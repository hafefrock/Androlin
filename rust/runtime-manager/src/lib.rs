//! Pemasangan rootfs: verifikasi SHA-256 lalu ekstraksi yang aman.
use flate2::read::GzDecoder;
use sha2::{Digest, Sha256};
use std::fs::{self, File};
use std::io;
use std::path::{Component, Path};
use tar::{Archive, EntryType};

pub mod shell;

type Result<T> = std::result::Result<T, String>;

fn text<E: std::fmt::Display>(e: E) -> String {
    e.to_string()
}

/// Mengambil hash untuk `name` dari isi berkas SHA256SUMS.
pub fn expected_hash<'a>(sums: &'a str, name: &str) -> Option<&'a str> {
    sums.lines().find_map(|line| {
        let (hash, file) = line.split_once(' ')?;
        (file.trim_start_matches([' ', '*']) == name).then_some(hash)
    })
}

pub fn file_hash(path: &Path) -> Result<String> {
    let mut hasher = Sha256::new();
    io::copy(&mut File::open(path).map_err(text)?, &mut hasher).map_err(text)?;
    Ok(hasher.finalize().iter().map(|b| format!("{b:02x}")).collect())
}

/// `dest` baru muncul jika seluruh proses berhasil.
pub fn install(archive: &Path, sums: &str, name: &str, dest: &Path) -> Result<()> {
    let expected = expected_hash(sums, name).ok_or("hash berkas tidak ada di SHA256SUMS")?;
    if !file_hash(archive)?.eq_ignore_ascii_case(expected) {
        return Err("hash tidak cocok, unduhan ditolak".into());
    }
    if dest.exists() {
        return Err("rootfs sudah terpasang".into());
    }
    let tmp = dest.with_extension("tmp");
    if tmp.exists() {
        fs::remove_dir_all(&tmp).map_err(text)?;
    }
    fs::create_dir_all(&tmp).map_err(text)?;
    if let Err(e) = extract(archive, &tmp) {
        let _ = fs::remove_dir_all(&tmp);
        return Err(e);
    }
    fs::rename(&tmp, dest).map_err(text)
}

/// `remove_dir_all` tidak mengikuti symlink, jadi berkas di luar rootfs aman.
pub fn remove(rootfs: &Path) -> Result<()> {
    if !rootfs.exists() {
        return Ok(());
    }
    // Ganti nama dulu agar penghapusan yang terputus tidak dianggap terpasang.
    let tmp = rootfs.with_extension("tmp");
    if tmp.exists() {
        fs::remove_dir_all(&tmp).map_err(text)?;
    }
    fs::rename(rootfs, &tmp).map_err(text)?;
    fs::remove_dir_all(tmp).map_err(text)
}

fn extract(archive: &Path, root: &Path) -> Result<()> {
    let root = root.canonicalize().map_err(text)?;
    let mut tar = Archive::new(GzDecoder::new(File::open(archive).map_err(text)?));
    for entry in tar.entries().map_err(text)? {
        let mut entry = entry.map_err(text)?;
        match entry.header().entry_type() {
            // Berkas perangkat tidak bisa dibuat tanpa root.
            EntryType::Char | EntryType::Block | EntryType::Fifo => {}
            // Android melarang hard link, jadi isinya disalin.
            EntryType::Link => {
                let path = entry.path().map_err(text)?.into_owned();
                let target = entry
                    .link_name()
                    .map_err(text)?
                    .ok_or("hard link tanpa tujuan")?
                    .into_owned();
                copy_link(&root, &target, &path)?;
            }
            _ => {
                entry.unpack_in(&root).map_err(text)?;
            }
        }
    }
    Ok(())
}

fn is_plain(path: &Path) -> bool {
    path.components()
        .all(|c| matches!(c, Component::Normal(_) | Component::CurDir))
}

fn copy_link(root: &Path, target: &Path, path: &Path) -> Result<()> {
    if !is_plain(target) || !is_plain(path) {
        return Err("jalur hard link tidak aman".into());
    }
    let source = root.join(target).canonicalize().map_err(text)?;
    let dest = root.join(path);
    let parent = dest.parent().ok_or("jalur tidak valid")?;
    let parent = parent.canonicalize().map_err(text)?;
    if !source.starts_with(root) || !parent.starts_with(root) {
        return Err("hard link keluar dari rootfs".into());
    }
    fs::copy(source, parent.join(dest.file_name().ok_or("jalur tidak valid")?)).map_err(text)?;
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;
    use flate2::{write::GzEncoder, Compression};

    fn sample(dir: &Path) -> std::path::PathBuf {
        let path = dir.join("a.tar.gz");
        let gz = GzEncoder::new(File::create(&path).unwrap(), Compression::fast());
        let mut tar = tar::Builder::new(gz);
        let mut h = tar::Header::new_gnu();
        h.set_size(2);
        h.set_mode(0o755);
        tar.append_data(&mut h, "usr/bin/sh", &b"hi"[..]).unwrap();
        let mut l = tar::Header::new_gnu();
        l.set_entry_type(EntryType::Link);
        l.set_size(0);
        tar.append_link(&mut l, "usr/bin/dash", "usr/bin/sh").unwrap();
        tar.into_inner().unwrap().finish().unwrap();
        path
    }

    fn dir(name: &str) -> std::path::PathBuf {
        let d = std::env::temp_dir().join(format!("rm-{name}-{}", std::process::id()));
        let _ = fs::remove_dir_all(&d);
        fs::create_dir_all(&d).unwrap();
        d
    }

    #[test]
    fn pasang_dan_salin_hard_link() {
        let d = dir("ok");
        let a = sample(&d);
        let sums = format!("{} *a.tar.gz\n", file_hash(&a).unwrap());
        install(&a, &sums, "a.tar.gz", &d.join("root")).unwrap();
        assert_eq!(fs::read(d.join("root/usr/bin/dash")).unwrap(), b"hi");
        fs::remove_dir_all(d).unwrap();
    }

    #[cfg(unix)]
    #[test]
    fn hapus_tidak_mengikuti_symlink() {
        let d = dir("rm");
        fs::create_dir_all(d.join("luar")).unwrap();
        fs::write(d.join("luar/aman"), "x").unwrap();
        fs::create_dir_all(d.join("root")).unwrap();
        std::os::unix::fs::symlink(d.join("luar"), d.join("root/tautan")).unwrap();
        remove(&d.join("root")).unwrap();
        assert!(!d.join("root").exists());
        assert!(d.join("luar/aman").exists());
        fs::remove_dir_all(d).unwrap();
    }

    #[test]
    fn hash_salah_ditolak() {
        let d = dir("bad");
        let a = sample(&d);
        let sums = format!("{} *a.tar.gz\n", "0".repeat(64));
        assert!(install(&a, &sums, "a.tar.gz", &d.join("root")).is_err());
        assert!(!d.join("root").exists());
        fs::remove_dir_all(d).unwrap();
    }
}
