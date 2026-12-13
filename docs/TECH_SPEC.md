# QCYRust — Technical Specification (v1.0)

## 1. Overview
**QCYRust** is a native Android companion app for **QCY MeloBuds Pro** (and compatible QCY BLE earbuds) designed as a complete replacement for the official QCY app with a modern **Flat Design** UI.

- **Architecture:** Hybrid **Rust Core (`qcy-core`)** + **Kotlin / Jetpack Compose UI & Android BLE**
- **Target Device:** QCY MeloBuds Pro (`Vendor ID: 19786`, Manufacturer Company ID: `0x521C`)
- **Min / Target SDK:** Android 10 (API 29) / Android 14 (API 34)
- **Themes:** 3 Flat Design themes — **System**, **Light**, **Dark**

---

## 2. Architecture

```text
app/ (Kotlin + Jetpack Compose + Android BLE)
  ├── ui/theme/        Flat Design tokens (System / Light / Dark)
  ├── ui/screens/      Dashboard, Scan, EQ Studio, Touch Controls, Device Settings
  ├── ble/             BleScanner (MSD 0x521C), QcyGattClient (Sequential Queue + Auto-Reconnect)
  ├── data/            DataStore preferences (theme, saved device, auto-reconnect, advanced gestures)
  └── core/            QcyCoreBridge (JNI bridge to libqcy_core.so)

rust/qcy-core/ (Pure Rust + JNI cdylib)
  ├── src/protocol.rs  0xFF packet framing, multi-command parser, command builders
  ├── src/adv.rs       0x521C BLE advertisement parser (L/R/Case battery, charging, MAC, vendorId)
  ├── src/anc.rs       7 ANC modes + levels (Indoor/Commuting/Noisy x3, Transparency x7, Anti-Wind, Adaptive, Off)
  ├── src/eq.rs        EQ v1/v2 parser & 10-band Parametric EQ builder (31Hz–16kHz, ±8dB, Q, Master Gain)
  ├── src/keys.rs      Touch control mapping (Single/Double/Triple + Experimental Quad 0x07-0x08 & Long Press 0x09-0x0A)
  └── src/jni_bridge.rs Clean JNI entrypoints exposed to Kotlin
```

---

## 3. BLE Protocol & Feature Parity

### GATT UUIDs
- Service: `0000a001-0000-1000-8000-00805f9b34fb`
- Command (Write): `00001001-0000-1000-8000-00805f9b34fb`
- Notify: `00001002-0000-1000-8000-00805f9b34fb`
- Battery: `00000008-0000-1000-8000-00805f9b34fb`
- Firmware Version: `00000007-0000-1000-8000-00805f9b34fb`
- EQ Direct: `0000000b-0000-1000-8000-00805f9b34fb`
- Key Function: `0000000d-0000-1000-8000-00805f9b34fb`

### Features
1. **Discovery & Auto-Reconnect:** MSD `0x521C` scan filter, instant L/R/Case battery from advertisement, auto-reconnect to last device and after reboot opcodes (`0x23` LDAC, `0x24` Dual-Device).
2. **ANC & Transparency (`0x17`):** 7 modes + per-mode intensity levels.
3. **Equalizer (`0x22`, `0000000b`):** 7 built-in presets + 10-band parametric EQ editor with interactive curve & vertical sliders.
4. **Touch Controls (`0000000d`):** Single / Double / Triple tap for Left & Right + toggleable **Experimental Gestures** for Long Press (`0x09`/`0x0A`) and Quad Tap (`0x07`/`0x08`) supported by the QCY protocol (availability depends on earbud firmware).
5. **Toggles & Audio:** Gaming / Low Latency (`0x09`), LDAC (`0x23`), Dual-Device (`0x24`), Sleep Mode (`0x10`), In-Ear Detection (`0x06`), Spatial Audio (`0x2D`), Volume L/R (`0x08`), Channel Balance (`0x16`).
6. **Utilities:** Find Earbuds / Flash (`0x05`), Auto Power-Off (`0x14`), Rename (`0x18`), Reset Defaults (`0x01`), Factory Reset (`0x03`).

---

## 4. Credits
Protocol definitions are based on [OpenQCY](https://github.com/HttpKiwi/OpenQCY) (MIT) and [Quicky](https://github.com/hui1601/Quicky) protocol documentation.
