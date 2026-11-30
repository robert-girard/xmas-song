---
phase: quick
plan: 261130-dep
subsystem: ci
tags: [github-actions, esp-idf, flutter, android, artifacts]

# Dependency graph
requires: []
provides:
  - Push-to-main ESP32 firmware and Android arm64 APK build workflow
affects: [CI-01, phase-01]

# Actuals (#2632)
actuals:
  tokens: 769
  tasks: 1
  commits: 1
plan_head_before: c6eb69aefa99704dd9531156390134c2abfe1014
plan_head_after: 3107245735bfed00ba69aaf3b0c94f7546760453

# Tech tracking
tech-stack:
  added: [GitHub Actions, ESP-IDF 6.1.1 container, Flutter 3.50.1]
  patterns: [independent read-only CI jobs, SHA-pinned actions and toolchains]

key-files:
  created: [.github/workflows/build-artifacts.yml]
  modified: []

key-decisions:
  - "Run ESP-IDF in a digest-pinned Docker container on ubuntu-24.04."
  - "Install the official Flutter archive only after validating its SHA-256."

requirements-completed: []

coverage:
  - id: D1
    description: "Main pushes independently build firmware and an Android arm64 release APK and upload both for 14 days."
    requirement: CI-01
    verification:
      - kind: other
        ref: "actionlint .github/workflows/build-artifacts.yml"
        status: pass
    human_judgment: true
    rationale: "Action syntax and workflow invariants passed locally; GitHub-hosted build execution has not run yet."

# Metrics
duration: 5min
completed: 2026-11-30
status: complete
---

# Quick 261130-dep: Main build artifacts Summary

**Pinned GitHub Actions jobs now build and retain the ESP32 firmware binary and Android arm64 release APK on pushes to main.**

## Performance

- **Duration:** 5 min
- **Started:** 2026-11-30T14:40:05Z (approximate)
- **Completed:** 2026-11-30T14:45:05Z
- **Tasks:** 1
- **Files modified:** 1

## Accomplishments

- Added separate firmware and Android jobs triggered by pushes to `main`, each with `contents: read` only. This delivers the main-branch artifact builds from the deferred CI-01 scope.
- Pinned ESP-IDF to the verified container digest; verified the official Flutter 3.50.1 archive checksum before extraction.
- Added nonempty-output checks and separate 14-day artifacts for `xmas_button.bin` and the Android arm64 release APK.

## Task Commits

1. **Task 1: Build and upload the firmware and arm64 APK on main pushes** - `3107245` (`feat`)

The quick plan and summary are tracked in a separate metadata commit.

## Files Created/Modified

- `.github/workflows/build-artifacts.yml` - Builds the ESP32 firmware and Android arm64 release APK in independent jobs and uploads each artifact.

## Decisions Made

- Used a direct Docker invocation for ESP-IDF as specified, keeping the repository checkout on the GitHub runner.
- Used the runner's `sdkmanager` with Android API 36, build-tools 36.0.0, and NDK 28.2.13676358; Flutter uses its bundled Dart SDK.

## Deviations from Plan

None - plan executed exactly as written.

## Issues Encountered

None. Firmware and Android builds are delegated to GitHub Actions and were not run locally.

## User Setup Required

None - no external service configuration required.

## Next Phase Readiness

- The workflow is ready to run on the next push to `main`; hosted execution will verify the full toolchain and artifact upload path.

---
*Phase: quick*
*Completed: 2026-11-30*

## Self-Check: PASSED

- Workflow and plan files exist.
- Task commit `3107245735bfed00ba69aaf3b0c94f7546760453` is an ancestor of HEAD.
- `actionlint` and `git diff --check` passed.
