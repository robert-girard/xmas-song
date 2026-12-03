---
status: complete
---

# Publish versioned main prereleases

1. Derive each binary’s prerelease version from its own base version and the workflow run number. Preserve the Android version code sequence.
2. Keep the parallel PR and main checks. After both main builds pass, attach both binaries to a commit-specific prerelease and delete the run’s temporary artifacts. Use one-day expiration as a fallback.
3. Validate the workflow, document versioning and retry behavior, and open a PR.
