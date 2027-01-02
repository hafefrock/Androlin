//! Sesi terminal: proses di balik PTY dengan layar yang diurai oleh vt100.
use std::collections::BTreeMap;
use std::fs::{File, OpenOptions};
use std::io::{self, Read, Write};
use std::os::fd::{AsRawFd, FromRawFd};
use std::os::unix::process::CommandExt;
use std::process::{Child, Command, Stdio};
use std::sync::mpsc::{sync_channel, SyncSender};
use std::sync::{Arc, Mutex, MutexGuard};

const SCROLLBACK: usize = 2000;
const MAX_SESSIONS: usize = 4;

struct Screen {
    parser: vt100::Parser,
    version: u64,
}

fn lock(screen: &Mutex<Screen>) -> MutexGuard<'_, Screen> {
    screen.lock().unwrap_or_else(|e| e.into_inner())
}

pub struct Snapshot {
    pub version: u64,
    pub lines: Vec<String>,
    /// (baris, kolom); `None` jika disembunyikan atau sedang melihat riwayat.
    pub cursor: Option<(u16, u16)>,
    pub app_cursor: bool,
    pub scroll: usize,
}

pub struct Terminal {
    master: File,
    input: SyncSender<Vec<u8>>,
    child: Child,
    screen: Arc<Mutex<Screen>>,
}

fn check(result: libc::c_int) -> io::Result<libc::c_int> {
    if result < 0 {
        Err(io::Error::last_os_error())
    } else {
        Ok(result)
    }
}

fn open_pty() -> io::Result<(File, File)> {
    // SAFETY: fd baru langsung dimiliki `File`; buffer ptsname_r cukup besar dan diakhiri NUL.
    unsafe {
        let fd = check(libc::posix_openpt(libc::O_RDWR | libc::O_NOCTTY | libc::O_CLOEXEC))?;
        let master = File::from_raw_fd(fd);
        check(libc::grantpt(fd))?;
        check(libc::unlockpt(fd))?;
        let mut name = [0 as libc::c_char; 128];
        if libc::ptsname_r(fd, name.as_mut_ptr(), name.len()) != 0 {
            return Err(io::Error::last_os_error());
        }
        let path = std::ffi::CStr::from_ptr(name.as_ptr()).to_string_lossy().into_owned();
        let slave = OpenOptions::new().read(true).write(true).open(path)?;
        Ok((master, slave))
    }
}

fn set_window(fd: libc::c_int, rows: u16, cols: u16) -> io::Result<()> {
    let size = libc::winsize { ws_row: rows, ws_col: cols, ws_xpixel: 0, ws_ypixel: 0 };
    // SAFETY: TIOCSWINSZ hanya membaca struktur `winsize` yang valid.
    check(unsafe { libc::ioctl(fd, libc::TIOCSWINSZ as _, &size) }).map(drop)
}

fn clamp(rows: u16, cols: u16) -> (u16, u16) {
    (rows.clamp(2, 200), cols.clamp(10, 300))
}

impl Terminal {
    pub fn spawn(mut command: Command, rows: u16, cols: u16) -> io::Result<Self> {
        let (rows, cols) = clamp(rows, cols);
        let (master, slave) = open_pty()?;
        set_window(master.as_raw_fd(), rows, cols)?;
        command
            .stdin(Stdio::from(slave.try_clone()?))
            .stdout(Stdio::from(slave.try_clone()?))
            .stderr(Stdio::from(slave));
        // SAFETY: hanya memanggil fungsi yang aman setelah fork (setsid, ioctl).
        unsafe {
            command.pre_exec(|| {
                check(libc::setsid())?;
                check(libc::ioctl(0, libc::TIOCSCTTY as _, 0))?;
                Ok(())
            });
        }
        let child = command.spawn()?;
        // Menutup salinan PTY sisi anak agar pembacaan berakhir saat proses keluar.
        drop(command);

        let screen = Arc::new(Mutex::new(Screen {
            parser: vt100::Parser::new(rows, cols, SCROLLBACK),
            version: 1,
        }));
        let (mut reader, shared) = (master.try_clone()?, screen.clone());
        std::thread::spawn(move || {
            let mut buffer = [0; 4096];
            while let Ok(n @ 1..) = reader.read(&mut buffer) {
                let mut s = lock(&shared);
                s.parser.process(&buffer[..n]);
                s.version += 1;
            }
        });
        // Thread penulis: program yang tidak membaca masukan tidak boleh membekukan pemanggil.
        let (input, queue) = sync_channel::<Vec<u8>>(256);
        let mut writer = master.try_clone()?;
        std::thread::spawn(move || {
            for data in queue {
                if writer.write_all(&data).is_err() {
                    break;
                }
            }
        });
        Ok(Self { master, input, child, screen })
    }

    pub fn write(&mut self, data: &[u8]) -> io::Result<()> {
        self.input
            .try_send(data.to_vec())
            .map_err(|_| io::Error::other("terminal tidak menerima masukan"))
    }

    pub fn resize(&mut self, rows: u16, cols: u16) -> io::Result<()> {
        let (rows, cols) = clamp(rows, cols);
        set_window(self.master.as_raw_fd(), rows, cols)?;
        let mut s = lock(&self.screen);
        s.parser.screen_mut().set_size(rows, cols);
        s.version += 1;
        Ok(())
    }

    /// `None` berarti masih berjalan; -1 berarti dihentikan sinyal.
    pub fn exit_code(&mut self) -> Option<i32> {
        match self.child.try_wait() {
            Ok(status) => status.map(|s| s.code().unwrap_or(-1)),
            Err(_) => Some(-1),
        }
    }

    /// `scroll` adalah jumlah baris riwayat di atas layar aktif.
    pub fn snapshot(&self, scroll: usize) -> Snapshot {
        let mut s = lock(&self.screen);
        let version = s.version;
        let screen = s.parser.screen_mut();
        screen.set_scrollback(scroll);
        let scroll = screen.scrollback();
        let (_, cols) = screen.size();
        let lines = screen.rows(0, cols).collect();
        let cursor = (scroll == 0 && !screen.hide_cursor()).then(|| screen.cursor_position());
        let app_cursor = screen.application_cursor();
        screen.set_scrollback(0);
        Snapshot { version, lines, cursor, app_cursor, scroll }
    }

    /// Seluruh riwayat dan layar aktif sebagai teks.
    pub fn text(&self) -> String {
        let mut s = lock(&self.screen);
        let screen = s.parser.screen_mut();
        let (rows, cols) = screen.size();
        let rows = usize::from(rows);
        screen.set_scrollback(usize::MAX);
        let mut offset = screen.scrollback();
        let mut lines: Vec<String> = Vec::new();
        loop {
            screen.set_scrollback(offset);
            lines.extend(screen.rows(0, cols));
            if offset == 0 {
                break;
            }
            if offset < rows {
                screen.set_scrollback(0);
                lines.extend(screen.rows(0, cols).skip(rows - offset));
                break;
            }
            offset -= rows;
        }
        screen.set_scrollback(0);
        let mut text = lines.iter().map(|l| l.trim_end()).collect::<Vec<_>>().join("\n");
        text.truncate(text.trim_end().len());
        text.push('\n');
        text
    }

    pub fn version(&self) -> u64 {
        lock(&self.screen).version
    }
}

impl Drop for Terminal {
    fn drop(&mut self) {
        // Hanya kirim sinyal selama PID belum dipungut, supaya tidak salah sasaran.
        if self.exit_code().is_none() {
            // SAFETY: anak adalah pemimpin grup prosesnya sendiri (setsid).
            unsafe { libc::kill(-(self.child.id() as libc::pid_t), libc::SIGHUP) };
            let _ = self.child.kill();
            let _ = self.child.wait();
        }
    }
}

#[derive(Default)]
pub struct Terminals {
    sessions: BTreeMap<u32, Terminal>,
    last_id: u32,
}

impl Terminals {
    pub fn open(&mut self, command: Command, rows: u16, cols: u16) -> io::Result<u32> {
        if self.sessions.len() >= MAX_SESSIONS {
            return Err(io::Error::other("batas 4 sesi tercapai"));
        }
        let terminal = Terminal::spawn(command, rows, cols)?;
        self.last_id += 1;
        self.sessions.insert(self.last_id, terminal);
        Ok(self.last_id)
    }

    pub fn get(&mut self, id: u32) -> Option<&mut Terminal> {
        self.sessions.get_mut(&id)
    }

    pub fn close(&mut self, id: u32) {
        self.sessions.remove(&id);
    }

    pub fn ids(&self) -> Vec<u32> {
        self.sessions.keys().copied().collect()
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::{Duration, Instant};

    fn sh(script: &str) -> Terminal {
        let mut c = Command::new("/bin/sh");
        c.args(["-c", script]);
        Terminal::spawn(c, 10, 40).unwrap()
    }

    fn wait_for(t: &mut Terminal, mut done: impl FnMut(&mut Terminal) -> bool) {
        let start = Instant::now();
        while !done(t) {
            assert!(start.elapsed() < Duration::from_secs(5), "{:?}", t.snapshot(0).lines);
            std::thread::sleep(Duration::from_millis(10));
        }
    }

    fn shows(t: &mut Terminal, text: &str) {
        wait_for(t, |t| t.snapshot(0).lines.iter().any(|l| l.contains(text)));
    }

    #[test]
    fn masukan_dan_ukuran_sampai_ke_proses() {
        let mut t = sh("[ -t 0 ] && echo tty; read x; echo dapat-$x; stty size; read y");
        shows(&mut t, "tty");
        t.resize(12, 50).unwrap();
        t.write(b"abc\r").unwrap();
        shows(&mut t, "dapat-abc");
        shows(&mut t, "12 50");
    }

    #[test]
    fn tulisan_besar_tidak_memblokir() {
        let mut t = sh("stty raw; echo siap; exec sleep 30");
        shows(&mut t, "siap");
        let start = Instant::now();
        t.write(&vec![b'x'; 1 << 20]).unwrap();
        assert!(start.elapsed() < Duration::from_secs(1));
    }

    #[test]
    fn ctrl_c_menghentikan_proses() {
        let mut t = sh("echo siap; exec sleep 30");
        shows(&mut t, "siap");
        t.write(&[3]).unwrap();
        wait_for(&mut t, |t| t.exit_code().is_some());
    }

    #[test]
    fn riwayat_bisa_digulir_melebihi_satu_layar() {
        let mut t = sh("i=0; while [ $i -lt 100 ]; do echo baris$i; i=$((i+1)); done; echo tamat");
        shows(&mut t, "tamat");
        let s = t.snapshot(9999);
        assert!(s.scroll > 10);
        assert_eq!(s.lines[0], "baris0");
    }

    #[test]
    fn teks_memuat_seluruh_riwayat_tanpa_ganda() {
        for total in [3, 9, 20, 95, 100] {
            let mut t = sh(&format!("i=0; while [ $i -lt {total} ]; do echo b$i; i=$((i+1)); done; printf tamat"));
            shows(&mut t, "tamat");
            let expected: String = (0..total).map(|i| format!("b{i}\n")).collect::<String>() + "tamat\n";
            assert_eq!(t.text(), expected);
        }
    }

    #[test]
    fn jumlah_sesi_dibatasi() {
        let mut all = Terminals::default();
        let open = |all: &mut Terminals| {
            let mut c = Command::new("/bin/sleep");
            c.arg("5");
            all.open(c, 10, 40)
        };
        for _ in 0..MAX_SESSIONS {
            open(&mut all).unwrap();
        }
        assert!(open(&mut all).is_err());
        all.close(1);
        assert_eq!(all.ids(), [2, 3, 4]);
    }
}
