//! Status desktop dan aturannya, tanpa ketergantungan pada Android.
use serde::{Deserialize, Serialize};

const MAX_RECENT: usize = 4;
pub const WORKSPACES: usize = 3;

#[derive(Debug, Default, Clone, PartialEq, Serialize, Deserialize)]
#[serde(default)]
pub struct DesktopState {
    pub pinned: Vec<String>,
    pub recent: Vec<String>,
    pub wallpaper: Option<String>,
    /// Ruang kerja aktif, mulai dari 0.
    pub workspace: usize,
    /// Panel yang terbuka di tiap ruang kerja; kosong berarti desktop.
    pub panels: Vec<String>,
}

impl DesktopState {
    pub fn set_workspace(&mut self, index: usize) {
        self.workspace = index.min(WORKSPACES - 1);
    }

    pub fn set_panel(&mut self, panel: &str) {
        self.workspace = self.workspace.min(WORKSPACES - 1);
        self.panels.resize(WORKSPACES, String::new());
        self.panels[self.workspace] = panel.to_owned();
    }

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
    fn tiap_ruang_kerja_mengingat_panelnya() {
        let mut s = DesktopState::default();
        s.set_panel("TERMINAL");
        s.set_workspace(1);
        s.set_panel("DRAWER");
        s.set_workspace(99);
        assert_eq!(s.workspace, WORKSPACES - 1);
        assert_eq!(s.panels, ["TERMINAL", "DRAWER", ""]);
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
