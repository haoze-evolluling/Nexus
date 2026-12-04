//! Windows virtual-microphone integration.
//!
//! Nexus uses Valve's WHQL-signed Steam Streaming audio driver (the same
//! approach as MicYou, GPL-3.0) so the phone can appear as a normal recording
//! endpoint. The installer stages the driver with `pnputil` and configures the
//! endpoints; this module only reports whether the driver/endpoint is present
//! so the settings UI can explain what is missing.

use std::path::PathBuf;

/// Names exposed by Valve's driver; Windows appends an endpoint index in some
/// locales, so match the stable prefix.
pub const DRIVER_NAME: &str = "SteamStreamingMicrophone";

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

