//! Windows virtual-microphone integration.
//!
//! Nexus uses Valve's WHQL-signed Steam Streaming audio driver (the same
//! approach as MicYou, GPL-3.0) so the phone can appear as a normal recording
//! endpoint. This module reports whether the driver/endpoint is present and
//! runs the bundled setup scripts on demand from Settings: the per-user
//! installer never touches the driver, and the `pnputil` step gets its own UAC
//! prompt only when the user asks for microphone mode.

use std::os::windows::process::CommandExt;
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::time::{Duration, Instant};

/// Detach the helper from the GUI process so no console window flashes.
const CREATE_NO_WINDOW: u32 = 0x0800_0000;

/// Names exposed by Valve's driver; Windows appends an endpoint index in some
/// locales, so match the stable prefix.
pub const DRIVER_NAME: &str = "SteamStreamingMicrophone";

/// A UAC prompt can stay open indefinitely, so setup is bounded.
const SCRIPT_TIMEOUT: Duration = Duration::from_secs(300);
/// Endpoints are created asynchronously after the driver package is added.
const ENDPOINT_WAIT: Duration = Duration::from_secs(20);

/// The driver package is staged even if its endpoint is disabled.
pub fn driver_present() -> bool {
    let windir = std::env::var_os("WINDIR")
        .map(PathBuf::from)
        .unwrap_or_else(|| PathBuf::from(r"C:\Windows"));
    windir
        .join("System32")
        .join("drivers")
        .join(format!("{DRIVER_NAME}.sys"))
        .is_file()
}

/// The render endpoint is present, which is what the app needs to route into.
pub fn is_installed() -> bool {
    crate::mic_output::list_outputs()
        .unwrap_or_default()
        .iter()
        .any(|device| {
            device
                .name
                .to_lowercase()
                .contains("steam streaming microphone")
        })
}

/// Locate a helper script in the installed layout or a development checkout.
pub fn script_path(name: &str) -> Option<PathBuf> {
    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            let installed = dir.join("resources/steam-audio").join(name);
            if installed.is_file() {
                return Some(installed);
            }
        }
    }
    let dev = Path::new(env!("CARGO_MANIFEST_DIR"))
        .join("resources/steam-audio")
        .join(name);
    dev.is_file().then_some(dev)
}

/// Run a helper script through one elevated PowerShell process.
fn run_elevated(script: &Path) -> Result<(), String> {
    let script_arg = format!("'{}'", script.to_string_lossy().replace('\'', "''"));
    let command = format!(
        "$p = Start-Process -FilePath 'powershell.exe' -ArgumentList @('-NoProfile','-ExecutionPolicy','Bypass','-File',{script_arg}) -Verb RunAs -WindowStyle Hidden -Wait -PassThru; exit $p.ExitCode"
    );

    let mut child = Command::new("powershell.exe")
        .args(["-NoProfile", "-NonInteractive", "-Command", &command])
        .creation_flags(CREATE_NO_WINDOW)
        .stdin(Stdio::null())
        .stdout(Stdio::null())
        .stderr(Stdio::null())
        .spawn()
        .map_err(|e| format!("start_elevation: {e}"))?;

    let deadline = Instant::now() + SCRIPT_TIMEOUT;
    let code = loop {
        match child.try_wait() {
            Ok(Some(status)) => break status.code().unwrap_or(-1),
            Ok(None) if Instant::now() < deadline => {
                std::thread::sleep(Duration::from_millis(200));
            }
            Ok(None) => {
                let _ = child.kill();
                return Err("script_timeout".to_string());
            }
            Err(e) => return Err(format!("wait_script: {e}")),
        }
    };

    // UAC cancellation surfaces as a non-zero outer PowerShell exit because
    // Start-Process throws before the inner script runs.
    if code != 0 && code != 3010 {
        return Err(format!("script_failed: {code}"));
    }
    Ok(())
}

/// Install and configure the driver through one elevated PowerShell process.
/// The caller re-reads [`is_installed`] afterwards: exit code 3010 means the
/// package was staged and the endpoint only appears after a reboot.
pub fn install() -> Result<(), String> {
    let script = script_path("install.ps1").ok_or_else(|| "install_script_missing".to_string())?;
    run_elevated(&script)?;

    let wait_until = Instant::now() + ENDPOINT_WAIT;
    while Instant::now() < wait_until {
        if is_installed() {
            break;
        }
        std::thread::sleep(Duration::from_millis(250));
    }
    Ok(())
}

/// Remove the driver packages and their device instances. Unlike uninstalling
/// Nexus, this is an explicit user action, so it also waits for the endpoint to
/// disappear before reporting success.
pub fn uninstall() -> Result<(), String> {
    let script =
        script_path("uninstall.ps1").ok_or_else(|| "uninstall_script_missing".to_string())?;
    run_elevated(&script)?;

    let wait_until = Instant::now() + ENDPOINT_WAIT;
    while Instant::now() < wait_until {
        if !is_installed() && !driver_present() {
            return Ok(());
        }
        std::thread::sleep(Duration::from_millis(250));
    }
    Err("uninstall_incomplete".to_string())
}
