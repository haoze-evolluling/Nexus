//! Discovery and trusted-device management.

use std::sync::Arc;

use crate::app::AppState;
use crate::discovery::Discovery;
use crate::types::{AuthorizedDevice, Device};

impl AppState {
    pub fn discover(self: &Arc<Self>) -> Result<(), String> {
        let weak = Arc::downgrade(self);
        let on_device = Box::new(move |device: Device| {
            if let Some(state) = weak.upgrade() {
                state.emit("device:found", device);
            }
        });
        let weak = Arc::downgrade(self);
        let on_lost = Box::new(move |device_id: String| {
            if let Some(state) = weak.upgrade() {
                state.emit("device:lost", device_id);
            }
        });
        let discovery = Discovery::start(on_device, on_lost)?;
        let previous = {
            let mut inner = self
                .inner
                .lock()
                .map_err(|_| crate::types::msg("err_control"))?;
            inner.discovery.replace(discovery)
        };
        drop(previous);
        Ok(())
    }

    pub fn list_authorized(&self) -> Vec<AuthorizedDevice> {
        self.config.list()
    }

    pub fn remove_authorized(&self, device_id: &str) {
        self.config.remove(device_id);
    }
}
