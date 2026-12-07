// Virtual-microphone integration follows the same approach as MicYou (GPL-3.0).

use std::os::windows::process::CommandExt;
use std::path::{Path, PathBuf};
use std::process::{Command, Stdio};
use std::time::{Duration, Instant};

const CREATE_NO_WINDOW: u32 = 0x0800_0000;

pub const DRIVER_NAME: &str = "SteamStreamingMicrophone";

const SCRIPT_TIMEOUT: Duration = Duration::from_secs(300);
const ENDPOINT_WAIT: Duration = Duration::from_secs(20);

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

    if code != 0 && code != 3010 {
        return Err(format!("script_failed: {code}"));
    }
    Ok(())
}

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
