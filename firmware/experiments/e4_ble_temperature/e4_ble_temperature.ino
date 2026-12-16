/*
 * Experiment 4 — First Bluetooth: temperature only
 * Advertises as "SafeView-Sensor" and sends the temperature every 2 s
 * as int16 hundredths of a degree (24.47 °C -> 2447), little-endian.
 * Test with nRF Connect: Connect -> service 5afe0001... -> enable notify on 5afe0002...
 */
#include <ArduinoBLE.h>
#include <Modulino.h>

// A "service" (a group) with one "characteristic" (one value), each with a unique ID
BLEService sensorService("5afe0001-8f2a-4c3e-9b1d-6a2e0c7d1f10");
BLEShortCharacteristic tempChar("5afe0002-8f2a-4c3e-9b1d-6a2e0c7d1f10",
                                BLERead | BLENotify);   // phone can read it AND get updates pushed

ModulinoThermo thermo;
unsigned long lastSendMs = 0;

void setup() {
  Serial.begin(115200);
  Modulino.begin();
  thermo.begin();

  // Start Bluetooth
  if (!BLE.begin()) {
    Serial.println("BLE failed — run Tools > Firmware Updater");
    while (true);
  }

  // Build the "menu" the phone will see
  BLE.setLocalName("SafeView-Sensor");         // name shown when the phone scans
  BLE.setAdvertisedService(sensorService);
  sensorService.addCharacteristic(tempChar);
  BLE.addService(sensorService);
  tempChar.writeValue((int16_t) 0);

  // Start "shouting" so phones can find us
  BLE.advertise();
  Serial.println("Advertising as SafeView-Sensor...");
}

void loop() {
  BLE.poll();                                   // let Bluetooth do its work (keep loop fast, no delay!)

  if (millis() - lastSendMs >= 2000) {          // every 2 seconds
    lastSendMs = millis();
    float t = thermo.getTemperature();          // e.g. 24.47
    int16_t value = (int16_t) lroundf(t * 100); // send as 2447 (whole number, 2 bytes)
    tempChar.writeValue(value);                 // updates the value + notifies the phone
    Serial.print("Sent: "); Serial.println(value);
  }
}
