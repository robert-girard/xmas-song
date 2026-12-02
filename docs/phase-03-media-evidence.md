# Phase 3 media acceptance evidence

## Acceptance status

Samsung Android 9 validation passed. Its installed base APK was rehashed and matched the inspected candidate. Robert confirmed on 2026-12-02 that an Android 13 or newer phone is currently unavailable.

## Acceptance APK

| Item | Evidence |
|---|---|
| Source | Clean committed checkout at `e9ef9ec5f31b395d8546492e6faf6f81109c6936` |
| Build | Flutter 3.50.1, arm64 release, build number 2, Gradle limited to one worker |
| Build output | `app/build/app/outputs/flutter-apk/app-release.apk`, with a local acceptance copy in `/tmp/xmas-phase03-install.fGs8cj/xmas-button-phase03-arm64.apk` |
| Package | `org.xmasbutton.phase01.xmas_button`, version 0.1.0, version code 2 |
| Platform | min SDK 28, target SDK 36, `arm64-v8a` |
| Signature | `apksigner verify --print-certs` passed with the configured Android Debug certificate |
| Signer SHA-256 | `284dff5db8bfbaad0067782df7bd2e9a6882455d3c2154003e05305e73aae071` |
| APK SHA-256 | `21a33190d27c2f788e9bee1ae2f0e310db05e709141948c22e3f60c85c339fc4` |
| Manifest | Non-exported ReadinessService, connectedDevice and mediaPlayback service types and permissions, no INTERNET or POST_NOTIFICATIONS declaration |
| Offline audio | Release resources include `raw/track_01` and `raw/track_02` |

## Samsung Android 9 / API 28

Samsung SM-G955W. The previous version code 1 APK had the same signer. `adb install -r` succeeded and preserved app data. The pulled installed base APK is byte-for-byte identical to the candidate and has the same SHA-256. ADB confirmed version code 2 and Bluetooth enabled. The display was locked after launch, with human interaction pending.

## Device scenarios

| Scenario | Samsung API 28 | Android 13+ |
|---|---|---|
| Ready status and full ordered song list with accessible selection | PASS — Ready, full list in bundled order, and visual highlight observed. Selected semantics passed in Flutter tests. | NOT RUN |
| Song selection while paused cues that song silently until Play | PASS — selected Jingle Bells after pausing Deck the Halls. The session stayed inactive until app Play, which started Jingle Bells at position zero. Deck the Halls was also visibly cued while paused. Android logged the locked short press and Robert confirmed the song started from the beginning. | NOT RUN |
| Active song selection changes playback and the current title | PASS — tapping Deck the Halls while Jingle Bells played published Deck the Halls at position zero in the active session. | NOT RUN |
| Notification shows the correct title, Pause and Next while playing | PASS — compact card showed Deck the Halls, Pause and Next. | NOT RUN |
| Lock screen shows the correct title, Pause and Next while playing | PASS — Samsung showed Deck the Halls, Pause and Next. Its lock-screen layout also drew Previous although the app advertised only Pause and Next. Tapping Previous left the title, playback state and update time unchanged. | NOT RUN |
| App, button and system actions keep the visible title and state synchronized | PASS — Play published Deck the Halls, and notification Next changed Jingle Bells to Deck the Halls. On the locked Samsung, BOOT play and resume published Jingle Bells, and a double press logged 0x02 and published Deck the Halls from position zero. Robert confirmed the switch. | NOT RUN |
| Pause hides media controls; locked short press resumes the same track and position | PASS — tapping Pause on the Samsung lock screen removed the media session and returned to readiness. BOOT resumed Jingle Bells at the reported 18,062 ms playback position, and Robert confirmed it resumed where paused. | NOT RUN |
| App Stop and long press hide media controls and reset to Jingle Bells | PASS — locked long press logged 0x04 and Robert confirmed playback stopped, then a short press started Jingle Bells. In-app Stop from Deck the Halls removed the media session, returned to readiness, and highlighted Jingle Bells. | NOT RUN |
| Final track completion hides media controls and resets to Jingle Bells | PASS — after final-track playback ended, the app media session and lock-screen player were absent. Robert confirmed a locked BOOT press started Jingle Bells. Android logged short-press command delivery. | NOT RUN |
| BLE remains available after the media player hides | PASS — a locked BOOT press restarted Jingle Bells after final completion. Pause and Stop have separate checks above. | NOT RUN |

On the Samsung, setup logged successful CCCD subscription. The readiness foreground notification (ID 42) stayed active at idle and returned after playback. During confirmed playback the app used media notification ID 43. Tests were run on 2026-12-02 local host date. Robert confirmed hearing Jingle Bells after the locked short press. Android logged multiple short presses during hardware testing. Lock-screen Pause and locked BOOT resume also passed. Locked Next and Stop passed with corresponding commands in the Android log. In-app Stop passed. A final locked BOOT press started Deck the Halls from its beginning after it was selected while paused. Android 13+ cases are NOT RUN because a compatible physical device is currently unavailable. Continuity with the existing ESP32 firmware remains part of physical acceptance. BG-02 remains pending until the required observations pass.
