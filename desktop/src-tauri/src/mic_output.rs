//! Phone-microphone monitor output selection and endpoint enumeration.

use std::sync::{Arc, Mutex};

use windows::core::{GUID, PROPVARIANT, PWSTR};
use windows::Win32::Media::Audio::{
    eConsole, eRender, IMMDevice, IMMDeviceEnumerator, MMDeviceEnumerator, DEVICE_STATE_ACTIVE,
};
use windows::Win32::System::Com::{
    CoCreateInstance, CoInitializeEx, CoTaskMemFree, CoUninitialize, CLSCTX_ALL,
    COINIT_MULTITHREADED, STGM_READ,
};
use windows::Win32::System::Com::StructuredStorage::{PropVariantClear, PropVariantToStringAlloc};
use windows::Win32::UI::Shell::PropertiesSystem::PROPERTYKEY;

/// User-selected output endpoint shared by every active session. `None` means
/// the system default render device.
pub struct MicOutput {
    device_id: Mutex<Option<String>>,
}

impl MicOutput {
    pub fn new(device_id: Option<String>) -> Arc<Self> {
        Arc::new(Self {
            device_id: Mutex::new(device_id),
        })
    }

    pub fn get(&self) -> Option<String> {
        self.device_id.lock().ok().and_then(|v| v.clone())
    }

    pub fn set(&self, device_id: Option<String>) {
        if let Ok(mut slot) = self.device_id.lock() {
            *slot = device_id.filter(|id| !id.trim().is_empty());
        }
    }
}

#[derive(Clone, Debug, serde::Serialize)]
#[serde(rename_all = "camelCase")]
pub struct MicOutputDevice {
    pub id: String,
    pub name: String,
    pub is_default: bool,
}

pub fn list_outputs() -> Result<Vec<MicOutputDevice>, String> {
    let com_ready = unsafe { CoInitializeEx(None, COINIT_MULTITHREADED).is_ok() };
    let result = unsafe { list_outputs_inner() };
    if com_ready {
        unsafe { CoUninitialize() };
    }
    result
}

unsafe fn list_outputs_inner() -> Result<Vec<MicOutputDevice>, String> {
    let enumerator: IMMDeviceEnumerator = CoCreateInstance(&MMDeviceEnumerator, None, CLSCTX_ALL)
        .map_err(|e| format!("audio endpoint enumerator: {e}"))?;
    let default_id = enumerator
        .GetDefaultAudioEndpoint(eRender, eConsole)
        .ok()
        .and_then(|device| device_id(&device));
    let collection = enumerator
        .EnumAudioEndpoints(eRender, DEVICE_STATE_ACTIVE)
        .map_err(|e| format!("enumerate outputs: {e}"))?;
    let count = collection.GetCount().map_err(|e| e.to_string())?;
    let mut outputs = Vec::with_capacity(count as usize);
    for index in 0..count {
        let Ok(device) = collection.Item(index) else {
            continue;
        };
        let Some(id) = device_id(&device) else {
            continue;
        };
        let name = device_name(&device).unwrap_or_else(|| id.clone());
        outputs.push(MicOutputDevice {
            is_default: default_id.as_deref() == Some(id.as_str()),
            id,
            name,
        });
    }
    outputs.sort_by(|a, b| b.is_default.cmp(&a.is_default).then(a.name.cmp(&b.name)));
    Ok(outputs)
}

unsafe fn device_id(device: &IMMDevice) -> Option<String> {
    let raw = device.GetId().ok()?;
    let id = raw.to_string().ok();
    CoTaskMemFree(Some(raw.0 as *const std::ffi::c_void));
    id
}

unsafe fn device_name(device: &IMMDevice) -> Option<String> {
    let store = device.OpenPropertyStore(STGM_READ).ok()?;
    let key = friendly_name_key();
    let mut value: PROPVARIANT = store.GetValue(&key).ok()?;
    let name_ptr = PropVariantToStringAlloc(&value).ok();
    let _ = PropVariantClear(&mut value);
    let name_ptr: PWSTR = name_ptr?;
    let name = name_ptr.to_string().ok();
    CoTaskMemFree(Some(name_ptr.0 as *const std::ffi::c_void));
    name
}

fn friendly_name_key() -> PROPERTYKEY {
    PROPERTYKEY {
        fmtid: GUID::from_u128(0xa45c254e_df1c_4efd_8020_67d146a850e0),
        pid: 14,
    }
}
