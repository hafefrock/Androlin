use desktop_core::DesktopState;
use ipc_protocol::Request;
use runtime_manager::shell::{self, Config, Session};
use serde_json::{json, Value};
use storage_engine::Store;

const STATE_KEY: &str = "desktop";

pub struct Core {
    store: Store,
    state: DesktopState,
    shell: Option<Session>,
}

impl Core {
    pub fn new(store: Store) -> Result<Self, String> {
        let state = match store.get(STATE_KEY).map_err(|e| e.to_string())? {
            // Data rusak tidak boleh membuat desktop gagal dibuka.
            Some(text) => serde_json::from_str(&text).unwrap_or_else(|e| {
                log::warn!("status tersimpan diabaikan: {e}");
                DesktopState::default()
            }),
            None => DesktopState::default(),
        };
        Ok(Self { store, state, shell: None })
    }

    fn shell_status(&mut self) -> Value {
        let (running, exit, output) = match self.shell.as_mut() {
            Some(s) => {
                let exit = s.exit_code();
                (exit.is_none(), exit, s.output())
            }
            None => (false, None, String::new()),
        };
        json!({ "ok": true, "shell": { "running": running, "exit": exit, "output": output } })
    }

    pub fn handle(&mut self, request: &str) -> Result<Value, String> {
        let request: Request = serde_json::from_str(request).map_err(|e| e.to_string())?;
        let mut next = self.state.clone();
        match request {
            Request::GetState => {}
            Request::TogglePin { key } => next.toggle_pin(&key),
            Request::RecordLaunch { key } => next.record_launch(&key),
            Request::SetWallpaper { uri } => next.wallpaper = uri,
            Request::Resources => {
                let usage = resource_monitor::current().map_err(|e| e.to_string())?;
                return Ok(json!({ "ok": true, "resources": usage }));
            }
            Request::ShellStart { script, native_dir, rootfs, tmp_dir } => {
                if self.shell.as_mut().is_some_and(|s| s.exit_code().is_none()) {
                    return Err("masih ada perintah yang berjalan".into());
                }
                let config = Config {
                    native_dir: native_dir.into(),
                    rootfs: rootfs.into(),
                    tmp_dir: tmp_dir.into(),
                };
                shell::prepare(&config).map_err(|e| e.to_string())?;
                let session = Session::start(shell::command(&config, &script))
                    .map_err(|e| format!("PRoot gagal dijalankan: {e}"))?;
                self.shell = Some(session);
                return Ok(self.shell_status());
            }
            Request::ShellStatus => return Ok(self.shell_status()),
            Request::ShellStop => {
                if let Some(s) = self.shell.as_mut() {
                    s.stop();
                }
                return Ok(self.shell_status());
            }
        }
        if next != self.state {
            let text = serde_json::to_string(&next).map_err(|e| e.to_string())?;
            self.store.set(STATE_KEY, &text).map_err(|e| e.to_string())?;
            self.state = next;
        }
        Ok(json!({ "ok": true, "state": self.state }))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn core() -> Core {
        Core::new(Store::in_memory().unwrap()).unwrap()
    }

    #[test]
    fn permintaan_mengubah_status() {
        let mut c = core();
        let r = c.handle(r#"{"type":"toggle_pin","key":"a/b"}"#).unwrap();
        assert_eq!(r["state"]["pinned"][0], "a/b");
    }

    #[test]
    fn status_bertahan_setelah_dibuka_ulang() {
        let path = std::env::temp_dir().join(format!("androlin-{}.db", std::process::id()));
        let _ = std::fs::remove_file(&path);
        Core::new(Store::open(&path).unwrap())
            .unwrap()
            .handle(r#"{"type":"set_wallpaper","uri":"content://x"}"#)
            .unwrap();
        let r = Core::new(Store::open(&path).unwrap())
            .unwrap()
            .handle(r#"{"type":"get_state"}"#)
            .unwrap();
        assert_eq!(r["state"]["wallpaper"], "content://x");
        std::fs::remove_file(path).unwrap();
    }

    #[test]
    fn permintaan_salah_menghasilkan_galat() {
        assert!(core().handle("bukan json").is_err());
    }
}
