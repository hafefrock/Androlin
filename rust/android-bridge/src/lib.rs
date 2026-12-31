mod core;

use crate::core::Core;
use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;
use std::panic::{catch_unwind, AssertUnwindSafe};
use std::path::Path;
use std::sync::{Mutex, MutexGuard};
use storage_engine::Store;

static CORE: Mutex<Option<Core>> = Mutex::new(None);

fn lock() -> MutexGuard<'static, Option<Core>> {
    CORE.lock().unwrap_or_else(|e| e.into_inner())
}

fn init_logging() {
    #[cfg(target_os = "android")]
    android_logger::init_once(
        android_logger::Config::default()
            .with_max_level(log::LevelFilter::Info)
            .with_tag("androlin"),
    );
}

fn error_json(message: &str) -> String {
    log::error!("{message}");
    serde_json::json!({ "ok": false, "error": message }).to_string()
}

fn reply(env: &mut JNIEnv, text: String) -> jstring {
    env.new_string(text)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn open(path: &str) -> Result<(), String> {
    let mut core = lock();
    if core.is_none() {
        let store = Store::open(Path::new(path)).map_err(|e| e.to_string())?;
        *core = Some(Core::new(store)?);
        log::info!("inti siap");
    }
    Ok(())
}

#[no_mangle]
pub extern "system" fn Java_id_androlin_app_NativeBridge_coreInfo<'l>(
    mut env: JNIEnv<'l>,
    _class: JClass<'l>,
) -> jstring {
    let info = format!("Inti Rust {} ({})", env!("CARGO_PKG_VERSION"), std::env::consts::ARCH);
    reply(&mut env, info)
}

#[no_mangle]
pub extern "system" fn Java_id_androlin_app_NativeBridge_init<'l>(
    mut env: JNIEnv<'l>,
    _class: JClass<'l>,
    path: JString<'l>,
) -> jstring {
    init_logging();
    let result = env
        .get_string(&path)
        .map_err(|e| e.to_string())
        .and_then(|p| open(&String::from(p)));
    let text = match result {
        Ok(()) => r#"{"ok":true}"#.to_owned(),
        Err(e) => error_json(&e),
    };
    reply(&mut env, text)
}

#[no_mangle]
pub extern "system" fn Java_id_androlin_app_NativeBridge_request<'l>(
    mut env: JNIEnv<'l>,
    _class: JClass<'l>,
    request: JString<'l>,
) -> jstring {
    let result = env
        .get_string(&request)
        .map_err(|e| e.to_string())
        .and_then(|r| match lock().as_mut() {
            Some(core) => {
                let request = String::from(r);
                catch_unwind(AssertUnwindSafe(|| core.handle(&request)))
                    .unwrap_or_else(|_| Err("kesalahan internal di inti".to_owned()))
            }
            None => Err("inti belum diinisialisasi".to_owned()),
        });
    let text = match result {
        Ok(value) => value.to_string(),
        Err(e) => error_json(&e),
    };
    reply(&mut env, text)
}

#[no_mangle]
pub extern "system" fn Java_id_androlin_app_NativeBridge_shutdown<'l>(
    _env: JNIEnv<'l>,
    _class: JClass<'l>,
) {
    lock().take();
}

/// Lama berjalan: panggil dari thread latar belakang. Tidak memakai kunci `CORE`.
#[no_mangle]
pub extern "system" fn Java_id_androlin_app_NativeBridge_installRootfs<'l>(
    mut env: JNIEnv<'l>,
    _class: JClass<'l>,
    archive: JString<'l>,
    sums: JString<'l>,
    name: JString<'l>,
    dest: JString<'l>,
) -> jstring {
    let mut read = |s: &JString| env.get_string(s).map(String::from).map_err(|e| e.to_string());
    let result = (|| {
        let (archive, sums, name, dest) = (read(&archive)?, read(&sums)?, read(&name)?, read(&dest)?);
        runtime_manager::install(Path::new(&archive), &sums, &name, Path::new(&dest))
    })();
    let text = match result {
        Ok(()) => r#"{"ok":true}"#.to_owned(),
        Err(e) => error_json(&e),
    };
    reply(&mut env, text)
}

/// Lama berjalan: panggil dari thread latar belakang.
#[no_mangle]
pub extern "system" fn Java_id_androlin_app_NativeBridge_removeRootfs<'l>(
    mut env: JNIEnv<'l>,
    _class: JClass<'l>,
    path: JString<'l>,
) -> jstring {
    let result = env
        .get_string(&path)
        .map_err(|e| e.to_string())
        .and_then(|p| runtime_manager::remove(Path::new(&String::from(p))));
    let text = match result {
        Ok(()) => r#"{"ok":true}"#.to_owned(),
        Err(e) => error_json(&e),
    };
    reply(&mut env, text)
}
