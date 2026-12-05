//! Tauri command surface exposed by the desktop backend.

use std::sync::Arc;

use tauri::State;

use crate::app::AppState;
use crate::mic_output::MicOutputDevice;
use crate::ntp;
use crate::types::{
    AudioSettings, AuthorizedDevice, ConnRequestInfo, Device, Identity, MicOutputSelection,
    NtpStatus, Status, VirtualMicStatus,
};

fn state_of(state: &State<'_, Arc<AppState>>) -> Arc<AppState> {
    state.inner().clone()
}

#[tauri::command]
pub fn get_identity(state: State<'_, Arc<AppState>>) -> Identity {
    state_of(&state).identity()
}

#[tauri::command]
pub fn discover_devices(state: State<'_, Arc<AppState>>) -> Result<(), String> {
    state_of(&state).discover()
}

#[tauri::command]
pub async fn connect(state: State<'_, Arc<AppState>>, device: Device) -> Result<(), String> {
    let state = state_of(&state);
    match tauri::async_runtime::spawn_blocking(move || state.connect(device, false, 0)).await {
        Ok(result) => result,
        Err(err) => Err(err.to_string()),
    }
}

#[tauri::command]
pub fn disconnect(state: State<'_, Arc<AppState>>, device_id: String) -> Result<(), String> {
    state_of(&state).disconnect(&device_id)
}

#[tauri::command]
pub fn get_status(state: State<'_, Arc<AppState>>) -> Status {
    state_of(&state).get_status()
}

#[tauri::command]
pub fn set_channel_route(
    state: State<'_, Arc<AppState>>,
    device_id: String,
    route: String,
) -> Result<(), String> {
    state_of(&state).set_channel_route(&device_id, &route)
}

#[tauri::command]
pub fn save_local_settings(state: State<'_, Arc<AppState>>, settings: AudioSettings) {
    state_of(&state).save_local_settings(settings);
}

#[tauri::command]
pub fn list_mic_outputs() -> Result<Vec<MicOutputDevice>, String> {
    crate::mic_output::list_outputs()
}

#[tauri::command]
pub fn get_mic_output(state: State<'_, Arc<AppState>>) -> MicOutputSelection {
    state_of(&state).mic_output_selection()
}

#[tauri::command]
pub fn set_mic_output(
    state: State<'_, Arc<AppState>>,
    device_id: Option<String>,
) -> Result<(), String> {
    state_of(&state).set_mic_output(device_id)
}

#[tauri::command]
pub fn get_virtual_mic_status(state: State<'_, Arc<AppState>>) -> VirtualMicStatus {
    state_of(&state).virtual_mic_status()
}

/// Install or repair the bundled Steam Streaming audio driver. This raises a
/// UAC prompt and may take a while, so it runs off the UI thread.
#[tauri::command]
pub async fn install_virtual_mic(state: State<'_, Arc<AppState>>) -> Result<VirtualMicStatus, String> {
    let app = state_of(&state);
    tauri::async_runtime::spawn_blocking(move || {
        crate::steam_audio::install()?;
        app.refresh_mic_output();
        Ok(app.virtual_mic_status())
    })
    .await
    .map_err(|e| e.to_string())?
}

/// Remove the bundled Steam Streaming audio driver on explicit user request.
/// The Nexus uninstaller intentionally leaves system drivers in place.
#[tauri::command]
pub async fn uninstall_virtual_mic(
    state: State<'_, Arc<AppState>>,
) -> Result<VirtualMicStatus, String> {
    let app = state_of(&state);
    tauri::async_runtime::spawn_blocking(move || {
        crate::steam_audio::uninstall()?;
        app.forget_removed_mic_output();
        Ok(app.virtual_mic_status())
    })
    .await
    .map_err(|e| e.to_string())?
}

#[tauri::command]
pub fn set_mic_volume(
    state: State<'_, Arc<AppState>>,
    device_id: String,
    volume: u16,
) -> Result<(), String> {
    state_of(&state).set_mic_volume(&device_id, volume)
}

#[tauri::command]
pub fn set_mic_muted(
    state: State<'_, Arc<AppState>>,
    device_id: String,
    muted: bool,
) -> Result<(), String> {
    state_of(&state).set_mic_muted(&device_id, muted)
}

#[tauri::command]
pub fn get_pending_requests(state: State<'_, Arc<AppState>>) -> Vec<ConnRequestInfo> {
    state_of(&state).pending_requests()
}

#[tauri::command]
pub fn respond_connection(
    state: State<'_, Arc<AppState>>,
    request_id: String,
    allow: bool,
    remember: bool,
) -> Result<(), String> {
    state_of(&state).respond_connection(&request_id, allow, remember)
}

#[tauri::command]
pub fn get_ntp_settings(state: State<'_, Arc<AppState>>) -> NtpStatus {
    NtpStatus {
        server: state_of(&state).config.ntp_server(),
        offset_ms: 0,
        reachable: false,
    }
}

#[tauri::command]
pub fn save_ntp_server(state: State<'_, Arc<AppState>>, server: String) -> Result<(), String> {
    state_of(&state).config.set_ntp_server(&server)
}

#[tauri::command]
pub async fn test_ntp_server(state: State<'_, Arc<AppState>>) -> Result<NtpStatus, String> {
    let app = state_of(&state);
    let server = app.config.ntp_server();
    let probe = server.clone();
    let offset = tauri::async_runtime::spawn_blocking(move || {
        ntp::query_offset_ms(&probe, std::time::Duration::from_secs(1))
    })
    .await
    .ok()
    .and_then(|r| r.ok());
    Ok(NtpStatus {
        server,
        offset_ms: offset.unwrap_or(0),
        reachable: offset.is_some(),
    })
}

#[tauri::command]
pub fn list_authorized_devices(state: State<'_, Arc<AppState>>) -> Vec<AuthorizedDevice> {
    state_of(&state).list_authorized()
}

#[tauri::command]
pub fn remove_authorized_device(
    state: State<'_, Arc<AppState>>,
    device_id: String,
) -> Result<(), String> {
    state_of(&state).remove_authorized(&device_id);
    Ok(())
}
