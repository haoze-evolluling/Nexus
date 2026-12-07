use serde::{Deserialize, Serialize};

const MSG_PREFIX: &str = "nxmsg:";

pub fn msg(code: &str) -> String {
    format!("{MSG_PREFIX}{code}")
}

pub fn msgf(code: &str, detail: impl std::fmt::Display) -> String {
    let detail = detail.to_string();
    if detail.is_empty() {
        msg(code)
    } else {
        format!("{MSG_PREFIX}{code}:{detail}")
    }
}

#[derive(Clone, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AudioSettings {
    pub bitrate: u32,
    pub frame_ms: u16,
    pub updated_at_ms: i64,
    pub settings_device_id: String,
}

#[derive(Clone, Debug, Default, Serialize, Deserialize)]
#[serde(rename_all = "camelCase", default)]
pub struct Device {
    pub name: String,
    pub host: String,
    pub port: u16,
    pub id: String,
    pub codec: String,
    pub sample_rate: u32,
    pub channels: u16,
    pub bitrate: u32,
    pub frame_ms: u16,
    pub supported_frame_ms: Vec<u16>,
    pub updated_at_ms: i64,
    pub settings_device_id: String,
    pub mode: String,
}

#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DeviceStatus {
    pub device_id: String,
    pub name: String,
    pub connected: bool,
    pub message: String,
    pub mode: String,
    pub bitrate: u32,
    pub frame_ms: u16,
    pub phase: i32,
    pub channel_route: String,
    pub mic_active: bool,
    pub mic_volume: u16,
    pub mic_muted: bool,
    pub mic_level: u16,
}

impl DeviceStatus {
    pub fn disconnected(
        device_id: impl Into<String>,
        name: impl Into<String>,
        message: String,
    ) -> Self {
        Self {
            device_id: device_id.into(),
            name: name.into(),
            connected: false,
            message,
            mode: "speaker".into(),
            bitrate: 0,
            frame_ms: 0,
            phase: 0,
            channel_route: "stereo".into(),
            mic_active: false,
            mic_volume: 800,
            mic_muted: false,
            mic_level: 0,
        }
    }
}

#[derive(Clone, Debug, serde::Serialize)]
#[serde(rename_all = "camelCase")]
pub struct MicOutputSelection {
    pub id: Option<String>,
    pub name: String,
    pub auto: bool,
    pub virtual_mic: bool,
}

#[derive(Clone, Debug, Default, serde::Serialize)]
#[serde(rename_all = "camelCase")]
pub struct VirtualMicStatus {
    pub available: bool,
    pub device_name: String,
    pub driver_present: bool,
    pub driver_installed: bool,
    pub selected_virtual: bool,
}

#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct CalibrationProgress {
    pub device_id: String,
    pub name: String,
    pub phase: i32,
    pub offset_ms: i32,
    pub rtt_ms: i32,
}

#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Status {
    pub connected_count: usize,
    pub message: String,
    pub devices: Vec<DeviceStatus>,
}

#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct ConnRequestInfo {
    pub request_id: String,
    pub device_id: String,
    pub name: String,
    pub host: String,
}

#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct Identity {
    pub device_id: String,
    pub name: String,
}

#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct NtpStatus {
    pub server: String,
    pub offset_ms: i64,
    pub reachable: bool,
}

#[derive(Clone, Debug, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AuthorizedDevice {
    pub id: String,
    pub name: String,
    pub added_at_ms: i64,
}
