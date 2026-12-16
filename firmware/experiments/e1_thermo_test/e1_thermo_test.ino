/*
 * Experiment 1 — Thermo only
 * Prints temperature and humidity to Serial Monitor (115200) once per second.
 * Wiring: Arduino UNO R4 WiFi --Qwiic--> Modulino Thermo
 */
#include <Modulino.h>

ModulinoThermo thermo;

void setup() {
  Serial.begin(115200);   // like Log.d — output goes to Serial Monitor
  Modulino.begin();       // start the Qwiic bus (Wire1 on UNO R4 WiFi)
  thermo.begin();
}

void loop() {
  Serial.print("Temp: ");
  Serial.print(thermo.getTemperature());
  Serial.print(" °C   Humidity: ");
  Serial.print(thermo.getHumidity());
  Serial.println(" %");
  delay(1000);            // once per second
}
