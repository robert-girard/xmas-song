---
phase: 01-one-press-locked-playback-spike
verified: 2026-11-30T14:32:13Z
status: passed
score: 18/18 must-haves verified
covered_files: [
    ".gitignore",
    ".planning/phases/01-one-press-locked-playback-spike/01-01-PLAN.md",
    ".planning/phases/01-one-press-locked-playback-spike/01-01-SUMMARY.md",
    ".planning/phases/01-one-press-locked-playback-spike/01-02-PLAN.md",
    ".planning/phases/01-one-press-locked-playback-spike/01-02-SUMMARY.md",
    ".planning/phases/01-one-press-locked-playback-spike/01-03-PLAN.md",
    ".planning/phases/01-one-press-locked-playback-spike/01-03-SUMMARY.md",
    ".planning/phases/01-one-press-locked-playback-spike/01-04-PLAN.md",
    ".planning/phases/01-one-press-locked-playback-spike/01-04-SUMMARY.md",
    ".vscode/settings.json",
    "PROTOCOL.md",
    "README.md",
    "app/.gitignore",
    "app/.metadata",
    "app/README.md",
    "app/analysis_options.yaml",
    "app/android/.gitignore",
    "app/android/app/build.gradle.kts",
    "app/android/app/src/debug/AndroidManifest.xml",
    "app/android/app/src/main/AndroidManifest.xml",
    "app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/MainActivity.kt",
    "app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt",
    "app/android/app/src/main/res/drawable-v21/launch_background.xml",
    "app/android/app/src/main/res/drawable/launch_background.xml",
    "app/android/app/src/main/res/mipmap-hdpi/ic_launcher.png",
    "app/android/app/src/main/res/mipmap-mdpi/ic_launcher.png",
    "app/android/app/src/main/res/mipmap-xhdpi/ic_launcher.png",
    "app/android/app/src/main/res/mipmap-xxhdpi/ic_launcher.png",
    "app/android/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png",
    "app/android/app/src/main/res/raw/track_01.ogg",
    "app/android/app/src/main/res/raw/track_02.ogg",
    "app/android/app/src/main/res/values-night/styles.xml",
    "app/android/app/src/main/res/values/styles.xml",
    "app/android/app/src/profile/AndroidManifest.xml",
    "app/android/build.gradle.kts",
    "app/android/gradle.properties",
    "app/android/gradle/wrapper/gradle-wrapper.properties",
    "app/android/settings.gradle.kts",
    "app/assets/AUDIO-LICENSES.md",
    "app/assets/xmas-present.png",
    "app/assets/xmas-present.svg",
    "app/lib/main.dart",
    "app/pubspec.lock",
    "app/pubspec.yaml",
    "app/test/readiness_status_test.dart",
    "app/test/setup_permissions_test.dart",
    "docs/phase-01-physical-evidence.md",
    "firmware/.gitignore",
    "firmware/CMakeLists.txt",
    "firmware/README.md",
    "firmware/dependencies.lock",
    "firmware/main/CMakeLists.txt",
    "firmware/main/Kconfig.projbuild",
    "firmware/main/idf_component.yml",
    "firmware/main/main.c",
    "firmware/sdkconfig.defaults",
    "xmas-song.code-workspace"
  ]
covered_digest: "v4:sha256:3deb3ad9394f40ea870a7ab5b299f5e1edd3f0a7dcac27e65889a41915f06b23"
behavior_unverified: 0
overrides_applied: 1
overrides:
  - must_have: "D-07/D-08/BG-01: the first audible note follows one physical press after a 30-second offline lock with Bluetooth on and the service already subscribed. Actual milliseconds and uncertainty support the approximately one-second judgment. Playback continues locked."
    reason: "Robert confirmed the physical playback check and chose “Close using my estimate” after describing the onset as near instant and under one second. This acceptance covers the synchronized recording, timing method, exact elapsed milliseconds, and quantified uncertainty."
    accepted_by: "Robert"
    accepted_at: "2026-11-26"
decision_coverage:
  honored: 8
  total: 8
  not_honored: []
---

# Phase 01 Verification — One-Press Locked Playback Spike

**Phase goal**  
As a household member, I want to press the physical button once while the connected Android phone is locked, so that I hear bundled Christmas music start offline in about one second.

**Verified** 2026-11-30T14:32:13Z  
**Status** `passed`  
**Re-verification** Initial verification

## User Flow Coverage

| Step | Expected | Evidence | Status |
|---|---|---|---|
| Open the app and select **Set up button** | Android requests the permissions applicable to its version, and denial has a recovery action. | The real widget requests Location on API 28 and Nearby Devices on API 31+. Widget assertions cover denial, settings and retry. Robert confirmed the release permission-recovery check on the Samsung. | Verified |
| Set up the powered button | The app connects by the advertised UUID and reaches Ready after subscribing and silently preparing audio. | The earlier physical smoke recorded the matching advertisement, CCCD success and silent preparation. The release uses the same firmware and runtime path. | Verified |
| Lock the connected phone and press BOOT once | After the 30-second offline lock interval, one short press starts music. | Robert confirmed the press and audible response on the exact release and target phone. | Verified |
| Hear music while the display stays off | Both bundled tracks are audible, with onset at about one second. | Robert confirmed both tracks and accepted the qualitative estimate of less than one second. The timing-method override is recorded above. | Verified with the timing override |

## Goal Achievement

### Observable Truths

The five roadmap success criteria are the first five rows. Additional plan checks appear below them.

| # | Truth | Status | Evidence |
|---|---|---|---|
| 1 | A BLE scanner can identify the powered button by its recognizable name and custom service UUID, and the permitted app can find that service, connect, and subscribe. | VERIFIED | `firmware/main/main.c:213` advertises the complete service and puts the name in the scan response. `ReadinessService.kt:114` filters and validates the returned service UUID, then connects, discovers and writes the CCCD at lines 147–204. The earlier direct smoke observed the advertised name, service and successful subscription. |
| 2 | On a clean app install, the user is asked for the required Android Bluetooth permissions and sees a clear next step when access is denied. | VERIFIED | `app/lib/main.dart:113` invokes the permission plugin after the button action, chooses the grant set at line 163 and renders retry/settings guidance at line 203. Widget cases cover both permission branches. Robert confirmed the final permission-recovery check. |
| 3 | The app can play every track in a small rights-documented bundled playlist with the phone offline and without an account or external music setup. | VERIFIED | Both Ogg payloads and the rights record match the release APK byte for byte. The manifest grants no Internet permission. `ReadinessService.kt:235` prepares packaged resources directly. Robert heard both tracks during the offline test. |
| 4 | On the physical target phone, a short press while already connected starts audible music in about one second with the phone locked and screen off. Playback continues with the screen off. The result confirms or revises the proposed service ownership before Phase 2. | VERIFIED | Robert confirmed this locked/offline sequence and screen-off playback on the Samsung SM-G955W and accepted an onset estimate below one second. The evidence record confirms sole ownership by the native foreground service. |
| 5 | `PROTOCOL.md` defines the service and characteristic UUIDs and all five command bytes. Both projects use matching protocol constants, starting with the short-press path in this phase. | VERIFIED | An independent comparison reversed the NimBLE byte arrays and compared both UUIDs and all five named commands with the document and Kotlin declarations. The active sender and receiver use `0x01`. |
| 6 | The verified KeeYees ESP32 starts with BOOT released and its subscribed short-press route sends one byte from the BOOT input. The on-air characteristic matches the contract. | VERIFIED | Historical serial and GATT observations identify the normal boot, physical GPIO0 wiring and matching characteristic. `firmware/sdkconfig.defaults` enables verified GPIO0. `main.c:89` consumes one pending click and sends one byte only for the matching subscription generation. `main.c:257` registers one single-click callback. |
| 7 | User-initiated permission grant precedes foreground startup and service-UUID scan. Ready requires successful CCCD setup and silent initial preparation. | VERIFIED | `MainActivity.kt:66` validates visibility and grants before the explicit start. Service promotion and acknowledgment precede scanning at `ReadinessService.kt:76`. The matched descriptor callback at line 198 leads to the initial `onPrepared` at line 263. Historical physical smoke observed the BLE and preparation sequence. |
| 8 | The earlier single-track smoke exercised the exact bundled recording and the team diagnosed first-audible delay before selecting the final track. | VERIFIED | Commit `d3057bb` contains the historical raw file and matching rights record. The historical smoke reported playback and pause with the phone locked. The initial recording's leading silence and the replacement choice are recorded separately from this release's acceptance. |
| 9 | Clean launch shows a Bluetooth rationale and **Set up button** without requesting permission until the user acts. | VERIFIED | Init requests a native snapshot, while the action initiates the grant flow. `setup_permissions_test.dart:105` checks the actual widget and keeps the permission-request counter at zero on clean launch. |
| 10 | Permission denial offers the applicable recovery action, and a grant after Settings proceeds once. | VERIFIED | `main.dart:203` chooses retry or settings guidance, and line 248 rechecks an explicitly initiated Settings visit. The named Settings-resume widget test passed, including the one-start assertion. |
| 11 | Platform error, missing match, failed subscription or failed preparation keeps the app visibly non-ready and offers an explicit retry. | VERIFIED | Scan, subscription and preparation have checked failures and timeouts. `ReadinessService.kt:312` clears the session and publishes Error. `main.dart:360` renders service state. The named retry test passed and the suite asserts non-ready intermediate and failed states. |
| 12 | The two familiar recordings have exact-file rights evidence and play from packaged Android resources in order. | VERIFIED | The APK contains the two rights-documented payloads. Resources are listed in playback order at `ReadinessService.kt:42` and the completion callback advances at line 246. Robert confirmed both were audible with the display off. |
| 13 | The first connection preloads track 01 silently and the same service/player owner continues to track 02. | VERIFIED | The CCCD callback supplies the default track and a false start flag, while completion advances the track and sets the start flag. Active session/player checks guard both callbacks. The earlier smoke observed silent preparation and the final run confirmed sequential screen-off audio. |
| 14 | The workspace opens both relative roots and retains build inputs and both locks while ignoring generated build output. | VERIFIED | A read-only parser found exactly `app` and `firmware` as existing relative roots. Git confirms both locks are tracked and ignores firmware build/config/components and Android SDK-local configuration. |
| 15 | The final Samsung release permission-recovery check succeeds and the release can reach the subscribed, silently prepared playback route. | VERIFIED | Robert confirmed permission recovery and a successful first physical press after the locked interval. In the release runtime path that response requires a matching GATT notification and a prepared player. The earlier physical smoke independently observed CCCD and preparation. The individual final-release permission transitions and native telemetry were not supplied. |
| 16 | The final installed release packages the two exact licensed tracks and both are audible offline with the display off. | VERIFIED | The release and firmware files match the recorded SHA-256 identifiers. The two source and APK Ogg digests match, and Robert confirmed both tracks with the display off. |
| 17 | D-07/D-08 adds synchronized physical-press-to-first-note timing, elapsed milliseconds and uncertainty to the confirmed locked/offline playback test. | PASSED (override) | Robert confirmed playback after 30 seconds locked and offline, then accepted the firsthand estimate below 1,000 ms on 2026-11-26. No synchronized capture, measurement method or quantified uncertainty was supplied. |
| 18 | The physical observations and service verdict are recorded with build identifiers. | VERIFIED | The committed [physical evidence](../../../docs/phase-01-physical-evidence.md) identifies both builds and the Samsung, records the current user observations, and dates and distinguishes the earlier telemetry. It records the accepted timing limit with the `CONFIRMED` verdict. |

**Score** 18/18 truths accepted, including one explicit timing-method override.

### Required Artifacts

The artifact command passed 13/13 declarations across the four plans, including the repeated rights document.

| Artifact | Expected | Status | Details |
|---|---|---|---|
| `PROTOCOL.md` | UUID and command contract | Verified | Two UUID values and five command meanings, compared independently with both implementations. |
| `firmware/main/main.c` | GPIO0 → BLE notification | Verified | Built from the ESP-IDF component source. Registers GATT and queues a single-byte notification from the button callback. |
| `ReadinessService.kt` | Foreground-owned GATT and player | Verified | Manifest service declaration and explicit Intent lead into foreground start, service scan, subscription and packaged-resource playback. |
| `track_01.ogg`, `track_02.ogg` | Two local audio resources | Verified | Native resource IDs are used as live player sources. Source/ZIP entry SHA-256 matches and both were heard on the target phone. |
| `app/assets/AUDIO-LICENSES.md` | Exact recording rights and attribution | Verified | Both entries name source, license, attribution, bytes and digests. The rights document is bundled through `app/pubspec.yaml`. |
| `app/lib/main.dart` | Setup and live readiness | Verified | Normal Flutter entry point renders the setup page and reads/writes the shared native bridge. |
| `app/test/setup_permissions_test.dart`, `app/test/readiness_status_test.dart` | Regression fixtures | Verified | Import the production widget, mock its Android boundaries, and assert state/action behavior. Focused executions passed. |
| `xmas-song.code-workspace`, `.gitignore` | Shared roots and output exclusions | Verified | Parser and Git ignore checks passed. Both dependency locks are tracked. |
| `docs/phase-01-physical-evidence.md` | Physical observations, identities and architecture verdict | Verified | Committed in `dcd67ba`. Existing local build digests and APK resources match. |

### Key Link Verification

The generic key-link matcher reported 2/11 direct filename matches. The remaining declarations use language-specific resource identifiers, a MethodChannel, or semantic evidence references. Each is traced below.

| From | To | Via | Status | Details |
|---|---|---|---|---|
| Firmware C | Protocol contract | UUID byte initializers and five command macros | Wired | Independent byte reversal and command comparison matched. |
| Flutter setup | MainActivity | `xmas_button/readiness` | Wired | Kotlin handles Flutter's `environment`, `start` and `snapshot` calls and publishes `stateChanged` to Dart. |
| MainActivity | ReadinessService | Explicit Intent and request acknowledgment | Wired | Native resume and grant checks at MainActivity line 66, service Intent at 102, correlated acknowledgment at 39–45. |
| ReadinessService | Track 01 and track 02 | `R.raw`, descriptor callback, player preparation and completion | Wired | Service indexes both raw resources and calls `setDataSource` with the Android resource descriptor. |
| Permission tests | App widget | Production widget import and mocked channels | Wired | API 28/31, reentry and settings fixtures drive the real app. |
| Rights record | Track 02 | Exact source provenance and payload digest | Wired | The documented SHA-256 matches the source and packaged ZIP member. |
| Physical evidence | Protocol | Exact UUIDs and historical scanner/GATT evidence | Wired | The evidence names both UUIDs. The reused firmware matches its recorded image digest. |
| Physical evidence | ReadinessService | Historical logs, current observations and service ownership | Wired | Earlier CCCD and silent preparation observations align with the required current code path. The final release evidence is firsthand for permission recovery and playback. |
| Physical evidence | Audio rights record | Packaged SHA-256 and audible results | Wired | The evidence names both resources and links the rights record. |

### Data-Flow Trace

| Artifact | Live value | Source and route | Status |
|---|---|---|---|
| Flutter setup view | Status and detail | Native scan, GATT and MediaPlayer callbacks publish via `stateChanged`. Flutter also fetches `snapshot` and displays the latest state. Permission recovery states use actual plugin responses. | Flowing |
| Foreground notification | Setup, Ready and playing state | Native phases update the foreground notification from actual service preparation and playback. | Flowing |
| Native audio | Two tracks | Packaged raw resource IDs become read-only file descriptors and reach the live MediaPlayer. | Flowing |

### Behavioral Spot-Checks

| Behavior | Check | Result |
|---|---|---|
| Returning from Settings with the grant starts exactly once | `flutter test --no-pub --concurrency=1 --plain-name 'starts once when permission is granted in settings and the app resumes' test/setup_permissions_test.dart` | PASS, one test |
| Native start error remains actionable | `flutter test --no-pub --concurrency=1 --plain-name 'shows native start errors and allows an explicit retry' test/readiness_status_test.dart` | PASS, one test |
| Firmware and app agree with the protocol | Read-only Python comparison of the documentation, reversed C UUIDs and Kotlin declarations | PASS, two UUIDs and five named bytes |
| Package identity, resources and offline service declaration | `sha256sum`, ZIP payload comparison and Android SDK `aapt dump` against the existing artifacts | PASS, both build hashes and four payloads matched. SDK 28/36 and one non-exported connectedDevice/mediaPlayback service verified. |

The audited APK SHA-256 is `bd56175537db60cd24a94c4d906f32d5277abdb70c24ebea715538c0bda9c598`. Commit `26ce5a4` then added four unused Kotlin protocol declarations. The declaration-only diff and current source parity were checked separately. The phase verification used the existing APK and firmware image.

### Probe Execution

No standalone probe scripts are declared or present. The plan's relevant read-only checks were run against the existing source and packaged artifacts above.

### Requirements Coverage

| Requirement | Source plans | Status | Evidence |
|---|---|---|---|
| BLE-01 | 01-01, 01-04 | Satisfied | Recognizable scan response and canonical advertised UUID, corroborated by the direct 01-01 scan. |
| BLE-03 | 01-01, 01-02, 01-04 | Satisfied | API-specific permission prompt and recovery, focused widget assertions and final user confirmation. |
| BLE-04 | 01-01, 01-02, 01-04 | Satisfied | Service UUID filter, GATT and successful descriptor path, historical direct telemetry and final press response. |
| AUD-01 | 01-01, 01-03, 01-04 | Satisfied | Two exact local resources with redistributable sources, packaged rights record and confirmed offline screen-off playback. |
| BG-01 | 01-01, 01-03, 01-04 | Satisfied with timing-method override | Confirmed physical locked/offline one-press playback, screen-off continuation and Robert's accepted qualitative onset estimate. |
| DOC-01 | 01-01, 01-04 | Satisfied | Two UUIDs and all five byte declarations match. Phase 1 wires the short press. |

All six Phase 1 roadmap requirements appear in plan frontmatter.

### Decision Coverage

All eight trackable context decisions are represented in the shipped artifacts. D-08 uses the expressly accepted timing evidence recorded in the frontmatter.

### Prohibition Checks

| Plan 01-03 prohibition | Disposition | Evidence |
|---|---|---|
| Runtime Internet, hosted music, accounts or external music folders | Verified | Audited release manifest has no Internet permission. Player resolves two package resources. Setup is Bluetooth-only. |
| Bundling recordings or arrangements without verified redistribution rights and attribution | Verified | Independently checked uploader/creator terms for the two exact recordings and matched the payload hashes to the bundled provenance record. [Robotchoir recording and dedication](https://commons.wikimedia.org/wiki/File:Jingle_Bells_Or_The_One_Horse_Open_Sleigh_Complete.ogg), [FreePats policy](https://freepats.zenvoid.org/about.html), [Ihaksi recording and CC0](https://freesound.org/people/Ihaksi/sounds/411420/), [Nos Galan tune record](https://www.hymnary.org/tune/nos_galan_welsh). |

### Test Quality Audit

| Test file | Linked requirements | Active | Skipped | Circular | Assertion level |
|---|---|---:|---:|---|---|
| `setup_permissions_test.dart` | BLE-03, BLE-04 | 8 | 0 | None | Behavioral, with request/start counts and retry/settings controls |
| `readiness_status_test.dart` | BLE-04 | 5 | 0 | None | Behavioral, with status progress, stale snapshot, disconnect and retry assertions |

The widget tests exercise Flutter's responses to native results. The physical verification supplies evidence for actual Android GATT and playback. Individual native CCCD failure and media-preparation error injections were not run. Source tracing confirms both publish the same terminal Error consumed by the tested retry UI.

### Anti-Patterns and Review Notes

| File | Line | Finding | Severity | Impact |
|---|---:|---|---|---|
| `app/android/app/build.gradle.kts` | 36 | Template signing TODO with local debug signing for the internal release | Warning | The existing internal acceptance APK is installable. |
| `app/lib/main.dart` | 399 | Initial legacy Location rationale could be clearer | Warning, deferred in review | The denial path identifies Location explicitly and the target-phone recovery check passed. |
| `firmware/sdkconfig.defaults` | 3 | NimBLE inherits some unused roles | Warning, deferred in review | Physical acceptance exercised the peripheral/server route. |
| `.vscode/settings.json` | 2 | Separate repo setting contains a checkout-specific path | Low, recorded in security audit | The shared multi-root workspace uses relative roots. |

The Gradle wrapper description was corrected in the app README. No unresolved blocking debt markers or stubbed production paths were found. The security report records zero open blocking threats and documents the accepted timing risk.

### Human Verification

Robert confirmed recovery, the locked/offline first press and both tracks audible with the display off. The scanner and GATT telemetry came from the earlier smoke. The final run's exact prompt sequence, native telemetry and synchronized timing capture remain outside the recorded evidence. The explicit override covers the timing method.

### Gaps Summary

No blocking gaps. The Android foreground service remains the selected BLE and playback owner for Phase 2.

_Verifier — gsd-verifier_
