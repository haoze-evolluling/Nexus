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

pub fn resolve_connected(
    current: &AudioSettings,
    requested: &AudioSettings,
    capture_frame: u16,
    speaker: bool,
) -> AudioSettings {
    if speaker && capture_frame != 0 {
        if requested.frame_ms == capture_frame
            && valid(requested)
            && (!valid(current) || newer(requested, current))
        {
            return requested.clone();
        }
        if valid(current) && current.frame_ms == capture_frame {
            return current.clone();
        }
        if requested.frame_ms == capture_frame {
            return requested.clone();
        }
        return AudioSettings {
            bitrate: if valid(current) {
                current.bitrate
            } else {
                requested.bitrate
            },
            frame_ms: capture_frame,
            ..requested.clone()
        };
    }
    if valid(requested) && (!valid(current) || newer(requested, current)) {
        return requested.clone();
    }
    if valid(current) {
        return current.clone();
    }
    requested.clone()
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

    pub fn apply_local_audio_settings(self: &Arc<Self>, next: &AudioSettings) {
        if !valid(next) {
            return;
        }
        let (targets, previous) = {
            let Ok(mut inner) = self.inner.lock() else {
                return;
            };
            if inner.audio_settings == *next {
                return;
            }
            let previous = inner.audio_settings.clone();
            inner.audio_settings = next.clone();
            let targets = inner
                .sessions
                .values()
                .filter(|session| session.audio_settings() != *next)
                .cloned()
                .collect();
            (targets, previous)
        };
        self.apply_audio_settings(targets, next, true, &previous);
    }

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
        let (targets, previous) = {
            let Ok(mut inner) = self.inner.lock() else {
                return;
            };
            if !newer(&incoming, &inner.audio_settings) {
                return;
            }
            let previous = inner.audio_settings.clone();
            inner.audio_settings = incoming.clone();
            let targets = inner
                .sessions
                .values()
                .filter(|other| other.audio_settings() != incoming)
                .cloned()
                .collect::<Vec<_>>();
            (targets, previous)
        };
        session.set_audio_settings(incoming.clone());
        self.apply_audio_settings(targets, &incoming, false, &previous);
    }

    fn apply_audio_settings(
        self: &Arc<Self>,
        sessions: Vec<Arc<Session>>,
        settings: &AudioSettings,
        send: bool,
        previous: &AudioSettings,
    ) {
        let (has_speaker, capture_frame) = self
            .inner
            .lock()
            .map(|inner| (inner.has_speaker_sessions(), inner.frame_ms))
            .unwrap_or((false, 0));
        let has_speaker = has_speaker
            || sessions
                .iter()
                .any(|session| session.mode == protocol::MODE_SPEAKER);
        let frame_changed =
            has_speaker && (capture_frame == 0 || capture_frame != settings.frame_ms);

        if frame_changed {
            let mut replacements = Vec::new();
            for session in self.speaker_sessions() {
                match Encoder::new(settings.bitrate, settings.frame_ms) {
                    Ok(encoder) => replacements.push((session, encoder)),
                    Err(err) => {
                        self.rollback_settings(
                            previous,
                            &format!("encoder for the new frame failed: {err}"),
                        );
                        return;
                    }
                }
            }
            if !self.reconfigure_capture(replacements, previous, settings.frame_ms) {
                return;
            }
        }

        for session in sessions {
            if let Ok(mut encoder) = session.encoder.lock() {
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
                self.emit_status(&snapshot);
            }
            if send {
                for _ in 0..3 {
                    let _ = session.sender.send_settings(wire(settings));
                }
            }
        }
        self.emit("settings:changed", settings.clone());
    }

    fn speaker_sessions(&self) -> Vec<Arc<Session>> {
        self.inner
            .lock()
            .map(|inner| {
                inner
                    .sessions
                    .values()
                    .filter(|s| s.mode == protocol::MODE_SPEAKER)
                    .cloned()
                    .collect()
            })
            .unwrap_or_default()
    }

    fn reconfigure_capture(
        self: &Arc<Self>,
        replacements: Vec<(Arc<Session>, Encoder)>,
        previous: &AudioSettings,
        frame_ms: u16,
    ) -> bool {
        let Ok(_gate) = self.capture_gate.lock() else {
            self.rollback_settings(previous, "capture gate unavailable");
            return false;
        };
        if let Some(capture) = self.capture.lock().ok().and_then(|mut slot| slot.take()) {
            capture.stop();
        }
        if let Ok(mut inner) = self.inner.lock() {
            inner.frame_ms = 0;
        }
        let mut old_encoders = Vec::new();
        for (session, next) in replacements {
            let old = session
                .encoder
                .lock()
                .ok()
                .map(|mut slot| std::mem::replace(&mut *slot, next));
            if let Some(old) = old {
                old_encoders.push((session, old));
            }
        }

        match self.start_capture(frame_ms) {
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
                for (session, old) in old_encoders {
                    if let Ok(mut slot) = session.encoder.lock() {
                        *slot = old;
                    }
                }
                if matches!(previous.frame_ms, 10 | 20) {
                    match self.start_capture(previous.frame_ms) {
                        Ok(capture) => {
                            if let Ok(mut slot) = self.capture.lock() {
                                *slot = Some(capture);
                            }
                            if let Ok(mut inner) = self.inner.lock() {
                                inner.frame_ms = previous.frame_ms;
                            }
                        }
                        Err(restore_err) => crate::app::log(&format!(
                            "restoring capture at {} ms also failed: {restore_err}",
                            previous.frame_ms
                        )),
                    }
                }
                self.rollback_settings(previous, &format!("reconfigure capture failed: {err}"));
                false
            }
        }
    }

    fn start_capture(
        self: &Arc<Self>,
        frame_ms: u16,
    ) -> Result<crate::capture::Capture, String> {
        let weak = self.callback_weak();
        crate::capture::start(
            frame_ms,
            Box::new(move |pcm| {
                if let Some(state) = weak.upgrade() {
                    state.handle_pcm(pcm);
                }
            }),
        )
    }

    fn rollback_settings(&self, previous: &AudioSettings, reason: &str) {
        crate::app::log(&format!("audio settings update rolled back: {reason}"));
        if let Ok(mut inner) = self.inner.lock() {
            inner.audio_settings = previous.clone();
        }
        if valid(previous) {
            self.emit("settings:changed", previous.clone());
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

    #[test]
    fn connect_prefers_newest_version_but_live_capture_pins_the_frame() {
        let current = AudioSettings {
            bitrate: 128_000,
            frame_ms: 20,
            updated_at_ms: 200,
            settings_device_id: "pc".into(),
        };
        let requested = AudioSettings {
            bitrate: 96_000,
            frame_ms: 10,
            updated_at_ms: 300,
            settings_device_id: "phone".into(),
        };
        assert_eq!(
            resolve_connected(&current, &requested, 0, true),
            requested
        );
        assert_eq!(
            resolve_connected(&current, &requested, 20, true),
            current
        );
        let compatible = AudioSettings {
            frame_ms: 20,
            ..requested.clone()
        };
        assert_eq!(
            resolve_connected(&current, &compatible, 20, true),
            compatible
        );
        assert_eq!(
            resolve_connected(&current, &requested, 20, false),
            requested
        );
    }
}
