//! UDP listener for receiver-initiated connection control (NXCR).

use std::net::{SocketAddr, UdpSocket};
use std::sync::atomic::{AtomicBool, Ordering};
use std::sync::Arc;
use std::thread::{self, JoinHandle};
use std::time::Duration;

use crate::protocol::{self, ConnControl, Peer};

pub type RequestHandler = Box<dyn Fn(Peer) + Send + 'static>;
pub type ByeHandler = Box<dyn Fn(String, u64, SocketAddr) + Send + 'static>;

pub struct Gateway {
    socket: Arc<UdpSocket>,
    self_id: String,
    stop: Arc<AtomicBool>,
    thread: Option<JoinHandle<()>>,
}

impl Gateway {
    pub fn start(
        port: u16,
        self_id: &str,
        on_request: RequestHandler,
        on_bye: ByeHandler,
    ) -> Result<Self, String> {
        let socket = UdpSocket::bind(("0.0.0.0", port)).map_err(|e| e.to_string())?;
        socket
            .set_read_timeout(Some(Duration::from_millis(500)))
            .map_err(|e| e.to_string())?;
        let socket = Arc::new(socket);
        let stop = Arc::new(AtomicBool::new(false));
        let read_socket = socket.clone();
        let thread_stop = stop.clone();
        let thread = thread::Builder::new()
            .name("nexus-gateway".into())
            .spawn(move || {
                let mut buf = [0u8; 512];
                while !thread_stop.load(Ordering::SeqCst) {
                    let (n, addr) = match read_socket.recv_from(&mut buf) {
                        Ok(v) => v,
                        Err(_) => continue,
                    };
                    let Some(msg) = protocol::decode_conn(&buf[..n]) else {
                        continue;
                    };
                    match msg.kind {
                        protocol::CONN_REQUEST => {
                            on_request(Peer {
                                device_id: msg.device_id,
                                name: msg.name,
                                addr,
                                nonce: msg.nonce,
                                mode: msg.mode,
                            });
                        }
                        protocol::CONN_BYE => on_bye(msg.device_id, msg.nonce, addr),
                        _ => {}
                    }
                }
            })
            .map_err(|e| e.to_string())?;
        Ok(Self {
            socket,
            self_id: self_id.to_string(),
            stop,
            thread: Some(thread),
        })
    }

    pub fn respond(&self, peer: &Peer, allow: bool) -> Result<(), String> {
        let bytes = protocol::encode_conn(&ConnControl {
            kind: protocol::CONN_RESPONSE,
            device_id: self.self_id.clone(),
            allow,
            nonce: peer.nonce,
            ..Default::default()
        })
        .ok_or_else(|| crate::types::msg("err_respond"))?;
        // A request is retransmitted until a response arrives. Send redundant
        // replies so one lost datagram does not turn into a new reconnect cycle.
        for attempt in 0..3 {
            self.socket
                .send_to(&bytes, peer.addr)
                .map_err(|e| crate::types::msgf("err_respond", e))?;
            if attempt < 2 {
                std::thread::sleep(Duration::from_millis(10));
            }
        }
        Ok(())
    }
}

impl Drop for Gateway {
    fn drop(&mut self) {
        self.stop.store(true, Ordering::SeqCst);
        if let Some(t) = self.thread.take() {
            let _ = t.join();
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sends_redundant_connection_responses() {
        let gateway = Gateway::start(
            0,
            "pc-1",
            Box::new(|_| {}),
            Box::new(|_, _, _| {}),
        )
        .expect("gateway");
        let client = UdpSocket::bind("127.0.0.1:0").expect("client");
        client
            .set_read_timeout(Some(Duration::from_secs(1)))
            .expect("timeout");
        let peer = Peer {
            device_id: "phone-1".into(),
            addr: client.local_addr().expect("client address"),
            nonce: 42,
            name: String::new(),
            mode: protocol::MODE_SPEAKER,
        };

        gateway.respond(&peer, true).expect("response");

        let mut buf = [0u8; 128];
        for _ in 0..3 {
            let n = client.recv(&mut buf).expect("redundant response");
            let response = protocol::decode_conn(&buf[..n]).expect("valid response");
            assert_eq!(response.nonce, 42);
            assert!(response.allow);
        }
    }
}
