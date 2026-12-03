mod app;
mod app_conn;
mod capture;
mod commands;
mod config;
mod discovery;
mod gateway;
mod ntp;
mod opus;
mod protocol;
mod protocol_control;
mod sender;
mod types;

use std::sync::Arc;

use tauri::Manager;

use app::AppState;

/// 窗口在部分 DPI 组合下会以工作区尺寸创建；显式恢复设计尺寸后再显示，
/// 避免无边框窗口首帧铺满屏幕。
fn restore_main_window(app: &tauri::AppHandle) {
    let Some(window) = app.get_webview_window("main") else {
        return;
    };
    let _ = window.unmaximize();
    let _ = window.set_size(tauri::LogicalSize::new(1120.0, 700.0));
    let _ = window.center();
    let _ = window.show();
}

pub fn run() {
    tauri::Builder::default()
        .setup(|app| {
            let state = AppState::new(app.handle().clone());
            state.startup();
            app.manage(state);
            restore_main_window(app.handle());
            Ok(())
        })
        .invoke_handler(tauri::generate_handler![
            commands::get_identity,
            commands::discover_devices,
            commands::connect,
            commands::disconnect,
            commands::get_status,
            commands::set_channel_route,
            commands::save_local_settings,
            commands::get_pending_requests,
            commands::respond_connection,
            commands::get_ntp_settings,
            commands::save_ntp_server,
            commands::test_ntp_server,
            commands::list_authorized_devices,
            commands::remove_authorized_device,
        ])
        .build(tauri::generate_context!())
        .expect("failed to build the Nexus desktop app")
        .run(|app, event| {
            if let tauri::RunEvent::ExitRequested { .. } = event {
                if let Some(state) = app.try_state::<Arc<AppState>>() {
                    state.shutdown();
                }
            }
        });
}
