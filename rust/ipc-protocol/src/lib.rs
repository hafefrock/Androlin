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
    ShellStart {
        script: String,
        native_dir: String,
        rootfs: String,
        tmp_dir: String,
    },
    ShellStatus,
    ShellStop,
}
