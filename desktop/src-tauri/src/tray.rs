//! 系统托盘：关闭主窗口时隐藏到托盘继续常驻，只有托盘菜单的“退出”才会真正结束进程。

use std::sync::atomic::{AtomicBool, Ordering};

use tauri::menu::{Menu, MenuItem};
use tauri::tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};
use tauri::{AppHandle, Manager, Runtime};

/// 记录应用是否正从托盘退出，避免关闭流程又把窗口藏起来。
#[derive(Default)]
pub struct TrayState {
    quitting: AtomicBool,
}

pub fn setup<R: Runtime>(app: &tauri::App<R>) -> tauri::Result<()> {
    let show = MenuItem::with_id(app, "show", "打开主窗口", true, None::<&str>)?;
    let quit = MenuItem::with_id(app, "quit", "退出", true, None::<&str>)?;
    let menu = Menu::with_items(app, &[&show, &quit])?;

    let mut builder = TrayIconBuilder::new()
        .menu(&menu)
        // 右键才弹出菜单，左键直接唤回窗口。
        .show_menu_on_left_click(false)
        .tooltip("Nexus")
        .on_menu_event(|app, event| match event.id.as_ref() {
            "show" => show_main_window(app),
            "quit" => quit_app(app),
            _ => {}
        })
        .on_tray_icon_event(|tray, event| {
            if let TrayIconEvent::Click {
                button: MouseButton::Left,
                button_state: MouseButtonState::Up,
                ..
            } = event
            {
                show_main_window(tray.app_handle());
            }
        });
    if let Some(icon) = app.default_window_icon() {
        builder = builder.icon(icon.clone());
    }
    builder.build(app)?;
    app.manage(TrayState::default());
    Ok(())
}

pub fn show_main_window<R: Runtime>(app: &AppHandle<R>) {
    if let Some(window) = app.get_webview_window("main") {
        let _ = window.show();
        let _ = window.unminimize();
        let _ = window.set_focus();
    }
}

fn quit_app<R: Runtime>(app: &AppHandle<R>) {
    if let Some(state) = app.try_state::<TrayState>() {
        state.quitting.store(true, Ordering::SeqCst);
    }
    app.exit(0);
}

/// 主窗口的关闭请求应转为隐藏到托盘；托盘“退出”引发的关闭则放行。
pub fn should_hide_on_close<R: Runtime>(window: &tauri::Window<R>) -> bool {
    window.label() == "main"
        && window
            .app_handle()
            .try_state::<TrayState>()
            .map(|state| !state.quitting.load(Ordering::SeqCst))
            .unwrap_or(true)
}
