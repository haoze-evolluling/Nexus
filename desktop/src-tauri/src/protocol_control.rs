//! Control datagrams riding the audio UDP path: settings sync (NXCS),
//! receiver feedback (NXCT), heartbeat (NXHB) and NTP-style time sync (NXTS).

use super::protocol::VERSION;

pub const SETTINGS_SIZE: usize = 40;

#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct Settings {
    /// Bits per second (the Android side divides by 1000 for display).
    pub bitrate: u32,
    pub frame_ms: u16,
    pub updated_at_ms: i64,
    pub session: u32,
    pub device_id: String,
}

pub fn decode_settings(b: &[u8]) -> Option<Settings> {
    if b.len() != SETTINGS_SIZE || &b[0..4] != b"NXCS" || b[4] != VERSION || !matches!(b[5], 1 | 2) {
        return None;
    }
    let id = std::str::from_utf8(&b[24..40]).ok()?.trim_end_matches('\0');
    // v2 splits the session across the low half at 6..8 and the formerly
    // reserved padding at 14..16. Packets from older senders leave 14..16
    // zeroed, so they still decode to their 16-bit session.
    let session = if b[5] == 2 {
        let lo = u16::from_be_bytes(b[6..8].try_into().ok()?) as u32;
        let hi = u16::from_be_bytes(b[14..16].try_into().ok()?) as u32;
        (hi << 16) | lo
    } else {
        0
    };
    Some(Settings {
        bitrate: u32::from_be_bytes(b[8..12].try_into().ok()?),
        frame_ms: u16::from_be_bytes(b[12..14].try_into().ok()?),
        session,
        updated_at_ms: i64::from_be_bytes(b[16..24].try_into().ok()?),
        device_id: id.to_string(),
    })
}

pub fn encode_settings(s: &Settings) -> Vec<u8> {
    let mut b = vec![0u8; SETTINGS_SIZE];
    b[0..4].copy_from_slice(b"NXCS");
    b[4] = VERSION;
    b[4] = VERSION;
    b[5] = 2;
    b[6..8].copy_from_slice(&s.session.to_be_bytes()[2..]);
    b[8..12].copy_from_slice(&s.bitrate.to_be_bytes());
    b[12..14].copy_from_slice(&s.frame_ms.to_be_bytes());
    // 14..16 was reserved padding; carry the session's high half so the phone
    // can match it against the full 32-bit audio session.
    b[14..16].copy_from_slice(&s.session.to_be_bytes()[..2]);
    b[16..24].copy_from_slice(&(s.updated_at_ms as u64).to_be_bytes());
    let id = s.device_id.as_bytes();
    let n = id.len().min(16);
    b[24..24 + n].copy_from_slice(&id[..n]);
    b
}

pub const FEEDBACK_SIZE: usize = 35;

#[allow(dead_code)]
pub const SYNC_UNKNOWN: u8 = 0;
#[allow(dead_code)]
pub const SYNC_CALIBRATING: u8 = 1;
pub const SYNC_ALIGNED: u8 = 2;
#[allow(dead_code)]
pub const SYNC_PLAYING: u8 = 3;

#[derive(Clone, Copy, Debug, Default)]
pub struct Feedback {
    // Sequence/queue counters are decoded for protocol completeness; the
    // desktop currently only adapts on bitrate and calibration state.
    pub session: u32,
    #[allow(dead_code)]
    pub highest_seq: u32,
    #[allow(dead_code)]
    pub received: u32,
    #[allow(dead_code)]
    pub lost: u32,
    #[allow(dead_code)]
    pub queue: u16,
    pub bitrate: u32,
    pub sync_state: u8,
    pub offset_ms: i16,
    pub rtt_ms: u16,
}

pub fn decode_feedback(b: &[u8]) -> Option<Feedback> {
    if b.len() != FEEDBACK_SIZE || &b[0..4] != b"NXCT" || b[4] != VERSION || b[5] != 1 {
        return None;
    }
    Some(Feedback {
        session: u32::from_be_bytes(b[8..12].try_into().ok()?),
        highest_seq: u32::from_be_bytes(b[12..16].try_into().ok()?),
        received: u32::from_be_bytes(b[16..20].try_into().ok()?),
        lost: u32::from_be_bytes(b[20..24].try_into().ok()?),
        queue: u16::from_be_bytes(b[24..26].try_into().ok()?),
        bitrate: u32::from_be_bytes(b[26..30].try_into().ok()?),
        sync_state: b[30],
        offset_ms: i16::from_be_bytes(b[31..33].try_into().ok()?),
        rtt_ms: u16::from_be_bytes(b[33..35].try_into().ok()?),
    })
}

pub const HEARTBEAT_SIZE: usize = 32;
pub const HEARTBEAT_PING: u8 = 1;
pub const HEARTBEAT_PONG: u8 = 2;

#[derive(Clone, Copy, Debug, Default)]
pub struct Heartbeat {
    pub kind: u8,
    pub session: u32,
    pub sequence: u32,
    pub timestamp_ns: u64,
}

pub fn encode_heartbeat(h: Heartbeat) -> Vec<u8> {
    let mut b = vec![0u8; HEARTBEAT_SIZE];
    b[0..4].copy_from_slice(b"NXHB");
    b[4] = VERSION;
    b[5] = h.kind;
    b[8..12].copy_from_slice(&h.session.to_be_bytes());
    b[12..16].copy_from_slice(&h.sequence.to_be_bytes());
    b[16..24].copy_from_slice(&h.timestamp_ns.to_be_bytes());
    b
}

pub fn decode_heartbeat(b: &[u8]) -> Option<Heartbeat> {
    if b.len() != HEARTBEAT_SIZE
        || &b[0..4] != b"NXHB"
        || b[4] != VERSION
        || (b[5] != HEARTBEAT_PING && b[5] != HEARTBEAT_PONG)
    {
        return None;
    }
    Some(Heartbeat {
        kind: b[5],
        session: u32::from_be_bytes(b[8..12].try_into().ok()?),
        sequence: u32::from_be_bytes(b[12..16].try_into().ok()?),
        timestamp_ns: u64::from_be_bytes(b[16..24].try_into().ok()?),
    })
}

// ---------------------------------------------------------------------------
// Phone microphone uplink control (NXMU)
// ---------------------------------------------------------------------------

pub const MIC_START: u8 = 1;
pub const MIC_STOP: u8 = 2;
pub const MIC_CONTROL_SIZE: usize = 32;

#[derive(Clone, Copy, Debug, Default)]
pub struct MicControl {
    pub kind: u8,
    pub session: u32,
    #[allow(dead_code)]
    pub bitrate: u32,
    #[allow(dead_code)]
    pub frame_ms: u16,
    #[allow(dead_code)]
    pub channels: u8,
}

pub fn decode_mic_control(b: &[u8]) -> Option<MicControl> {
    if b.len() != MIC_CONTROL_SIZE || &b[0..4] != b"NXMU" || b[4] != VERSION {
        return None;
    }
    let kind = b[5];
    if kind != MIC_START && kind != MIC_STOP {
        return None;
    }
    Some(MicControl {
        kind,
        session: u32::from_be_bytes(b[8..12].try_into().ok()?),
        bitrate: u32::from_be_bytes(b[12..16].try_into().ok()?),
        frame_ms: u16::from_be_bytes(b[16..18].try_into().ok()?),
        channels: b[18],
    })
}

pub const TIMESYNC_REQUEST: u8 = 1;
pub const TIMESYNC_RESPONSE: u8 = 2;
pub const TIMESYNC_SIZE: usize = 40;

#[derive(Clone, Copy, Debug, Default)]
pub struct TimeSync {
    pub kind: u8,
    pub t1: u64,
    pub t2: u64,
    pub t3: u64,
}

pub fn encode_timesync(s: TimeSync) -> Vec<u8> {
    let mut b = vec![0u8; TIMESYNC_SIZE];
    b[0..4].copy_from_slice(b"NXTS");
    b[4] = VERSION;
    b[5] = s.kind;
    b[8..16].copy_from_slice(&s.t1.to_be_bytes());
    b[16..24].copy_from_slice(&s.t2.to_be_bytes());
    b[24..32].copy_from_slice(&s.t3.to_be_bytes());
    b
}

pub fn decode_timesync(b: &[u8]) -> Option<TimeSync> {
    if b.len() != TIMESYNC_SIZE || &b[0..4] != b"NXTS" || b[4] != VERSION {
        return None;
    }
    if b[5] != TIMESYNC_REQUEST && b[5] != TIMESYNC_RESPONSE {
        return None;
    }
    Some(TimeSync {
        kind: b[5],
        t1: u64::from_be_bytes(b[8..16].try_into().ok()?),
        t2: u64::from_be_bytes(b[16..24].try_into().ok()?),
        t3: u64::from_be_bytes(b[24..32].try_into().ok()?),
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn settings_round_trip_preserves_version_and_values() {
        let original = Settings {
            bitrate: 192_000,
            frame_ms: 20,
            updated_at_ms: 1_700_000_000_123,
            device_id: "phone-1".into(),
            session: 0xDEAD_BEEF,
        };
        assert_eq!(decode_settings(&encode_settings(&original)), Some(original.clone()));
        let mut invalid = encode_settings(&Settings {
            bitrate: 128_000,
            ..Settings::default()
        });
        invalid[5] = 3;
        assert_eq!(decode_settings(&invalid), None);
        assert_eq!(decode_settings(&invalid[..39]), None);
        let mut legacy = encode_settings(&original);
        legacy[5] = 1;
        legacy[6] = 0;
        legacy[7] = 0;
        assert_eq!(decode_settings(&legacy), Some(Settings { session: 0, ..original }));
    }

    fn control(kind: u8) -> Vec<u8> {
        let mut b = vec![0u8; MIC_CONTROL_SIZE];
        b[0..4].copy_from_slice(b"NXMU");
        b[4] = VERSION;
        b[5] = kind;
        b[8..12].copy_from_slice(&0x0102_0304u32.to_be_bytes());
        b[12..16].copy_from_slice(&48_000u32.to_be_bytes());
        b[16..18].copy_from_slice(&20u16.to_be_bytes());
        b[18] = 1;
        b
    }

    #[test]
    fn decodes_start_and_stop() {
        let start = decode_mic_control(&control(MIC_START)).expect("start");
        assert_eq!(start.session, 0x0102_0304);
        assert_eq!(start.frame_ms, 20);
        let stop = decode_mic_control(&control(MIC_STOP)).expect("stop");
        assert_eq!(stop.kind, MIC_STOP);
    }

    #[test]
    fn rejects_unknown_control_kind() {
        assert!(decode_mic_control(&control(9)).is_none());
    }
}
