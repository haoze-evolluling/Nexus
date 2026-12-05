//! Inbound phone-microphone stream: Opus decoding, jitter buffering and
//! WASAPI rendering to a user-selected output endpoint.
//!
//! The desktop only decodes here; encoding happens on the phone. Audio rides
//! the same authorised UDP socket as the downlink, so no extra port or
//! handshake is involved.

use std::collections::VecDeque;
use std::ffi::c_int;
use std::os::raw::c_uchar;
use std::ptr;
use std::sync::atomic::{AtomicBool, AtomicU32, AtomicU64, Ordering};
use std::sync::{Arc, Mutex};
use std::thread::{self, JoinHandle};
use std::time::Duration;

use windows::core::PCWSTR;
use windows::Win32::Media::Audio::{
    eConsole, eRender, IAudioClient, IAudioRenderClient, IMMDevice, IMMDeviceEnumerator,
    MMDeviceEnumerator, AUDCLNT_SHAREMODE_SHARED, AUDCLNT_STREAMFLAGS_AUTOCONVERTPCM,
    AUDCLNT_STREAMFLAGS_SRC_DEFAULT_QUALITY, WAVEFORMATEX,
};
use windows::Win32::System::Com::{
    CoCreateInstance, CoInitializeEx, CoUninitialize, CLSCTX_ALL, COINIT_MULTITHREADED,
};

use crate::app::log;
use crate::mic_output::MicOutput;
use crate::protocol_control::{MicControl, MIC_START};
use crate::types::DeviceStatus;

const SAMPLE_RATE: u32 = 48_000;
const TARGET_BUFFER_SAMPLES: usize = 48_000 * 40 / 1000;
/// Hard latency ceiling; above this the oldest audio is dropped so clock
/// drift between the phone capture and the PC render endpoint cannot grow
/// into a permanent delay.
const SOFT_MAX_SAMPLES: usize = TARGET_BUFFER_SAMPLES + 48_000 * 100 / 1000;
const DEFAULT_VOLUME: u16 = 800;
const RENDER_BUFFER_MS: i64 = 50;

#[repr(C)]
pub struct OpusDecoderRaw {
    _private: [u8; 0],
}

extern "C" {
    fn opus_decoder_create(fs: i32, channels: i32, error: *mut c_int) -> *mut OpusDecoderRaw;
    fn opus_decoder_destroy(st: *mut OpusDecoderRaw);
    fn opus_decode(
        st: *mut OpusDecoderRaw,
        data: *const c_uchar,
        len: i32,
        pcm: *mut i16,
        frame_size: c_int,
        decode_fec: c_int,
    ) -> c_int;
    fn nx_opus_decoder_reset(st: *mut OpusDecoderRaw) -> c_int;
}

struct Decoder {
    ptr: *mut OpusDecoderRaw,
}

fn frame_len(frame_ms: u16) -> usize {
    (SAMPLE_RATE as usize * frame_ms as usize / 1000).max(1)
}

// The decoder is only used behind the session's mutex.
unsafe impl Send for Decoder {}

impl Decoder {
    fn new() -> Result<Self, String> {
        let mut err = 0;
        let ptr = unsafe { opus_decoder_create(SAMPLE_RATE as i32, 1, &mut err) };
        if ptr.is_null() || err != 0 {
            return Err(format!("opus decoder init failed: {err}"));
        }
        Ok(Self { ptr })
    }

    fn decode(&mut self, data: &[u8], frame_ms: u16) -> Result<Vec<i16>, String> {
        let samples = frame_len(frame_ms);
        let mut pcm = vec![0i16; samples];
        let n = unsafe {
            opus_decode(
                self.ptr,
                data.as_ptr(),
                data.len() as i32,
                pcm.as_mut_ptr(),
                samples as c_int,
                0,
            )
        };
        if n < 0 {
            return Err(format!("opus decode failed: {n}"));
        }
        pcm.truncate(n as usize);
        Ok(pcm)
    }

    fn conceal(&mut self, frame_ms: u16) -> Vec<i16> {
        let samples = frame_len(frame_ms);
        let mut pcm = vec![0i16; samples];
        let n = unsafe {
            opus_decode(
                self.ptr,
                ptr::null(),
                0,
                pcm.as_mut_ptr(),
                samples as c_int,
                0,
            )
        };
        pcm.truncate(if n < 0 { 0 } else { n as usize });
        pcm
    }

    fn reset(&mut self) {
        unsafe {
            let _ = nx_opus_decoder_reset(self.ptr);
        }
    }
}

impl Drop for Decoder {
    fn drop(&mut self) {
        if !self.ptr.is_null() {
            unsafe { opus_decoder_destroy(self.ptr) };
            self.ptr = ptr::null_mut();
        }
    }
}

/// Events handed from the per-receiver socket thread to the mic pipeline.
pub enum MicEvent {
    Start { session: u32 },
    Stop,
    Audio {
        session: u32,
        frame_ms: u16,
        sequence: u32,
        opus: Vec<u8>,
    },
}

impl From<MicControl> for MicEvent {
    fn from(c: MicControl) -> Self {
        if c.kind == MIC_START {
            MicEvent::Start { session: c.session }
        } else {
            MicEvent::Stop
        }
    }
}

struct Buffer {
    samples: VecDeque<i16>,
    playing: bool,
}

struct MicInner {
    decoder: Mutex<Option<Decoder>>,
    buffer: Mutex<Buffer>,
    volume: AtomicU32,
    muted: AtomicBool,
    active: AtomicBool,
    session: AtomicU32,
    last_seq: AtomicU32,
    has_seq: AtomicBool,
    last_packet_ms: AtomicU64,
    /// Smoothed RMS level, 0-1000, for the desktop meter.
    level: AtomicU32,
    output: Arc<MicOutput>,
    stop: AtomicBool,
}

pub struct MicUplink {
    inner: Arc<MicInner>,
    thread: Mutex<Option<JoinHandle<()>>>,
}

impl MicUplink {
    pub fn new(output: Arc<MicOutput>) -> Arc<Self> {
        Arc::new(Self {
            inner: Arc::new(MicInner {
                decoder: Mutex::new(None),
                buffer: Mutex::new(Buffer {
                    samples: VecDeque::new(),
                    playing: false,
                }),
                volume: AtomicU32::new(DEFAULT_VOLUME as u32),
                muted: AtomicBool::new(false),
                active: AtomicBool::new(false),
                session: AtomicU32::new(0),
                last_seq: AtomicU32::new(0),
                has_seq: AtomicBool::new(false),
                last_packet_ms: AtomicU64::new(0),
                level: AtomicU32::new(0),
                output,
                stop: AtomicBool::new(false),
            }),
            thread: Mutex::new(None),
        })
    }

    /// Handles one uplink event. Returns true when the visible state changed,
    /// so the caller can emit a fresh `stream:status` without spamming.
    pub fn handle(&self, event: MicEvent) -> bool {
        match event {
            MicEvent::Start { session } => {
                let changed = self.inner.session.load(Ordering::SeqCst) != session
                    || !self.inner.active.load(Ordering::SeqCst);
                self.begin_session(session);
                self.inner.last_packet_ms.store(now_ms(), Ordering::SeqCst);
                self.ensure_started();
                changed
            }
            MicEvent::Stop => {
                let changed = self.inner.active.swap(false, Ordering::SeqCst);
                self.inner.last_packet_ms.store(0, Ordering::SeqCst);
                self.inner.level.store(0, Ordering::SeqCst);
                if let Ok(mut buffer) = self.inner.buffer.lock() {
                    buffer.samples.clear();
                    buffer.playing = false;
                }
                changed
            }
            MicEvent::Audio {
                session,
                frame_ms,
                sequence,
                opus,
            } => {
                let session_changed = self.inner.session.load(Ordering::SeqCst) != session;
                if session_changed {
                    self.begin_session(session);
                }
                self.decode_frame(frame_ms, sequence, &opus);
                self.inner.last_packet_ms.store(now_ms(), Ordering::SeqCst);
                self.ensure_started();
                session_changed
            }
        }
    }

    pub fn is_active(&self) -> bool {
        if !self.inner.active.load(Ordering::SeqCst) {
            return false;
        }
        let last = self.inner.last_packet_ms.load(Ordering::SeqCst);
        last != 0 && now_ms().saturating_sub(last) < 3_000
    }

    pub fn volume(&self) -> u16 {
        self.inner.volume.load(Ordering::SeqCst) as u16
    }

    pub fn set_volume(&self, volume: u16) {
        self.inner
            .volume
            .store(volume.min(1000) as u32, Ordering::SeqCst);
    }

    pub fn muted(&self) -> bool {
        self.inner.muted.load(Ordering::SeqCst)
    }

    pub fn set_muted(&self, muted: bool) {
        self.inner.muted.store(muted, Ordering::SeqCst);
    }

    pub fn level(&self) -> u16 {
        self.inner.level.load(Ordering::SeqCst).min(1000) as u16
    }

    /// Copies the live uplink state onto `status` and reports whether any
    /// visible field changed, so callers can skip duplicate status events.
    pub fn apply_to_status(&self, status: &mut DeviceStatus) -> bool {
        let active = self.is_active();
        let volume = self.volume();
        let muted = self.muted();
        let level = if active { self.level() } else { 0 };
        let changed = status.mic_active != active
            || status.mic_volume != volume
            || status.mic_muted != muted
            || status.mic_level != level;
        status.mic_active = active;
        status.mic_volume = volume;
        status.mic_muted = muted;
        status.mic_level = level;
        changed
    }

    fn begin_session(&self, session: u32) {
        self.inner.session.store(session, Ordering::SeqCst);
        self.inner.active.store(true, Ordering::SeqCst);
        self.inner.last_seq.store(0, Ordering::SeqCst);
        self.inner.has_seq.store(false, Ordering::SeqCst);
        self.inner.level.store(0, Ordering::SeqCst);
        if let Ok(mut decoder) = self.inner.decoder.lock() {
            if let Some(decoder) = decoder.as_mut() {
                decoder.reset();
            }
        }
        if let Ok(mut buffer) = self.inner.buffer.lock() {
            buffer.samples.clear();
            buffer.playing = false;
        }
    }

    fn decode_frame(&self, frame_ms: u16, sequence: u32, opus: &[u8]) {
        let mut slot = match self.inner.decoder.lock() {
            Ok(slot) => slot,
            Err(_) => return,
        };
        if slot.is_none() {
            *slot = Decoder::new().ok();
        }
        let Some(decoder) = slot.as_mut() else {
            return;
        };
        let mut pcm_frames: Vec<Vec<i16>> = Vec::new();
        if self.inner.has_seq.load(Ordering::SeqCst) {
            let last = self.inner.last_seq.load(Ordering::SeqCst);
            let expected = last.wrapping_add(1);
            if sequence > expected {
                let missing = (sequence - expected).min(3) as usize;
                for _ in 0..missing {
                    pcm_frames.push(decoder.conceal(frame_ms));
                }
            }
        }
        if let Ok(pcm) = decoder.decode(opus, frame_ms) {
            pcm_frames.push(pcm);
        }
        self.inner.last_seq.store(sequence, Ordering::SeqCst);
        self.inner.has_seq.store(true, Ordering::SeqCst);
        drop(slot);
        let level = pcm_level(&pcm_frames);
        let previous = self.inner.level.load(Ordering::SeqCst);
        // Light smoothing keeps the meter readable without hiding speech.
        let smoothed = if level > previous {
            (previous + level * 2) / 3
        } else {
            (previous * 3 + level) / 4
        };
        self.inner.level.store(smoothed.min(1000), Ordering::SeqCst);
        if let Ok(mut buffer) = self.inner.buffer.lock() {
            for pcm in pcm_frames {
                buffer.samples.extend(pcm);
            }
            // Clock drift correction: keep at most ~140 ms queued.
            while buffer.samples.len() > SOFT_MAX_SAMPLES {
                buffer.samples.pop_front();
            }
        }
    }

    fn ensure_started(&self) {
        let Ok(mut slot) = self.thread.lock() else {
            return;
        };
        if let Some(handle) = slot.as_ref() {
            if !handle.is_finished() {
                return;
            }
        }
        if let Some(finished) = slot.take() {
            let _ = finished.join();
        }
        let inner = self.inner.clone();
        match thread::Builder::new()
            .name("nexus-mic-render".into())
            .spawn(move || render_loop(inner))
        {
            Ok(handle) => *slot = Some(handle),
            Err(err) => log(&format!("mic render thread failed: {err}")),
        }
    }
}

impl Drop for MicUplink {
    fn drop(&mut self) {
        self.inner.stop.store(true, Ordering::SeqCst);
        if let Ok(mut slot) = self.thread.lock() {
            if let Some(handle) = slot.take() {
                let _ = handle.join();
            }
        }
    }
}

fn render_loop(inner: Arc<MicInner>) {
    let com_ready = unsafe { CoInitializeEx(None, COINIT_MULTITHREADED).is_ok() };
    // The driver may have been installed after the app started; resolve the
    // automatic virtual-mic choice once for each new uplink instead of
    // silently falling back to the physical default output.
    if inner.output.get().is_none() {
        if let Some(id) = crate::mic_output::best_virtual_id() {
            inner.output.set(Some(id));
        }
    }
    let mut client: Option<RenderClient> = None;
    let mut opened_for: Option<String> = None;
    let mut opened = false;

    while !inner.stop.load(Ordering::SeqCst) {
        let last = inner.last_packet_ms.load(Ordering::SeqCst);
        let stale = last != 0 && now_ms().saturating_sub(last) > 5_000;
        if !inner.active.load(Ordering::SeqCst) || stale {
            break;
        }
        let desired = inner.output.get();
        if !opened || opened_for != desired {
            client = None;
            match RenderClient::open(desired.as_deref()) {
                Ok(next) => {
                    client = Some(next);
                    opened_for = desired;
                    opened = true;
                }
                Err(err) => {
                    log(&format!("mic output unavailable: {err}"));
                    thread::sleep(Duration::from_millis(200));
                    continue;
                }
            }
        }
        if let Some(render) = client.as_mut() {
            if let Err(err) = render.pump(&inner) {
                log(&format!("mic render failed: {err}"));
                client = None;
                opened = false;
            }
        }
        thread::sleep(Duration::from_millis(5));
    }
    drop(client);
    if com_ready {
        unsafe { CoUninitialize() };
    }
}

struct RenderClient {
    client: IAudioClient,
    render: IAudioRenderClient,
    buffer_frames: u32,
}

impl RenderClient {
    fn open(device_id: Option<&str>) -> Result<Self, String> {
        unsafe { open_inner(device_id) }
    }

    fn pump(&mut self, inner: &MicInner) -> Result<(), String> {
        unsafe {
            let padding = self.client.GetCurrentPadding().map_err(|e| e.to_string())?;
            let available = self.buffer_frames.saturating_sub(padding);
            if available == 0 {
                return Ok(());
            }
            // Write at most 10 ms per pass so the endpoint buffer stays short
            // and the jitter buffer, not WASAPI, owns the added latency.
            let frames = available.min(480);
            let data = self.render.GetBuffer(frames).map_err(|e| e.to_string())?;
            let out = std::slice::from_raw_parts_mut(data as *mut i16, frames as usize);
            let volume = inner.volume.load(Ordering::SeqCst).min(1000) as i32;
            let muted = inner.muted.load(Ordering::SeqCst);
            let mut produced = 0usize;
            if let Ok(mut buffer) = inner.buffer.lock() {
                if !buffer.playing && buffer.samples.len() >= TARGET_BUFFER_SAMPLES {
                    buffer.playing = true;
                }
                if buffer.playing {
                    while produced < out.len() {
                        match buffer.samples.pop_front() {
                            Some(sample) => {
                                out[produced] = scale_sample(sample, volume, muted);
                                produced += 1;
                            }
                            None => {
                                buffer.playing = false;
                                break;
                            }
                        }
                    }
                }
            }
            for sample in &mut out[produced..] {
                *sample = 0;
            }
            self.render
                .ReleaseBuffer(frames, 0)
                .map_err(|e| e.to_string())?;
        }
        Ok(())
    }
}

impl Drop for RenderClient {
    fn drop(&mut self) {
        unsafe {
            let _ = self.client.Stop();
        }
    }
}

unsafe fn open_inner(device_id: Option<&str>) -> Result<RenderClient, String> {
    let enumerator: IMMDeviceEnumerator =
        CoCreateInstance(&MMDeviceEnumerator, None, CLSCTX_ALL)
            .map_err(|e| format!("audio endpoint enumerator: {e}"))?;
    let device: IMMDevice = match device_id {
        Some(id) => {
            let wide: Vec<u16> = id.encode_utf16().chain(std::iter::once(0)).collect();
            enumerator
                .GetDevice(PCWSTR(wide.as_ptr()))
                .or_else(|_| enumerator.GetDefaultAudioEndpoint(eRender, eConsole))
                .map_err(|e| e.to_string())?
        }
        None => enumerator
            .GetDefaultAudioEndpoint(eRender, eConsole)
            .map_err(|e| format!("default render endpoint: {e}"))?,
    };
    let client: IAudioClient = device
        .Activate(CLSCTX_ALL, None)
        .map_err(|e| format!("audio client: {e}"))?;
    let format = WAVEFORMATEX {
        wFormatTag: 1,
        nChannels: 1,
        nSamplesPerSec: SAMPLE_RATE,
        nAvgBytesPerSec: SAMPLE_RATE * 2,
        nBlockAlign: 2,
        wBitsPerSample: 16,
        cbSize: 0,
    };
    let flags = AUDCLNT_STREAMFLAGS_AUTOCONVERTPCM | AUDCLNT_STREAMFLAGS_SRC_DEFAULT_QUALITY;
    client
        .Initialize(
            AUDCLNT_SHAREMODE_SHARED,
            flags,
            RENDER_BUFFER_MS * 10_000,
            0,
            &format,
            None,
        )
        .map_err(|e| format!("audio client init: {e}"))?;
    let render: IAudioRenderClient = client
        .GetService::<IAudioRenderClient>()
        .map_err(|e| format!("audio render service: {e}"))?;
    client.Start().map_err(|e| format!("audio start: {e}"))?;
    let buffer_frames = client
        .GetBufferSize()
        .map_err(|e| format!("audio buffer size: {e}"))?;
    Ok(RenderClient {
        client,
        render,
        buffer_frames,
    })
}

fn scale_sample(sample: i16, volume: i32, muted: bool) -> i16 {
    if muted || volume <= 0 {
        return 0;
    }
    (sample as i32 * volume / 1000) as i16
}

fn pcm_level(frames: &[Vec<i16>]) -> u32 {
    let mut sum = 0.0f64;
    let mut count = 0usize;
    for pcm in frames {
        for &sample in pcm {
            let value = sample as f64 / 32768.0;
            sum += value * value;
            count += 1;
        }
    }
    if count == 0 {
        return 0;
    }
    let rms = (sum / count as f64).sqrt();
    (rms * 4.0 * 1000.0).min(1000.0) as u32
}

fn now_ms() -> u64 {
    std::time::SystemTime::now()
        .duration_since(std::time::UNIX_EPOCH)
        .map(|d| d.as_millis() as u64)
        .unwrap_or(0)
}
