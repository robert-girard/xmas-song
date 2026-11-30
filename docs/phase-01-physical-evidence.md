# Phase 1 Physical Acceptance Evidence

**Reported:** 2026-11-26. The physical run's exact date/time and any capture reference were not supplied.
**Architecture verdict:** **CONFIRMED**, using the user's explicitly accepted estimate in place of the planned synchronized timing record.

## Current final-release run

| Item | Identity / result |
|---|---|
| Phone | Samsung SM-G955W, Android 9 / API 28, `arm64-v8a` |
| App | `org.xmasbutton.phase01.xmas_button`; release APK `app/build/app/outputs/flutter-apk/app-release.apk`; SHA-256 `bd56175537db60cd24a94c4d906f32d5277abdb70c24ebea715538c0bda9c598` |
| Release package inspection | Compile/target SDK 36, minimum SDK 28; no `INTERNET`; one non-exported `ReadinessService` with `connectedDevice` and `mediaPlayback` foreground types. Both packaged Oggs, the rights document, and the green-present Flutter asset matched their source hashes. |
| Firmware | Unchanged 01-01 image from commit `d3057bb`; `firmware/build/xmas_button.bin` SHA-256 `9e46af2a1c8af4cb477570ab6ab15001b86fa39f30d5f6c384a9829c0aad104a`. No rebuild or reflash was needed. |
| Hardware | The acceptance board is the previously identified KeeYees ESP32-D0WDQ6 revision 1.0. BOOT-to-active-low-GPIO0 wiring and released-BOOT startup were verified during 01-01; a separate current-run wiring capture was not supplied. |

The user confirmed the listed permission-recovery check. The user also confirmed one physical BOOT press after the stated 30-second locked/offline interval and that both bundled tracks were audible with the display off. When asked about the green-present release's first-audible timing and method, the user estimated it was “near instant, under one second,” then explicitly chose: “Close using my estimate.” The recorded timing is therefore **user-estimated `<1,000 ms`**, not a measured elapsed time.

The timing endpoint was described as physical actuation to first audible note. The timing method, exact milliseconds, sample count beyond the reported press, and measurement uncertainty were not supplied. No synchronized audio/video or C920 recording is available. The exact permission prompt/denial/retry/settings sequence and current-release native CCCD/Prepared log were also not supplied. ADB reported no connected device when this record was prepared, so no current-run handset logs were available to add.

### Packaged playlist identity

- Track 01: “Jingle Bells,” packaged as `track_01.ogg`; SHA-256 `9cef62c273dce5f05c8eacc8ddd6b6ba49544f90da29f284708074014d115599`.
- Track 02: “Deck the Halls,” packaged as `track_02.ogg`; SHA-256 `197a340753f5584b94b02485e644e5877edf28309edc6166eaf6aa4a7162a174`.
- Rights and exact recording provenance: [`app/assets/AUDIO-LICENSES.md`](../app/assets/AUDIO-LICENSES.md). The APK payload hashes matched both packaged source files.

## Earlier direct smoke evidence — Plan 01-01

These results are historical support and are not represented as current-release logs. On the same verified board and unchanged firmware image, the 01-01 serial capture recorded normal released-BOOT startup, GATT registration, and advertising. The isolated `.smoke` app logs recorded discovery of **Xmas Button**, service UUID `55f93b80-da2b-42f4-bad6-a4ec40e3ea7c`, subscription to characteristic UUID `2206a557-99b7-4176-98f4-d066c053335e`, successful CCCD setup, silent `MediaPlayer` preparation, and a later `0x01` command. The 01-01 user-observed offline smoke used the earlier one-track package, played while unlocked and locked for more than 30 seconds, and paused on a second press. See [01-01-SUMMARY.md](../.planning/phases/01-one-press-locked-playback-spike/01-01-SUMMARY.md).

That earlier smoke establishes the board/protocol/service path for the same firmware and architecture, but it does not establish current-release permission transitions, current-run CCCD/Prepared telemetry, or final two-track audible timing.

## Outcome and evidence limit

The selected single-service architecture is **CONFIRMED** for this Phase 1 decision based on the historical direct subscription smoke and the user's firsthand confirmation of the final-release permission-recovery, locked/offline press, and screen-off playlist checks. The user-approved estimate places the first audible onset below the approximately one-second target. This conclusion is qualitative: it has no instrument-derived precision or quantified uncertainty, and should not be cited as a synchronized latency measurement. No architecture revision was reported or required by the accepted outcome.

`PROTOCOL.md` remains the canonical service/characteristic and command contract. The evidence intentionally excludes device serials, BLE addresses, account data, raw logs, and personal capture data.
