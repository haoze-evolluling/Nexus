//! mDNS discovery and advertisement for `_nexus._udp.local.`.
//!
//! Android receivers advertise role=speaker with codec/frame metadata; this
//! desktop advertises role=pc so phones can initiate connections.

use std::collections::HashMap;
use std::net::IpAddr;

use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;
use std::thread::{self, JoinHandle};
use std::time::{Duration, Instant};

use mdns_sd::{ServiceDaemon, ServiceEvent, ServiceInfo};

use crate::types::Device;

pub const SERVICE_TYPE: &str = "_nexus._udp.local.";
const LOST_AFTER: Duration = Duration::from_secs(12);

pub struct Discovery {
    daemon: ServiceDaemon,
    stop: Arc<AtomicBool>,
    thread: Option<JoinHandle<()>>,
}

impl Discovery {
    pub fn start(
        on_device: Box<dyn Fn(Device) + Send + 'static>,
        on_lost: Box<dyn Fn(String) + Send + 'static>,
    ) -> Result<Self, String> {
        let daemon = ServiceDaemon::new().map_err(|e| e.to_string())?;
        let receiver = daemon.browse(SERVICE_TYPE).map_err(|e| e.to_string())?;
        let stop = Arc::new(AtomicBool::new(false));
        let thread_stop = stop.clone();
        let thread = thread::Builder::new()
            .name("nexus-mdns".into())
            .spawn(move || {
                let mut seen: HashMap<String, Instant> = HashMap::new();
                let mut by_fullname: HashMap<String, String> = HashMap::new();
                loop {
                    if thread_stop.load(Ordering::SeqCst) {
                        break;
                    }
                    match receiver.recv_timeout(Duration::from_millis(1000)) {
                        Ok(ServiceEvent::ServiceResolved(info)) => {
                            if let Some((device, fullname)) = parse_entry(&info) {
                                seen.insert(device.id.clone(), Instant::now());
                                by_fullname.insert(fullname, device.id.clone());
                                on_device(device);
                            }
                        }
                        Ok(ServiceEvent::ServiceRemoved(_, fullname)) => {
                            if let Some(id) = by_fullname.remove(&fullname) {
                                if seen.remove(&id).is_some() {
                                    on_lost(id);
                                }
                            }
                        }
                        Ok(_) => {}
                        Err(_) => {}
                    }
                    let now = Instant::now();
                    let lost: Vec<String> = seen
                        .iter()
                        .filter(|(_, at)| now.duration_since(**at) > LOST_AFTER)
                        .map(|(id, _)| id.clone())
                        .collect();
                    for id in lost {
                        seen.remove(&id);
                        by_fullname.retain(|_, value| value != &id);
                        on_lost(id);
                    }
                }
            })
            .map_err(|e| e.to_string())?;
        Ok(Self {
            daemon,
            stop,
            thread: Some(thread),
        })
    }
}

impl Drop for Discovery {
    fn drop(&mut self) {
        self.stop.store(true, Ordering::SeqCst);
        let _ = self.daemon.stop_browse(SERVICE_TYPE);
        let _ = self.daemon.shutdown();
        if let Some(t) = self.thread.take() {
            let _ = t.join();
        }
    }
}

pub struct Advertisement {
    daemon: ServiceDaemon,
}

impl Advertisement {
    pub fn start(instance: &str, device_id: &str, port: u16) -> Result<Self, String> {
        let daemon = ServiceDaemon::new().map_err(|e| e.to_string())?;
        let host = host_label(instance);
        let txt = [
            ("role".to_string(), "pc".to_string()),
            ("device_id".to_string(), device_id.to_string()),
            ("codec".to_string(), "opus".to_string()),
        ];
        let info = ServiceInfo::new(SERVICE_TYPE, instance, &host, "", port, txt.as_slice())
            .map_err(|e| e.to_string())?
            .enable_addr_auto();
        daemon.register(info).map_err(|e| e.to_string())?;
        Ok(Self { daemon })
    }
}

impl Drop for Advertisement {
    fn drop(&mut self) {
        let _ = self.daemon.shutdown();
    }
}

fn host_label(instance: &str) -> String {
    let mut label: String = instance
        .chars()
        .map(|c| if c.is_ascii_alphanumeric() { c } else { '-' })
        .collect();
    label = label.trim_matches('-').to_string();
    if label.is_empty() {
        label = "nexus".to_string();
    }
    label.make_ascii_lowercase();
    format!("{label}.local.")
}

fn parse_entry(info: &ServiceInfo) -> Option<(Device, String)> {
    let prop = |key: &str| -> String {
        info.get_property_val_str(key)
            .map(|v| v.trim().to_string())
            .unwrap_or_default()
    };
    if prop("role").eq_ignore_ascii_case("pc") {
        return None;
    }
    if !prop("codec").eq_ignore_ascii_case("opus") {
        return None;
    }
    let fullname = info.get_fullname().to_string();
    let instance = fullname
        .split('.')
        .next()
        .unwrap_or_default()
        .replace("\\ ", " ");
    let mut name = instance.trim().to_string();
    if name.is_empty() {
        name = info.get_hostname().trim_end_matches('.').to_string();
    }
    let name = name.strip_prefix("Nexus-").unwrap_or(&name).to_string();

    let host = info
        .get_addresses()
        .iter()
        .find(|a| a.is_ipv4())
        .or_else(|| info.get_addresses().iter().next())
        .map(IpAddr::to_string)
        .unwrap_or_default();
    if host.is_empty() {
        return None;
    }

    let number = |key: &str, fallback: i64| -> i64 {
        prop(key)
            .parse::<i64>()
            .ok()
            .filter(|n| *n > 0)
            .unwrap_or(fallback)
    };
    let mut frame_options: Vec<u16> = prop("frame_ms")
        .split(',')
        .filter_map(|v| v.trim().parse::<u16>().ok())
        .filter(|v| *v == 10 || *v == 20)
        .collect();
    if frame_options.is_empty() {
        frame_options.push(10);
    }
    let mut current_frame = number("current_frame_ms", frame_options[0] as i64) as u16;
    if current_frame != 10 && current_frame != 20 {
        current_frame = frame_options[0];
    }
    let mut id = prop("device_id");
    if id.is_empty() {
        id = prop("settings_device_id");
    }
    if id.is_empty() {
        id = instance.clone();
    }

    let device = Device {
        name,
        host,
        port: info.get_port(),
        id,
        codec: prop("codec"),
        sample_rate: number("sample_rate", 48_000) as u32,
        channels: number("channels", 2) as u16,
        bitrate: number("bitrate", 128_000) as u32,
        frame_ms: current_frame,
        supported_frame_ms: frame_options,
        updated_at_ms: prop("settings_updated_at").parse::<i64>().unwrap_or(0),
        settings_device_id: prop("settings_device_id"),
        mode: crate::protocol::mode_name(crate::protocol::mode_from_name(&prop("mode")))
            .to_string(),
    };
    Some((device, fullname))
}
