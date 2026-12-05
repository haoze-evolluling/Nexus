//! Per-receiver session and process-wide streaming state.
//!
//! Kept separate from `app.rs` so the lifecycle and pipeline code stays
//! readable (and each file well under the project's size limit).

use std::collections::{HashMap, HashSet};
use std::sync::atomic::AtomicBool;
use std::sync::{Arc, Mutex};
use std::time::Instant;

use crate::discovery::{Advertisement, Discovery};
use crate::gateway::Gateway;
use crate::mic::MicUplink;
use crate::opus::Encoder;
use crate::protocol::{self, Peer};
use crate::sender::Sender;
use crate::types::{AudioSettings, ConnRequestInfo, Device, DeviceStatus};

#[derive(Default)]
pub struct Calib {
    pub phase: i32,
    pub offset: i32,
    pub rtt: i32,
    pub emitted: Option<Instant>,
}

pub struct Session {
    pub device: Device,
    /// `protocol::MODE_SPEAKER` or `protocol::MODE_MICROPHONE`.
    pub mode: u8,
    pub sender: Arc<Sender>,
    pub encoder: Mutex<Encoder>,
    pub status: Mutex<DeviceStatus>,
    pub channel_route: Mutex<String>,
    pub stale: AtomicBool,
    pub audio_settings: Mutex<AudioSettings>,
    pub calib: Mutex<Calib>,
    pub mic: Arc<MicUplink>,
}

pub struct Pending {
    pub info: ConnRequestInfo,
    pub peer: Peer,
}

pub struct Inner {
    pub sessions: HashMap<String, Arc<Session>>,
    pub pending: HashMap<String, Pending>,
    pub pending_by_device: HashMap<String, String>,
    pub connecting: HashSet<String>,
    pub frame_ms: u16,
    pub clock_anchor: Option<Instant>,
    pub last_pcm: Instant,
    pub audio_settings: AudioSettings,
    pub discovery: Option<Discovery>,
    pub advertisement: Option<Advertisement>,
    pub gateway: Option<Gateway>,
}

impl Inner {
    /// Only speaker sessions need the shared loopback capture.
    pub fn has_speaker_sessions(&self) -> bool {
        self.sessions
            .values()
            .any(|session| session.mode == protocol::MODE_SPEAKER)
    }
}
