#include <Arduino.h>

#include "BluetoothSerial.h"

BluetoothSerial SerialBT;

const int GSR_PIN = 34; // A0
unsigned long lastSent = 0;
const unsigned long interval = 100; // 100ms = 10Hz sampling

void setup() {
  Serial.begin(115200);
  SerialBT.begin("ESP32-GSR_1"); // Bluetooth device name
  pinMode(GSR_PIN, INPUT);
  Serial.println("GSR Sensor Bluetooth Started");
}

void loop() {
  unsigned long now = millis();
  if (now - lastSent >= interval) {
    int gsrValue = analogRead(GSR_PIN);
    unsigned long timestamp = millis();
    
    String data = String(timestamp) + "," + String(gsrValue);
    SerialBT.println(data); // Send over Bluetooth
    Serial.println(data);   // Optional: debug via USB

    lastSent = now;
  }
}