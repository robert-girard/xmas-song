# Xmas Button

Xmas Button is a physical ESP32 button and Android companion app. The project aims for one press on the board's BOOT button to start or pause a bundled Christmas song on a connected, ready Android phone, including with the screen off. The playlist is local, so playback works offline.

## Components

- [`firmware/`](firmware/README.md) — C firmware built with ESP-IDF 6.1.1, NimBLE, and Espressif Button 4.2.3.
- [`app/`](app/README.md) — Flutter/Dart setup UI and a Kotlin Android foreground service. The service owns Android BLE GATT and `MediaPlayer` playback; `permission_handler` manages the app's runtime permission flow.
- [`PROTOCOL.md`](PROTOCOL.md) — the custom BLE service, notify-only command characteristic, and command bytes.

Open [`xmas-song.code-workspace`](xmas-song.code-workspace) to work with the app and firmware roots together.

## CI prereleases

After both builds and their tests pass on `main`, CI publishes the ESP32 application image and Android ARM64 APK together on the [Releases page](https://github.com/robert-girard/xmas-song/releases). Each prerelease is tagged `main-<run number>` and points to the commit that was built.

Set the firmware base version in [`firmware/version.txt`](firmware/version.txt) and the Android base version in [`app/pubspec.yaml`](app/pubspec.yaml). CI adds `-dev.<run number>` to each base version and uses the run number as the Android version code. The APK uses debug signing. Installing a later build over an existing installation requires the same signing key.

PRs run the build and test checks without uploading binaries. On `main`, CI deletes the temporary handoff artifacts after the publishing job finishes, including on failure when cleanup can run. Artifacts expire after one day if cleanup cannot finish. To retry a failed publication, rerun all jobs so both binaries are rebuilt.
