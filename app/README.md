# Android companion app

The app provides setup and readiness UI for the Xmas Button. Its Android foreground service owns BLE scanning/GATT and local `MediaPlayer` playback so a connected button can start or pause the bundled playlist while the phone is locked. Playback assets and their rights records are bundled with the app; playback does not require network access.

## Requirements and one-time setup

- Flutter 3.50.1 stable with Dart 3.14.0 (the SDK constraint is `^3.14.0`). Keep the Flutter SDK's `bin` directory on `PATH`.
- Android SDK Platform 36, its compatible Build Tools selected by Android Gradle Plugin 9.3.1, and JDK 17 for the Android Gradle build.
- Android NDK 28.2.13676358, selected through Flutter's `flutter.ndkVersion` used by this project.
- Android Gradle Plugin 9.3.1, Kotlin Gradle plugin 2.4.20, and Gradle 9.5 are declared by the project. Flutter provisions the Gradle wrapper scripts and JAR. The tracked wrapper properties select Gradle 9.5.
- Dart dependencies are declared in `pubspec.yaml` and locked in `pubspec.lock`. The direct runtime package is `permission_handler` 13.0.2 (with `permission_handler_android` 13.0.1 locked by the dependency override).
- Physical BLE use requires an Android 9 / API 28 or newer phone with Bluetooth Low Energy. The app requests runtime permission through its setup UI.

## Build

From this directory, resolve the locked Dart packages and build the arm64 release APK:

```sh
flutter pub get
flutter build apk --release --target-platform android-arm64
```

The artifact is `build/app/outputs/flutter-apk/app-release.apk` relative to this directory.

**Signing:** the release build currently uses the local Android debug signing key for internal testing.
