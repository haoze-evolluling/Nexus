fn main() {
    tauri_build::build();
    // tauri-build embeds icons/icon.ico into the Windows resource but does not
    // watch it, so relink whenever the generated icon set changes.
    println!("cargo:rerun-if-changed=icons/icon.ico");
    build_opus();
}

/// Opus is vendored under `vendor/opus` and built as a static library, so the
/// app ships without depending on a system libopus installation.
fn build_opus() {
    let dst = cmake::Config::new("vendor/opus")
        // Always build Opus with the release CRT: its debug configuration
        // asserts through CrtDbgReportW, which the Rust debug target does not
        // link, so `cargo test` would fail at link time.
        .profile("Release")
        .define("OPUS_BUILD_PROGRAMS", "OFF")
        .define("OPUS_BUILD_TESTING", "OFF")
        .define("OPUS_BUILD_SHARED_LIBRARY", "OFF")
        .define("OPUS_INSTALL_PKG_CONFIG_MODULE", "OFF")
        .define("OPUS_INSTALL_CMAKE_CONFIG_MODULE", "OFF")
        .define("OPUS_DRED", "OFF")
        .define("OPUS_OSCE", "OFF")
        .define("OPUS_DEEP_PLC", "OFF")
        .build();

    println!(
        "cargo:rustc-link-search=native={}",
        dst.join("lib").display()
    );

    // The shim references libopus, so it must appear before `-lopus` in the
    // link line (GNU ld does not rescan static archives).
    cc::Build::new()
        .file("src/opus_shim.c")
        .include("vendor/opus/include")
        .compile("nx_opus_shim");
    println!("cargo:rustc-link-lib=static=opus");

    println!("cargo:rerun-if-changed=src/opus_shim.c");
    println!("cargo:rerun-if-changed=vendor/opus/CMakeLists.txt");
}
