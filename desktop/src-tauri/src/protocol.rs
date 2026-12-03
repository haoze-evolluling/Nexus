//! Nexus wire protocol v4: audio datagrams (NX01) and connection control
//! datagrams (NXCR). Layouts mirror the Android receiver byte-for-byte.

use std::net::SocketAddr;

pub const MAGIC: &[u8; 4] = b"NX01";
pub const VERSION: u8 = 4;
pub const CODEC_OPUS: u8 = 1;
pub const HEADER_SIZE: usize = 40;
pub const SAMPLE_RATE: u32 = 48_000;
pub const CHANNELS: u8 = 2;
pub const RECEIVER_AUDIO_PORT: u16 = 40125;
pub const DESKTOP_CONTROL_PORT: u16 = 40126;

pub const FLAG_FEC: u8 = 1 << 0;
pub const FLAG_DTX: u8 = 1 << 1;

#[derive(Clone, Copy, Debug, Default)]
pub struct Header {
    pub codec: u8,
    pub sample_rate: u32,
    pub channels: u8,
    pub bitrate: u32,
    pub session: u32,
    pub sequence: u32,
    pub frame_ms: u16,
    pub flags: u8,
    /// Capture time of the frame's first sample, in nanoseconds since the
    /// shared capture epoch. Receivers use it for synchronised playback.
    pub timestamp_ns: u64,
}

pub fn encode_audio(h: Header, opus: &[u8]) -> Option<Vec<u8>> {
    if opus.len() > u16::MAX as usize || opus.len() > 65_535 {
        return None;
    }
    let mut b = vec![0u8; HEADER_SIZE + opus.len()];
    b[0..4].copy_from_slice(MAGIC);
    b[4] = VERSION;
    b[5] = if h.codec == 0 { CODEC_OPUS } else { h.codec };
    b[6..10].copy_from_slice(
        &if h.sample_rate == 0 {
            SAMPLE_RATE
        } else {
            h.sample_rate
        }
        .to_be_bytes(),
    );
    b[10] = if h.channels == 0 {
        CHANNELS
    } else {
        h.channels
    };
    b[12..16].copy_from_slice(&h.bitrate.to_be_bytes());
    b[16..20].copy_from_slice(&h.session.to_be_bytes());
    b[20..24].copy_from_slice(&h.sequence.to_be_bytes());
    b[24..26].copy_from_slice(&(opus.len() as u16).to_be_bytes());
    b[26..28].copy_from_slice(&if h.frame_ms == 0 { 20 } else { h.frame_ms }.to_be_bytes());
    b[28] = h.flags;
    b[32..40].copy_from_slice(&h.timestamp_ns.to_be_bytes());
    b[HEADER_SIZE..].copy_from_slice(opus);
    Some(b)
}

// ---------------------------------------------------------------------------
// Connection control (NXCR)
// ---------------------------------------------------------------------------

pub const CONN_REQUEST: u8 = 1;
pub const CONN_RESPONSE: u8 = 2;
pub const CONN_BYE: u8 = 3;
const CONN_MAGIC: &[u8; 4] = b"NXCR";
const CONN_HEADER: usize = 8;
const CONN_MAX_ID: usize = 64;
const CONN_MAX_NAME: usize = 64;
const CONN_ALLOW: u8 = 1;
const CONN_DENY: u8 = 2;

#[derive(Clone, Debug, Default)]
pub struct ConnControl {
    pub kind: u8,
    pub device_id: String,
    pub name: String,
    pub allow: bool,
    pub nonce: u64,
}

pub fn encode_conn(c: &ConnControl) -> Option<Vec<u8>> {
    if c.device_id.is_empty() || c.device_id.len() > CONN_MAX_ID {
        return None;
    }
    let mut name = c.name.clone();
    if name.len() > CONN_MAX_NAME {
        let mut end = CONN_MAX_NAME;
        while end > 0 && !name.is_char_boundary(end) {
            end -= 1;
        }
        name.truncate(end);
    }
    let mut body = Vec::with_capacity(8 + c.device_id.len() + name.len() + 2);
    body.extend_from_slice(&c.nonce.to_be_bytes());
    body.extend_from_slice(c.device_id.as_bytes());
    match c.kind {
        CONN_REQUEST => {
            body.push(0);
            body.extend_from_slice(name.as_bytes());
        }
        CONN_RESPONSE => {
            body.push(0);
            body.push(if c.allow { CONN_ALLOW } else { CONN_DENY });
        }
        CONN_BYE => {}
        _ => return None,
    }
    let mut b = vec![0u8; CONN_HEADER + body.len()];
    b[0..4].copy_from_slice(CONN_MAGIC);
    b[4] = VERSION;
    b[5] = c.kind;
    b[CONN_HEADER..].copy_from_slice(&body);
    Some(b)
}

pub fn decode_conn(b: &[u8]) -> Option<ConnControl> {
    if b.len() < CONN_HEADER + 8 || &b[0..4] != CONN_MAGIC || b[4] != VERSION {
        return None;
    }
    let kind = b[5];
    let nonce = u64::from_be_bytes(b[CONN_HEADER..CONN_HEADER + 8].try_into().ok()?);
    let body = &b[CONN_HEADER + 8..];
    let mut c = ConnControl {
        kind,
        nonce,
        ..Default::default()
    };
    match kind {
        CONN_REQUEST => {
            let nul = body.iter().position(|v| *v == 0)?;
            if nul == 0 {
                return None;
            }
            c.device_id = String::from_utf8(body[..nul].to_vec()).ok()?;
            c.name = String::from_utf8(body[nul + 1..].to_vec()).ok()?;
        }
        CONN_RESPONSE => {
            let nul = body.iter().position(|v| *v == 0)?;
            if nul == 0 || body.len() != nul + 2 {
                return None;
            }
            c.device_id = String::from_utf8(body[..nul].to_vec()).ok()?;
            c.allow = match body[nul + 1] {
                CONN_ALLOW => true,
                CONN_DENY => false,
                _ => return None,
            };
        }
        CONN_BYE => {
            if body.len() > CONN_MAX_ID || body.contains(&0) {
                return None;
            }
            c.device_id = String::from_utf8(body.to_vec()).ok()?;
        }
        _ => return None,
    }
    if c.device_id.is_empty() || c.device_id.len() > CONN_MAX_ID {
        return None;
    }
    Some(c)
}

pub fn new_nonce() -> u64 {
    let raw = uuid::Uuid::new_v4();
    let bytes = raw.as_bytes();
    let mut v = [0u8; 8];
    v.copy_from_slice(&bytes[..8]);
    let n = u64::from_be_bytes(v);
    if n == 0 {
        1
    } else {
        n
    }
}

/// Identifies the remote side of a connection control datagram.
#[derive(Clone, Debug)]
pub struct Peer {
    pub device_id: String,
    pub name: String,
    pub addr: SocketAddr,
    pub nonce: u64,
}
