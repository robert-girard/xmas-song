# Xmas Button

Xmas Button is a physical ESP32 button and Android companion app. The project aims for one press on the board's BOOT button to start or pause a bundled Christmas song on a connected, ready Android phone, including with the screen off. The playlist is local, so playback works offline.

## Components

- [`firmware/`](firmware/README.md) — C firmware built with ESP-IDF 6.1.1, NimBLE, and Espressif Button 4.2.3.
- [`app/`](app/README.md) — Flutter/Dart setup UI and a Kotlin Android foreground service. The service owns Android BLE GATT and `MediaPlayer` playback; `permission_handler` manages the app's runtime permission flow.
- [`PROTOCOL.md`](PROTOCOL.md) — the custom BLE service, notify-only command characteristic, and command bytes.

Open [`xmas-song.code-workspace`](xmas-song.code-workspace) to work with the app and firmware roots together.
