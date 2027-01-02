//! Pemakaian sumber daya proses Androlin, dibaca dari /proc.
use serde::Serialize;

#[derive(Debug, Default, PartialEq, Serialize)]
pub struct Usage {
    pub rss_kb: u64,
    pub threads: u64,
}

pub fn parse_status(text: &str) -> Usage {
    let field = |name: &str| {
        text.lines()
            .find_map(|l| l.strip_prefix(name))
            .and_then(|v| v.split_whitespace().next())
            .and_then(|v| v.parse().ok())
            .unwrap_or(0)
    };
    Usage { rss_kb: field("VmRSS:"), threads: field("Threads:") }
}

pub fn current() -> std::io::Result<Usage> {
    std::fs::read_to_string("/proc/self/status").map(|t| parse_status(&t))
}

#[derive(Debug, PartialEq, Serialize)]
pub struct Process {
    pub pid: u32,
    pub name: String,
    pub rss_kb: u64,
}

fn value<'a>(text: &'a str, name: &str) -> Option<&'a str> {
    text.lines().find_map(|l| l.strip_prefix(name)).map(str::trim)
}

/// Proses milik pengguna (UID) yang sama, yaitu milik aplikasi ini. Terbesar lebih dulu.
pub fn processes() -> std::io::Result<Vec<Process>> {
    let uid = |text: &str| value(text, "Uid:").and_then(|v| v.split_whitespace().next().map(str::to_owned));
    let own = uid(&std::fs::read_to_string("/proc/self/status")?);
    let mut list: Vec<Process> = std::fs::read_dir("/proc")?
        .flatten()
        .filter_map(|entry| {
            let pid = entry.file_name().to_str()?.parse().ok()?;
            // Proses bisa selesai saat daftar dibaca; lewati saja.
            let text = std::fs::read_to_string(entry.path().join("status")).ok()?;
            (uid(&text) == own).then(|| Process {
                pid,
                name: value(&text, "Name:").unwrap_or("?").to_owned(),
                rss_kb: parse_status(&text).rss_kb,
            })
        })
        .collect();
    list.sort_by_key(|p| std::cmp::Reverse(p.rss_kb));
    Ok(list)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn daftar_memuat_proses_sendiri() {
        let me = std::process::id();
        assert!(processes().unwrap().iter().any(|p| p.pid == me && p.rss_kb > 0));
    }

    #[test]
    fn membaca_rss_dan_thread() {
        let u = parse_status("Name:\tx\nVmRSS:\t  1234 kB\nThreads:\t7\n");
        assert_eq!(u, Usage { rss_kb: 1234, threads: 7 });
    }
}
