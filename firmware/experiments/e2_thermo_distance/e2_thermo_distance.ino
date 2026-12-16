/*
 * Experiment 2 — Thermo + Distance
 * Prints temperature, humidity and distance (mm) to Serial Monitor (115200).
 * Distance: 0 = nothing in range, "-" = no new measurement ready yet.
 * Wiring: Arduino --> Thermo --> Distance (Qwiic chain)
 */
#include <Modulino.h>

ModulinoThermo thermo;
ModulinoDistance distance;

void setup() {
  Serial.begin(115200);
  Modulino.begin();
  thermo.begin();
  distance.begin();
}

void loop() {
  Serial.print("Temp: ");
  Serial.print(thermo.getTemperature());
  Serial.print(" °C   Humidity: ");
  Serial.print(thermo.getHumidity());
  Serial.print(" %   Distance: ");

  if (distance.available()) {          // a new measurement is ready
    Serial.print(distance.get());
    Serial.println(" mm");
  } else {
    Serial.println("-");
  }
  delay(500);
}
