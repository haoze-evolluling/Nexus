# Vendored dependencies

`opus/` is the unmodified Opus 1.6.1 source distribution (BSD, see
`opus/COPYING`), copied from the Android NDK build under
`android/app/src/main/cpp/third_party/opus`. It is compiled as a static
library by `build.rs` so the desktop app does not depend on a system libopus.

Upstream third-party sources are kept as-is and are not subject to this
repository's per-file line-count rule.
