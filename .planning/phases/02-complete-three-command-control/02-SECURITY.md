---
phase: "02"
slug: complete-three-command-control
status: verified
threats_open: 0
asvs_level: 1
created: "2026-11-30"
---

# Phase 2 Security Verification

The GSD security auditor verified all seven planned controls. High severity is the blocking threshold.

| Plan | Threat | Severity | Disposition | Evidence |
| --- | --- | --- | --- | --- |
| 02-01 | T-02-01 | High | Closed | Both Android notification callbacks share the current GATT and characteristic checks. The transport accepts exactly one byte and only the three supported values. The native tests cover malformed, retired, and stale-session input. |
| 02-01 | T-02-02 | High | Closed | The transport serializes play intent and invalidates retired player callbacks with generation checks. The JVM suite exercises preparation, Stop, and completion races. |
| 02-01 | T-02-03 | Medium | Closed | The firmware stamps queued commands with the connection and subscription generation and rechecks both on the NimBLE host queue before sending. |
| 02-01 | T-02-SC | High | Closed | The ESP-IDF and Flutter locks are unchanged. The pinned JUnit addition applies to tests and its cached JAR matches Maven Central. |
| 02-02 | T-02-04 | High | Closed | The exact installed release has both raw assets and a non-exported foreground readiness service. The merged manifest excludes `INTERNET`. |
| 02-02 | T-02-05 | Medium | Closed | The installed APK hash matches the inspected build, and esptool verified the identified firmware image. The signing certificate matches the prior install. |
| 02-02 | T-02-SC | High | Closed | The release build reused the pinned SDKs and dependency inputs, with no additional release dependency changes. |

Local Android notification delivery is enabled before the CCCD acknowledgement. The receive gate checks the current GATT and characteristic. The verified firmware transmits only for the active CCCD subscriber, and the current-run logs show successful CCCD confirmation before the reported button commands.

The [code review](02-REVIEW.md) records the production source checks. The [physical evidence](../../../docs/phase-02-physical-evidence.md) records the exact staged artifacts and the separately tracked on-device acceptance.
