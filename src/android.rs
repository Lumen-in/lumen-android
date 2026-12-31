//! Android's entry point: the system loads the app as a library and calls `android_main`.

use std::sync::OnceLock;
use std::sync::atomic::{AtomicBool, Ordering};

use android_activity::AndroidApp;

static APP: OnceLock<AndroidApp> = OnceLock::new();
static STARTED: AtomicBool = AtomicBool::new(false);

pub fn app() -> Option<AndroidApp> {
    APP.get().cloned()
}

#[unsafe(no_mangle)]
fn android_main(app: AndroidApp) {
    // The window system can only be set up once in a process: start over in a new one.
    if STARTED.swap(true, Ordering::SeqCst) {
        std::process::exit(0);
    }
    if let Some(dir) = app.internal_data_path() {
        let certs = certificates(&dir);
        // SAFETY: nothing else is running yet to read the environment.
        unsafe {
            std::env::set_var("HOME", &dir);
            std::env::set_var("XDG_DATA_HOME", dir.join("data"));
            std::env::set_var("XDG_CONFIG_HOME", dir.join("config"));
            std::env::set_var("XDG_CACHE_HOME", dir.join("cache"));
            std::env::set_var("YTM_DATA_DIR", dir.join("data"));
            if let Some(file) = certs {
                std::env::set_var("SSL_CERT_FILE", file);
            }
        }
        let _ = std::fs::create_dir_all(dir.join("data"));
    }
    let _ = APP.set(app);
    if let Err(e) = crate::main() {
        log::error!("failed to start: {e}");
    }
    std::process::exit(0);
}

/// The system's certificates in one file: the built-in OpenSSL can't read Android's
/// folder of them, so no secure connection would work.
fn certificates(dir: &std::path::Path) -> Option<std::path::PathBuf> {
    let folder = ["/apex/com.android.conscrypt/cacerts", "/system/etc/security/cacerts"]
        .into_iter()
        .find(|d| std::path::Path::new(d).is_dir())?;
    let mut all = Vec::new();
    for entry in std::fs::read_dir(folder).ok()?.flatten() {
        if let Ok(pem) = std::fs::read(entry.path()) {
            all.extend(pem);
            all.push(b'\n');
        }
    }
    let file = dir.join("cacerts.pem");
    std::fs::write(&file, all).ok()?;
    Some(file)
}
