# Nexus Desktop

Windows 桌面发送端：把系统正在播放的声音通过局域网推送到 Nexus Android 接收端。

界面为 **React 19 + Vite + TypeScript**，运行在 **Rust + Tauri 2** 无边框窗口中。视觉沿用 Android 端的 Material 3 Expressive 设计语言：动态取色（9 种预设种子色）、16dp 外层卡片圆角与 5dp 分段内层、surfaceContainer 背景、Material Symbols 形状的内联 SVG 图标，以及统一的动效曲线与间距。正文使用系统默认字体，不随包分发字体文件；交互上改为左侧悬浮胶囊导航、自定义标题栏和键盘操作。

## 界面

- **接收端**：发现/重新寻访、多台接收端卡片、连接状态与实时码率、多设备同步校准、声道路由
- **设置**：音质（码率 / 帧长）、时间校准（NTP）、已授权设备、外观（深色模式与种子色）、语言
- **关于**：版本信息、开源致谢与隐私说明

## 功能

- mDNS 自动发现同一局域网内的 Nexus 接收端（`_nexus._udp.local.`）
- 抓取默认 Windows 播放设备的环回音频，48 kHz 立体声，10 / 20 ms Opus 帧
- 同时连接多台接收端，按接收端反馈自适应码率
- 多设备同步校准时序反馈（校准 / 对齐 / 合拍）
- 独立声道路由（立体声 / 左 / 右）
- 首次连接授权、记住设备、授权列表管理
- NTP 服务器配置与连通性测试
- 深色模式、动态取色、中英文界面

## 开发

需要：

- Rust MSVC 工具链（`stable-x86_64-pc-windows-msvc`，已由 `rust-toolchain.toml` 固定）
- Visual Studio 生成工具（“使用 C++ 的桌面开发”负载，含 MSVC 与 Windows SDK）
- Node.js 20+（Vite 与 Tauri CLI）
- CMake 3.16+（用于编译随仓库携带的 libopus）
- Windows 10/11 与 WebView2 Runtime
- Inno Setup 7（打包时自动下载，无需手动安装）

```powershell
npm install
npm run tauri dev
```

只调界面时可在浏览器中运行（用内置模拟数据，不启动 Rust 后端）：

```powershell
npm run dev
```

打开 `http://localhost:1420/?mock=1`，或任意页面追加 `?mock=1`。仅检查 Rust：

```powershell
cargo check --manifest-path src-tauri/Cargo.toml
```

## 打包

```powershell
npm run package
```

或直接运行 `build.bat`。安装包由 **Inno Setup 7** 构建，产物写入 `release/`：

- `release/Nexus.exe`：单文件便携版（MSVC 静态链接 WebView2Loader，无需额外 DLL）
- `release/Nexus_<版本>_x64-setup.exe`：安装包，按当前用户安装，无需管理员权限

打包脚本会优先使用已安装的 Inno Setup 7；若未检测到，则自动下载并校验 7.1.1，以当前用户身份安装到 `desktop/.tools/InnoSetup7`，不会污染系统目录。WebView2 引导程序也会在缺失时自动下载并随安装包携带。

安装器特性：

- 原生向导，启动快；`WizardStyle=modern dynamic` 自动跟随系统深色/浅色模式
- 中英文界面按系统 UI 语言自动选择，无语言选择弹窗
- 覆盖升级旧版 NSIS 安装：复用原安装目录、清理旧卸载项与快捷方式，设置数据保留
- 安装或卸载前先关闭正在运行的 Nexus，避免 `Nexus.exe` 被占用导致失败或残留
- 仅在系统缺少 WebView2 时才运行运行时引导程序，避免无网络时卡住
- 卸载时保留应用数据（`%APPDATA%\Nexus\desktop.json` 与 WebView2 数据目录）

安装包未做代码签名，首次运行可能在 SmartScreen 中提示“未知发布者”；配置代码签名证书后可消除。

也可分步执行：`npm run build:app` 只构建应用，`npm run build:installer` 只构建安装包（要求应用已构建）。`npm run tauri build` 只生成可执行文件，不再生成安装包。

## 目录

```
desktop/
├─ src/                   React 界面
│  ├─ pages/              接收端、设置、关于
│  ├─ components/         标题栏/导航栏、接收端卡片、通用控件
│  ├─ hooks/              设备、偏好、主题、窗口边框
│  ├─ lib/                Tauri 桥接、Material 动态取色、i18n、模拟数据
│  └─ styles/             M3 令牌、外壳、卡片、设置页样式
├─ release/               构建产物（便携版与安装包）
├─ installer/             Inno Setup 脚本、语言配置与深/浅色品牌图
├─ src-tauri/
│  ├─ src/                Rust 后端
│  │  ├─ app.rs           采集/编码/发送流水线与会话状态
│  │  ├─ app_conn.rs      连接握手、入站授权、发现
│  │  ├─ capture.rs       WASAPI 环回采集与格式转换
│  │  ├─ opus.rs          libopus 封装
│  │  ├─ protocol*.rs     NX01 / NXCR / NXCS / NXCT / NXHB / NXTS
│  │  ├─ sender.rs        单接收端 UDP 发送与反馈处理
│  │  ├─ gateway.rs       40126 控制端口监听
│  │  ├─ discovery.rs     mDNS 广播与浏览
│  │  └─ config.rs        身份、授权列表、NTP 配置
│  └─ vendor/opus/        随包编译的 libopus（Opus 1.6.1，BSD）
└─ scripts/               图标/安装器资源生成与安装包构建
```

## 与手机端的兼容性

桌面端沿用 Nexus v4 协议，端口与 Android 端保持一致：

| 用途 | 端口 |
| --- | --- |
| 接收端音频 / 反馈 / 时钟同步 | UDP 40125 |
| 桌面端连接控制（NXCR） | UDP 40126 |

mDNS 服务类型 `_nexus._udp.local.`，桌面端广播 `role=pc`、`device_id`，与 Android 的 `NsdManager` 解析字段一致，界面只通过 Tauri 命令与事件访问后端，不改变手机端接口。

## 参考

音频采集与 mDNS 的 Windows/Rust 实现参考了 `LearningObjects/lan-audio-main`（MIT）中经过验证的 WASAPI 环回与 `mdns-sd` 用法；线路协议与交互细节保持与 Nexus Android 端逐字节一致。
