/*
 * SafeView-Sensor firmware 1.0.1
 * Arduino UNO R4 WiFi + Modulino Thermo, Distance, Movement, Buzzer (Qwiic).
 * BLE GATT server — contract: docs/ble-contract.md (keep in sync with the Android app).
 */
#include <ArduinoBLE.h>
#include <Modulino.h>

// ---------- GATT contract ----------
#define SERVICE_UUID  "5afe0001-8f2a-4c3e-9b1d-6a2e0c7d1f10"
#define TEMP_UUID     "5afe0002-8f2a-4c3e-9b1d-6a2e0c7d1f10"
#define HUM_UUID      "5afe0003-8f2a-4c3e-9b1d-6a2e0c7d1f10"
#define DIST_UUID     "5afe0004-8f2a-4c3e-9b1d-6a2e0c7d1f10"
#define MOTION_UUID   "5afe0005-8f2a-4c3e-9b1d-6a2e0c7d1f10"
#define BUZZER_UUID   "5afe0006-8f2a-4c3e-9b1d-6a2e0c7d1f10"
#define FW_UUID       "5afe0007-8f2a-4c3e-9b1d-6a2e0c7d1f10"

const char*    FW_VERSION      = "1.0.1";
const bool     DEBUG_LOG       = true;  // true = print values to Serial Monitor every 2 s
const uint16_t NO_TARGET       = 0xFFFF;
const uint16_t MAX_RANGE_MM    = 1300;   // VL53L4CD practical range
const uint16_t DIST_DELTA_MM   = 20;     // notify only on real change...
const uint32_t DIST_MAX_GAP_MS = 1000;   // ...or at least once a second
const uint32_t DIST_MIN_GAP_MS = 200;    // ...but max 5 notifications per second (UNO R4 BLE bridge is slow)
const uint32_t ALARM_HOLD_MS   = 2000;   // alarm self-stops unless refreshed (fail-safe)
const uint32_t MOTION_HOLD_MS  = 1500;   // stay "moving" briefly after the last movement
const float    MOTION_THRESH_G = 0.04f;  // deviation from 1 g that counts as movement

enum BuzzerCmd : uint8_t { BUZZ_OFF = 0, BUZZ_BEEP = 1, BUZZ_ALARM = 2, BUZZ_CHIRP = 3 };

BLEService sensorService(SERVICE_UUID);
BLEShortCharacteristic         tempChar  (TEMP_UUID,   BLERead | BLENotify);              // int16, 0.01 °C
BLEUnsignedShortCharacteristic humChar   (HUM_UUID,    BLERead | BLENotify);              // uint16, 0.01 %RH
BLEUnsignedShortCharacteristic distChar  (DIST_UUID,   BLERead | BLENotify);              // uint16, mm
BLEUnsignedCharCharacteristic  motionChar(MOTION_UUID, BLERead | BLENotify);              // 0/1
BLEUnsignedCharCharacteristic  buzzerChar(BUZZER_UUID, BLEWrite | BLEWriteWithoutResponse);
BLEStringCharacteristic        fwChar    (FW_UUID,     BLERead, 16);

// Human-readable names, shown in BLE tools like nRF Connect (0x2901 = User Description)
BLEDescriptor tempDesc  ("2901", "Temperature 0.01C");
BLEDescriptor humDesc   ("2901", "Humidity 0.01%");
BLEDescriptor distDesc  ("2901", "Distance mm");
BLEDescriptor motionDesc("2901", "Motion 0/1");
BLEDescriptor buzzerDesc("2901", "Buzzer 0-3");

ModulinoThermo   thermo;
ModulinoDistance distance;
ModulinoMovement movement;
ModulinoBuzzer   buzzer;

// ---------- state ----------
int16_t  lastSentTemp = INT16_MIN;
uint16_t lastSentHum  = 0xFFFF;
uint32_t lastClimateMs = 0, lastDistReadMs = 0, lastDistSentMs = 0, lastMotionReadMs = 0;
uint16_t lastSentDist = NO_TARGET;
float    motionEma = 0;
uint32_t lastMoveMs = 0;
uint8_t  motionState = 0;

uint8_t  buzzerMode = BUZZ_OFF;
uint32_t alarmUntilMs = 0, nextToneMs = 0;

// ---------- BLE events ----------
void onConnected(BLEDevice central) {
  Serial.print("Connected: "); Serial.println(central.address());
}

void onDisconnected(BLEDevice central) {
  Serial.print("Disconnected: "); Serial.println(central.address());
  buzzerMode = BUZZ_OFF;           // never keep alarming without a phone
  BLE.advertise();                 // be discoverable again
}

void onBuzzerWritten(BLEDevice, BLECharacteristic) {
  uint8_t cmd = buzzerChar.value();
  uint32_t now = millis();
  switch (cmd) {
    case BUZZ_OFF:   buzzerMode = BUZZ_OFF; break;
    case BUZZ_BEEP:  buzzer.tone(2000, 150); buzzerMode = BUZZ_OFF; break;
    case BUZZ_CHIRP: buzzer.tone(1500, 60);  buzzerMode = BUZZ_OFF; break;
    case BUZZ_ALARM: buzzerMode = BUZZ_ALARM; alarmUntilMs = now + ALARM_HOLD_MS; break;
    default: break;                // unknown command: ignore
  }
}

// ---------- sensors ----------
void readClimate() {
  int16_t  t = (int16_t)  lroundf(thermo.getTemperature() * 100.0f);
  uint16_t h = (uint16_t) lroundf(thermo.getHumidity()    * 100.0f);
  // Only send when the value changed: less radio traffic = more stable link
  if (t != lastSentTemp) { tempChar.writeValue(t); lastSentTemp = t; }
  if (h != lastSentHum)  { humChar.writeValue(h);  lastSentHum  = h; }

  if (DEBUG_LOG) {
    Serial.print("T="); Serial.print(t / 100.0);
    Serial.print(" H="); Serial.print(h / 100.0);
    Serial.print(" D="); Serial.print(lastSentDist == NO_TARGET ? -1 : (int) lastSentDist);
    Serial.print(" M="); Serial.println(motionState);
  }
}

void readDistance(uint32_t now) {
  if (!distance.available()) return;
  if (now - lastDistSentMs < DIST_MIN_GAP_MS) return;   // rate limit
  int mm = (int) distance.get();
  uint16_t value = (mm <= 0 || mm > MAX_RANGE_MM) ? NO_TARGET : (uint16_t) mm;

  bool changed = abs((int) value - (int) lastSentDist) >= DIST_DELTA_MM
              || (value == NO_TARGET) != (lastSentDist == NO_TARGET);
  if (changed || now - lastDistSentMs >= DIST_MAX_GAP_MS) {
    distChar.writeValue(value);
    lastSentDist = value;
    lastDistSentMs = now;
  }
}

void readMotion(uint32_t now) {
  movement.update();
  float x = movement.getX(), y = movement.getY(), z = movement.getZ();   // acceleration in g
  float deviation = fabsf(sqrtf(x * x + y * y + z * z) - 1.0f);          // at rest ~ 1 g, any tilt
  motionEma = 0.8f * motionEma + 0.2f * deviation;                        // smooth out noise
  if (motionEma > MOTION_THRESH_G) lastMoveMs = now;

  uint8_t state = (now - lastMoveMs < MOTION_HOLD_MS) ? 1 : 0;
  if (state != motionState) {
    motionState = state;
    motionChar.writeValue(state);
  }
}

void runBuzzer(uint32_t now) {
  if (buzzerMode != BUZZ_ALARM) return;
  if (now > alarmUntilMs) { buzzerMode = BUZZ_OFF; return; }   // not refreshed -> stop
  if (now >= nextToneMs) {
    buzzer.tone(2800, 200);
    nextToneMs = now + 400;                                     // beep-beep-beep
  }
}

// ---------- setup / loop ----------
void setup() {
  Serial.begin(115200);
  pinMode(LED_BUILTIN, OUTPUT);

  Modulino.begin();                // Qwiic bus (Wire1 on UNO R4 WiFi)
  thermo.begin();
  distance.begin();
  movement.begin();
  buzzer.begin();

  if (!BLE.begin()) {
    Serial.println("BLE init failed — update the radio firmware (Tools > Firmware Updater)");
    while (true) { digitalWrite(LED_BUILTIN, !digitalRead(LED_BUILTIN)); delay(150); }
  }

  BLE.setLocalName("SafeView-Sensor");
  BLE.setDeviceName("SafeView-Sensor");
  BLE.setAdvertisedService(sensorService);

  tempChar.addDescriptor(tempDesc);
  humChar.addDescriptor(humDesc);
  distChar.addDescriptor(distDesc);
  motionChar.addDescriptor(motionDesc);
  buzzerChar.addDescriptor(buzzerDesc);

  sensorService.addCharacteristic(tempChar);
  sensorService.addCharacteristic(humChar);
  sensorService.addCharacteristic(distChar);
  sensorService.addCharacteristic(motionChar);
  sensorService.addCharacteristic(buzzerChar);
  sensorService.addCharacteristic(fwChar);
  BLE.addService(sensorService);

  tempChar.writeValue((int16_t) 0);
  humChar.writeValue((uint16_t) 0);
  distChar.writeValue(NO_TARGET);
  motionChar.writeValue((uint8_t) 0);
  fwChar.writeValue(FW_VERSION);

  BLE.setEventHandler(BLEConnected, onConnected);
  BLE.setEventHandler(BLEDisconnected, onDisconnected);
  buzzerChar.setEventHandler(BLEWritten, onBuzzerWritten);

  BLE.advertise();
  buzzer.tone(1500, 60);           // startup chirp: firmware is alive
  Serial.println("SafeView-Sensor advertising");
}

void loop() {
  BLE.poll();                      // runs BLE events (connect, writes) — keep loop non-blocking
  uint32_t now = millis();

  // Sensor reads take time on the I2C bus: poll BLE between them so the link never starves
  if (now - lastClimateMs    >= 2000) { lastClimateMs    = now; readClimate();     BLE.poll(); }
  if (now - lastDistReadMs   >= 200)  { lastDistReadMs   = now; readDistance(now); BLE.poll(); }
  if (now - lastMotionReadMs >= 100)  { lastMotionReadMs = now; readMotion(now);   BLE.poll(); }
  runBuzzer(now);

  digitalWrite(LED_BUILTIN, BLE.connected() ? HIGH : LOW);   // LED on = phone connected
}