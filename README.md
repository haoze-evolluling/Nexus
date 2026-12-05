# Nexus

**Turn an Android phone into a driverless Bluetooth HID peripheral hub — and stream Windows system audio to it over LAN with Opus.**

Nexus is an open-source, cross-platform control suite built around two independent engines:

- **Android client** — a native app (Kotlin · Jetpack Compose · NDK/C++) that emulates standard Bluetooth HID hardware: a multitouch touchpad, mechanical keyboard, gamepad, and smart TV remote, plus a synchronized low-latency Opus audio receiver.
- **Windows desktop sender** — a Rust + Tauri 2 application with a React 19 interface that captures system audio through WASAPI loopback, encodes it with libopus, and streams it over UDP to one or more Android devices with per-device routing and clock synchronization.

The target host needs no driver, companion app, or proprietary receiver: input enumerates as ordinary Bluetooth HID, while audio uses a compact UDP protocol between Nexus endpoints.

---

## Highlights

- **One phone, five controllers** — touchpad, mechanical keyboard, gamepad, TV remote, and a terminal-oriented agent console, all over standard Bluetooth HID.
- **Dual HID enumeration profiles** — switch between a keyboard/mouse-first descriptor and a gamepad-first descriptor so Windows, Linux, Android TV, and browser Gamepad API hosts each see the intended device.
- **Portrait combo mode** — touchpad and keyboard share one portrait screen, turning the phone into a compact laptop-style input surface.
- **Realistic keyboard acoustics** — 12 synthesized mechanical switch profiles, mute control, and import of Mechvibes V2 sound packs; six character layouts including QWERTY, AZERTY, QWERTZ, Dvorak, Colemak, and ЙЦУКЕН.
- **A gamepad that adapts to the target** — Native, Android, and Web output modes; Xbox Series and PlayStation 5 skins; a draggable layout editor with persisted per-element positions; haptic feedback.
- **Low-latency LAN audio** — 48 kHz stereo Opus at 10/20 ms frames and 64–192 kbps, WASAPI loopback capture, NTP-style clock sync, adaptive jitter buffering, per-device Left/Right/Stereo routing, and multi-receiver calibration.
- **Two independent wireless-audio modes** — choose **Speaker** (PC audio plays on the phone) or **Microphone** (the phone becomes a PC microphone) on the Android device. Each mode runs only its own pipeline, so the phone never holds the microphone in speaker mode and never decodes downlink audio in microphone mode.
- **Phone as a real PC microphone** — the microphone uplink carries 48 kHz mono Opus at 48 kbps with VOIP tuning, in-band FEC, DTX and AGC. On Windows the decoded stream is written into a virtual audio endpoint (auto-detected, with Valve's Steam Streaming Microphone installed and configured on demand from **Settings → Phone microphone**), so calls, games and streaming apps can select it as a normal microphone. Per-phone volume/mute and a live input meter are available on the desktop; echo cancellation remains best-effort and headphones are recommended.
- **A real desktop app again** — frameless Material 3 Expressive window with live receiver discovery, multi-device session management, trusted-device controls, and an Inno Setup installer.
- **Private by design** — local-network only, nonce-based handshakes, explicit approval prompts, remember-device whitelists, and instant session teardown.

---

## Architecture

```text
┌────────────────────────────────────────────────────────┐
│                 Windows Desktop Sender                 │
│   Rust · Tauri 2 · WASAPI Loopback · libopus           │
│   React 19 UI · mDNS discovery · multi-device routing  │
└──────────────┬───────────────────────────▲─────────────┘
               │ NX01 audio over UDP       │ NXCT/NXTS feedback
               ▼                           │
┌──────────────────────────────────────────┴─────────────┐
│                 Android Client (Nexus)                 │
│        Kotlin · Jetpack Compose · NDK libopus          │
├────────────────────────────┬───────────────────────────┤
│    Audio Receiver Engine   │   Bluetooth HID Emulation  │
│  - UDP jitter buffer       │   - Touchpad (gestures)   │
│  - NXTS clock sync         │   - Mechanical keyboard   │
│  - NXAC peer calibration   │   - Gamepad               │
│  - Background MediaSession │   - TV & media remote     │
│                            │   - Agent console         │
└────────────────────────────┴─────────────┬─────────────┘
                                           │ Standard Bluetooth HID
                                           ▼
                                 ┌───────────────────┐
                                 │    Target Host    │
                                 │ PC / TV / Console │
                                 │  No Drivers Req.  │
                                 └───────────────────┘
```

---

## Android Client

### Bluetooth HID emulation

Nexus registers as a standard `BluetoothHidDevice`, so hosts pair with it as they would with any Bluetooth keyboard, mouse, or controller. Two report-descriptor profiles control how the host enumerates the same physical collections:

- **`KEYBOARD_MOUSE`** — the keyboard top-level collection (TLC) comes first, so the host registers a composite keyboard and mouse.
- **`GAMEPAD`** — the gamepad TLC comes first, so the host registers a standard HID game controller. Keyboard, mouse, and consumer-control collections remain available.

Switching profiles disconnects the current link and takes effect on the next connection. A host that still caches the previous descriptor can be fixed by removing the pairing and pairing again.

### Touchpad

- Single-finger cursor tracking and single-tap left click.
- Two-finger scrolling with optional natural direction.
- Two-finger tap for right click; three-finger tap for middle click.
- Long-press drag with anti-jitter thresholds.
- Adjustable pointer sensitivity, cursor speed, and haptic feedback.

### Keyboard

- Mechanical on-screen keyboard with Ctrl, Shift, Alt, and GUI modifiers and 6-key rollover.
- Six character layouts: US QWERTY, French AZERTY, German QWERTZ, Dvorak, Colemak, and Russian ЙЦУКЕН.
- Twelve synthesized switch profiles: Cherry MX Brown, Blue, and Black; Holy Panda; Alpaca; Turquoise Tealio; Gateron Black Ink; Kailh Box Navy; Buckling Spring; SKCM Blue Alps; Topre 45g; NovelKeys Cream.
- Import Mechvibes V2 sound packs (ZIP with `config.json`) for custom press/release samples, with a mute toggle.

### Portrait combo mode

A dedicated portrait screen combines the touchpad and a compact touch keyboard, so the phone can drive a cursor and type without switching between landscape activities. It keeps the same gesture, sensitivity, and keyboard-sound settings as the standalone views.

### Gamepad

- 19 mappable buttons, an 8-direction hat D-pad, and five 16-bit axes; the right stick is mirrored to `Rx` for compatibility with both `Z/Rz` and `Rx/Rz` mappings. LT/RT are reported as digital button bits.
- Three output modes that reuse the same descriptor, so no re-registration or re-pairing is needed:
  - **Native** — standard HID hat switch for Windows and Linux games.
  - **Android** — button offsets rearranged for Android's `Generic.kl` mapping.
  - **Web** — D-pad mapped to buttons 12–15 for the browser Gamepad API.
- Xbox Series and PlayStation 5 layout skins, with themed face buttons, sticks, and guide keys.
- Drag-and-scale layout editor with per-element coordinate persistence.
- Haptic vibration on button activation.

### Smart TV remote

Circular navigation D-pad, OK, Back, Home, Power, Volume +/−/Mute, Play/Pause, Next/Previous/Stop, and a voice-assistant key, all sent through standard consumer-control report codes.

### Developer / agent console

A controller for terminal workflows and coding agents:

- One-tap responses: `y`, Yes to All, `n`, `Ctrl+C`, Backspace, and Enter.
- Slash-command presets: `/clear`, `/compact`, `/model`, `/btw`.
- Custom macro manager for creating, editing, sorting, and triggering shell sequences.

### Audio receiver

- Two mutually exclusive modes: **Speaker** (receive PC audio) and **Microphone** (send the phone microphone). The mode is advertised over mDNS and carried in the connection request; the desktop only starts WASAPI loopback capture when a speaker session exists.
- Microphone mode starts capture automatically after the connection is authorised and uses the `microphone` foreground-service type; speaker mode uses `mediaPlayback`.
- Foreground service with MediaSession integration, lock-screen controls, and sticky lifecycle.
- mDNS discovery of nearby desktop senders and Android peer speakers.
- Adaptive jitter buffer, NTP-style clock synchronization, and synchronized playback scheduling.
- Multi-receiver channel routing: Stereo, Left, or Right (mono duplicated to both output channels).
- Receiver-to-receiver acoustic calibration (`NXAC`) for multi-speaker alignment.
- Automatic reconnection when network interfaces change.
- Android 17+ local-network permission handling, with graceful startup only after the user grants access.

### Interface and lifecycle

- Jetpack Compose with Material 3 Expressive styling, dynamic Monet colors (Android 12+), explicit dark/light modes, and selectable palettes.
- Reorderable floating bottom navigation (Home, Audio, Agent, TV Remote, Settings).
- Bilingual English and Simplified Chinese interface.
- Quick Settings tile for Bluetooth HID, auto-connect on launch, configurable auto-reconnect, keep-screen-on, and connection notifications.

---

## Windows Desktop Sender

The desktop app is a **React 19 + Vite + TypeScript** interface running inside a frameless **Rust + Tauri 2** window. It mirrors the Android design language: Material 3 tokens, nine seed colors, segmented surface cards, Material Symbols-style inline icons, and consistent motion and spacing.

### Interface

- **Receivers** — discover and rescan, view nearby devices, connect multiple receivers, monitor live bitrate and connection state, run multi-device sync calibration, and choose per-device channel routing.
- **Settings** — bitrate and frame length, NTP server configuration and connectivity test, trusted-device management, virtual-microphone install/repair/uninstall, dark mode, seed color, and language.
- **About** — version, open-source credits, and privacy notes.

### Audio pipeline

- Captures the default Windows playback device through WASAPI loopback.
- Encodes 48 kHz stereo Opus with in-band FEC and DTX enabled.
- Streams to multiple receivers simultaneously and adapts bitrate from receiver feedback.
- Supports 10 ms or 20 ms frames and 64/96/128/192 kbps bitrates.
- Uses the same mDNS service and wire protocol as the Android client, so either side can discover and initiate a session.

### Installer

`build.bat` / `npm run package` produces artifacts in `desktop/release/`:

- `Nexus.exe` — single-file portable build.
- `Nexus_<version>_x64-setup.exe` — per-user Inno Setup installer.

The installer follows the system dark/light theme, selects Chinese or English from the system UI language, closes a running Nexus before upgrading, only launches the WebView2 bootstrapper when the runtime is missing, and preserves app data on uninstall. It does **not** install Valve's Steam Streaming audio driver: the driver is bundled with the app and installed or removed explicitly from **Settings → Phone microphone** (one UAC prompt), so setup needs no driver elevation and users who never use the virtual microphone are unaffected. Because the driver is a shared system component, uninstalling Nexus also leaves it in place. The package is not code-signed, so SmartScreen may warn on first run.

---

## Network & Wire Protocol

All audio and control traffic uses UDP.

| Port | Protocol | Description |
| :--- | :--- | :--- |
| **`40125`** | UDP | Android receiver port: `NX01` audio, `NXCR` connection control, `NXTS` time sync, `NXCS` settings sync, `NXCT` feedback, `NXHB` heartbeat, and `NXAC` peer calibration. |
| **`40126`** | UDP | Desktop control port: inbound connection requests and session control from Android receivers. |

### Datagram types

- **`NX01` (Audio frame)** — 40-byte header containing version, codec, 48 kHz sample rate, channel count, bitrate, session ID, sequence counter, payload length, frame duration (10/20 ms), FEC/DTX flags, and a nanosecond sender timestamp, followed by Opus payload bytes.
- **`NXCR` (Connection control)** — request, response, and immediate disconnect (`ConnBye`) datagrams carrying a random nonce and up to 64 bytes of UTF-8 device identity. Requests append a `0`-terminated name and one mode byte (`0` speaker, `1` microphone); older peers ignore the trailing byte.
- **`NXCT` (Receiver feedback)** — 35-byte periodic report: session, highest sequence, received/lost counts, jitter-buffer depth, current bitrate, sync state, clock offset, and round-trip time.
- **`NXCS` (Stream settings)** — 40-byte propagation of bitrate and frame size across peers.
- **`NXTS` (Time sync)** — 40-byte NTP-style probe carrying `T1`, `T2`, and `T3` timestamps to estimate clock offset and drift.
- **`NXHB` (Heartbeat)** — 32-byte ping/pong keepalive for idle or silent sessions.
- **`NXAC` (Peer calibration)** — Android-to-Android `REQUEST`, `ACCEPT`, `REJECT`, `COMMIT`, `COMPLETE`, and `CANCEL` messages for speaker-to-speaker acoustic alignment.

### Discovery and trust

Devices advertise over mDNS as `_nexus._udp.local.`:

- Android receivers publish `role=speaker` with codec, sample-rate, channel, bitrate, and frame metadata.
- The desktop publishes `role=pc` with its device ID.

First-time connections require approval on the receiving side. Random nonces tie each handshake to a session, trusted devices can be remembered permanently, and explicit disconnect notices prevent stale feedback loops.

---

## Repository Structure

```text
Nexus/
├── android/                       # Android client
│   ├── app/
│   │   ├── src/main/cpp/          # CMake and vendored libopus source
│   │   ├── src/main/java/com/haoze/nexus/
│   │   │   ├── audio/             # UDP receiver, jitter buffer, clock sync, NSD, JNI
│   │   │   ├── bluetooth/         # HID service, descriptors, profile switching, senders
│   │   │   ├── macro/             # Agent macros and presets
│   │   │   ├── sound/             # Switch sound synthesis and custom sound packs
│   │   │   ├── ui/                # Compose UI: touchpad, keyboard, combo, gamepad, TV, audio
│   │   │   ├── util/              # Haptics and platform helpers
│   │   │   └── crash/             # Crash handling
│   │   └── build.gradle.kts       # SDK/NDK config and versioned APK copy tasks
│   ├── build_apk.bat              # Interactive APK build tool
│   └── gradlew.bat
├── desktop/                       # Windows sender
│   ├── src/                       # React 19 UI (Vite, TypeScript)
│   │   ├── pages/                 # Receivers, Settings, About
│   │   ├── components/            # Shell, device cards, shared controls
│   │   ├── hooks/                 # Devices, preferences, theme, window frame
│   │   ├── lib/                   # Tauri bridge, Material color, i18n, mock transport
│   │   └── styles/                # M3 tokens and page styles
│   ├── src-tauri/
│   │   ├── src/
│   │   │   ├── app.rs             # Capture/encode/send pipeline and session state
│   │   │   ├── app_conn.rs        # Handshake, inbound authorization, discovery
│   │   │   ├── capture.rs         # WASAPI loopback capture
│   │   │   ├── opus.rs            # Vendored libopus wrapper
│   │   │   ├── protocol*.rs       # NX01 / NXCR / NXCS / NXCT / NXHB / NXTS
│   │   │   ├── sender.rs          # Per-receiver sender and feedback loop
│   │   │   ├── gateway.rs         # UDP control listener (40126)
│   │   │   ├── discovery.rs       # mDNS advertiser and browser
│   │   │   └── config.rs          # Identity, trusted devices, NTP settings
│   │   └── vendor/opus/           # libopus 1.6.1 compiled with the app
│   ├── installer/                 # Inno Setup script, languages, branding assets
│   ├── scripts/                   # Icon and installer resource generation
│   └── build.bat                  # Package app + installer
├── scripts/                       # Repository maintenance scripts
├── Docs/                          # Design and maintenance notes
├── AGENTS.md
└── recognition_members.json
```

---

## Requirements

### Android

- **JDK 21** (the module targets Java 21).
- **Android SDK** — compile SDK `37`, target SDK `37`, min SDK `28` (Android 9.0+).
- **Android NDK** `27.0.12077973` and **CMake** `3.22.1+`.
- A device that supports the Bluetooth HID Device profile (`BluetoothHidDevice`).

### Windows desktop

- Windows 10/11 (64-bit) with the WebView2 Runtime.
- Rust stable MSVC toolchain (`stable-x86_64-pc-windows-msvc`, pinned by `desktop/rust-toolchain.toml`; Rust 1.77+).
- Node.js 20+ and npm.
- Visual Studio Build Tools with the MSVC toolchain and Windows SDK.
- CMake 3.16+ (builds the vendored libopus).
- Inno Setup 7 is downloaded automatically by the build script if missing.

---

## Building from Source

### One-shot release build

From the repository root, build both installers with one command:

```powershell
.\build-release.bat            # desktop installer + signed Android release APK
.\build-release.bat desktop    # desktop only
.\build-release.bat android    # Android only
```

### Android client

Open `android/` in Android Studio, or build from a terminal:

```powershell
cd android

# Interactive script with build-type menu:
.\build_apk.bat

# Direct Gradle build:
.\gradlew.bat assembleDebug -PsignDebugWithRelease=true
```

Versioned APKs are written to `app/build/outputs/apk/versioned/<debug|release>/Nexus-<type>-v<versionName>.apk`. The build script also reports APK size, bundled native ABIs, and the signing certificate.

### Windows desktop

```powershell
cd desktop

npm install

# Live development:
npm run tauri dev

# UI-only preview with mock data:
npm run dev
# then open http://localhost:1420/?mock=1

# Portable exe + Inno Setup installer:
.\build.bat
```

Artifacts are collected in `desktop/release/`.

---

## Usage

### Bluetooth HID peripherals

1. Launch Nexus on the Android device.
2. On the Home screen, connect or pair with the target host.
3. Choose the device profile: **Keyboard / Mouse** or **Gamepad**. If the host still shows the old device type after switching, remove the pairing on the host and pair again.
4. Open Touchpad, Keyboard, Combo, Gamepad, TV Remote, or Agent to start controlling.
5. In the Gamepad view, use **Edit Layout** to reposition and resize sticks, D-pad, buttons, and triggers.

### LAN audio streaming

1. Connect the Windows PC and Android device to the same LAN.
2. Open **Wireless Audio** on Android, grant local-network permission, and choose **Speaker** or **Microphone** before connecting (the mode cannot change while connected).
3. Launch `Nexus.exe`. The desktop discovers the receiver over mDNS and shows its mode.
4. On the **Receivers** page, select the device and connect. Approve the request on the Android side; choose **Remember** for future sessions.
5. In microphone mode, open **Settings → Phone microphone**. If no virtual device is detected, click **Install**, approve the administrator prompt, and (if Windows asks for a reboot) restart and click **Install** once more. Confirm a device marked **Virtual microphone** is selected, then pick its recording endpoint in your call/game app.
6. Adjust bitrate, frame length, channel route, NTP, and trusted devices in **Settings**. Audio keeps streaming while other desktop pages are open.

---

## Notes

- Nexus is intended for devices and networks you own or are authorized to use.
- The desktop installer is unsigned; first-run SmartScreen warnings are expected until a code-signing certificate is configured.
- Bluetooth HID profile changes take effect on the next connection and may require re-pairing on hosts that cache descriptors.

---

## Recognition & Acknowledgments

Thanks to all community supporters and co-builders who contribute to the project. See [`recognition_members.json`](./recognition_members.json) for the full list of recognized contributors and sponsors.

Audio and virtual-microphone work also builds on these open-source projects:

- **[MicYou](https://github.com/MicYou-Dev/MicYou)** (GPL-3.0) — Windows virtual-microphone setup, Steam Streaming driver configuration, virtual-device detection, and Android capture/transport patterns. See [`THIRD_PARTY_NOTICES.md`](./THIRD_PARTY_NOTICES.md) and [`Docs/audio-codec-evaluation.md`](./Docs/audio-codec-evaluation.md).
- **Valve Steam Streaming audio driver** — proprietary WHQL-signed driver bundled with the app and installed on demand from Settings; see [`desktop/src-tauri/resources/LICENSE-SteamAudio.txt`](./desktop/src-tauri/resources/LICENSE-SteamAudio.txt).
- **Opus** (BSD-3-Clause) and **lan-audio** (MIT) — codec and WASAPI/mDNS references.
