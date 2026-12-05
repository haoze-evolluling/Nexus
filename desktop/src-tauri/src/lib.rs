mod app;
mod app_conn;
mod app_discovery;
mod audio_sync;
mod capture;
mod commands;
mod config;
mod discovery;
mod gateway;
mod mic;
mod mic_output;
mod ntp;
mod opus;
mod protocol;
mod protocol_control;
mod sender;
mod session;
mod steam_audio;
mod tray;
mod types;

use std::sync::Arc;

use tauri::Manager;

use app::AppState;

/// 窗口在部分 DPI 组合下会以工作区尺寸创建；显式恢复设计尺寸后再显示，
/// 并在显示前把原生窗口与 WebView 背景设成当前主题的底色，避免深色模式
/// 启动瞬间闪出浅色。
fn restore_main_window(app: &tauri::AppHandle) {
    let Some(window) = app.get_webview_window("main") else {
        return;
    };
    let _ = window.unmaximize();
    let _ = window.set_size(tauri::LogicalSize::new(1120.0, 700.0));
    let _ = window.center();

    let dark = matches!(window.theme(), Ok(tauri::Theme::Dark));
    let background = if dark {
        tauri::webview::Color(33, 31, 38, 255)
    } else {
        tauri::webview::Color(243, 237, 247, 255)
    };
    let _ = window.set_background_color(Some(background));
    let _ = window.show();
}

pub fn run() {
    tauri::Builder::default()
        .setup(|app| {
            let state = AppState::new(app.handle().clone());
            state.startup();
            app.manage(state);
            tray::setup(app)?;
            restore_main_window(app.handle());
            Ok(())
        })
        .on_window_event(|window, event| {
            if let tauri::WindowEvent::CloseRequested { api, .. } = event {
                if tray::should_hide_on_close(window) {
                    api.prevent_close();
                    let _ = window.hide();
                }
            }
        })
        .invoke_handler(tauri::generate_handler![
            commands::get_identity,
            commands::discover_devices,
            commands::connect,
            commands::disconnect,
            commands::get_status,
            commands::set_channel_route,
            commands::save_local_settings,
            commands::list_mic_outputs,
            commands::get_mic_output,
            commands::set_mic_output,
            commands::get_virtual_mic_status,
            commands::install_virtual_mic,
            commands::uninstall_virtual_mic,
            commands::set_mic_volume,
            commands::set_mic_muted,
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
