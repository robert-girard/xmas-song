---
type: quick
quick_id: 261130-jrq
status: complete
completed: 2026-11-30
---

# Run app tests before CI artifact uploads

**GitHub Actions now runs Flutter and Android native unit tests before uploading the release APK.**

## Accomplishments

- Added serialized Flutter tests immediately after dependency resolution.
- Added the native `:app:testDebugUnitTest` suite after the release APK build, using one Gradle worker so the generated wrapper and `local.properties` are available.
- Kept the `main` push trigger, SDK/toolchain setup, versioned release build, and 14-day artifact retention unchanged. Both tests gate the Android artifact upload.

## Verification

- `actionlint .github/workflows/build-artifacts.yml` passed.
- Workflow assertions confirmed both test steps precede the APK upload and that the trigger, build number, and 14-day artifact retention remain present.
- The parent executor reported that the shared workspace already passed all 13 Flutter tests and all 11 native Gradle tests; these resource-intensive suites were not rerun for this workflow-only change.

## Task Commit

- `4c76798` — `test(261130-jrq): run app tests before CI artifact uploads`

## Files Modified

- `.github/workflows/build-artifacts.yml` — Adds the Flutter and Android native test gates.

## Deviations

- Used `--max-workers=1` as directed for this execution; the plan's example command specified two workers.

## Deferred Validation

- GitHub-hosted workflow execution and artifact upload have not been run for this change.
