//! Pesan bertipe antara Kotlin dan inti Rust (JSON).
use serde::Deserialize;

#[derive(Debug, Deserialize)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum Request {
    GetState,
    TogglePin { key: String },
    RecordLaunch { key: String },
    SetWallpaper { uri: Option<String> },
    Resources,
    Processes,
    SetWorkspace { index: usize },
    SetPanel { panel: String },
    TermText { id: u32 },
    ShellStart {
        script: String,
        native_dir: String,
        rootfs: String,
        tmp_dir: String,
        shared_dir: String,
    },
    ShellStatus,
    ShellStop,
    TermOpen {
        native_dir: String,
        rootfs: String,
        tmp_dir: String,
        shared_dir: String,
        rows: u16,
        cols: u16,
    },
    TermList,
    TermRead { id: u32, seen: u64, scroll: usize },
    TermWrite { id: u32, data: String },
    TermResize { id: u32, rows: u16, cols: u16 },
    TermClose { id: u32 },
}
