# Phase 2 Physical Acceptance Evidence

**Status:** USER-VERIFIED PASS WITH EVIDENCE LIMITATIONS.
**Reported:** 2026-11-30. Exact physical-run date/time and synchronized capture reference were not supplied. Device clock timestamps are omitted.

## Staged current-release run

| Item | Identity / result |
|---|---|
| Board | KeeYees ESP32-D0WDQ6 revision 1.0; chip-ID check confirmed ESP32-D0WDQ6 v1.0 at 40 MHz. Phase 1 verified BOOT is active-low GPIO0 on this board. |
| Phone | Samsung SM-G955W, Android 9 / API 28, `arm64-v8a`. |
| App | `org.xmasbutton.phase01.xmas_button`; release APK `app/build/app/outputs/flutter-apk/app-release.apk`; SHA-256 `8216fc0052430012f687d0e88cd2881fee928c9b0753a9a1ce17bca47b7fef8c`. |
| Installed APK identity | Installed with `adb install -r`. A read-only pull of the installed base APK had the same SHA-256 as the inspected release APK. APK signer certificate SHA-256: `284dff5db8bfbaad0067782df7bd2e9a6882455d3c2154003e05305e73aae071`, matching the preserved Phase 1 APK and pre-update installed package. |
| Existing package data | Package ID and data directory `/data/user/0/org.xmasbutton.phase01.xmas_button` stayed the same; `firstInstallTime` stayed unchanged. `ACCESS_FINE_LOCATION` was granted before and after the update. No clear-data or uninstall was performed. |
| Release inspection | `arm64-v8a`; minimum SDK 28; compile/target SDK 36; Bluetooth declarations present; no `android.permission.INTERNET`; `ReadinessService` is non-exported and declares `connectedDevice` plus `mediaPlayback`. |
| Firmware | `firmware/build/xmas_button.bin`; SHA-256 `167ba1a602a3797275407341f878cc0166510e6d62c181eecbab56d8fe147f45`. Flashed from the existing generated ESP-IDF `flash_args`; esptool reported hash verification success for bootloader, partition table, and application image. No erase or rebuild was performed. |

The app package contained the two raw resources in its resource table. Packaged payload hashes matched source files: `track_01.ogg` `9cef62c273dce5f05c8eacc8ddd6b6ba49544f90da29f284708074014d115599`; `track_02.ogg` `197a340753f5584b94b02485e644e5877edf28309edc616e6af6aa4a7162a174`. The embedded `AUDIO-LICENSES.md` matched its source hash `aa3ec2844f0829912db3617253af47389aba5cf71f40c41fb521395fe6c933b8`. Exact recording provenance is documented in [`app/assets/AUDIO-LICENSES.md`](../app/assets/AUDIO-LICENSES.md).

## Current-run connection and gesture observations

The user reported that the phone was connected and that the double press worked. The user also reported that the single press was “still immediate.” No numeric actuation-to-audible interval, timing instrument, sample count, or latency method was provided; this is a qualitative report, not a measured timing result.

After receiving the requested checklist covering a 30-second locked-screen short press, active Next and wrap, pause, silent Next, and subsequent play, the user replied “confirmed.” These checks are recorded as user-confirmed at checklist level. The individual event sequence, selected track at each step, and exact one-command/one-action counts were not supplied, so the logs cannot be joined to every individual physical gesture.

After a targeted hold of approximately two seconds, the user reported: “done. stop works to reset the list.” Scoped `XmasReadiness` logs from the staged release include foreground-service promotion, recognition of the expected service UUID `55f93b80-da2b-42f4-bad6-a4ec40e3ea7c`, successful CCCD setup, and handled command bytes `0x01`, `0x02`, and `0x04`. Multiple separate `0x04` records support that Stop commands were handled, but the available summary does not establish a one-to-one mapping between every physical hold and log record. Ordered `0x01` records support playback start/restart; they do not independently identify which gesture or natural-completion boundary produced each event. No raw device addresses, serials, timestamps, or log dump are included here.

After the request to complete the full locked/offline natural progression, the user replied “verified.” The user-confirmed sequence was Jingle Bells reaching its natural end and advancing to Deck the Halls, Deck the Halls reaching its natural end and stopping with the first track cued, then one short press restarting Jingle Bells. This is firsthand user verification; no synchronized audio capture or per-transition elapsed time was supplied.

Read-only Android observations showed Wi-Fi off, mobile data off, and Bluetooth on; a later observation showed Dozing with the display off. The user confirmed the locked-screen test set, including the 30-second wait. The exact radio/display state at each individual gesture was not synchronized to the command logs.

The configured single/double interval is 180 ms and long-press threshold is 1,500 ms. The user’s approximately two-second hold exceeded that threshold. No exact timing of the single or double gesture was measured.

### Reported checks and evidence limits

| Check | Current record |
|---|---|
| Connected/subscribed session | User reported connected; scoped logs record service discovery and CCCD success. |
| Short press | User reported it was still immediate; no numeric or instrumented latency. User confirmed the locked-screen short-press checklist, but exact per-press action counts were not captured. |
| Double press / Next | User reported the double press works. Active Next and wrap were included in the user-confirmed checklist; no per-event count or synchronized track-state capture was supplied. |
| Paused/idle Next and subsequent play | Included in the user-confirmed checklist; details were not itemized or synchronized to logs. |
| Long press / Stop | User reported a targeted approximately two-second hold and that Stop reset the list. Logs contain multiple separated handled `0x04` commands; exact per-gesture mapping is unavailable. |
| Non-final natural completion | User verified Jingle Bells completed naturally and Deck the Halls began next while locked/offline. |
| Final-track completion and cue-first behavior | User verified Deck the Halls completed naturally, playback stopped with the first track cued, and a subsequent short press restarted Jingle Bells. |
| Unsubscribe/reconnect queued-command invalidation | Not physically exercised; optional in the plan. |

Plan 02-01’s production JVM suite passed 11 tests, including malformed/retired command no-ops, stale-session handling, callback cancellation, and natural-completion transitions. The user separately verified the natural-completion behavior on the staged physical setup. The reconnect queued-command edge was not physically exercised during this acceptance run.

## Current outcome

**User-verified pass for this plan, with limitations recorded.** The exact inspected release APK and firmware image were staged and identified, app data/permission continuity was checked, and the user verified the locked/offline gesture and ordered two-track behavior, including natural completion and restart at track one. The available evidence lacks synchronized event-to-command counts and a measured first-audible interval, so this record does not claim instrumented one-to-one telemetry or a numeric latency result. The optional unsubscribe/reconnect queued-command edge was not physically exercised; automated Plan 02-01 tests cover stale-session and callback-supersession behavior.

This record excludes device serial numbers, BLE addresses, raw logs, and personal capture data.
