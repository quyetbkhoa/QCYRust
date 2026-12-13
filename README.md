# QCYRust

Modern **Flat Design** Android companion app for **QCY MeloBuds Pro** (and compatible QCY BLE earbuds), built with a **Rust protocol core (`qcy-core` via JNI)** and **Kotlin / Jetpack Compose + Android BLE**.

## Architecture

- **`rust/qcy-core/` (Rust):** Pure Rust QCY BLE protocol implementation compiled to `libqcy_core.so` (`arm64-v8a`):
  - `0x521C` BLE Advertisement parser (Left/Right/Case battery, charging state, control MAC, vendor ID)
  - `0xFF` packet framing & multi-command notification parser
  - 7 ANC modes + levels (`0x17`)
  - 10-band Parametric EQ v1/v2 (`0x22`)
  - Touch control mapping (`0x000D`), including experimental Long Press (`0x09`/`0x0A`) and Quad Tap (`0x07`/`0x08`)
- **`app/` (Kotlin + Jetpack Compose):**
  - Sequential Android `BluetoothGatt` client with reboot-aware auto-reconnect (`0x23` LDAC, `0x24` Dual-Device)
  - Modern Flat Design UI with **3 Theme Options** (`System`, `Light`, `Dark`)
  - Dashboard, EQ Studio (interactive frequency response curve + 10-band sliders), Touch Controls, and Device Settings

## Build

```bash
# 1. Build Rust native library (arm64-v8a)
cd rust/qcy-core
cargo test
cargo build --release
cp target/release/libqcy_core.so ../../app/src/main/jniLibs/arm64-v8a/

# 2. Build Android APK
cd ../..
./gradlew assembleRelease
```

## Credits
Protocol based on [OpenQCY](https://github.com/HttpKiwi/OpenQCY) (MIT) and [Quicky](https://github.com/hui1601/Quicky).
