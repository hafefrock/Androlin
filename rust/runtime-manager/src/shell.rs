//! Menjalankan satu perintah Bash di dalam rootfs lewat PRoot.
use std::io::Read;
use std::path::{Path, PathBuf};
use std::process::{Child, Command, Stdio};
use std::sync::{Arc, Mutex};

const MAX_OUTPUT: usize = 64 * 1024;

pub struct Config {
    /// Folder pustaka native aplikasi, berisi libproot.so.
    pub native_dir: PathBuf,
    pub rootfs: PathBuf,
    pub tmp_dir: PathBuf,
    /// Satu-satunya folder yang dipetakan dari aplikasi, sebagai /root/shared.
    pub shared_dir: PathBuf,
}

/// `script` kosong berarti Bash interaktif.
pub fn command(config: &Config, script: Option<&str>) -> Command {
    let lib = |name: &str| config.native_dir.join(name);
    let mut c = Command::new(lib("libproot.so"));
    c.env("LD_LIBRARY_PATH", &config.native_dir)
        .env("PROOT_LOADER", lib("libproot-loader.so"))
        .env("PROOT_TMP_DIR", &config.tmp_dir);
    if lib("libproot-loader32.so").exists() {
        c.env("PROOT_LOADER_32", lib("libproot-loader32.so"));
    }
    c.args(["--kill-on-exit", "--link2symlink", "-0", "-r"])
        .arg(&config.rootfs)
        .args(["-b", "/dev", "-b", "/proc", "-b", "/sys", "-w", "/root", "-b"])
        .arg({
            let mut bind = config.shared_dir.clone().into_os_string();
            bind.push(":/root/shared");
            bind
        })
        // `env -i` mencegah variabel Android bocor ke Ubuntu.
        .args([
            "/usr/bin/env",
            "-i",
            "HOME=/root",
            "PATH=/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
            "LANG=C.UTF-8",
        ]);
    match script {
        Some(script) => c.args(["TERM=dumb", "/bin/bash", "-lc", script]),
        None => c.args(["TERM=xterm-256color", "/bin/bash", "-l"]),
    };
    c
}

/// Ubuntu Base tidak membawa konfigurasi DNS.
pub fn prepare(config: &Config) -> std::io::Result<()> {
    let fail = |m: &str| Err(std::io::Error::other(m.to_owned()));
    if !config.native_dir.join("libproot.so").is_file() {
        return fail("PRoot tidak tersedia untuk ABI perangkat ini");
    }
    if !config.rootfs.join("usr/bin/bash").is_file() {
        return fail("Ubuntu belum terpasang atau tidak lengkap; pasang lewat menu pengaturan");
    }
    std::fs::create_dir_all(&config.tmp_dir)?;
    std::fs::create_dir_all(&config.shared_dir)?;
    let root = config.rootfs.canonicalize()?;
    // PRoot tidak bisa berganti pengguna sungguhan, jadi apt tidak memakai sandbox `_apt`.
    write_inside(&root, "etc/apt/apt.conf.d/99androlin", "APT::Sandbox::User \"root\";\n", true)?;
    write_inside(&root, "etc/resolv.conf", "nameserver 8.8.8.8\nnameserver 1.1.1.1\n", false)
}

/// Menulis berkas hanya jika foldernya benar-benar berada di dalam rootfs.
fn write_inside(root: &Path, path: &str, content: &str, replace: bool) -> std::io::Result<()> {
    let target = root.join(path);
    let (Some(parent), Some(name)) = (target.parent(), target.file_name()) else {
        return Ok(());
    };
    let Ok(parent) = parent.canonicalize() else {
        return Ok(());
    };
    if !parent.starts_with(root) {
        return Ok(());
    }
    let target = parent.join(name);
    let usable = std::fs::symlink_metadata(&target).is_ok_and(|m| m.is_file() && m.len() > 0);
    if usable && !replace {
        return Ok(());
    }
    let _ = std::fs::remove_file(&target);
    std::fs::write(target, content)
}

pub struct Session {
    child: Child,
    output: Arc<Mutex<Vec<u8>>>,
}

fn collect(mut from: impl Read + Send + 'static, into: Arc<Mutex<Vec<u8>>>) {
    std::thread::spawn(move || {
        let mut buffer = [0; 4096];
        while let Ok(n @ 1..) = from.read(&mut buffer) {
            let mut out = into.lock().unwrap_or_else(|e| e.into_inner());
            out.extend_from_slice(&buffer[..n]);
            let excess = out.len().saturating_sub(MAX_OUTPUT);
            out.drain(..excess);
        }
    });
}

impl Session {
    pub fn start(mut command: Command) -> std::io::Result<Self> {
        let mut child = command
            .stdin(Stdio::null())
            .stdout(Stdio::piped())
            .stderr(Stdio::piped())
            .spawn()?;
        let output = Arc::new(Mutex::new(Vec::new()));
        if let Some(out) = child.stdout.take() {
            collect(out, output.clone());
        }
        if let Some(err) = child.stderr.take() {
            collect(err, output.clone());
        }
        Ok(Self { child, output })
    }

    /// `None` berarti masih berjalan; -1 berarti dihentikan sinyal.
    pub fn exit_code(&mut self) -> Option<i32> {
        match self.child.try_wait() {
            Ok(status) => status.map(|s| s.code().unwrap_or(-1)),
            Err(_) => Some(-1),
        }
    }

    pub fn output(&self) -> String {
        String::from_utf8_lossy(&self.output.lock().unwrap_or_else(|e| e.into_inner())).into_owned()
    }

    pub fn stop(&mut self) {
        let _ = self.child.kill();
        let _ = self.child.wait();
    }
}

impl Drop for Session {
    fn drop(&mut self) {
        self.stop();
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::time::{Duration, Instant};

    fn sh(script: &str) -> Session {
        let mut c = Command::new("/bin/sh");
        c.args(["-c", script]);
        Session::start(c).unwrap()
    }

    fn wait_for(mut done: impl FnMut() -> bool) {
        let start = Instant::now();
        while !done() {
            assert!(start.elapsed() < Duration::from_secs(5));
            std::thread::sleep(Duration::from_millis(10));
        }
    }

    #[test]
    fn keluaran_dan_kode_keluar() {
        let mut s = sh("echo halo; echo galat >&2; exit 3");
        wait_for(|| s.exit_code().is_some() && s.output().len() >= 11);
        assert_eq!(s.exit_code(), Some(3));
        assert!(s.output().contains("halo") && s.output().contains("galat"));
    }

    #[test]
    fn pesan_jelas_bila_belum_siap_dan_folder_bersama_dipetakan() {
        let none = PathBuf::from("/tidak-ada");
        let config = Config {
            native_dir: none.clone(),
            rootfs: none.clone(),
            tmp_dir: none.clone(),
            shared_dir: "/data/shared".into(),
        };
        assert!(prepare(&config).unwrap_err().to_string().contains("PRoot"));
        let c = command(&config, None);
        assert!(c.get_args().any(|a| a == "/data/shared:/root/shared"));
    }

    #[cfg(unix)]
    #[test]
    fn tidak_menulis_menembus_symlink() {
        let d = std::env::temp_dir().join(format!("sh-link-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&d);
        std::fs::create_dir_all(d.join("root/etc")).unwrap();
        std::fs::create_dir_all(d.join("luar")).unwrap();
        std::fs::write(d.join("luar/data"), "asli").unwrap();
        std::os::unix::fs::symlink(d.join("luar/data"), d.join("root/etc/resolv.conf")).unwrap();
        std::os::unix::fs::symlink(d.join("luar"), d.join("root/etc/apt")).unwrap();
        std::fs::create_dir_all(d.join("luar/apt.conf.d")).unwrap();
        let root = d.join("root").canonicalize().unwrap();
        write_inside(&root, "etc/resolv.conf", "baru", false).unwrap();
        write_inside(&root, "etc/apt/apt.conf.d/99androlin", "baru", true).unwrap();
        assert_eq!(std::fs::read_to_string(d.join("luar/data")).unwrap(), "asli");
        assert_eq!(std::fs::read_to_string(d.join("root/etc/resolv.conf")).unwrap(), "baru");
        assert!(!d.join("luar/apt.conf.d/99androlin").exists());
        std::fs::remove_dir_all(d).unwrap();
    }

    #[test]
    fn bisa_dihentikan() {
        let mut s = sh("exec sleep 30");
        assert_eq!(s.exit_code(), None);
        s.stop();
        assert!(s.exit_code().is_some());
    }
}
