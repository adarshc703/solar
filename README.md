# SolarMiuix

Native Android solar-panel monitor built with Kotlin, Jetpack Compose and Miuix UI.

## Features
- HyperOS-inspired Miuix dark interface.
- Live voltage, current, calculated power and energy.
- ESP32 Wi-Fi HTTP polling with configurable URL and endpoint.
- Manual refresh, connection state and error reporting.
- In-memory power trend and up to three panel display slots.
- Analytics and sensor/API settings.

## ESP32 API
Default request: `GET http://192.168.4.1/api/readings`

Example response:
```json
{"voltage":12.4,"current":1.2,"power":14.88,"energy_wh":32.1}
```
Required: voltage and current. Power and energy_wh are optional; power is calculated as voltage × current if omitted. Accepted aliases: voltage_v/v, current_a/a, power_w/w, energy/wh.

## Build
Open this project in Android Studio with JDK 17 and Android SDK 36, sync Gradle, then Build > Build APK(s). GitHub Actions also builds a debug APK on pushes to main and uploads it as the `SolarMiuix-debug-apk` artifact.

## Hardware note
The app reads values supplied by ESP32 firmware; it does not calibrate the voltage divider/current sensor. Confirm sensor scaling against a multimeter before relying on measurements. Low output alone cannot prove dust accumulation; shading, wiring, panel angle and sensor faults can also reduce readings.


Latest CI configuration uses the runner's installed Android command-line tools and builds a debug APK on pushes to `main`.
