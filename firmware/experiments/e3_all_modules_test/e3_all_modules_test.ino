/*
 * Experiment 3 — All four modules
 * Prints temperature, humidity, distance and acceleration to Serial Monitor (115200),
 * and beeps when something is closer than 10 cm (first hardware "danger zone").
 * Wiring: Arduino --> Movement --> Buzzer --> Distance --> Thermo (any order works)
 */
#include <Modulino.h>

ModulinoThermo thermo;
ModulinoDistance distance;
ModulinoMovement movement;
ModulinoBuzzer buzzer;

float lastDistance = 0;                 // latest reading (read ONCE per loop, then reuse)

void setup() {
  Serial.begin(115200);
  Modulino.begin();
  thermo.begin();
  distance.begin();
  movement.begin();
  buzzer.begin();
  buzzer.tone(1500, 150);               // beep = all modules started
}

void loop() {
  Serial.print("Temp: ");     Serial.print(thermo.getTemperature());
  Serial.print(" °C  Hum: "); Serial.print(thermo.getHumidity());

  if (distance.available()) {           // only read when a NEW measurement is ready
    lastDistance = distance.get();
  }
  Serial.print(" %  Dist: "); Serial.print(lastDistance); Serial.print(" mm");

  movement.update();
  Serial.print("  Accel X/Y/Z: ");
  Serial.print(movement.getX()); Serial.print(" / ");
  Serial.print(movement.getY()); Serial.print(" / ");
  Serial.println(movement.getZ());      // ~1.0 total when still (gravity)

  // Beep when something is closer than 10 cm (0 = nothing in range)
  if (lastDistance > 0 && lastDistance < 100) {
    buzzer.tone(2500, 100);
  }

  delay(300);
}
