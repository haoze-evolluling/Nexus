//! Per-receiver UDP audio sender: handshake, heartbeats, time-sync replies
//! and receiver feedback handling.

use std::net::{ToSocketAddrs, UdpSocket};
use std::sync::atomic::{AtomicBool, AtomicU16, AtomicU32, AtomicU64, Ordering};
use std::sync::mpsc::{self, Receiver, RecvTimeoutError, Sender as MpscSender};
use std::sync::{Arc, Mutex};
use std::thread::{self, JoinHandle};
use std::time::{Duration, Instant};

use crate::mic::MicEvent;
use crate::protocol::{self, ConnControl};
use crate::protocol_control::{self, Feedback, Heartbeat, TimeSync};

const CONNECT_REQUEST_INTERVAL: Duration = Duration::from_millis(1500);
const HEARTBEAT_INTERVAL: Duration = Duration::from_secs(1);

type Callback = Box<dyn Fn(Feedback) + Send + Sync>;
type BitrateCallback = Box<dyn Fn(u32) + Send + Sync>;
type ClockFn = Box<dyn Fn() -> u64 + Send + Sync>;
type MicCallback = Box<dyn Fn(MicEvent) + Send + Sync>;
type SettingsCallback = Box<dyn Fn(protocol_control::Settings) + Send + Sync>;

struct Inner {
    socket: UdpSocket,
    session: u32,
    frame_ms: AtomicU16,
    seq: AtomicU32,
    bitrate: AtomicU32,
    nonce: AtomicU64,
    closed: AtomicBool,
    last_feedback: Mutex<Instant>,
    conn_tx: MpscSender<ConnControl>,
    on_feedback: Mutex<Option<Callback>>,
    on_bitrate: Mutex<Option<BitrateCallback>>,
    on_mic: Mutex<Option<MicCallback>>,
    on_settings: Mutex<Option<SettingsCallback>>,
    clock: Mutex<Option<ClockFn>>,
    heartbeat_seq: AtomicU32,
    last_heartbeat: Mutex<Instant>,
}

pub struct Sender {
    inner: Arc<Inner>,
    conn_rx: Mutex<Option<Receiver<ConnControl>>>,
    thread: Mutex<Option<JoinHandle<()>>>,
}

impl Sender {
    pub fn new(address: &str, bitrate: u32, frame_ms: u16) -> Result<Self, String> {
        if frame_ms != 10 && frame_ms != 20 {
            return Err(crate::types::msgf("err_frame", frame_ms));
        }
        let addr = address
            .to_socket_addrs()
            .map_err(|e| e.to_string())?
            .next()
            .ok_or_else(|| "invalid receiver address".to_string())?;
        let socket = UdpSocket::bind("0.0.0.0:0").map_err(|e| e.to_string())?;
        socket.connect(addr).map_err(|e| e.to_string())?;
        socket
            .set_read_timeout(Some(Duration::from_millis(200)))
            .map_err(|e| e.to_string())?;

        let (conn_tx, conn_rx) = mpsc::channel();
        let mut session = uuid::Uuid::new_v4().as_u128() as u32;
        if session == 0 {
            session = 1;
        }
        let now = Instant::now();
        let inner = Arc::new(Inner {
            socket,
            session,
            frame_ms: AtomicU16::new(frame_ms),
            seq: AtomicU32::new(0),
            bitrate: AtomicU32::new(bitrate),
            nonce: AtomicU64::new(0),
            closed: AtomicBool::new(false),
            last_feedback: Mutex::new(now),
            conn_tx,
            on_feedback: Mutex::new(None),
            on_bitrate: Mutex::new(None),
            on_mic: Mutex::new(None),
            on_settings: Mutex::new(None),
            clock: Mutex::new(None),
            heartbeat_seq: AtomicU32::new(0),
            // Send the first heartbeat immediately: in microphone mode the
            // phone has no downlink audio to learn this port from.
            last_heartbeat: Mutex::new(now - HEARTBEAT_INTERVAL),
        });

        let loop_inner = inner.clone();
        let thread = thread::Builder::new()
            .name("nexus-sender".into())
            .spawn(move || feedback_loop(loop_inner))
            .map_err(|e| e.to_string())?;

        Ok(Self {
            inner,
            conn_rx: Mutex::new(Some(conn_rx)),
            thread: Mutex::new(Some(thread)),
        })
    }

    pub fn session_id(&self) -> u32 {
        self.inner.session
    }

    pub fn set_clock(&self, clock: ClockFn) {
        if let Ok(mut c) = self.inner.clock.lock() {
            *c = Some(clock);
        }
    }

    pub fn set_feedback_callback(&self, cb: Callback) {
        if let Ok(mut slot) = self.inner.on_feedback.lock() {
            *slot = Some(cb);
        }
    }

    pub fn set_bitrate_callback(&self, cb: BitrateCallback) {
        if let Ok(mut slot) = self.inner.on_bitrate.lock() {
            *slot = Some(cb);
        }
    }

    pub fn set_mic_callback(&self, cb: MicCallback) {
        if let Ok(mut slot) = self.inner.on_mic.lock() {
            *slot = Some(cb);
        }
    }

    pub fn set_settings_callback(&self, cb: SettingsCallback) {
        if let Ok(mut slot) = self.inner.on_settings.lock() {
            *slot = Some(cb);
        }
    }

    pub fn set_conn_nonce(&self, nonce: u64) {
        self.inner.nonce.store(nonce, Ordering::SeqCst);
    }

    pub fn conn_nonce(&self) -> u64 {
        self.inner.nonce.load(Ordering::SeqCst)
    }

    pub fn feedback_idle(&self) -> Duration {
        self.inner
            .last_feedback
            .lock()
            .map(|t| t.elapsed())
            .unwrap_or_default()
    }

    /// Asks the receiver for permission, retransmitting until it answers or
    /// the timeout elapses. Returns true only on an allow with our nonce.
    pub fn request_connection(
        &self,
        self_id: &str,
        self_name: &str,
        mode: u8,
        timeout: Duration,
    ) -> bool {
        let nonce = protocol::new_nonce();
        self.set_conn_nonce(nonce);
        let Some(bytes) = protocol::encode_conn(&ConnControl {
            kind: protocol::CONN_REQUEST,
            device_id: self_id.to_string(),
            name: self_name.to_string(),
            nonce,
            mode,
            ..Default::default()
        }) else {
            return false;
        };
        let Ok(mut guard) = self.conn_rx.lock() else {
            return false;
        };
        let Some(rx) = guard.as_mut() else {
            return false;
        };
        let deadline = Instant::now() + timeout;
        loop {
            if self.inner.closed.load(Ordering::SeqCst) {
                return false;
            }
            if self.inner.socket.send(&bytes).is_err() {
                return false;
            }
            let now = Instant::now();
            if now >= deadline {
                return false;
            }
            let wait = CONNECT_REQUEST_INTERVAL.min(deadline - now);
            match rx.recv_timeout(wait) {
                Ok(msg) => {
                    if msg.nonce == nonce {
                        return msg.allow;
                    }
                }
                Err(RecvTimeoutError::Timeout) => {}
                Err(RecvTimeoutError::Disconnected) => return false,
            }
        }
    }

    pub fn send_opus(&self, timestamp_ns: u64, opus: &[u8]) -> Result<(), String> {
        let seq = self.inner.seq.fetch_add(1, Ordering::SeqCst);
        let bytes = protocol::encode_audio(
            protocol::Header {
                codec: protocol::CODEC_OPUS,
                sample_rate: protocol::SAMPLE_RATE,
                channels: protocol::CHANNELS,
                bitrate: self.inner.bitrate.load(Ordering::SeqCst),
                session: self.inner.session,
                sequence: seq,
                frame_ms: self.inner.frame_ms.load(Ordering::SeqCst),
                flags: protocol::FLAG_FEC | protocol::FLAG_DTX,
                timestamp_ns,
            },
            opus,
        )
        .ok_or_else(|| "audio frame too large".to_string())?;
        self.inner
            .socket
            .send(&bytes)
            .map(|_| ())
            .map_err(|e| e.to_string())
    }

    pub fn set_audio_settings(&self, bitrate: u32, frame_ms: u16) {
        self.inner.bitrate.store(bitrate, Ordering::SeqCst);
        self.inner.frame_ms.store(frame_ms, Ordering::SeqCst);
    }

    pub fn send_settings(&self, mut settings: protocol_control::Settings) -> Result<(), String> {
        settings.session = self.inner.session;
        self.inner
            .socket
            .send(&protocol_control::encode_settings(&settings))
            .map(|_| ())
            .map_err(|e| e.to_string())
    }

    pub fn send_bye(&self, self_id: &str) -> Result<(), String> {
        let bytes = protocol::encode_conn(&ConnControl {
            kind: protocol::CONN_BYE,
            device_id: self_id.to_string(),
            nonce: self.conn_nonce(),
            ..Default::default()
        })
        .ok_or_else(|| "invalid bye".to_string())?;
        self.inner
            .socket
            .send(&bytes)
            .map(|_| ())
            .map_err(|e| e.to_string())
    }

    pub fn close(&self) {
        self.inner.closed.store(true, Ordering::SeqCst);
        if let Ok(mut guard) = self.thread.lock() {
            if let Some(handle) = guard.take() {
                let _ = handle.join();
            }
        }
    }
}

impl Drop for Sender {
    fn drop(&mut self) {
        self.close();
    }
}

fn feedback_loop(inner: Arc<Inner>) {
    let mut buf = [0u8; 2048];
    while !inner.closed.load(Ordering::SeqCst) {
        let send_heartbeat = inner
            .last_heartbeat
            .lock()
            .map(|t| t.elapsed() >= HEARTBEAT_INTERVAL)
            .unwrap_or(false);
        if send_heartbeat {
            if let Ok(mut t) = inner.last_heartbeat.lock() {
                *t = Instant::now();
            }
            let seq = inner.heartbeat_seq.fetch_add(1, Ordering::SeqCst);
            let ts = clock(&inner);
            let _ = inner
                .socket
                .send(&protocol_control::encode_heartbeat(Heartbeat {
                    kind: protocol_control::HEARTBEAT_PING,
                    session: inner.session,
                    sequence: seq,
                    timestamp_ns: ts,
                }));
        }

        let n = match inner.socket.recv(&mut buf) {
            Ok(n) => n,
            Err(_) => continue,
        };
        let data = &buf[..n];

        if let Some(c) = protocol::decode_conn(data) {
            if c.kind == protocol::CONN_RESPONSE && c.nonce == inner.nonce.load(Ordering::SeqCst) {
                let _ = inner.conn_tx.send(c);
            }
            continue;
        }

        if let Some(settings) = protocol_control::decode_settings(data) {
            if settings.session != 0 && settings.session != inner.session {
                continue;
            }
            touch_feedback(&inner);
            if let Ok(cb) = inner.on_settings.lock() {
                if let Some(cb) = cb.as_ref() {
                    cb(settings);
                }
            }
            continue;
        }

        if let Some(ts) = protocol_control::decode_timesync(data) {
            if ts.kind == protocol_control::TIMESYNC_REQUEST {
                let t2 = clock(&inner);
                let t3 = clock(&inner);
                let _ = inner
                    .socket
                    .send(&protocol_control::encode_timesync(TimeSync {
                        kind: protocol_control::TIMESYNC_RESPONSE,
                        t1: ts.t1,
                        t2,
                        t3,
                    }));
            }
            continue;
        }

        if let Some(hb) = protocol_control::decode_heartbeat(data) {
            if hb.session != inner.session {
                continue;
            }
            if hb.kind == protocol_control::HEARTBEAT_PING {
                let ts = clock(&inner);
                let _ = inner
                    .socket
                    .send(&protocol_control::encode_heartbeat(Heartbeat {
                        kind: protocol_control::HEARTBEAT_PONG,
                        session: hb.session,
                        sequence: hb.sequence,
                        timestamp_ns: ts,
                    }));
            }
            touch_feedback(&inner);
            continue;
        }

        if let Some(control) = protocol_control::decode_mic_control(data) {
            touch_feedback(&inner);
            deliver_mic(&inner, MicEvent::from(control));
            continue;
        }

        if let Some(mic) = protocol::decode_mic_audio(data) {
            touch_feedback(&inner);
            deliver_mic(
                &inner,
                MicEvent::Audio {
                    session: mic.session,
                    frame_ms: mic.frame_ms,
                    sequence: mic.sequence,
                    opus: mic.opus,
                },
            );
            continue;
        }

        if let Some(f) = protocol_control::decode_feedback(data) {
            if f.session != inner.session {
                continue;
            }
            touch_feedback(&inner);
            let mut changed_bitrate = None;
            if f.bitrate > 0 && f.bitrate != inner.bitrate.load(Ordering::SeqCst) {
                inner.bitrate.store(f.bitrate, Ordering::SeqCst);
                changed_bitrate = Some(f.bitrate);
            }
            if let Ok(cb) = inner.on_feedback.lock() {
                if let Some(cb) = cb.as_ref() {
                    cb(f);
                }
            }
            if let Some(b) = changed_bitrate {
                if let Ok(cb) = inner.on_bitrate.lock() {
                    if let Some(cb) = cb.as_ref() {
                        cb(b);
                    }
                }
            }
        }
    }
}

fn deliver_mic(inner: &Arc<Inner>, event: MicEvent) {
    if let Ok(cb) = inner.on_mic.lock() {
        if let Some(cb) = cb.as_ref() {
            cb(event);
        }
    }
}

fn touch_feedback(inner: &Arc<Inner>) {
    if let Ok(mut t) = inner.last_feedback.lock() {
        *t = Instant::now();
    }
}

fn clock(inner: &Arc<Inner>) -> u64 {
    inner
        .clock
        .lock()
        .ok()
        .and_then(|c| c.as_ref().map(|f| f()))
        .unwrap_or(0)
}
