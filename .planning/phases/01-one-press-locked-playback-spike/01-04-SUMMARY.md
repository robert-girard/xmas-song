---
phase: 01-one-press-locked-playback-spike
plan: 04
subsystem: physical-acceptance
tags: [android, esp32, ble, audio, physical-test]

# Dependency graph
requires:
  - phase: 01-01
    provides: [verified KeeYees board and firmware image, direct BLE subscription smoke]
  - phase: 01-02
    provides: [permission recovery and readiness UI]
  - phase: 01-03
    provides: [two licensed offline tracks and sequential service playback]
provides:
  - "Hash-identified final arm64 release APK and package inspection record."
  - "User-approved physical acceptance record with its timing and telemetry limits made explicit."
  - "CONFIRMED service-architecture verdict on the user's accepted estimate."
affects: [phase-01-verification, android-playback, firmware]

# Actuals: chars/4 over the realized planned evidence diff; commits measured from the plan ledger.
actuals:
  tokens: 1183
  tasks: 3
  commits: 1
commits: 1
plan_head_before: 972809f193402716f05aab0866445d6072250ecf
plan_head_after: dcd67bad2ce256df38dc0a00fb05adaba44de540

# Tech tracking
tech-stack:
  added: []
  patterns:
    - "Final-run user reports and exact build identities are separated from earlier direct smoke logs."

key-files:
  created:
    - docs/phase-01-physical-evidence.md
  modified: []

key-decisions:
  - "Reuse the unchanged 01-01 firmware image, identified by its exact SHA-256."
  - "Accept the user's qualitative under-one-second estimate in place of a synchronized timing capture, and record that evidence limit."
  - "Use CONFIRMED for the selected service architecture on the user's approved evidence basis; do not claim measured timing precision."

patterns-established:
  - "Physical evidence identifies the tested APK and firmware and keeps prior smoke results in a separate history."

requirements-completed: [BLE-01, BLE-03, BLE-04, AUD-01, BG-01, DOC-01]

coverage:
  - id: D1
    description: "The final arm64 release package has the isolated application ID, expected SDK and foreground-service manifest, no INTERNET permission, and both exact licensed Ogg resources."
    requirement: AUD-01
    verification:
      - kind: other
        ref: "Task 1: Flutter arm64 release build, APK manifest/resource inspection, payload SHA-256 comparison, and internal debug signer verification."
        status: pass
    human_judgment: false
  - id: D2
    description: "The canonical name, service/characteristic identities, CCCD subscription, and silent preparation were directly recorded in the earlier 01-01 smoke on the unchanged board/firmware architecture."
    requirement: BLE-01
    verification:
      - kind: manual_procedural
        ref: "01-01-SUMMARY.md: direct scanner/GATT log evidence for Xmas Button, CCCD success, silent preparation, and a later 0x01."
        status: pass
    human_judgment: true
    rationale: "The direct scanner/GATT record is from the earlier isolated smoke, not the final release session; see the evidence record for the limitation."
  - id: D3
    description: "The user confirmed the final-release permission-recovery check; the current report did not include exact prompt transitions or native readiness logs."
    requirement: BLE-03
    verification:
      - kind: manual_procedural
        ref: "User report on 2026-11-26: confirmed the listed permission-recovery check."
        status: pass
    human_judgment: true
    rationale: "Permission prompts and recovery are firsthand UI observations; exact individual transitions were not included in the report."
  - id: D4
    description: "The user confirmed a physical BOOT press after the stated 30-second locked/offline interval and both packaged tracks audible with the screen off; onset was estimated below one second."
    requirement: BG-01
    verification:
      - kind: manual_procedural
        ref: "User report on 2026-11-26: confirmed; timing estimate ‘near instant, under one second’; explicit decision to close using the estimate."
        status: pass
    human_judgment: true
    rationale: "The user accepted the estimate, but no synchronized capture, timing method, exact milliseconds, or quantified uncertainty was supplied."
  - id: D5
    description: "PROTOCOL.md retains the service UUID, notify characteristic UUID, and five command values declared by both sides. Phase 1 implements play/pause."
    requirement: DOC-01
    verification:
      - kind: other
        ref: "PROTOCOL.md and matching firmware and Kotlin UUID and byte constants."
        status: pass
    human_judgment: false

# Metrics
duration: "not measured (includes human-action checkpoint wait)"
completed: 2026-11-26
status: complete
---

# Phase 1 Plan 04: Physical Acceptance Evidence Summary

**The green-present release passed the user's physical checks, with first-audible latency accepted as a qualitative estimate below one second.**

## Performance

- **Duration:** Not measured; execution paused for the physical-action checkpoint.
- **Started:** Not separately recorded.
- **Completed:** 2026-11-26.
- **Tasks:** 3/3.
- **Files modified:** 1 planned evidence artifact.

## Accomplishments

- Built, inspected, and installed the exact 17,863,591-byte Android arm64 release APK. Its SHA-256 is `bd56175537db60cd24a94c4d906f32d5277abdb70c24ebea715538c0bda9c598`. It uses application ID `org.xmasbutton.phase01.xmas_button`, compile/target SDK 36 and minimum SDK 28, has no INTERNET permission, and declares one non-exported readiness service with the expected foreground types.
- Matched both packaged track payloads to the rights-documented source hashes and verified the bundled rights file and green-present artwork. The APK uses the local Android debug signer for internal testing.
- Recorded the user's confirmed permission-recovery, locked/offline press, and screen-off two-track checks. The user chose to close using their “near instant, under one second” estimate.
- Preserved the earlier direct board, scanner, CCCD, and silent-preparation logs as historical support, separate from the current release report.

## Task Commits

1. **Task 1: Build and inspect the final offline APK** — Generated artifact; no tracked source commit (APK is ignored by design).
2. **Task 2: Operate the actual board and phone for acceptance** — Human-action checkpoint; acceptance was reported by the user and accepted on their estimate.
3. **Task 3: Record the physical outcome and service verdict** — `dcd67ba` (`docs(01-04): record physical acceptance evidence`).

The plan ledger measures one task commit from `972809f193402716f05aab0866445d6072250ecf` through `dcd67bad2ce256df38dc0a00fb05adaba44de540`. The separate summary/state/roadmap/requirements commit is recorded after the self-check.

## Files Created/Modified

- [docs/phase-01-physical-evidence.md](../../../docs/phase-01-physical-evidence.md) — final release identities, user-reported checks, timing limits, earlier direct smoke history, and the architecture verdict.

## Decisions Made

- Reused the unchanged 01-01 firmware image: commit `d3057bb`, SHA-256 `9e46af2a1c8af4cb477570ab6ab15001b86fa39f30d5f6c384a9829c0aad104a`.
- Accepted the user's estimate below one second instead of requiring the planned synchronized timing capture. The result is not presented as an instrumented measurement, and no uncertainty value is invented.
- Confirmed the selected single-service architecture on the user's approved evidence basis. Direct 01-01 scanner/CCCD/preparation logs remain explicitly historical; no current-release native log was supplied.

## Deviations from Plan

### User-approved evidence deviation

**1. Used the user's estimate instead of a synchronized latency capture.**
- **Found during:** Task 2 (Operate the actual board and phone for acceptance)
- **Issue:** The planned common-time-base timing method, exact elapsed milliseconds, and measurement uncertainty were not supplied.
- **Resolution:** The user explicitly chose “Close using my estimate.” Record the first audible onset as a qualitative estimate of `<1,000 ms`; method, precision, and uncertainty remain unspecified, and there is no C920 capture.
- **Files modified:** `docs/phase-01-physical-evidence.md`
- **Verification:** The report distinguishes the user's firsthand result from direct instrumentation and from historical smoke data.
- **Committed in:** `dcd67ba`

**2. Kept final-release protocol telemetry distinct from historical direct logs.**
- **Found during:** Task 3 (Record the physical outcome and service verdict)
- **Issue:** No exact current-release scan record or CCCD/Prepared log was supplied; ADB was unavailable when the record was prepared.
- **Resolution:** Record those direct details only for the 01-01 smoke on the same board/unchanged firmware architecture, and identify them as historical. Current final-release permissions and audible outcomes are recorded as user-reported checks.
- **Files modified:** `docs/phase-01-physical-evidence.md`
- **Verification:** The current-run and historical sections identify their separate sources and limits.
- **Committed in:** `dcd67ba`

**Total deviations:** 2 evidence deviations, both explicitly accepted or bounded by the user-reported evidence.  
**Impact on plan:** The user-approved service-architecture decision is recorded as CONFIRMED; timing remains a qualitative estimate rather than a measured latency result.

## Issues Encountered

- No current-run ADB device was available while preparing the evidence record. No device operation or rebuild was performed during this continuation.

## User Setup Required

None.

## Next Phase Readiness

Plan 01-04 evidence and the user-approved architecture decision are recorded. Phase 1 remains subject to the root executor's final verifier and phase-closure decision; this plan does not advance Phase 2.

## Self-Check: PASSED

The evidence file and task commit exist. Commit `26ce5a4` mirrors all five command declarations in Kotlin. The installed APK identifies the tested release before that declaration-only change.

---
*Phase: 01-one-press-locked-playback-spike*  
*Completed: 2026-11-26*
