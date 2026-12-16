# SafeView BLE contract

The agreement between the **SafeView-Sensor firmware** (`firmware/safeview_sensor/`) and the **Android app** (`dev.pratik.safeview.ble`).
Both sides must match this file exactly. Change it here first, then update the firmware and the app together.

- Contract version: **1.0**
- Firmware version: **1.0.0**
- Device name (advertised): **`SafeView-Sensor`**
- Hardware: Arduino UNO R4 WiFi + Modulino Thermo, Distance, Movement, Buzzer (Qwiic)

## Service

| Name | UUID |
|---|---|
| SafeView Sensor Service | `5afe0001-8f2a-4c3e-9b1d-6a2e0c7d1f10` |

The service UUID is included in the advertising packet, so the app can scan with a filter on it.

## Characteristics

All multi-byte values are **little-endian**.

| Name | UUID | Properties | Type | Unit / scale | Example |
|---|---|---|---|---|---|
| Temperature | `5afe0002-8f2a-4c3e-9b1d-6a2e0c7d1f10` | Read, Notify | `int16` | 0.01 °C | `5C 08` = 2140 → 21.40 °C |
| Humidity | `5afe0003-8f2a-4c3e-9b1d-6a2e0c7d1f10` | Read, Notify | `uint16` | 0.01 %RH | `D8 0E` = 3800 → 38.00 % |
| Distance | `5afe0004-8f2a-4c3e-9b1d-6a2e0c7d1f10` | Read, Notify | `uint16` | mm | `B0 04` = 1200 → 1.20 m |
| Motion | `5afe0005-8f2a-4c3e-9b1d-6a2e0c7d1f10` | Read, Notify | `uint8` | state | `00` still, `01` moving |
| Buzzer | `5afe0006-8f2a-4c3e-9b1d-6a2e0c7d1f10` | Write, Write without response | `uint8` | command | see below |
| Firmware | `5afe0007-8f2a-4c3e-9b1d-6a2e0c7d1f10` | Read | UTF-8 string (≤16 bytes) | — | `1.0.0` |

Each characteristic has a User Description descriptor (`0x2901`), so BLE tools such as nRF Connect show a readable name.

### Special values

| Characteristic | Value | Meaning |
|---|---|---|
| Distance | `0xFFFF` (`FF FF`) | Nothing in range (no target, or farther than ~1.3 m) |
| Temperature / Humidity | `0` right after connect | No reading yet (first reading within 2 s) |

### Buzzer commands

| Value | Name | Behaviour |
|---|---|---|
| `0x00` | OFF | Stops the alarm immediately |
| `0x01` | BEEP | One short beep (2 kHz, 150 ms) |
| `0x02` | ALARM | Repeating beep (2.8 kHz, 200 ms on / 200 ms off). **Stops by itself after 2 s unless the app sends `0x02` again** |
| `0x03` | CHIRP | Short confirmation chirp (1.5 kHz, 60 ms) |
| other | — | Ignored |

## Timing and update rules

| Data | Sensor read rate | When a notification is sent |
|---|---|---|
| Temperature, Humidity | every 2 s | every 2 s |
| Distance | every 100 ms (10 Hz) | when the value changes by ≥ 20 mm, when it switches to/from `0xFFFF`, or at least once per second |
| Motion | every 50 ms (20 Hz) | only when the state changes (still ↔ moving) |

- **Motion** is `1` while acceleration deviates from 1 g by more than ~0.04 g (smoothed), and stays `1` for 1.5 s after the last movement.
- **Distance** sensor range is about **1.3 m**. Use it as a close-range confirmation, not a long-range sensor.

## Safety rules

1. **Alarm heartbeat (fail-safe):** while the app is in the RED zone it must re-send `ALARM (0x02)` at least once per second. If the app crashes, freezes or loses the link, the buzzer stops within 2 s instead of sounding forever.
2. **On disconnect** the firmware stops the buzzer and starts advertising again.
3. **Camera safety never depends on BLE.** If the sensor is missing or disconnected, the app keeps warning from the camera alone and shows the sensor as offline.

## Android side (`dev.pratik.safeview.ble`)

| Rule | Detail |
|---|---|
| Scan | Filter on the service UUID; show the device name and RSSI |
| Subscribe | Enable notifications (write `0x2902` CCCD) on Temperature, Humidity, Distance, Motion, **one at a time** (Android allows only one GATT operation in flight) |
| Decode | `ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)`; temperature `getShort() / 100.0`, humidity `(getShort().toInt() and 0xFFFF) / 100.0`, distance `getShort().toInt() and 0xFFFF` |
| Write buzzer | Write without response for the alarm heartbeat; write with response for one-off commands |
| Reconnect | Auto-reconnect with back-off after an unexpected disconnect |

## Testing without the app

Use **nRF Connect for Mobile** (Nordic):

1. Scan → `SafeView-Sensor` → Connect (the board's LED turns on).
2. Open service `5afe0001…` and enable notify on characteristics `…0002` to `…0005`.
3. Write `01` to Buzzer for one beep, or `02` for an alarm that stops by itself after 2 s.

## Change log

| Version | Date | Change |
|---|---|---|
| 1.0 | 2026-12-16 | First version: temperature, humidity, distance, motion, buzzer, firmware version |
