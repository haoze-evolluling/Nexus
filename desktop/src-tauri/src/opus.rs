//! Thin safe wrapper around the vendored libopus encoder.

use std::ffi::c_int;
use std::os::raw::c_uchar;
use std::ptr;

use crate::types::msgf;

#[repr(C)]
pub struct OpusEncoder {
    _private: [u8; 0],
}

extern "C" {
    fn opus_encoder_create(
        fs: i32,
        channels: i32,
        application: c_int,
        error: *mut c_int,
    ) -> *mut OpusEncoder;
    fn opus_encoder_destroy(st: *mut OpusEncoder);
    fn opus_encode(
        st: *mut OpusEncoder,
        pcm: *const i16,
        frame_size: c_int,
        data: *mut c_uchar,
        max_data_bytes: c_int,
    ) -> c_int;
    fn opus_strerror(error: c_int) -> *const std::os::raw::c_char;

    fn nx_opus_set_bitrate(st: *mut OpusEncoder, value: i32) -> c_int;
    fn nx_opus_set_inband_fec(st: *mut OpusEncoder, value: i32) -> c_int;
    fn nx_opus_set_dtx(st: *mut OpusEncoder, value: i32) -> c_int;
    fn nx_opus_set_packet_loss(st: *mut OpusEncoder, value: i32) -> c_int;
    fn nx_opus_set_signal(st: *mut OpusEncoder, value: i32) -> c_int;
    fn nx_opus_set_complexity(st: *mut OpusEncoder, value: i32) -> c_int;
    fn nx_opus_set_vbr(st: *mut OpusEncoder, value: i32) -> c_int;
    fn nx_opus_set_lsb_depth(st: *mut OpusEncoder, value: i32) -> c_int;
}

const OPUS_APPLICATION_AUDIO: c_int = 2049;
const OPUS_SIGNAL_MUSIC: c_int = 3002;
const OPUS_COMPLEXITY: c_int = 10;
const OPUS_LSB_DEPTH: c_int = 16;
const MIN_BITRATE: u32 = 48_000;
const MAX_BITRATE: u32 = 192_000;
const BITRATE_STEP: u32 = 16_000;
const MAX_PACKET: usize = 1500;

pub struct Encoder {
    ptr: *mut OpusEncoder,
    bitrate: u32,
    frame_ms: u16,
}

// The encoder is only used behind the session mutex.
unsafe impl Send for Encoder {}

impl Encoder {
    pub fn new(bitrate: u32, frame_ms: u16) -> Result<Self, String> {
        if frame_ms != 10 && frame_ms != 20 {
            return Err(msgf("err_frame", frame_ms));
        }
        let bitrate = clamp_bitrate(bitrate);
        let mut err = 0;
        let ptr = unsafe { opus_encoder_create(48_000, 2, OPUS_APPLICATION_AUDIO, &mut err) };
        if ptr.is_null() || err != 0 {
            return Err(msgf("err_opus_init", opus_error(err)));
        }
        let enc = Self {
            ptr,
            bitrate,
            frame_ms,
        };
        enc.configure()?;
        Ok(enc)
    }

    fn configure(&self) -> Result<(), String> {
        unsafe {
            let mut rc = nx_opus_set_bitrate(self.ptr, self.bitrate as i32);
            rc |= nx_opus_set_signal(self.ptr, OPUS_SIGNAL_MUSIC);
            rc |= nx_opus_set_complexity(self.ptr, OPUS_COMPLEXITY);
            rc |= nx_opus_set_vbr(self.ptr, 1);
            rc |= nx_opus_set_lsb_depth(self.ptr, OPUS_LSB_DEPTH);
            rc |= nx_opus_set_inband_fec(self.ptr, 1);
            rc |= nx_opus_set_dtx(self.ptr, 1);
            rc |= nx_opus_set_packet_loss(self.ptr, 10);
            if rc < 0 {
                return Err(msgf("err_opus_init", opus_error(rc)));
            }
        }
        Ok(())
    }

    pub fn set_bitrate(&mut self, bitrate: u32) -> Result<(), String> {
        let bitrate = clamp_bitrate(bitrate);
        let rc = unsafe { nx_opus_set_bitrate(self.ptr, bitrate as i32) };
        if rc < 0 {
            return Err(msgf("err_opus_init", opus_error(rc)));
        }
        self.bitrate = bitrate;
        Ok(())
    }

    /// Encodes one stereo interleaved frame. `pcm.len()` must equal
    /// `480 * frame_ms / 10 * 2` samples.
    pub fn encode(&mut self, pcm: &[i16]) -> Result<Vec<u8>, String> {
        let expected = 480 * self.frame_ms as usize / 10 * 2;
        if pcm.len() != expected {
            return Err(format!(
                "opus frame must be {expected} samples, got {}",
                pcm.len()
            ));
        }
        let mut out = vec![0u8; MAX_PACKET];
        let n = unsafe {
            opus_encode(
                self.ptr,
                pcm.as_ptr(),
                (expected / 2) as c_int,
                out.as_mut_ptr(),
                MAX_PACKET as c_int,
            )
        };
        if n < 0 {
            return Err(msgf("err_opus_init", opus_error(n)));
        }
        out.truncate(n as usize);
        Ok(out)
    }
}

impl Drop for Encoder {
    fn drop(&mut self) {
        if !self.ptr.is_null() {
            unsafe { opus_encoder_destroy(self.ptr) };
            self.ptr = ptr::null_mut();
        }
    }
}

fn clamp_bitrate(b: u32) -> u32 {
    let b = b.clamp(MIN_BITRATE, MAX_BITRATE);
    MIN_BITRATE + ((b - MIN_BITRATE + BITRATE_STEP / 2) / BITRATE_STEP) * BITRATE_STEP
}

fn opus_error(code: c_int) -> String {
    unsafe {
        let p = opus_strerror(code);
        if p.is_null() {
            format!("opus error {code}")
        } else {
            std::ffi::CStr::from_ptr(p).to_string_lossy().into_owned()
        }
    }
}
