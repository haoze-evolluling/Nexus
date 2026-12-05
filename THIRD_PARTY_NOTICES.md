# Third-party notices

Nexus is distributed under the GNU General Public License, version 3. See
[`LICENSE`](LICENSE). The components below keep their own copyrights and
licenses.

## MicYou

- Project: MicYou — Turns your Android device into a high-quality PC microphone
- Source: <https://github.com/MicYou-Dev/MicYou>
- Copyright (C) 2026 LanRhyme
- License: GNU General Public License, version 3.0 (with the MicYou Plugin
  Exception for MicYou's own plugin interfaces; the exception does not apply to
  code reused in Nexus)

Nexus reuses and adapts the following GPL-3.0 code/approach from MicYou:

- Windows virtual-microphone setup: staging Valve's Steam Streaming audio
  driver with `pnputil`, configuring the render/capture endpoints
  (`steam-audio/configure.ps1`), and detecting the driver/endpoint
  (`desktop/src-tauri/resources/steam-audio/`, `desktop/src-tauri/src/steam_audio.rs`).
- Virtual audio device detection and preferred-output selection
  (`desktop/src-tauri/src/mic_output.rs`).
- Android microphone capture patterns: non-blocking `AudioRecord` reads, stall
  detection, and effect setup (`android/.../audio/AudioMicUplink.kt`).
- Audio transport and jitter-buffer design ideas used when tuning the Nexus
  Opus pipeline (see [`Docs/audio-codec-evaluation.md`](Docs/audio-codec-evaluation.md)).

Because Nexus is distributed under GPL-3.0, the combined work remains
GPL-3.0-compatible. Keep the MicYou copyright notice and this notice with any
redistribution.

## Valve Steam Streaming audio driver

The files under `desktop/src-tauri/resources/steam-audio/x64/` are Valve
Corporation's Steam Streaming audio driver package (WHQL-signed). They are
**proprietary** and are not covered by the GPL. See
[`desktop/src-tauri/resources/LICENSE-SteamAudio.txt`](desktop/src-tauri/resources/LICENSE-SteamAudio.txt)
for the full notice and provenance. Valve has not granted Nexus a separate
redistribution license for these binaries; they are bundled because the
virtual-microphone feature depends on them. If redistribution is not
acceptable, delete that directory and install VB-Cable or Valve's driver from
the Steam client instead.

## Opus

- Project: Opus audio codec
- Source: <https://opus-codec.org/>
- License: BSD 3-Clause (see the vendored `COPYING` files under
  `android/app/src/main/cpp/third_party/opus/` and
  `desktop/src-tauri/vendor/opus/`)

## lan-audio

- Project: lan-audio (WASAPI loopback and mDNS reference)
- License: MIT
- The existing WASAPI capture and MDNS approach in Nexus follows this project.

## Other libraries

Nexus also uses AndroidX/Compose, Tauri, React, Vite, and their transitive
dependencies. Their license texts are available from their upstream projects.
