//! Persistent desktop identity and trusted-receiver list.
//!
//! The JSON shape stays compatible with the previous Wails build
//! (`%APPDATA%\\Nexus\\desktop.json`), so an existing install keeps its
//! identity and authorisations after the migration.

use std::fs;
use std::path::PathBuf;
use std::sync::Mutex;

use serde::{Deserialize, Serialize};

use crate::types::AuthorizedDevice;

pub const DEFAULT_NTP_SERVER: &str = "ntp.aliyun.com";

#[derive(Clone, Debug, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
struct ConfigData {
    #[serde(default)]
    device_id: String,
    #[serde(default)]
    device_name: String,
    #[serde(default)]
    authorized: Vec<AuthorizedDevice>,
    #[serde(default)]
    ntp_server: String,
    #[serde(default)]
    mic_output_id: Option<String>,
    #[serde(default)]
    mic_output_name: String,
}

impl Default for ConfigData {
    fn default() -> Self {
        Self {
            device_id: new_identity(),
            device_name: String::new(),
            authorized: Vec::new(),
            ntp_server: String::new(),
            mic_output_id: None,
            mic_output_name: String::new(),
        }
    }
}

pub struct ConfigStore {
    path: Option<PathBuf>,
    data: Mutex<ConfigData>,
}

impl ConfigStore {
    pub fn load_default() -> Self {
        let path = default_path();
        let data = match &path {
            Some(p) => match fs::read(p) {
                Ok(raw) => serde_json::from_slice::<ConfigData>(&raw).unwrap_or_default(),
                Err(_) => ConfigData::default(),
            },
            None => ConfigData::default(),
        };
        let store = Self {
            path,
            data: Mutex::new(data),
        };
        if store
            .data
            .lock()
            .map(|d| d.device_id.is_empty())
            .unwrap_or(true)
        {
            if let Ok(mut d) = store.data.lock() {
                d.device_id = new_identity();
            }
        }
        store.save();
        store
    }

    pub fn device_id(&self) -> String {
        self.data
            .lock()
            .map(|d| d.device_id.clone())
            .unwrap_or_default()
    }

    pub fn name(&self) -> String {
        self.data
            .lock()
            .map(|d| d.device_name.clone())
            .unwrap_or_default()
    }

    pub fn set_name(&self, name: &str) {
        if let Ok(mut d) = self.data.lock() {
            if d.device_name != name {
                d.device_name = name.to_string();
                drop(d);
                self.save();
            }
        }
    }

    pub fn ntp_server(&self) -> String {
        let stored = self
            .data
            .lock()
            .map(|d| d.ntp_server.clone())
            .unwrap_or_default();
        if stored.trim().is_empty() {
            DEFAULT_NTP_SERVER.to_string()
        } else {
            stored
        }
    }

    pub fn set_ntp_server(&self, server: &str) -> Result<(), String> {
        let trimmed = server.trim();
        if trimmed.is_empty() || trimmed.len() > 253 || trimmed.chars().any(|c| c.is_whitespace()) {
            return Err(crate::types::msg("err_ntp_server"));
        }
        if let Ok(mut d) = self.data.lock() {
            d.ntp_server = trimmed.to_string();
        }
        self.save();
        Ok(())
    }

    pub fn mic_output_id(&self) -> Option<String> {
        self.data
            .lock()
            .ok()
            .and_then(|d| d.mic_output_id.clone())
            .filter(|id| !id.trim().is_empty())
    }

    pub fn mic_output_name(&self) -> String {
        self.data
            .lock()
            .map(|d| d.mic_output_name.clone())
            .unwrap_or_default()
    }

    pub fn set_mic_output(&self, id: Option<String>, name: &str) {
        if let Ok(mut d) = self.data.lock() {
            let id = id.filter(|id| !id.trim().is_empty());
            if d.mic_output_id == id && d.mic_output_name == name {
                return;
            }
            d.mic_output_id = id;
            d.mic_output_name = name.to_string();
            drop(d);
            self.save();
        }
    }

    pub fn is_authorized(&self, device_id: &str) -> bool {
        self.data
            .lock()
            .map(|d| d.authorized.iter().any(|a| a.id == device_id))
            .unwrap_or(false)
    }

    pub fn authorize(&self, device_id: &str, name: &str) {
        if let Ok(mut d) = self.data.lock() {
            if let Some(existing) = d.authorized.iter_mut().find(|a| a.id == device_id) {
                existing.name = name.to_string();
            } else {
                d.authorized.push(AuthorizedDevice {
                    id: device_id.to_string(),
                    name: name.to_string(),
                    added_at_ms: now_ms(),
                });
            }
            drop(d);
            self.save();
        }
    }

    pub fn remove(&self, device_id: &str) {
        if let Ok(mut d) = self.data.lock() {
            d.authorized.retain(|a| a.id != device_id);
            drop(d);
            self.save();
        }
    }

    pub fn list(&self) -> Vec<AuthorizedDevice> {
        self.data
            .lock()
            .map(|d| d.authorized.clone())
            .unwrap_or_default()
    }

    fn save(&self) {
        let Some(path) = &self.path else { return };
        let Ok(data) = self.data.lock().map(|d| d.clone()) else {
            return;
        };
        let Ok(raw) = serde_json::to_vec_pretty(&data) else {
            return;
        };
        if let Some(parent) = path.parent() {
            let _ = fs::create_dir_all(parent);
        }
        let _ = fs::write(path, raw);
    }
}

fn default_path() -> Option<PathBuf> {
    let base = std::env::var_os("APPDATA").map(PathBuf::from)?;
    Some(base.join("Nexus").join("desktop.json"))
}

fn now_ms() -> i64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

fn new_identity() -> String {
    uuid::Uuid::new_v4().simple().to_string()
}
