//! WASAPI loopback capture of the default Windows render endpoint.
//!
//! The capture thread converts the endpoint mix format (float or 16-bit PCM,
//! any channel count / sample rate) into 48 kHz stereo 16-bit frames matching
//! the Nexus wire format. The approach follows the Windows loopback reference
//! in the lan-audio project (MIT).

use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::mpsc;
use std::sync::Arc;
use std::thread::{self, JoinHandle};
use std::time::Duration;

use windows::core::Result as WinResult;
use windows::Win32::Media::Audio::{
    eConsole, eRender, IAudioCaptureClient, IAudioClient, IMMDeviceEnumerator, MMDeviceEnumerator,
    AUDCLNT_BUFFERFLAGS_SILENT, AUDCLNT_SHAREMODE_SHARED, AUDCLNT_STREAMFLAGS_LOOPBACK,
    WAVEFORMATEX,
};
use windows::Win32::System::Com::{
    CoCreateInstance, CoInitializeEx, CoTaskMemFree, CoUninitialize, CLSCTX_ALL,
    COINIT_MULTITHREADED,
};

use crate::types::msgf;

const TARGET_RATE: u32 = 48_000;
const TARGET_CHANNELS: usize = 2;

#[derive(Clone, Copy, PartialEq, Eq)]
enum SampleKind {
    F32,
    I16,
}

struct FormatInfo {
    rate: u32,
    channels: usize,
    kind: SampleKind,
}

pub type FrameCallback = Box<dyn Fn(Vec<i16>) + Send + 'static>;

pub struct Capture {
    stop: Arc<AtomicBool>,
    thread: Option<JoinHandle<()>>,
}

impl Capture {
    pub fn stop(mut self) {
        self.stop.store(true, Ordering::SeqCst);
        if let Some(t) = self.thread.take() {
            let _ = t.join();
        }
    }
}

impl Drop for Capture {
    fn drop(&mut self) {
        self.stop.store(true, Ordering::SeqCst);
        if let Some(t) = self.thread.take() {
            let _ = t.join();
        }
    }
}

/// Starts loopback capture. Blocks until the audio client is initialised, so
/// format/device errors surface to the caller as a normal command error.
pub fn start(frame_ms: u16, on_frame: FrameCallback) -> Result<Capture, String> {
    if frame_ms != 10 && frame_ms != 20 {
        return Err(msgf("err_frame", frame_ms));
    }
    let stop = Arc::new(AtomicBool::new(false));
    let thread_stop = stop.clone();
    let (ready_tx, ready_rx) = mpsc::channel::<Result<(), String>>();
    let thread = thread::Builder::new()
        .name("nexus-wasapi".into())
        .spawn(move || run_capture(frame_ms, on_frame, thread_stop, ready_tx))
        .map_err(|e| msgf("err_capture", e))?;

    match ready_rx.recv() {
        Ok(Ok(())) => Ok(Capture {
            stop,
            thread: Some(thread),
        }),
        Ok(Err(err)) => {
            let _ = thread.join();
            Err(err)
        }
        Err(_) => {
            let _ = thread.join();
            Err(msgf("err_capture", "capture thread exited during startup"))
        }
    }
}

fn run_capture(
    frame_ms: u16,
    on_frame: FrameCallback,
    stop: Arc<AtomicBool>,
    ready: mpsc::Sender<Result<(), String>>,
) {
    match init_client(frame_ms) {
        Ok((client, capture, format)) => {
            if let Err(err) = unsafe { client.Start() } {
                ready.send(Err(msgf("err_capture", err))).ok();
                return;
            }
            ready.send(Ok(())).ok();
            pump(capture, format, frame_ms, on_frame, stop);
            unsafe {
                let _ = client.Stop();
            }
        }
        Err(err) => {
            ready.send(Err(err)).ok();
        }
    }
    unsafe { CoUninitialize() };
}

fn init_client(frame_ms: u16) -> Result<(IAudioClient, IAudioCaptureClient, FormatInfo), String> {
    unsafe {
        CoInitializeEx(None, COINIT_MULTITHREADED)
            .ok()
            .map_err(|e| msgf("err_capture", e))?;

        let enumerator: IMMDeviceEnumerator =
            CoCreateInstance(&MMDeviceEnumerator, None, CLSCTX_ALL)
                .map_err(|e| msgf("err_capture", e))?;
        let device = enumerator
            .GetDefaultAudioEndpoint(eRender, eConsole)
            .map_err(|e| msgf("err_capture", e))?;
        let client: IAudioClient = device
            .Activate::<IAudioClient>(CLSCTX_ALL, None)
            .map_err(|e| msgf("err_capture", e))?;

        let mix_ptr = client.GetMixFormat().map_err(|e| msgf("err_capture", e))?;
        if mix_ptr.is_null() {
            return Err(msgf("err_capture", "GetMixFormat returned null"));
        }
        let format = parse_format(mix_ptr)?;

        let hns_buffer = (frame_ms as i64) * 10_000;
        let init_result: WinResult<()> = client.Initialize(
            AUDCLNT_SHAREMODE_SHARED,
            AUDCLNT_STREAMFLAGS_LOOPBACK,
            hns_buffer,
            0,
            mix_ptr,
            None,
        );
        CoTaskMemFree(Some(mix_ptr as *const std::ffi::c_void));
        init_result.map_err(|e| msgf("err_capture", e))?;

        let capture: IAudioCaptureClient = client
            .GetService::<IAudioCaptureClient>()
            .map_err(|e| msgf("err_capture", e))?;
        Ok((client, capture, format))
    }
}

fn parse_format(mix_ptr: *const WAVEFORMATEX) -> Result<FormatInfo, String> {
    unsafe {
        let mix = *mix_ptr;
        let tag = mix.wFormatTag as u32;
        let bits = mix.wBitsPerSample;
        let kind = match tag {
            3 => SampleKind::F32,
            1 => SampleKind::I16,
            0xFFFE => {
                if mix.cbSize < 22 {
                    return Err(msgf("err_capture", "invalid WAVE_FORMAT_EXTENSIBLE header"));
                }
                let base = mix_ptr as *const u8;
                let sub = base.add(std::mem::size_of::<WAVEFORMATEX>() + 2 + 4);
                let data1 = u32::from_le_bytes([*sub, *sub.add(1), *sub.add(2), *sub.add(3)]);
                match data1 {
                    3 => SampleKind::F32,
                    1 => SampleKind::I16,
                    other => {
                        return Err(msgf(
                            "err_capture",
                            format!("unsupported mix subformat {other}"),
                        ))
                    }
                }
            }
            other => {
                return Err(msgf(
                    "err_capture",
                    format!("unsupported mix format tag {other}"),
                ))
            }
        };
        if kind == SampleKind::F32 && bits != 32 {
            return Err(msgf(
                "err_capture",
                format!("unsupported float depth {bits}"),
            ));
        }
        if kind == SampleKind::I16 && bits != 16 {
            return Err(msgf("err_capture", format!("unsupported PCM depth {bits}")));
        }
        if mix.nChannels == 0 {
            return Err(msgf("err_capture", "mix format has no channels"));
        }
        Ok(FormatInfo {
            rate: mix.nSamplesPerSec,
            channels: mix.nChannels as usize,
            kind,
        })
    }
}

fn pump(
    capture: IAudioCaptureClient,
    format: FormatInfo,
    frame_ms: u16,
    on_frame: FrameCallback,
    stop: Arc<AtomicBool>,
) {
    let frame_samples = 480 * frame_ms as usize / 10 * TARGET_CHANNELS;
    let mut pending: Vec<i16> = Vec::with_capacity(frame_samples * 2);
    let mut resampler = Resampler::new(format.rate);
    let mut packet: Vec<i16> = Vec::new();

    while !stop.load(Ordering::SeqCst) {
        let mut produced = false;
        loop {
            let next = unsafe { capture.GetNextPacketSize() }.unwrap_or(0);
            if next == 0 {
                break;
            }
            produced = true;
            let mut data: *mut u8 = std::ptr::null_mut();
            let mut frames = 0u32;
            let mut flags = 0u32;
            let got = unsafe { capture.GetBuffer(&mut data, &mut frames, &mut flags, None, None) };
            if got.is_err() {
                return;
            }
            let silent = (flags & AUDCLNT_BUFFERFLAGS_SILENT.0 as u32) != 0;
            packet.clear();
            if silent || data.is_null() {
                resampler.push_silence(frames as usize, &mut packet);
            } else {
                unsafe {
                    resampler.push(
                        data,
                        frames as usize,
                        format.channels,
                        format.kind,
                        &mut packet,
                    )
                };
            }
            let _ = unsafe { capture.ReleaseBuffer(frames) };

            pending.extend_from_slice(&packet);
            while pending.len() >= frame_samples {
                let frame: Vec<i16> = pending.drain(..frame_samples).collect();
                on_frame(frame);
            }
        }
        if !produced {
            thread::sleep(Duration::from_millis(4));
        }
    }
}

/// Converts the endpoint mix format to 48 kHz stereo 16-bit, carrying the
/// fractional resampling position across packets so boundaries stay smooth.
///
/// Interpolation is 4-point Catmull-Rom rather than linear: the common
/// 44.1 kHz endpoint would otherwise fold high frequencies into audible
/// aliasing before Opus ever sees the signal.
struct Resampler {
    step: f64,
    pos: f64,
    /// The last four input frames, oldest first.
    history: [(f32, f32); 4],
}

impl Resampler {
    fn new(in_rate: u32) -> Self {
        let step = if in_rate == 0 {
            1.0
        } else {
            in_rate as f64 / TARGET_RATE as f64
        };
        Self {
            step,
            pos: 0.0,
            history: [(0.0, 0.0); 4],
        }
    }

    unsafe fn push(
        &mut self,
        data: *const u8,
        frames: usize,
        channels: usize,
        kind: SampleKind,
        out: &mut Vec<i16>,
    ) {
        match kind {
            SampleKind::F32 => {
                let src = std::slice::from_raw_parts(data as *const f32, frames * channels);
                for f in 0..frames {
                    let l = src[f * channels];
                    let r = if channels >= 2 {
                        src[f * channels + 1]
                    } else {
                        l
                    };
                    self.emit(l, r, out);
                }
            }
            SampleKind::I16 => {
                let src = std::slice::from_raw_parts(data as *const i16, frames * channels);
                for f in 0..frames {
                    let l = src[f * channels] as f32 / 32768.0;
                    let r = if channels >= 2 {
                        src[f * channels + 1] as f32 / 32768.0
                    } else {
                        l
                    };
                    self.emit(l, r, out);
                }
            }
        }
    }

    fn push_silence(&mut self, frames: usize, out: &mut Vec<i16>) {
        for _ in 0..frames {
            self.emit(0.0, 0.0, out);
        }
    }

    fn emit(&mut self, l: f32, r: f32, out: &mut Vec<i16>) {
        self.history = [
            self.history[1],
            self.history[2],
            self.history[3],
            (l, r),
        ];
        while self.pos < 1.0 {
            let t = self.pos as f32;
            let out_l = catmull_rom(
                self.history[0].0,
                self.history[1].0,
                self.history[2].0,
                self.history[3].0,
                t,
            );
            let out_r = catmull_rom(
                self.history[0].1,
                self.history[1].1,
                self.history[2].1,
                self.history[3].1,
                t,
            );
            out.push(to_i16(out_l));
            out.push(to_i16(out_r));
            self.pos += self.step;
        }
        self.pos -= 1.0;
    }
}

/// Catmull-Rom interpolation between `p1` and `p2`.
fn catmull_rom(p0: f32, p1: f32, p2: f32, p3: f32, t: f32) -> f32 {
    0.5 * ((2.0 * p1)
        + (-p0 + p2) * t
        + (2.0 * p0 - 5.0 * p1 + 4.0 * p2 - p3) * t * t
        + (-p0 + 3.0 * p1 - 3.0 * p2 + p3) * t * t * t)
}

fn to_i16(v: f32) -> i16 {
    (v.clamp(-1.0, 1.0) * 32767.0) as i16
}
