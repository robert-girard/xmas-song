---
status: complete
---

# Publish versioned main prereleases

Firmware and Android use independently maintained base versions with a shared CI run suffix. The existing parallel jobs run on PRs and on main. On main, each job stages its binary after its checks pass. The publisher attaches both binaries to one prerelease at the tested commit. Cleanup deletes staging artifacts from that run, with one-day expiry as a fallback.

Verified with actionlint, the firmware host SIL suite, an ESP-IDF build with image version inspection, and mocked release and artifact deletion commands. Live publication runs on main after merge.
