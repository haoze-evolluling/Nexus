//! Connection lifecycle: outbound handshakes, inbound authorisation,
//! discovery wiring and shutdown.

use std::sync::{Arc, Mutex};
use std::time::{Duration, Instant};

use crate::app::{log, AppState, AUTH_TIMEOUT, REQUEST_TIMEOUT, STALE_AFTER, VALID_BITRATES};
use crate::audio_sync;
use crate::capture;
use crate::opus::Encoder;
use crate::protocol::{self, Peer};
use crate::protocol_control::{self, Settings as WireSettings};
use crate::sender::Sender;
use crate::session::{Calib, Pending, Session};
use crate::types::*;

impl AppState {
    pub fn connect(
        self: &Arc<Self>,
        device: Device,
        inbound: bool,
        nonce: u64,
    ) -> Result<(), String> {
        {
            let mut inner = self.inner.lock().map_err(|_| msg("err_control"))?;
            if !inner.connecting.insert(device.id.clone()) {
                return Err(msgf("err_connecting", device.id));
            }
        }
        let result = self.connect_inner(&device, inbound, nonce);
        if let Ok(mut inner) = self.inner.lock() {
            inner.connecting.remove(&device.id);
        }
        result
    }

    fn connect_inner(
        self: &Arc<Self>,
        device: &Device,
        inbound: bool,
        nonce: u64,
    ) -> Result<(), String> {
        let mode = protocol::mode_from_name(&device.mode);
        let bitrate = if device.bitrate == 0 {
            128_000
        } else {
            device.bitrate
        };
        if !VALID_BITRATES.contains(&bitrate) {
            return Err(msgf("err_bitrate", bitrate));
        }
        let frame_ms = if device.frame_ms == 0 {
            10
        } else {
            device.frame_ms
        };
        if frame_ms != 10 && frame_ms != 20 {
            return Err(msgf("err_frame", frame_ms));
        }
        if !device.supported_frame_ms.is_empty() && !device.supported_frame_ms.contains(&frame_ms) {
            return Err(msgf("err_frame_receiver", frame_ms));
        }
        if !device.codec.eq_ignore_ascii_case("opus") {
            return Err(msgf("err_codec", &device.codec));
        }
        // The global frame length belongs to the loopback capture; microphone
        // sessions never touch it.
        if mode == protocol::MODE_SPEAKER {
            let inner = self.inner.lock().map_err(|_| msg("err_control"))?;
            if inner.frame_ms != 0 && inner.frame_ms != frame_ms {
                return Err(msgf("err_frame_in_use", inner.frame_ms));
            }
        }

        let port = if device.port == 0 {
            protocol::RECEIVER_AUDIO_PORT
        } else {
            device.port
        };
        let sender = Arc::new(Sender::new(
            &format!("{}:{}", device.host, port),
            bitrate,
            frame_ms,
        )?);
        let weak = Arc::downgrade(self);
        sender.set_clock(Box::new(move || {
            weak.upgrade().map(|s| s.stream_clock()).unwrap_or(0)
        }));

        if inbound {
            if nonce != 0 {
                sender.set_conn_nonce(nonce);
            }
        } else if !sender.request_connection(
            &self.config.device_id(),
            &self.pc_name(),
            mode,
            AUTH_TIMEOUT,
        ) {
            sender.close();
            return Err(msgf("err_denied", ""));
        }

        let encoder = match Encoder::new(bitrate, frame_ms) {
            Ok(enc) => enc,
            Err(err) => {
                sender.close();
                return Err(err);
            }
        };
        let mic = crate::mic::MicUplink::new(self.mic_output.clone());
        let status = DeviceStatus {
            device_id: device.id.clone(),
            name: device.name.clone(),
            connected: true,
            message: msg("streaming"),
            mode: protocol::mode_name(mode).to_string(),
            bitrate,
            frame_ms,
            phase: 0,
            channel_route: "stereo".to_string(),
            mic_active: false,
            mic_volume: mic.volume(),
            mic_muted: mic.muted(),
            mic_level: 0,
        };
        let audio_settings = AudioSettings {
            bitrate,
            frame_ms,
            updated_at_ms: device.updated_at_ms,
            settings_device_id: device.settings_device_id.clone(),
        };
        let initial_settings = if audio_sync::valid(&audio_settings) {
            let current = self
                .inner
                .lock()
                .map(|inner| inner.audio_settings.clone())
                .unwrap_or_default();
            if audio_sync::valid(&current) {
                // Refreshing mDNS may lag behind the connected UDP session.
                // Keep the current audio values with the newly announced version.
                AudioSettings {
                    bitrate: current.bitrate,
                    frame_ms: current.frame_ms,
                    ..audio_settings.clone()
                }
            } else {
                audio_settings.clone()
            }
        } else {
            audio_settings.clone()
        };
        let status_fallback = status.clone();
        let session = Arc::new(Session {
            device: device.clone(),
            mode,
            sender: sender.clone(),
            encoder: Mutex::new(encoder),
            status: Mutex::new(status),
            channel_route: Mutex::new("stereo".to_string()),
            stale: std::sync::atomic::AtomicBool::new(false),
            audio_settings: Mutex::new(initial_settings.clone()),
            calib: Mutex::new(Calib::default()),
            mic,
        });

        self.initialize_audio_settings(audio_settings);
        Self::install_callbacks(self, &session);
        let initial_settings = session.audio_settings();

        // Only speaker sessions need the WASAPI loopback capture. A microphone
        // session uses the same UDP session for the opposite direction.
        if mode == protocol::MODE_SPEAKER {
            if let Err(err) = self.ensure_capture(frame_ms) {
                sender.close();
                return Err(err);
            }
        }

        let previous = {
            let mut inner = self.inner.lock().map_err(|_| msg("err_control"))?;
            inner.sessions.insert(device.id.clone(), session.clone())
        };
        if let Some(previous) = previous {
            previous.sender.close();
        }
        // The listener must be active before sending the first settings packet:
        // the phone may answer immediately on the newly discovered UDP port.
        if audio_sync::valid(&initial_settings) {
            let _ = session.sender.send_settings(WireSettings {
                bitrate: initial_settings.bitrate,
                frame_ms: initial_settings.frame_ms,
                updated_at_ms: initial_settings.updated_at_ms,
                device_id: initial_settings.settings_device_id.clone(),
                ..WireSettings::default()
            });
        }
        // A disconnect/monitor sweep may have stopped capture in the tiny
        // window before this session was installed; restore it if so.
        if mode == protocol::MODE_SPEAKER
            && self.capture.lock().map(|c| c.is_none()).unwrap_or(false)
        {
            let _ = self.ensure_capture(frame_ms);
        }
        let snapshot = session
            .status
            .lock()
            .map(|mut status| {
                status.mic_active = session.mic.is_active();
                status.mic_volume = session.mic.volume();
                status.mic_muted = session.mic.muted();
                status.clone()
            })
            .unwrap_or(status_fallback);
        self.emit("stream:status", snapshot);
        Ok(())
    }

    fn install_callbacks(state: &Arc<AppState>, session: &Arc<Session>) {
        let device_id = session.device.id.clone();
        let device_name = session.device.name.clone();
        let marker = session.sender.session_id();

        let weak = Arc::downgrade(state);
        let settings_id = device_id.clone();
        let settings_session = session.clone();
        session
            .sender
            .set_settings_callback(Box::new(move |settings| {
                let Some(state) = weak.upgrade() else { return };
                let current = state
                    .inner
                    .lock()
                    .ok()
                    .and_then(|inner| inner.sessions.get(&settings_id).cloned());
                if current.map(|current| current.sender.session_id()) != Some(marker) {
                    return;
                }
                state.receive_audio_settings(&settings_session, settings);
            }));

        let mic = session.mic.clone();
        let weak = Arc::downgrade(state);
        let mic_device = device_id.clone();
        session.sender.set_mic_callback(Box::new(move |event| {
            let changed = mic.handle(event);
            if !changed {
                return;
            }
            let Some(state) = weak.upgrade() else { return };
            let current = state
                .inner
                .lock()
                .ok()
                .and_then(|inner| inner.sessions.get(&mic_device).cloned());
            if let Some(current) = current {
                state.emit_mic_status(&current);
            }
        }));

        let weak = Arc::downgrade(state);
        let feedback_id = device_id.clone();
        let feedback_name = device_name.clone();
        session.sender.set_feedback_callback(Box::new(move |f| {
            if f.sync_state == 0 {
                return;
            }
            let Some(state) = weak.upgrade() else { return };
            let current = state
                .inner
                .lock()
                .ok()
                .and_then(|inner| inner.sessions.get(&feedback_id).cloned());
            let Some(current) = current else { return };
            if current.sender.session_id() != marker {
                return;
            }
            let phase = f.sync_state as i32;
            let now = Instant::now();
            let (should_emit, offset, rtt) = {
                let Ok(mut calib) = current.calib.lock() else {
                    return;
                };
                let phase_changed = phase != calib.phase;
                let stats_changed = phase >= protocol_control::SYNC_ALIGNED as i32
                    && (f.offset_ms as i32 != calib.offset || f.rtt_ms as i32 != calib.rtt);
                let throttled = calib
                    .emitted
                    .map(|t| now.duration_since(t) >= Duration::from_millis(500))
                    .unwrap_or(true);
                let should_emit = phase_changed || (stats_changed && throttled);
                if should_emit {
                    calib.emitted = Some(now);
                    calib.offset = f.offset_ms as i32;
                    calib.rtt = f.rtt_ms as i32;
                }
                calib.phase = phase;
                (should_emit, f.offset_ms as i32, f.rtt_ms as i32)
            };
            if let Ok(mut status) = current.status.lock() {
                status.phase = phase;
            }
            if should_emit {
                state.emit(
                    "calibration:progress",
                    CalibrationProgress {
                        device_id: feedback_id.clone(),
                        name: feedback_name.clone(),
                        phase,
                        offset_ms: offset,
                        rtt_ms: rtt,
                    },
                );
            }
        }));

        let weak = Arc::downgrade(state);
        let bitrate_id = device_id;
        session.sender.set_bitrate_callback(Box::new(move |next| {
            let Some(state) = weak.upgrade() else { return };
            let current = state
                .inner
                .lock()
                .ok()
                .and_then(|inner| inner.sessions.get(&bitrate_id).cloned());
            let Some(current) = current else { return };
            if current.sender.session_id() != marker {
                return;
            }
            if state
                .inner
                .lock()
                .map(|inner| audio_sync::valid(&inner.audio_settings))
                .unwrap_or(false)
            {
                return;
            }
            if let Ok(mut encoder) = current.encoder.lock() {
                let _ = encoder.set_bitrate(next);
            }
            let snapshot = current.status.lock().ok().map(|mut status| {
                status.bitrate = next;
                status.clone()
            });
            if let Some(snapshot) = snapshot {
                state.emit("stream:status", snapshot);
            }
        }));
    }

    fn ensure_capture(self: &Arc<Self>, frame_ms: u16) -> Result<(), String> {
        let _gate = self.capture_gate.lock().map_err(|_| msg("err_control"))?;
        let active_frame = self.inner.lock().map(|inner| inner.frame_ms).unwrap_or(0);
        if active_frame != 0 {
            return if active_frame == frame_ms {
                Ok(())
            } else {
                Err(msgf("err_frame_in_use", active_frame))
            };
        }
        let weak = Arc::downgrade(self);
        let capture = capture::start(
            frame_ms,
            Box::new(move |pcm| {
                if let Some(state) = weak.upgrade() {
                    state.handle_pcm(pcm);
                }
            }),
        )?;
        if let Ok(mut slot) = self.capture.lock() {
            *slot = Some(capture);
        }
        if let Ok(mut inner) = self.inner.lock() {
            inner.frame_ms = frame_ms;
            inner.clock_anchor = Some(Instant::now());
            inner.last_pcm = Instant::now();
        }
        Ok(())
    }

    pub fn on_conn_request(self: &Arc<Self>, peer: Peer) {
        let session = self
            .inner
            .lock()
            .ok()
            .and_then(|inner| inner.sessions.get(&peer.device_id).cloned());
        let trusted = self.config.is_authorized(&peer.device_id);

        if let Some(session) = session {
            let same_endpoint =
                session.device.host == peer.addr.ip().to_string() && session.mode == peer.mode;
            if same_endpoint && session.sender.conn_nonce() == peer.nonce {
                // Retransmissions of one handshake must not rebuild the session.
                // In particular, a delayed audio start must not reset it again.
                let _ = self.respond(&peer, true);
                return;
            }
            if same_endpoint && session.sender.feedback_idle() <= STALE_AFTER {
                // The phone may have restarted its handshake while this sender is
                // still healthy. Adopt the new nonce without changing the audio
                // session or interrupting the receiver's heartbeat tracking.
                session.sender.set_conn_nonce(peer.nonce);
                let _ = self.respond(&peer, true);
                return;
            }
            if let Ok(mut inner) = self.inner.lock() {
                inner.sessions.remove(&peer.device_id);
            }
            let _ = self.respond(&peer, true);
            session.sender.close();
            self.spawn_connect(self.device_from_peer(&peer), peer.nonce);
            return;
        }

        if trusted {
            let _ = self.respond(&peer, true);
            self.spawn_connect(self.device_from_peer(&peer), peer.nonce);
            return;
        }

        let request_id = uuid::Uuid::new_v4().simple().to_string()[..16].to_string();
        let duplicate_id = self
            .inner
            .lock()
            .ok()
            .and_then(|inner| inner.pending_by_device.get(&peer.device_id).cloned());
        {
            let Ok(mut inner) = self.inner.lock() else {
                return;
            };
            if let Some(old_id) = duplicate_id {
                if let Some(old) = inner.pending.get_mut(&old_id) {
                    // Retransmissions keep the same modal open and only refresh
                    // the peer's current address/nonce.
                    old.peer = peer;
                    return;
                }
            }
            let info = ConnRequestInfo {
                request_id: request_id.clone(),
                device_id: peer.device_id.clone(),
                name: peer.name.clone(),
                host: peer.addr.ip().to_string(),
            };
            inner.pending.insert(
                request_id.clone(),
                Pending {
                    info: info.clone(),
                    peer: peer.clone(),
                },
            );
            inner
                .pending_by_device
                .insert(peer.device_id.clone(), request_id.clone());
            drop(inner);
            self.emit("conn:request", info);
        }

        let weak = Arc::downgrade(self);
        std::thread::spawn(move || {
            std::thread::sleep(REQUEST_TIMEOUT);
            let Some(state) = weak.upgrade() else { return };
            let mut removed = false;
            if let Ok(mut inner) = state.inner.lock() {
                if let Some(entry) = inner.pending.remove(&request_id) {
                    if inner
                        .pending_by_device
                        .get(&entry.info.device_id)
                        .map(|v| v == &request_id)
                        == Some(true)
                    {
                        inner.pending_by_device.remove(&entry.info.device_id);
                    }
                    removed = true;
                }
            }
            if removed {
                state.emit("conn:cancelled", request_id);
            }
        });
    }

    pub fn respond_connection(
        self: &Arc<Self>,
        request_id: &str,
        allow: bool,
        remember: bool,
    ) -> Result<(), String> {
        let entry = {
            let Ok(mut inner) = self.inner.lock() else {
                return Err(msg("err_control"));
            };
            let entry = inner.pending.remove(request_id);
            if let Some(entry) = &entry {
                inner.pending_by_device.remove(&entry.info.device_id);
            }
            entry
        };
        let Some(entry) = entry else {
            return Err(msg("err_request_expired"));
        };
        if remember && allow {
            self.config
                .authorize(&entry.peer.device_id, &entry.peer.name);
        }
        self.respond(&entry.peer, allow)?;
        if allow {
            self.spawn_connect(self.device_from_peer(&entry.peer), entry.peer.nonce);
        }
        Ok(())
    }

    fn respond(&self, peer: &Peer, allow: bool) -> Result<(), String> {
        let inner = self.inner.lock().map_err(|_| msg("err_control"))?;
        let Some(gateway) = inner.gateway.as_ref() else {
            return Err(msg("err_control"));
        };
        gateway.respond(peer, allow)
    }

    pub fn on_conn_bye(self: &Arc<Self>, device_id: &str, nonce: u64) {
        let session = self
            .inner
            .lock()
            .ok()
            .and_then(|inner| inner.sessions.get(device_id).cloned());
        let Some(session) = session else { return };
        let sender_nonce = session.sender.conn_nonce();
        if nonce != 0 && sender_nonce != 0 && sender_nonce != nonce {
            return;
        }
        if let Err(err) = self.disconnect(device_id) {
            log(&format!(
                "disconnect after bye from {device_id} failed: {err}"
            ));
        }
    }

    fn spawn_connect(self: &Arc<Self>, device: Device, nonce: u64) {
        let state = self.clone();
        std::thread::spawn(move || {
            if let Err(err) = state.connect(device.clone(), true, nonce) {
                log(&format!("inbound connect to {} failed: {err}", device.name));
                state.emit(
                    "stream:status",
                    DeviceStatus::disconnected(device.id, device.name, msgf("err_connect", err)),
                );
            }
        });
    }

    pub fn device_from_peer(&self, peer: &Peer) -> Device {
        let name = peer.name.trim();
        let (bitrate, frame_ms, audio_settings) = self
            .inner
            .lock()
            .map(|inner| {
                let settings = inner.audio_settings.clone();
                (
                    if settings.bitrate == 0 {
                        128_000
                    } else {
                        settings.bitrate
                    },
                    if settings.frame_ms == 0 {
                        10
                    } else {
                        settings.frame_ms
                    },
                    settings,
                )
            })
            .unwrap_or((128_000, 10, AudioSettings::default()));
        Device {
            name: if name.is_empty() {
                "Android device".into()
            } else {
                name.to_string()
            },
            host: peer.addr.ip().to_string(),
            port: protocol::RECEIVER_AUDIO_PORT,
            id: peer.device_id.clone(),
            codec: "opus".into(),
            sample_rate: protocol::SAMPLE_RATE,
            channels: protocol::CHANNELS as u16,
            bitrate,
            frame_ms,
            supported_frame_ms: vec![10, 20],
            updated_at_ms: audio_settings.updated_at_ms,
            settings_device_id: audio_settings.settings_device_id,
            mode: protocol::mode_name(peer.mode).to_string(),
        }
    }
}
