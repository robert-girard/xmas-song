# Phase 2 — Complete Three-Command Control

**Gathered** 2026-11-30
**Status** Ready for planning

<domain>

## Phase boundary

Make one physical button control the bundled playlist on the connected Android phone while it is locked. This phase covers three gestures, their BLE commands, and ordered playback.

</domain>

<decisions>

## Implementation decisions

### Button and commands

- **D-01 — BOOT gestures** Keep the verified active-low BOOT button on GPIO0 of the KeeYees board. Use short press for play/pause, double press for Next, and long press for Stop. Validate one command and one matching action per gesture on the physical board and locked Samsung.
- **D-02 — Command bytes** The three supported command values are `0x01` for play/pause, `0x02` for Next, and `0x04` for Stop. Previous and shuffle are out of scope. Treat their existing byte values, `0x03` and `0x05`, as retired. Ignore them along with unknown or malformed notifications. Update protocol documentation and the two implementations in the same commit when retiring those commands.

### Playlist behavior

- **D-03 — Ordered completion** The app controls the bundled track order. Natural completion advances to the next track in order while playing. Completion of the last track stops playback and cues the beginning of the first track.
- **D-04 — Stop reset** Long-press Stop halts playback and returns the playlist to the beginning of the first track. The next play action starts there.
- **D-05 — Next behavior** Double-press Next selects the beginning of the next track and wraps from the last to the first. If playback was active, play the selected track. If playback was paused or otherwise idle, cue the selected track silently. The subsequent play action starts that track.

### Planner discretion

Choose debounce and gesture timing, and verify that distinguishing short from double presses supports the existing response target. Preserve the native service as the owner of BLE readiness and playback.

</decisions>

<canonical_refs>

## Canonical references

- `.planning/ROADMAP.md` defines the revised Phase 2 scope and the Phase 3 track-selection boundary.
- `.planning/REQUIREMENTS.md` defines HW-01, BLE-02, BLE-05, AUD-02, and the Phase 3 UI-01 requirement.
- `.planning/PROJECT.md` records the product scope and project conventions.
- `PRD.md` §6.3 records the original command meanings and default gestures. Use the revised roadmap for current scope.
- `PROTOCOL.md` defines the existing BLE UUIDs and byte assignments.
- `.planning/phases/01-one-press-locked-playback-spike/01-CONTEXT.md` records the demo hardware and locked playback decisions.
- `docs/phase-01-physical-evidence.md` records the verified board, Samsung target, and Phase 1 service verdict.

</canonical_refs>

<code_context>

## Existing code

- `firmware/main/main.c` registers a single-click listener for the verified BOOT input. It sends the command through the active subscribed GATT connection.
- `app/android/app/src/main/kotlin/org/xmasbutton/phase01/xmas_button/ReadinessService.kt` owns GATT and MediaPlayer. It handles play/pause and already advances through the two bundled tracks on completion before cueing the first track silently.
- `firmware/sdkconfig.defaults` records the verified BOOT input configuration. `app/assets/AUDIO-LICENSES.md` identifies the two bundled tracks.

</code_context>

<specifics>

## Demo example

With the playlist ordered Jingle Bells then Deck the Halls, double-press Next during Deck the Halls selects Jingle Bells and preserves the playing or paused state. Letting Deck the Halls finish naturally stops playback and cues Jingle Bells for the next play action.

</specifics>

<deferred>

## Deferred work

Selecting a track in the app is Phase 3 work.

</deferred>
