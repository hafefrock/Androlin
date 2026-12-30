use jni::objects::JClass;
use jni::sys::jstring;
use jni::JNIEnv;

pub fn core_info() -> String {
    format!("Inti Rust {} ({})", env!("CARGO_PKG_VERSION"), std::env::consts::ARCH)
}

#[no_mangle]
pub extern "system" fn Java_id_androlin_app_NativeBridge_coreInfo<'l>(
    env: JNIEnv<'l>,
    _class: JClass<'l>,
) -> jstring {
    env.new_string(core_info())
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

#[cfg(test)]
mod tests {
    #[test]
    fn info_berisi_versi() {
        assert!(super::core_info().contains("0.1.0"));
    }
}
