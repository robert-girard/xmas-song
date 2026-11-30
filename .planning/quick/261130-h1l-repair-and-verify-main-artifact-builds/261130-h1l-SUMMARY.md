---
type: quick
quick_id: 261130-h1l
status: complete
completed: 2026-11-30
---

# Repair and verify main artifact builds

- The original Android job exited 127 because `sdkmanager` was outside the runner's PATH. The workflow now invokes the executable under `ANDROID_HOME`.
- GitHub Actions uses its run number for the Android version code and the ESP-IDF project version (`build-N`). The APK keeps its version name from `pubspec.yaml`.
- Both jobs and artifact uploads passed on the fix branch. The Android job passed on retry after Maven Central returned HTTP 429 on the first attempt. Inspection of the downloaded artifacts confirmed firmware version `build-2` and an arm64 APK with version name `0.1.0` and version code `2`. [Successful Actions run](https://github.com/robert-girard/xmas-song/actions/runs/46471495972)
- Restored the main-only push trigger in `1634aab`. The post-test workflow differs from the tested workflow by only the temporary branch entry. `actionlint` passed on the final workflow.
