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

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn membaca_rss_dan_thread() {
        let u = parse_status("Name:\tx\nVmRSS:\t  1234 kB\nThreads:\t7\n");
        assert_eq!(u, Usage { rss_kb: 1234, threads: 7 });
    }
}
