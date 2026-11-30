---
phase: "01"
slug: one-press-locked-playback-spike
status: verified
threats_open: 0
asvs_level: 1
created: "2026-11-26"
---

# Phase 1 Security Verification

The audit verified the planned controls at ASVS Level 1. High severity is the phase's blocking threshold.

## Trust boundaries

| Boundary | Data crossing |
| --- | --- |
| ESP32 to Android | Public service UUID, characteristic UUID, and a one-byte control command |
| Android OS to the app | Permission results, foreground start, and Bluetooth connection state |
| Build inputs to distributed artifacts | Locked dependencies, local recordings, and firmware and APK binaries |
| Test hardware to the evidence record | Device model, build identifiers, and physical observations |

## Threat register

| Plan | Threat | Severity | Disposition | Evidence |
| --- | --- | --- | --- | --- |
| 01-01 | T-01-01 | High | Closed | Active GATT and characteristic checks precede exact one-byte command handling in `ReadinessService.kt`. |
| 01-01 | T-01-02 | Low | Closed | Advertising and diagnostics use a generic name and service UUID. The evidence omits device addresses. |
| 01-01 | T-01-03 | Medium | Closed | `firmware/main/main.c` exposes the notify-only command characteristic and NimBLE supplies the CCCD. |
| 01-01 | T-01-04 | Medium | Closed | The 01-01 smoke verified GPIO0 and normal power-up with BOOT released before enabling the input. |
| 01-01 | T-01-SC | High | Closed | ESP-IDF and Flutter dependencies are locked. Both final audio hashes match the rights record and packaged resources. |
| 01-02 | T-01-05 | High | Closed | `MainActivity.kt` checks visibility and Android grants before service start. Widget tests exercise permission recovery. |
| 01-02 | T-01-06 | Medium | Closed | The native service validates the advertised UUID, CCCD success, and audio preparation before reporting Ready. |
| 01-02 | T-01-07 | Medium | Closed | Flutter and Kotlin serialize setup requests. Widget tests cover overlapping taps and Settings returns. |
| 01-02 | T-01-08 | Low | Closed | Service errors and disconnects clear readiness. Widget tests exercise the resulting UI and retry. |
| 01-02 | T-01-SC | Low | Closed | The Flutter lockfile retains the reviewed permission packages. The committed widget suites use those inputs. |
| 01-03 | T-01-09 | Medium | Closed | Both APK resources match the exact, sourced Ogg files and their documented rights. |
| 01-03 | T-01-10 | Low | Open below threshold | Build and local SDK files are ignored. The shared workspace uses relative roots. The separately committed `.vscode/settings.json` contains an absolute checkout path. |
| 01-03 | T-01-SC | Low | Closed | Both project lockfiles remain tracked and match the reviewed dependencies. |
| 01-04 | T-01-11 | High | Closed | The release install used the specified Samsung. The verified KeeYees board and firmware are identified in the evidence. |
| 01-04 | T-01-12 | High | Accepted | The user accepted a firsthand estimate below one second for this release and hardware. The evidence records the timing limit. |
| 01-04 | T-01-13 | Medium | Closed | The physical report records model, build IDs, and observations. It excludes addresses, serial numbers, and raw logs. |
| 01-04 | T-01-14 | Medium | Closed | The report identifies the exact final builds and distinguishes the earlier one-track smoke from the final release run. |
| 01-04 | T-01-SC | Low | Closed | The installed release APK and reused firmware image match the audited SHA-256 identifiers. |

## Accepted risk

| Threat | Acceptance | Accepted by | Date |
| --- | --- | --- | --- |
| T-01-12 | Close Phase 1 on the firsthand under-one-second estimate for the identified board, phone, and release. The estimate has unquantified uncertainty. | Robert | 2026-11-26 |

The [physical evidence report](../../../docs/phase-01-physical-evidence.md) records the acceptance and its scope. The audit closed 16 register entries, recorded one accepted risk, and retained one low-severity item. No blocking threats remain.

## Security audit trail

| Date | Audit | Entries | Blocking open |
| --- | --- | --- | --- |
| 2026-11-26 | GSD security auditor | 18 | 0 |
