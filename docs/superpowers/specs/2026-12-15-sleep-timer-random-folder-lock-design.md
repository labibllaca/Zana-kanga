# Sleep Timer Random Folder, Radio Shutdown and Lock — Design

Date: 2026-12-15
Status: Approved

## Intent

When a sleep timer expires, optionally start a random track from one chosen local folder instead of leaving playback silent, turn off the selected connectivity radios (GPS, Bluetooth, Wi-Fi, and the existing mobile-data option), and lock the screen. The user kicks this off the same way as today: by starting a manual sleep timer or by having the automatic night timer active. There is no new schedule, shortcut, or trigger.

## Goals

- Let the user choose one local music folder used for expiry playback.
- On expiry, replace the current track with a shuffled track from that folder and keep playing behind the lock screen.
- Let the user toggle "Lock screen" alongside the existing shutdown actions; locking uses Device Admin `lockNow()` and requires a one-time in-app activation.
- Reuse the existing Bluetooth, Wi-Fi, mobile-data and GPS shutdown actions and their Shizuku/root/fallback behavior.
- Apply the same expiry routine to manual and automatic night timers.
- Preserve today's behavior when the new options are off or unusable.

## Non-goals

- A new alarm, clock trigger, shortcut or background scheduler separate from the sleep timer.
- Changing wake-alarm behavior or wake playback.
- Locking via Accessibility services, Shizuku key events, or root shell commands.
- A true Android "logout"; the requested lock-screen result is a locked device screen.
- Redesigning the Sleep Timer dialog or changing timer duration/countdown semantics.
- Guaranteeing that Android lets the app disable every radio; shutdown remains best-effort with existing fallbacks.

## Approaches

1. **Device Admin for locking (chosen).** Add a `DeviceAdminReceiver` with the `force-lock` policy and call `DevicePolicyManager.lockNow()` after expiry actions. Reliable on supported Android versions and persists across reboots after one-time activation. Tradeoff: the user must activate the app once as a device administrator.
2. **Shizuku shell sleep key.** Reuses existing Shizuku setup with no admin activation, but only works while Shizuku is running and is closer to best-effort than a true lock.
3. **Accessibility service.** Avoids device admin but requires a sensitive accessibility permission and is fragile. Rejected.

For folder selection, choose from the app's already-scanned local folders (`allDiscoveredLocalFolders`) inside the Sleep Timer UI and persist the selected folder identity/path. A separate storage-access-framework picker would duplicate the library scanning and is not needed.

## Constraints

- Android does not provide a normal app "logout"; lock is implemented as screen lock through Device Admin.
- Radio shutdown on modern Android is restricted; keep `DeviceConnectionManager`'s existing Shizuku/root/fallback chain. A failure to disable one radio must not stop the remaining steps.
- Local playback must continue while radios are off and the screen is locked; use the existing foreground playback service and wake-lock behavior.
- The timer expiry path currently pauses playback, saves a wake-alarm snapshot, clears the timer and runs shutdown actions. Follow that shared path rather than adding a parallel timer.
- Existing options remain off by default; no migration should turn new actions on.

## Behavior

### Settings

- Extend the persisted sleep-timer options with:
  - `lockScreen` (default off),
  - `playRandomFromFolder` (default off) and a selected local folder identifier/path (default none).
- The existing manual and night timers share these saved options, as they already share shutdown choices.
- In the Sleep Timer dialog, add "Lock screen" next to the existing shutdown switches and a "Play random from folder" control with a folder chooser from discovered local folders. Show whether Device Admin is active and offer an activation action when it is not.
- If the selected folder is no longer present or has no tracks, keep the option saved but skip random playback at expiry (fall back to the existing pause) rather than blocking other actions.

### Expiry routine

On timer expiry, in order:

1. Save the wake-alarm snapshot and clear the timer as today.
2. If random-folder playback is enabled and the chosen folder resolves to at least one playable local track, replace the current playback with a shuffled queue from that folder starting at a random track. Otherwise pause as today. The new track keeps playing after the subsequent steps.
3. Run the selected shutdown actions through `DeviceConnectionManager` (existing order/toggles, including GPS which is already present). Each action is independent; failures are reported as today. When "Lock screen" is selected, suppress the "open the relevant Settings page" fallbacks so no activity steals focus immediately before locking; report the remaining radios in the existing toast instead.
4. If "Lock screen" is enabled and Device Admin is active, lock with `lockNow()`. If Device Admin is not active, skip locking and show a short toast hint without replaying the earlier steps; do not open an activity that steals focus after expiry.

The routine runs for both manual and night timer expiry. Locking happens last so the screen does not lock before playback starts and radio shutdown has been attempted. Exceptions in any step must not abort the rest of the routine.

### Settled implementation calls

- The chosen folder is resolved fresh at expiry from `LocalAudioRepository` using the app context, not from ViewModel-held folder state; this works after the activity is gone. A failed/empty scan falls back to pause and still runs the other actions.
- The shuffled folder queue uses the user's current repeat mode. It is not forced to loop; with repeat off, playback stops after the last track in the folder.
- Sleep-folder playback is transient: it does not overwrite the persisted playback queue or the saved last-track/position session.
- When the wake alarm fires while the sleep folder is playing, hand over to the saved wake-alarm snapshot as today instead of ramping the sleep track.
- Random playback starts at expiry whenever the option is on and the folder resolves, regardless of whether anything was playing when the timer was set.

## UX

- Surface: the existing Sleep Timer modal (`FullPlayerModal`) and its current grouping for end-of-timer actions.
- Words: concise labels matching the existing localized strings; add strings for the new toggles, folder picker title/empty state, and Device Admin activation/status.
- States: switches reflect saved preferences on reopen; the selected folder is visible when random playback is enabled; an inactive Device Admin state is clear and actionable; no folder/discovered folders unavailable yields an explanatory empty state.
- Access: keep switch/button semantics and touch targets consistent with surrounding Compose controls.

## Architecture

- **Options/persistence:** extend `SleepTimerOptions` and `SleepTimerOptionsPreferences` (and the existing VM/controller option propagation) with the new fields. Update all `copy`/construction sites so updates preserve them.
- **Playback selection:** add a small pure helper that, given local folders and the selected folder id/path, returns the folder's playable tracks in shuffled order or empty; reuse the existing local track playback path (`playTrackList`/equivalent) from the expiry routine. Keep selection logic testable without Android playback.
- **Expiry orchestration:** extend `SleepTimerCompletion.run` / `AudioPlayerController` expiry callbacks so it can start the random folder playback before actions and then run the new screen-lock step. Manual and night timer paths both call the same routine.
- **Screen lock:** add `NaviromDeviceAdminReceiver`, `res/xml/device_admin.xml` with `force-lock`, manifest receiver registration with `BIND_DEVICE_ADMIN`, and a small `DeviceAdminManager` wrapper exposing `isActive`, `activationIntent`, and `lockNow`. Make the expiry routine depend on an interface/callback so unit tests can fake lock behavior.
- **UI wiring:** extend `FullPlayerModal` sleep-timer dialog with the new toggles, folder picker and admin status/activation, threading callbacks through `NaviromApp`/`NaviromViewModel` similarly to existing sleep-timer options.
- **Radio shutdown:** no new mechanism; keep `DeviceConnectionManager.executeSleepTimerActions` as the single place for selected shutdown actions, verifying all selected actions are invoked from the new expiry routine.

## Tests

- Unit tests for options persistence/defaults/migration and for preserving new fields across all existing option updates.
- Unit tests for folder selection: only tracks inside the selected folder are eligible, random start order includes the folder's tracks, missing/empty folder falls back to pause, and shuffled queue starts at index 0.
- Unit tests for expiry orchestration: random playback precedes shutdown actions and lock; selected radios map to the right actions; lock only runs when enabled and Device Admin is active; failures in playback/shutdown/lock do not prevent later best-effort steps; both manual and night timer expiry use the same routine; with new options off behavior matches today.
- Verify build and relevant existing sleep-timer tests; check the Sleep Timer dialog in light/dark for the new states and that existing controls still behave.

## Builder calls

- Exact stored key/name for the selected folder (id + path fallback) and picker presentation (dialog list vs. sheet) within the current Compose style.
- How the inactive-Device-Admin hint is shown after a locked/skipped expiry (toast vs. notification).
- Minor layout/spacing and localized string wording for the new controls.
