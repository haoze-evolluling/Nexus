//! Minimal SNTP client used by the settings page (ported from the Go build).

use std::net::{ToSocketAddrs, UdpSocket};
use std::time::{Duration, SystemTime, UNIX_EPOCH};

pub const DEFAULT_SERVER: &str = "ntp.aliyun.com";

/// Returns local clock minus server clock in milliseconds.
pub fn query_offset_ms(server: &str, timeout: Duration) -> Result<i64, String> {
    let server = if server.trim().is_empty() {
        DEFAULT_SERVER
    } else {
        server.trim()
    };
    let addr = format!("{server}:123")
        .to_socket_addrs()
        .map_err(|e| e.to_string())?
        .next()
        .ok_or_else(|| "no address".to_string())?;
    let socket = UdpSocket::bind("0.0.0.0:0").map_err(|e| e.to_string())?;
    socket.connect(addr).map_err(|e| e.to_string())?;
    socket
        .set_read_timeout(Some(timeout))
        .map_err(|e| e.to_string())?;

    let mut packet = [0u8; 48];
    packet[0] = 0x1b;
    let t1 = SystemTime::now();
    socket.send(&packet).map_err(|e| e.to_string())?;
    socket.recv(&mut packet).map_err(|e| e.to_string())?;
    let t4 = SystemTime::now();

    let secs = u32::from_be_bytes(packet[40..44].try_into().unwrap());
    if secs == 0 {
        return Err("invalid NTP response".to_string());
    }
    let frac = u32::from_be_bytes(packet[44..48].try_into().unwrap());
    let server_unix_ns = (secs as i64 - 2_208_988_800) * 1_000_000_000
        + (frac as i64) * 1_000_000_000 / (1i64 << 32);

    let t1_ns = unix_ns(t1);
    let t4_ns = unix_ns(t4);
    Ok((((t1_ns + t4_ns) / 2) - server_unix_ns) / 1_000_000)
}

fn unix_ns(t: SystemTime) -> i64 {
    t.duration_since(UNIX_EPOCH)
        .map(|d| d.as_nanos() as i64)
        .unwrap_or(0)
}
