# SafeView

![SafeView overview](docs/safeview-poster.png)

**An Android operator-assistance prototype: on-device object detection + a BLE sensor device, fused into one safety state.**

SafeView is one app with two modes:

- **Machine mode**: a live camera feed with on-device object detection (TensorFlow Lite), danger zones, and a BLE distance/motion sensor. When something is in the red zone **and the machine is moving**, the app raises an alarm: a full-screen STOP panel, sound, vibration and an in-cab buzzer on the sensor device.
- **Room mode**: the same BLE device as a climate monitor, with live temperature/humidity, a comfort status, a 24 h history chart, and configurable limits that chirp the buzzer.

It's a personal learning and portfolio project, inspired by camera-based obstacle detection on construction machines. It isn't affiliated with any manufacturer.

![Home](docs/screenshots/home.png)

| Machine: CAUTION | Machine: STOP |
|---|---|
| ![Machine mode, caution](docs/screenshots/machine.png) | ![Machine mode, STOP alarm](docs/screenshots/stop.png) |

| Room mode | Room: limit exceeded | Connect sensor | GATT service (nRF Connect) |
|---|---|---|---|
| <img src="docs/screenshots/room.png" width="200"> | <img src="docs/screenshots/room-limit.png" width="200"> | <img src="docs/screenshots/connect.png" width="200"> | <img src="docs/screenshots/gatt-nrf-connect.png" width="200"> |

<sub>The two Machine images are UI renders built from the app's design and measured values; the camera scene is illustrative. All other images are device screenshots or photos.</sub>

---

## Highlights

- **CameraX + TensorFlow Lite** (EfficientDet-Lite0 via MediaPipe Tasks), fully on-device, with a separate 640×480 analysis stream and a runtime **CPU/GPU delegate switch**
- **BLE companion app**: scan with a service filter, GATT operation queue, notifications, RSSI, and **auto-reconnect with back-off**
- **Custom GATT contract** shared between the Android app and the Arduino firmware (C++)
- **Sensor fusion**: camera zones + ToF distance + motion → one `SafetyState` (worst source wins, fail-safe when offline)
- **Alarm heartbeat**: the phone re-sends ALARM every second, and the firmware stops the buzzer by itself if the phone goes silent
- **Glove-friendly, high-contrast operator UI** in Jetpack Compose with an animated STOP panel
- **Hilt DI, MVVM, StateFlow, DataStore, type-safe Navigation**, and unit tests for all the pure logic

---

## Architecture

```mermaid
flowchart LR
    subgraph Device["Arduino UNO R4 WiFi (BLE GATT server)"]
        T[Thermo] --- D[Distance ToF] --- M[Movement] --- B[Buzzer]
    end

    subgraph App["Android app (single :app module)"]
        CAM[CameraX\nPreview + ImageAnalysis] --> DET[TfLiteObjectAnalyzer\nMediaPipe ObjectDetector]
        DET --> ZONE[ZoneClassifier\n+ ZoneStabilizer]
        BLE[BleScanner / BleConnection\nGATT queue] --> REPO[SensorRepository\n@Singleton, reconnect]
        ZONE --> FUS[SafetyFusion]
        REPO --> FUS
        FUS --> VM[CameraViewModel\nSafetyState]
        VM --> UI[Compose UI\nrail · pill · STOP panel]
        VM --> AL[AlertController\nvibration · tone]
        VM -->|ALARM heartbeat| REPO
        REPO --> HIST[ClimateHistory]
        REPO --> CLA[ClimateAlerts\nhysteresis]
        STORE[ClimateLimitsStore\nDataStore] --> CLA
        HIST --> RVM[RoomViewModel]
        CLA --> RVM
    end

    Device <-->|BLE notifications / writes| BLE
```

**Key rules**
- One `SensorRepository` (`@Singleton`) owns the BLE connection, and both modes share it.
- The safety state is collected **eagerly**. Safety never pauses because no screen is watching.
- UI screens are split into a *route* (collects state) and stateless *content* (previewable).

---

## Tech stack

| Area | Used |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Architecture | MVVM, StateFlow, unidirectional data flow, state hoisting |
| DI | Hilt (KSP), `@HiltViewModel`, qualifiers, factory for runtime params |
| Camera | CameraX (`camera-compose` viewfinder, `ImageAnalysis`, `ResolutionSelector`) |
| ML | TensorFlow Lite, EfficientDet-Lite0 (fp16), MediaPipe Tasks Object Detector |
| Connectivity | Android BLE (GATT client, notifications, CCCD, RSSI) |
| Persistence | Jetpack DataStore (Preferences) |
| Navigation | Navigation Compose with type-safe `@Serializable` routes |
| Concurrency | Coroutines, `callbackFlow`, `Mutex` + `CompletableDeferred` GATT queue |
| Firmware | C++ (Arduino framework), ArduinoBLE, Modulino library |
| Testing | JUnit unit tests for the pure logic |

Min SDK 26 · Target SDK 37 · Tested on a Pixel 10 Pro XL (Android 16)

---

## Project structure

```
SafeView/
├── app/src/main/
│   ├── assets/efficientdet_lite0.tflite      # detection model (fp16)
│   └── java/dev/pratik/safeview/
│       ├── SafeViewApplication.kt            # @HiltAndroidApp, starts ClimateHistory + ClimateAlerts
│       ├── MainActivity.kt
│       ├── di/            BleModule, CoroutinesModule (@ApplicationScope)
│       ├── camera/        CameraController (Preview + 640×480 analysis), Hud
│       ├── detection/     TfLiteObjectAnalyzer, Detection, FrameStats
│       ├── fusion/        Zones (classifier + stabilizer), SafetyFusion, SafetyState
│       ├── alerts/        AlertLevel, PhoneAlerts, AlertController
│       ├── ble/           SafeViewGatt, BleScanner, BleConnection(+Factory), SensorModels, SensorRepository
│       ├── room/          Comfort, ClimateBuckets, ClimateHistory, ClimateLimits (LimitWatcher),
│       │                  ClimateLimitsStore (DataStore), ClimateAlerts
│       └── ui/
│           ├── SafeViewApp.kt                # NavHost
│           ├── navigation/  Routes (type-safe)
│           ├── home/        HomeScreen, HomeViewModel
│           ├── connect/     ConnectScreen, ConnectViewModel
│           ├── camera/      CameraScreen, CameraViewModel, MachineRail (rail + STOP panel), ZoneText
│           ├── overlay/     DetectionOverlay, FillCenterMapper
│           ├── room/        RoomScreen, RoomViewModel, ClimateChart, LimitsCard
│           ├── permission/  CameraPermissionGate, BlePermissionGate
│           ├── common/      LockLandscape, PlaceholderScreen
│           └── theme/       SafeViewTheme
├── app/src/test/                             # JVM unit tests (see below)
├── firmware/
│   ├── safeview_sensor/safeview_sensor.ino   # GATT server, firmware 1.0.1
│   └── experiments/                          # e1–e4: module bring-up and first BLE test
└── docs/ble-contract.md                      # shared GATT contract (source of truth)
```

---

## BLE GATT contract

Service `5afe0001-8f2a-4c3e-9b1d-6a2e0c7d1f10`. All values are little-endian. The full spec is in [`docs/ble-contract.md`](docs/ble-contract.md).

| UUID (…-8f2a-…) | Characteristic | Type | Properties |
|---|---|---|---|
| `5afe0002` | Temperature | int16, 0.01 °C | read, notify |
| `5afe0003` | Humidity | uint16, 0.01 % | read, notify |
| `5afe0004` | Distance | uint16 mm, `0xFFFF` = nothing | read, notify |
| `5afe0005` | Motion | uint8, 0/1 | read, notify |
| `5afe0006` | Buzzer | uint8: 0 OFF, 1 BEEP, 2 ALARM, 3 CHIRP | write |
| `5afe0007` | Firmware version | UTF-8 string | read |

**Android-side rules:** one GATT operation at a time (queue), always `close()` the GATT (avoids status 133), subscribe to the notification flow *before* enabling notifications, and reconnect with back-off of 2 → 4 → 8 → 16 → 30 s.

**Firmware rules:** non-blocking loop, `BLE.poll()` between sensor reads, climate sent only on change, distance rate-limited to one notification per 200 ms, and ALARM auto-stops 2 s after the last heartbeat.

---

## Safety logic

| Source | YELLOW | RED |
|---|---|---|
| Camera (box height + centre corridor) | object in the near band | object large and central |
| ToF distance | < 1200 mm | < 500 mm |

- **Worst source wins.**
- **Alarm = RED && machine moving.** A parked machine shows "DANGER", not "STOP".
- **Escalate immediately, de-escalate after 1 s** (stabilizer), so the alarm doesn't flicker.
- **Sensor offline → assume moving** (fail-safe).
- **Mute 30 s** silences sound and the buzzer only. Vibration and the red STOP panel stay.

---

## Performance

EfficientDet-Lite0 fp16, 640×480 analysis frames, `STRATEGY_KEEP_ONLY_LATEST`, Pixel 10 Pro XL:

| Delegate | FPS | Inference latency |
|---|---|---|
| **CPU** (default) | **25** | **40 ms** |
| GPU | 26 | 53 ms |

**Why CPU is the default:** for a model this small, the cost of moving data to and from the GPU outweighs the compute gain. CPU gives lower latency at the same frame rate. The delegate can be switched at runtime from the HUD. The new detector is created off the main thread, and the old one is closed on the analysis thread.

---

## Hardware

| Part | Role |
|---|---|
| Arduino UNO R4 WiFi | BLE GATT server |
| Modulino Thermo | temperature + humidity (Room mode, cab temperature) |
| Modulino Distance (ToF) | obstacle distance |
| Modulino Movement (IMU) | "machine moving" signal |
| Modulino Buzzer | in-cab alarm / chirp |

All modules are daisy-chained over Qwiic (I²C). Each module has its own I²C address, so the chain order doesn't matter.

| As built | Wiring |
|---|---|
| <img src="docs/screenshots/hardware-photo.jpg" width="320"> | <img src="docs/screenshots/hardware.png" width="520"> |

---

## Build & run

1. Open the project in Android Studio and run the `app` configuration on a phone with BLE.
2. Flash `firmware/safeview_sensor/safeview_sensor.ino` (the `experiments/` sketches are optional module tests) with the Arduino IDE (board: UNO R4 WiFi; libraries: ArduinoBLE, Modulino).
3. In the app: **Home → Connect sensor → SafeView-Sensor**, then choose **Machine** or **Room**.

Unit tests:
```bash
./gradlew testDebugUnitTest
```
| Test | Covers |
|---|---|
| `FillCenterMapperTest` | image → view coordinates (centre crop) |
| `ZonesTest` | zone classification + stabilizer timing |
| `SafetyFusionTest` | worst-source-wins, ToF thresholds, offline fail-safe |
| `AlertLevelTest` | NONE / WARNING / ALARM escalation |
| `SafeViewGattTest` | little-endian parsing, `0xFFFF` = no distance, buzzer bytes |
| `FrameStatsTest` | rolling FPS + latency EMA |
| `ZoneTextTest` | "STOP · Person · 0.4 m" status text |
| `ComfortTest` | temperature/humidity comfort bands |
| `ClimateBucketsTest` | 1-minute averaging + 24 h trim |

---

## Known limitations

- **Climate history is in-memory.** It's lost if Android kills the process. The next step would be a Room database + a foreground service for the BLE link.
- Distance zones are camera-relative heuristics (box size), not calibrated metric depth.
- No OTA firmware update: the UNO R4 doesn't support BLE DFU. That would need an nRF52840-class board.
- Not a certified safety system. It's a learning prototype.

## Roadmap

- [ ] Persistent history (Room DB) + foreground service
- [ ] Chunked "OTA-style" data transfer with CRC and progress
- [ ] Thermal status in the HUD
- [ ] Unit tests for `LimitWatcher` hysteresis and reconnect back-off
- [ ] Instrumented UI tests for the STOP flow
