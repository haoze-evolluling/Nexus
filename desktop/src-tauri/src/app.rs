//! Application state and the streaming pipeline that ties capture, encoding
//! and per-receiver senders together.

use std::borrow::Cow;
use std::collections::{HashMap, HashSet};
use std::sync::atomic::Ordering;
use std::sync::{Arc, Mutex, Weak};
use std::time::{Duration, Instant};

use serde::Serialize;
use tauri::{AppHandle, Emitter};

use crate::capture::Capture;
use crate::config::ConfigStore;
use crate::discovery::Advertisement;
use crate::gateway::Gateway;
use crate::mic_output::MicOutput;
use crate::protocol::{self, Peer};
use crate::session::{Inner, Session};
use crate::types::*;

pub const STALE_AFTER: Duration = Duration::from_secs(3);
pub const DROP_AFTER: Duration = Duration::from_secs(30);
pub const REQUEST_TIMEOUT: Duration = Duration::from_secs(36);
pub const KEEPALIVE_IDLE: Duration = Duration::from_millis(40);
pub const AUTH_TIMEOUT: Duration = Duration::from_secs(36);
pub const VALID_BITRATES: [u32; 4] = [64_000, 96_000, 128_000, 192_000];

pub struct AppState {
    app: Mutex<Option<AppHandle>>,
    pub config: ConfigStore,
    pub inner: Mutex<Inner>,
    pub capture: Mutex<Option<Capture>>,
    pub capture_gate: Mutex<()>,
    pub mic_output: Arc<MicOutput>,
}

impl AppState {
    pub fn new(handle: AppHandle) -> Arc<Self> {
        let config = ConfigStore::load_default();
        // An unset selection means "auto": prefer a virtual cable so a phone in
        // microphone mode works without an extra trip through Settings.
        let mic_output = MicOutput::new(
            config
                .mic_output_id()
                .or_else(crate::mic_output::best_virtual_id),
        );
        Arc::new(Self {
            app: Mutex::new(Some(handle)),
            config,
            inner: Mutex::new(Inner {
                sessions: HashMap::new(),
                pending: HashMap::new(),
                pending_by_device: HashMap::new(),
                connecting: HashSet::new(),
                frame_ms: 0,
                clock_anchor: None,
                last_pcm: Instant::now(),
                audio_settings: AudioSettings::default(),
                discovery: None,
                advertisement: None,
                gateway: None,
            }),
            capture: Mutex::new(None),
            capture_gate: Mutex::new(()),
            mic_output,
        })
    }

    pub fn startup(self: &Arc<Self>) {
        if self.config.name().trim().is_empty() {
            if let Ok(host) = std::env::var("COMPUTERNAME") {
                if !host.trim().is_empty() {
                    self.config.set_name(host.trim());
                }
            }
        }
        let weak = Arc::downgrade(self);
        let self_id = self.config.device_id();
        let on_request: Box<dyn Fn(Peer) + Send> = Box::new(move |peer| {
            if let Some(state) = weak.upgrade() {
                state.on_conn_request(peer);
            }
        });
        let weak = Arc::downgrade(self);
        let on_bye: Box<dyn Fn(String, u64, std::net::SocketAddr) + Send> =
            Box::new(move |device_id, nonce, _addr| {
                if let Some(state) = weak.upgrade() {
                    state.on_conn_bye(&device_id, nonce);
                }
            });
        match Gateway::start(
            crate::protocol::DESKTOP_CONTROL_PORT,
            &self_id,
            on_request,
            on_bye,
        ) {
            Ok(gateway) => {
                if let Ok(mut inner) = self.inner.lock() {
                    inner.gateway = Some(gateway);
                }
            }
            Err(err) => log(&format!("control listener unavailable: {err}")),
        }

        let instance = format!("Nexus-{}", self.pc_name());
        match Advertisement::start(&instance, &self_id, crate::protocol::DESKTOP_CONTROL_PORT) {
            Ok(adv) => {
                if let Ok(mut inner) = self.inner.lock() {
                    inner.advertisement = Some(adv);
                }
            }
            Err(err) => log(&format!("mDNS advertise failed: {err}")),
        }

        Self::spawn_keepalive(Arc::downgrade(self));
        Self::spawn_monitor(Arc::downgrade(self));
    }

    pub fn pc_name(&self) -> String {
        let name = self.config.name();
        if name.trim().is_empty() {
            "PC".to_string()
        } else {
            name
        }
    }

    pub fn emit<T: Serialize + Clone>(&self, event: &str, payload: T) {
        let handle = self.app.lock().ok().and_then(|g| g.clone());
        if let Some(handle) = handle {
            let _ = handle.emit(event, payload);
        }
    }

    fn emit_status(&self, status: &DeviceStatus) {
        self.emit("stream:status", status.clone());
    }

    pub fn callback_weak(self: &Arc<Self>) -> Weak<AppState> {
        Arc::downgrade(self)
    }

    pub fn stream_clock(&self) -> u64 {
        self.inner
            .lock()
            .ok()
            .and_then(|inner| inner.clock_anchor.map(|a| a.elapsed().as_nanos() as u64))
            .unwrap_or(0)
    }

    pub(crate) fn handle_pcm(self: &Arc<Self>, pcm: Vec<i16>) {
        let (anchor, sessions) = {
            let Ok(inner) = self.inner.lock() else { return };
            (
                inner.clock_anchor,
                inner.sessions.values().cloned().collect::<Vec<_>>(),
            )
        };
        let Some(anchor) = anchor else { return };
        if let Ok(mut inner) = self.inner.lock() {
            inner.last_pcm = Instant::now();
        }
        let ts = anchor.elapsed().as_nanos() as u64;
        Self::send_frame(&sessions, ts, &pcm);
    }

    fn send_frame(sessions: &[Arc<Session>], ts_ns: u64, pcm: &[i16]) {
        for session in sessions {
            let route = session
                .channel_route
                .lock()
                .map(|r| r.clone())
                .unwrap_or_else(|_| "stereo".to_string());
            let frame = filter_pcm(pcm, &route);
            let encoded = match session.encoder.lock() {
                Ok(mut encoder) => encoder.encode(&frame),
                Err(_) => continue,
            };
            match encoded {
                Ok(data) => {
                    let _ = session.sender.send_opus(ts_ns, &data);
                }
                Err(err) => log(&format!("encode for {} failed: {err}", session.device.name)),
            }
        }
    }

    fn spawn_keepalive(weak: Weak<AppState>) {
        std::thread::Builder::new()
            .name("nexus-keepalive".into())
            .spawn(move || {
                let mut last_keepalive: Option<Instant> = None;
                loop {
                    std::thread::sleep(Duration::from_millis(10));
                    let Some(state) = weak.upgrade() else { return };
                    let (frame_ms, anchor, idle, sessions) = {
                        let Ok(inner) = state.inner.lock() else {
                            continue;
                        };
                        (
                            inner.frame_ms,
                            inner.clock_anchor,
                            inner.last_pcm.elapsed(),
                            inner.sessions.values().cloned().collect::<Vec<_>>(),
                        )
                    };
                    if frame_ms == 0 || anchor.is_none() || sessions.is_empty() {
                        last_keepalive = None;
                        continue;
                    }
                    let frame_dur = Duration::from_millis(frame_ms as u64);
                    if idle <= KEEPALIVE_IDLE
                        || last_keepalive
                            .map(|t| t.elapsed() < frame_dur)
                            .unwrap_or(false)
                    {
                        continue;
                    }
                    last_keepalive = Some(Instant::now());
                    let silence = vec![0i16; 480 * frame_ms as usize / 10 * 2];
                    Self::send_frame(&sessions, state.stream_clock(), &silence);
                }
            })
            .ok();
    }

    fn spawn_monitor(weak: Weak<AppState>) {
        std::thread::Builder::new()
            .name("nexus-monitor".into())
            .spawn(move || loop {
                std::thread::sleep(Duration::from_secs(1));
                let Some(state) = weak.upgrade() else { return };
                state.check_sessions();
            })
            .ok();
    }

    fn check_sessions(self: &Arc<Self>) {
        let mut updated: Vec<DeviceStatus> = Vec::new();
        let mut dropped: Vec<Arc<Session>> = Vec::new();
        let mut stop_capture = false;
        {
            let Ok(mut inner) = self.inner.lock() else {
                return;
            };
            let mut drop_ids: Vec<String> = Vec::new();
            for (id, session) in inner.sessions.iter() {
                let idle = session.sender.feedback_idle();
                if idle > DROP_AFTER {
                    drop_ids.push(id.clone());
                    dropped.push(session.clone());
                    continue;
                }
                let stale = idle > STALE_AFTER;
                if stale != session.stale.load(Ordering::SeqCst) {
                    session.stale.store(stale, Ordering::SeqCst);
                    if let Ok(mut status) = session.status.lock() {
                        status.message = if stale {
                            msg("receiver_unresponsive")
                        } else {
                            msg("streaming")
                        };
                        updated.push(status.clone());
                    }
                }
                let mic_active = session.mic.is_active();
                let mic_volume = session.mic.volume();
                let mic_muted = session.mic.muted();
                let mic_level = if mic_active { session.mic.level() } else { 0 };
                if let Ok(mut status) = session.status.lock() {
                    if status.mic_active != mic_active
                        || status.mic_volume != mic_volume
                        || status.mic_muted != mic_muted
                        || status.mic_level != mic_level
                    {
                        status.mic_active = mic_active;
                        status.mic_volume = mic_volume;
                        status.mic_muted = mic_muted;
                        status.mic_level = mic_level;
                        updated.push(status.clone());
                    }
                }
            }
            for id in drop_ids {
                inner.sessions.remove(&id);
            }
            // Capture is shared by speaker sessions only; a microphone-only
            // setup must not keep the WASAPI loopback running.
            let no_speaker = inner
                .sessions
                .values()
                .all(|s| s.mode != protocol::MODE_SPEAKER);
            if no_speaker && !dropped.is_empty() {
                stop_capture = true;
            }
        }
        if stop_capture {
            if let Ok(mut slot) = self.capture.lock() {
                if let Some(capture) = slot.take() {
                    capture.stop();
                }
            }
            if let Ok(mut inner) = self.inner.lock() {
                inner.frame_ms = 0;
                inner.clock_anchor = None;
            }
        }
        for status in updated {
            self.emit_status(&status);
        }
        let self_id = self.config.device_id();
        for session in dropped {
            let _ = session.sender.send_bye(&self_id);
            session.sender.close();
            let status = DeviceStatus::disconnected(
                session.device.id.clone(),
                session.device.name.clone(),
                msg("receiver_dropped"),
            );
            self.emit_status(&status);
        }
    }

    pub fn get_status(&self) -> Status {
        let Ok(inner) = self.inner.lock() else {
            return Status {
                connected_count: 0,
                message: msg("idle"),
                devices: Vec::new(),
            };
        };
        let mut devices: Vec<DeviceStatus> = inner
            .sessions
            .values()
            .filter_map(|s| s.status.lock().ok().map(|v| v.clone()))
            .collect();
        devices.sort_by(|a, b| a.name.cmp(&b.name));
        let count = devices.len();
        let message = if count == 0 {
            msg("idle")
        } else {
            msgf("connected", count)
        };
        Status {
            connected_count: count,
            message,
            devices,
        }
    }

    pub fn identity(&self) -> Identity {
        Identity {
            device_id: self.config.device_id(),
            name: self.pc_name(),
        }
    }

    /// Authorization prompts still waiting for the user. Callers read this at
    /// startup so a request that arrived before a listener attached is not
    /// lost.
    pub fn pending_requests(&self) -> Vec<ConnRequestInfo> {
        self.inner
            .lock()
            .map(|inner| inner.pending.values().map(|p| p.info.clone()).collect())
            .unwrap_or_default()
    }

    pub fn set_channel_route(&self, device_id: &str, route: &str) -> Result<(), String> {
        if route != "stereo" && route != "left" && route != "right" {
            return Err(msgf("err_channel_route", route));
        }
        let session = {
            let Ok(inner) = self.inner.lock() else {
                return Err(msg("err_not_connected"));
            };
            inner.sessions.get(device_id).cloned()
        };
        let Some(session) = session else {
            return Err(msgf("err_not_connected", device_id));
        };
        if session.mode != protocol::MODE_SPEAKER {
            return Ok(());
        }
        if let Ok(mut slot) = session.channel_route.lock() {
            *slot = route.to_string();
        }
        let status = if let Ok(mut status) = session.status.lock() {
            status.channel_route = route.to_string();
            status.clone()
        } else {
            return Err(msg("err_not_connected"));
        };
        self.emit_status(&status);
        Ok(())
    }

    pub fn set_mic_volume(&self, device_id: &str, volume: u16) -> Result<(), String> {
        let session = self
            .inner
            .lock()
            .ok()
            .and_then(|inner| inner.sessions.get(device_id).cloned())
            .ok_or_else(|| msgf("err_not_connected", device_id))?;
        if session.mode != protocol::MODE_MICROPHONE {
            return Ok(());
        }
        session.mic.set_volume(volume);
        self.emit_mic_status(&session);
        Ok(())
    }

    pub fn set_mic_muted(&self, device_id: &str, muted: bool) -> Result<(), String> {
        let session = self
            .inner
            .lock()
            .ok()
            .and_then(|inner| inner.sessions.get(device_id).cloned())
            .ok_or_else(|| msgf("err_not_connected", device_id))?;
        if session.mode != protocol::MODE_MICROPHONE {
            return Ok(());
        }
        session.mic.set_muted(muted);
        self.emit_mic_status(&session);
        Ok(())
    }

    pub fn set_mic_output(&self, device_id: Option<String>) -> Result<(), String> {
        // `None` means auto: prefer a virtual cable so microphone mode works
        // out of the box, falling back to the system default output.
        let effective = device_id
            .clone()
            .or_else(crate::mic_output::best_virtual_id);
        let name = effective
            .as_deref()
            .and_then(|id| {
                crate::mic_output::list_outputs()
                    .unwrap_or_default()
                    .into_iter()
                    .find(|device| device.id == id)
                    .map(|device| device.name)
            })
            .unwrap_or_default();
        self.mic_output.set(effective);
        self.config.set_mic_output(device_id, &name);
        Ok(())
    }

    pub fn mic_output_selection(&self) -> MicOutputSelection {
        let stored = self.config.mic_output_id();
        let effective = stored.clone().or_else(|| self.mic_output.get());
        let name = if stored.is_some() {
            self.config.mic_output_name()
        } else {
            effective
                .as_deref()
                .and_then(|id| {
                    crate::mic_output::list_outputs()
                        .unwrap_or_default()
                        .into_iter()
                        .find(|device| device.id == id)
                        .map(|device| device.name)
                })
                .unwrap_or_default()
        };
        MicOutputSelection {
            virtual_mic: effective
                .as_deref()
                .map(crate::mic_output::is_virtual_id)
                .unwrap_or(false),
            auto: stored.is_none(),
            id: effective,
            name,
        }
    }

    pub fn virtual_mic_status(&self) -> VirtualMicStatus {
        crate::mic_output::virtual_mic_status(self.mic_output.get().as_deref())
    }

    /// Re-resolve the auto selection after the virtual driver appears.
    pub fn refresh_mic_output(&self) {
        if self.config.mic_output_id().is_none() {
            self.mic_output.set(crate::mic_output::best_virtual_id());
        }
    }

    /// Drop a persisted output that no longer exists after the driver is
    /// removed, so microphone mode falls back to auto instead of a dead id.
    pub fn forget_removed_mic_output(&self) {
        let Some(stored) = self.config.mic_output_id() else {
            return;
        };
        let present = crate::mic_output::list_outputs()
            .unwrap_or_default()
            .iter()
            .any(|device| device.id == stored);
        if present {
            return;
        }
        self.config.set_mic_output(None, "");
        self.mic_output.set(crate::mic_output::best_virtual_id());
    }

    pub fn emit_mic_status(&self, session: &Arc<Session>) {
        let snapshot = session.status.lock().ok().map(|mut status| {
            status.mic_active = session.mic.is_active();
            status.mic_volume = session.mic.volume();
            status.mic_muted = session.mic.muted();
            status.mic_level = session.mic.level();
            status.clone()
        });
        if let Some(snapshot) = snapshot {
            self.emit("stream:status", snapshot);
        }
    }

    pub fn save_local_settings(self: &Arc<Self>, settings: AudioSettings) {
        self.apply_local_audio_settings(&settings);
    }

    pub fn disconnect(&self, device_id: &str) -> Result<(), String> {
        let session = {
            let Ok(mut inner) = self.inner.lock() else {
                return Ok(());
            };
            inner.sessions.remove(device_id)
        };
        let Some(session) = session else {
            return Ok(());
        };
        let stop_capture = {
            let Ok(inner) = self.inner.lock() else {
                return Ok(());
            };
            inner
                .sessions
                .values()
                .all(|s| s.mode != protocol::MODE_SPEAKER)
        };
        if stop_capture {
            if let Ok(mut slot) = self.capture.lock() {
                if let Some(capture) = slot.take() {
                    capture.stop();
                }
            }
            if let Ok(mut inner) = self.inner.lock() {
                inner.frame_ms = 0;
                inner.clock_anchor = None;
            }
        }
        let _ = session.sender.send_bye(&self.config.device_id());
        session.sender.close();
        self.emit_status(&DeviceStatus::disconnected(
            device_id.to_string(),
            session.device.name.clone(),
            msg("disconnected"),
        ));
        Ok(())
    }

    pub fn shutdown(&self) {
        let sessions: Vec<Arc<Session>> = {
            let Ok(mut inner) = self.inner.lock() else {
                return;
            };
            inner.sessions.drain().map(|(_, s)| s).collect()
        };
        if let Ok(mut slot) = self.capture.lock() {
            if let Some(capture) = slot.take() {
                capture.stop();
            }
        }
        let self_id = self.config.device_id();
        for session in sessions {
            let _ = session.sender.send_bye(&self_id);
            session.sender.close();
        }
        if let Ok(mut inner) = self.inner.lock() {
            inner.gateway = None;
            inner.advertisement = None;
            inner.discovery = None;
        }
    }
}

/// Applies a channel route to a 16-bit stereo interleaved frame:
/// left → duplicate L into both, right → duplicate R, otherwise pass through.
fn filter_pcm<'a>(pcm: &'a [i16], route: &str) -> Cow<'a, [i16]> {
    if route != "left" && route != "right" {
        return Cow::Borrowed(pcm);
    }
    let mut out = Vec::with_capacity(pcm.len());
    for pair in pcm.chunks_exact(2) {
        if route == "left" {
            out.push(pair[0]);
            out.push(pair[0]);
        } else {
            out.push(pair[1]);
            out.push(pair[1]);
        }
    }
    Cow::Owned(out)
}

pub fn log(message: &str) {
    eprintln!("[nexus] {message}");
}
