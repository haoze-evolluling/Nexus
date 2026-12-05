//! Versioned, bidirectional audio settings synchronization.

use std::sync::Arc;
use std::time::Instant;

use crate::app::{AppState, VALID_BITRATES};
use crate::opus::Encoder;
use crate::protocol;
use crate::protocol_control::Settings as WireSettings;
use crate::session::Session;
use crate::types::AudioSettings;

pub fn valid(settings: &AudioSettings) -> bool {
    VALID_BITRATES.contains(&settings.bitrate)
        && matches!(settings.frame_ms, 10 | 20)
        && settings.updated_at_ms > 0
        && !settings.settings_device_id.is_empty()
        && settings.settings_device_id.len() <= 16
}

fn newer(incoming: &AudioSettings, current: &AudioSettings) -> bool {
    (incoming.updated_at_ms, &incoming.settings_device_id)
        > (current.updated_at_ms, &current.settings_device_id)
}

fn wire(settings: &AudioSettings) -> WireSettings {
    WireSettings {
        bitrate: settings.bitrate,
        frame_ms: settings.frame_ms,
        updated_at_ms: settings.updated_at_ms,
        device_id: settings.settings_device_id.clone(),
        ..WireSettings::default()
    }
}

impl AppState {
    /// Adopts a discovery/connect version before its session is installed.
    pub fn initialize_audio_settings(&self, next: AudioSettings) {
        if !valid(&next) {
            return;
        }
        let adopt = self
            .inner
            .lock()
            .map(|mut inner| {
                if !newer(&next, &inner.audio_settings) {
                    return false;
                }
                inner.audio_settings = next.clone();
                true
            })
            .unwrap_or(false);
        if adopt {
            self.emit("settings:changed", next);
        }
    }

    /// Propagates a UI change to sessions that did not already supply it.
    pub fn apply_local_audio_settings(self: &Arc<Self>, next: &AudioSettings) {
        if !valid(next) {
            return;
        }
        let targets = {
            let Ok(mut inner) = self.inner.lock() else {
                return;
            };
            if inner.audio_settings == *next {
                return;
            }
            inner.audio_settings = next.clone();
            inner
                .sessions
                .values()
                .filter(|session| session.audio_settings() != *next)
                .cloned()
                .collect()
        };
        self.apply_audio_settings(targets, next, true);
    }

    /// Called by a session's UDP reader after its connected peer is authenticated.
    pub fn receive_audio_settings(
        self: &Arc<Self>,
        session: &Arc<Session>,
        incoming: WireSettings,
    ) {
        let incoming = AudioSettings {
            bitrate: incoming.bitrate,
            frame_ms: incoming.frame_ms,
            updated_at_ms: incoming.updated_at_ms,
            settings_device_id: incoming.device_id,
        };
        if !valid(&incoming) {
            return;
        }
        let targets = {
            let Ok(mut inner) = self.inner.lock() else {
                return;
            };
            if !newer(&incoming, &inner.audio_settings) {
                return;
            }
            inner.audio_settings = incoming.clone();
            inner
                .sessions
                .values()
                .filter(|other| other.audio_settings() != incoming)
                .cloned()
                .collect::<Vec<_>>()
        };
        session.set_audio_settings(incoming.clone());
        self.apply_audio_settings(targets, &incoming, false);
    }

    fn apply_audio_settings(
        self: &Arc<Self>,
        sessions: Vec<Arc<Session>>,
        settings: &AudioSettings,
        send: bool,
    ) {
        let speaker_frame_changed = sessions.iter().any(|session| {
            session.mode == protocol::MODE_SPEAKER
                && session
                    .status
                    .lock()
                    .map(|status| status.frame_ms != settings.frame_ms)
                    .unwrap_or(false)
        });
        if speaker_frame_changed && !self.reconfigure_capture(settings.frame_ms) {
            return;
        }
        for session in sessions {
            if session.mode == protocol::MODE_SPEAKER {
                let Ok(next) = Encoder::new(settings.bitrate, settings.frame_ms) else {
                    continue;
                };
                if let Ok(mut encoder) = session.encoder.lock() {
                    *encoder = next;
                }
            } else if let Ok(mut encoder) = session.encoder.lock() {
                let _ = encoder.set_bitrate(settings.bitrate);
            }
            session
                .sender
                .set_audio_settings(settings.bitrate, settings.frame_ms);
            session.set_audio_settings(settings.clone());
            let snapshot = session.status.lock().ok().map(|mut status| {
                status.bitrate = settings.bitrate;
                status.frame_ms = settings.frame_ms;
                status.clone()
            });
            if let Some(snapshot) = snapshot {
                self.emit("stream:status", snapshot);
            }
            if send {
                // UDP can drop a packet. Repeating one version is idempotent.
                for _ in 0..3 {
                    let _ = session.sender.send_settings(wire(settings));
                }
            }
        }
        self.emit("settings:changed", settings.clone());
    }

    fn reconfigure_capture(self: &Arc<Self>, frame_ms: u16) -> bool {
        let Ok(_gate) = self.capture_gate.lock() else {
            return false;
        };
        let previous = self.capture.lock().ok().and_then(|mut slot| slot.take());
        if let Some(previous) = previous {
            previous.stop();
        }
        let has_speakers = self
            .inner
            .lock()
            .map(|mut inner| {
                inner.frame_ms = 0;
                inner
                    .sessions
                    .values()
                    .any(|s| s.mode == protocol::MODE_SPEAKER)
            })
            .unwrap_or(false);
        if !has_speakers {
            return true;
        }
        let weak = self.callback_weak();
        match crate::capture::start(
            frame_ms,
            Box::new(move |pcm| {
                if let Some(state) = weak.upgrade() {
                    state.handle_pcm(pcm);
                }
            }),
        ) {
            Ok(capture) => {
                if let Ok(mut slot) = self.capture.lock() {
                    *slot = Some(capture);
                }
                if let Ok(mut inner) = self.inner.lock() {
                    inner.frame_ms = frame_ms;
                    if inner.clock_anchor.is_none() {
                        inner.clock_anchor = Some(Instant::now());
                    }
                }
                true
            }
            Err(err) => {
                crate::app::log(&format!("reconfigure capture failed: {err}"));
                false
            }
        }
    }
}

impl Session {
    pub fn audio_settings(&self) -> AudioSettings {
        self.audio_settings
            .lock()
            .map(|s| s.clone())
            .unwrap_or_default()
    }

    fn set_audio_settings(&self, settings: AudioSettings) {
        if let Ok(mut current) = self.audio_settings.lock() {
            *current = settings;
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn validates_and_orders_settings() {
        let base = AudioSettings {
            bitrate: 128_000,
            frame_ms: 10,
            updated_at_ms: 100,
            settings_device_id: "phone-1".into(),
        };
        assert!(valid(&base));
        assert!(newer(
            &AudioSettings {
                updated_at_ms: 101,
                ..base.clone()
            },
            &base
        ));
        assert!(newer(
            &AudioSettings {
                settings_device_id: "phone-2".into(),
                ..base.clone()
            },
            &base
        ));
        assert!(!newer(&base, &base));
        assert!(!valid(&AudioSettings {
            bitrate: 1,
            ..base.clone()
        }));
        assert!(!valid(&AudioSettings {
            updated_at_ms: 0,
            ..base
        }));
    }
}
