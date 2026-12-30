//! Status desktop dan aturannya, tanpa ketergantungan pada Android.
use serde::{Deserialize, Serialize};

const MAX_RECENT: usize = 4;

#[derive(Debug, Default, Clone, PartialEq, Serialize, Deserialize)]
#[serde(default)]
pub struct DesktopState {
    pub pinned: Vec<String>,
    pub recent: Vec<String>,
    pub wallpaper: Option<String>,
}

impl DesktopState {
    pub fn toggle_pin(&mut self, key: &str) {
        match self.pinned.iter().position(|k| k == key) {
            Some(i) => {
                self.pinned.remove(i);
            }
            None => self.pinned.push(key.to_owned()),
        }
    }

    pub fn record_launch(&mut self, key: &str) {
        self.recent.retain(|k| k != key);
        self.recent.insert(0, key.to_owned());
        self.recent.truncate(MAX_RECENT);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sematan_bisa_dipasang_dan_dilepas() {
        let mut s = DesktopState::default();
        s.toggle_pin("a");
        assert_eq!(s.pinned, ["a"]);
        s.toggle_pin("a");
        assert!(s.pinned.is_empty());
    }

    #[test]
    fn terbaru_unik_dan_dibatasi() {
        let mut s = DesktopState::default();
        for k in ["a", "b", "c", "d", "e", "c"] {
            s.record_launch(k);
        }
        assert_eq!(s.recent, ["c", "e", "d", "b"]);
    }
}
