# Sleep Timer Random Folder, Radio Shutdown and Lock Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** At sleep-timer expiry, optionally start a shuffled track from a chosen local folder, turn off the selected radios, and lock the screen through Device Admin.

**Architecture:** Extend the existing shared sleep-timer options and expiry path. A pure selector picks tracks from the chosen folder, a pure policy decides playback/session/wake behavior, `SleepTimerCompletion` orchestrates the ordered expiry routine, and `AudioPlayerController` supplies local tracks and Device Admin locking. The existing Sleep Timer dialog gains the two new controls.

**Tech Stack:** Kotlin, Jetpack Compose, Android MediaStore, DevicePolicyManager, SharedPreferences, JUnit 4.

**Spec:** `docs/superpowers/specs/2026-12-15-sleep-timer-random-folder-lock-design.md`

## Global Constraints

- `minSdk = 24`, `targetSdk = 36`, compile SDK 36; do not raise them.
- No new third-party dependencies.
- Radio shutdown stays best-effort through the existing Shizuku/root/reflection/Settings chain.
- Both manual and automatic night timer expiry use the same routine.
- New options default to off; existing saved options must keep working without migration.
- The selected folder is resolved fresh at expiry from the app-context local repository.
- Sleep-folder playback is transient and must not overwrite the persisted queue or saved last-track/position.
- Locking happens last, only when the option is on and Device Admin is active.
- Do not open a Settings activity from radio shutdown when locking is selected.

## Review Focus

- Selected folder deleted, renamed, empty, or unreadable: playback must fall back to pause while radios and lock still run.
- Lock selected but Device Admin not active: no lock, no focus-stealing activity, short toast hint.
- Wake alarm fires while the sleep folder is playing: the saved wake snapshot must play, not the sleep track.
- Timer set while nothing is playing: the random folder track must still start at expiry.
- A radio shutdown is blocked while locking is selected: no Settings page may open; remaining actions and the lock still run.

---

### Task 1: Extend sleep-timer options and persistence

**Files:**
- Modify: `app/src/main/java/com/labix/navirom/data/model/Models.kt` (`SleepTimerOptions`, around line 84)
- Modify: `app/src/main/java/com/labix/navirom/data/local/SleepTimerOptionsPreferences.kt`
- Create: `app/src/test/java/com/labix/SleepTimerOptionsDefaultsTest.kt`
- Modify: `app/src/androidTest/java/com/labix/SleepTimerOptionsPersistenceTest.kt`

**Interfaces:**
- Produces: `SleepTimerOptions(disableBluetooth, disableWifi, disableMobileData, disableGps, lockScreen, playRandomFromFolder, randomFolderPath: String?)`
- Produces: `SleepTimerOptionsPreferences.load(preferences): SleepTimerOptions` and `.save(preferences, options)` round-trip the new fields.

- [ ] **Step 1: Write the failing JVM test**

```kotlin
class SleepTimerOptionsDefaultsTest {
    @Test fun newActionsDefaultOff() {
        val options = SleepTimerOptions()
        assertFalse(options.lockScreen)
        assertFalse(options.playRandomFromFolder)
        assertNull(options.randomFolderPath)
    }

    @Test fun copyKeepsRandomFolderSelection() {
        val options = SleepTimerOptions(playRandomFromFolder = true, randomFolderPath = "/storage/emulated/0/Music/Sleep")
        assertEquals("/storage/emulated/0/Music/Sleep", options.copy(lockScreen = true).randomFolderPath)
    }
}
```

- [ ] **Step 2: Run it and confirm it fails**

Run: `sh ./gradlew :app:testDebugUnitTest --tests com.labix.SleepTimerOptionsDefaultsTest`
Expected: FAIL because the fields do not exist.

- [ ] **Step 3: Add the fields and persistence**

Add to `SleepTimerOptions`:

```kotlin
val lockScreen: Boolean = false,
val playRandomFromFolder: Boolean = false,
val randomFolderPath: String? = null
```

Persist them in `SleepTimerOptionsPreferences` under `sleep_timer_lock_screen`, `sleep_timer_random_folder_enabled`, and `sleep_timer_random_folder_path`; load the path with `getString(..., null)` and clear the key when saving null.

- [ ] **Step 4: Extend the instrumented round-trip test**

In `SleepTimerOptionsPersistenceTest`, save and assert `lockScreen = true`, `playRandomFromFolder = true`, `randomFolderPath = "/storage/emulated/0/Music/Sleep"` alongside the existing radio choices.

- [ ] **Step 5: Run the JVM test and compile the instrumented test**

Run: `sh ./gradlew :app:testDebugUnitTest --tests com.labix.SleepTimerOptionsDefaultsTest :app:compileDebugAndroidTestKotlin`
Expected: PASS and BUILD SUCCESSFUL.

- [ ] **Step 6: Commit**

```bash
git add app/src/main/java/com/labix/navirom/data/model/Models.kt app/src/main/java/com/labix/navirom/data/local/SleepTimerOptionsPreferences.kt app/src/test/java/com/labix/SleepTimerOptionsDefaultsTest.kt app/src/androidTest/java/com/labix/SleepTimerOptionsPersistenceTest.kt
git commit -m "feat: add sleep timer folder and lock options"
```

### Task 2: Select tracks from the chosen local folder

**Files:**
- Create: `app/src/main/java/com/labix/navirom/player/SleepFolderSelection.kt`
- Create: `app/src/test/java/com/labix/SleepFolderSelectionTest.kt`

**Interfaces:**
- Consumes: `LocalMusicFolder(id, name, path, tracks)` and `NaviromTrack`.
- Produces: `SleepFolderSelection.tracksForFolder(folders: List<LocalMusicFolder>, folderPath: String?): List<NaviromTrack>`
- Produces: `SleepFolderSelection.shuffledQueue(folders: List<LocalMusicFolder>, folderPath: String?, random: Random = Random.Default): List<NaviromTrack>`

- [ ] **Step 1: Write the failing tests**

```kotlin
class SleepFolderSelectionTest {
    private fun track(id: String, path: String, streamUrl: String = "content://media/$id") =
        NaviromTrack(id = id, title = id, path = path, streamUrl = streamUrl)

    private val folderA = LocalMusicFolder(
        id = "/music/a", name = "A", path = "/music/a", displayPath = "Music/A",
        trackCount = 2, totalDurationSeconds = 0,
        tracks = listOf(track("a1", "/music/a/a1.mp3"), track("a2", "/music/a/a2.mp3"))
    )
    private val folderB = LocalMusicFolder(
        id = "/music/b", name = "B", path = "/music/b", displayPath = "Music/B",
        trackCount = 1, totalDurationSeconds = 0,
        tracks = listOf(track("b1", "/music/b/b1.mp3"))
    )

    @Test fun returnsOnlyTheSelectedFoldersPlayableTracks() {
        assertEquals(listOf("a1", "a2"), SleepFolderSelection.tracksForFolder(listOf(folderA, folderB), "/music/a").map { it.id })
    }

    @Test fun matchesByPathWhenTheIdDiffers() {
        val byPath = folderA.copy(id = "stable-a")
        assertEquals(listOf("a1", "a2"), SleepFolderSelection.tracksForFolder(listOf(byPath), "/music/a").map { it.id })
    }

    @Test fun missingBlankOrEmptySelectionReturnsEmpty() {
        assertTrue(SleepFolderSelection.tracksForFolder(listOf(folderA), null).isEmpty())
        assertTrue(SleepFolderSelection.tracksForFolder(listOf(folderA), "").isEmpty())
        assertTrue(SleepFolderSelection.tracksForFolder(listOf(folderA), "/music/missing").isEmpty())
        assertTrue(SleepFolderSelection.tracksForFolder(listOf(folderA.copy(tracks = emptyList())), "/music/a").isEmpty())
    }

    @Test fun excludesTracksWithoutAStreamOrLocalFile() {
        val dead = track("dead", "/music/a/dead.mp3", streamUrl = "")
        val folder = folderA.copy(tracks = folderA.tracks + dead)
        assertEquals(listOf("a1", "a2"), SleepFolderSelection.tracksForFolder(listOf(folder), "/music/a").map { it.id })
    }

    @Test fun shuffledQueueContainsEveryTrackOnce() {
        val queue = SleepFolderSelection.shuffledQueue(listOf(folderA), "/music/a", Random(7))
        assertEquals(setOf("a1", "a2"), queue.map { it.id }.toSet())
        assertEquals(2, queue.size)
    }
}
```

- [ ] **Step 2: Run them and confirm they fail**

Run: `sh ./gradlew :app:testDebugUnitTest --tests com.labix.SleepFolderSelectionTest`
Expected: FAIL because `SleepFolderSelection` does not exist.

- [ ] **Step 3: Implement the selector**

Match the selected path against `folder.id` or `folder.path` after `trimEnd('/')`. Return only tracks where `streamUrl.isNotBlank() || !localFilePath.isNullOrBlank()`. `shuffledQueue` returns `tracksForFolder(...).shuffled(random)`.

- [ ] **Step 4: Run the tests**

Run: `sh ./gradlew :app:testDebugUnitTest --tests com.labix.SleepFolderSelectionTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/labix/navirom/player/SleepFolderSelection.kt app/src/test/java/com/labix/SleepFolderSelectionTest.kt
git commit -m "feat: select sleep folder tracks"
```

### Task 3: Make the expiry routine ordered and failure-tolerant

**Files:**
- Modify: `app/src/main/java/com/labix/navirom/player/SleepTimerCompletion.kt`
- Modify: `app/src/test/java/com/labix/SleepTimerCompletionTest.kt`

**Interfaces:**
- Produces: `SleepTimerCompletion.run(options, pausePlayback, clearTimer, executeActions, startRandomFolderPlayback = { false }, lockScreen = { false }, onExpirySnapshot = {})`
- `startRandomFolderPlayback` returns `true` only when playback actually started; when it returns false the routine pauses.

- [ ] **Step 1: Add the failing tests**

Add tests that assert these exact event sequences:

```kotlin
// random playback succeeds
listOf("snapshot", "random", "clear", "actions", "lock")

// random option off or playback fails
listOf("snapshot", "pause", "clear", "actions")

// random playback throws
listOf("snapshot", "pause", "clear", "actions")

// shutdown throws, lock still runs
listOf("snapshot", "pause", "clear", "lock")
```

Use `SleepTimerOptions(playRandomFromFolder = true, lockScreen = true)` where relevant and callbacks that append to a `mutableListOf<String>()`.

- [ ] **Step 2: Run them and confirm they fail**

Run: `sh ./gradlew :app:testDebugUnitTest --tests com.labix.SleepTimerCompletionTest`
Expected: FAIL because the new parameters do not exist.

- [ ] **Step 3: Implement the routine**

Order: `onExpirySnapshot()`, try random playback if enabled, pause only if it did not start, `clearTimer()`, run actions, then lock if enabled. Wrap random playback, actions, and lock in `runCatching` so one failure does not abort the rest.

- [ ] **Step 4: Run the tests**

Run: `sh ./gradlew :app:testDebugUnitTest --tests com.labix.SleepTimerCompletionTest`
Expected: PASS, including the two original tests.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/labix/navirom/player/SleepTimerCompletion.kt app/src/test/java/com/labix/SleepTimerCompletionTest.kt
git commit -m "feat: orchestrate sleep timer random playback and lock"
```

### Task 4: Add pure playback and wake-handover policies

**Files:**
- Create: `app/src/main/java/com/labix/navirom/player/SleepTimerPlaybackPolicy.kt`
- Create: `app/src/test/java/com/labix/SleepTimerPlaybackPolicyTest.kt`

**Interfaces:**
- Produces: `SleepTimerPlaybackPolicy.shouldStartRandomFolder(options: SleepTimerOptions, playableTrackCount: Int): Boolean`
- Produces: `SleepTimerPlaybackPolicy.shouldPersistSession(sleepFolderSession: Boolean): Boolean`
- Produces: `SleepTimerPlaybackPolicy.shouldHandOverToWakeAlarm(sleepFolderSession: Boolean, hasSnapshot: Boolean): Boolean`
- Produces: `SleepTimerPlaybackPolicy.isLocalPlayback(track: NaviromTrack?): Boolean`

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun startsOnlyWhenEnabledAndTheFolderHasTracks() {
    assertTrue(SleepTimerPlaybackPolicy.shouldStartRandomFolder(SleepTimerOptions(playRandomFromFolder = true), 3))
    assertFalse(SleepTimerPlaybackPolicy.shouldStartRandomFolder(SleepTimerOptions(playRandomFromFolder = true), 0))
    assertFalse(SleepTimerPlaybackPolicy.shouldStartRandomFolder(SleepTimerOptions(), 3))
}

@Test fun sleepFolderSessionIsNotPersisted() {
    assertFalse(SleepTimerPlaybackPolicy.shouldPersistSession(sleepFolderSession = true))
    assertTrue(SleepTimerPlaybackPolicy.shouldPersistSession(sleepFolderSession = false))
}

@Test fun wakeAlarmTakesOverOnlyFromASleepFolderSessionWithASnapshot() {
    assertTrue(SleepTimerPlaybackPolicy.shouldHandOverToWakeAlarm(true, true))
    assertFalse(SleepTimerPlaybackPolicy.shouldHandOverToWakeAlarm(true, false))
    assertFalse(SleepTimerPlaybackPolicy.shouldHandOverToWakeAlarm(false, true))
}

@Test fun localPlaybackDoesNotNeedTheNetwork() {
    assertTrue(SleepTimerPlaybackPolicy.isLocalPlayback(NaviromTrack(id = "local_1", title = "Local")))
    assertTrue(SleepTimerPlaybackPolicy.isLocalPlayback(NaviromTrack(id = "x", title = "X", streamUrl = "content://media/1")))
    assertFalse(SleepTimerPlaybackPolicy.isLocalPlayback(NaviromTrack(id = "x", title = "X", streamUrl = "https://server/stream")))
    assertFalse(SleepTimerPlaybackPolicy.isLocalPlayback(null))
}
```

- [ ] **Step 2: Run and confirm failure**

Run: `sh ./gradlew :app:testDebugUnitTest --tests com.labix.SleepTimerPlaybackPolicyTest`
Expected: FAIL because the object does not exist.

- [ ] **Step 3: Implement the predicates**

`shouldStartRandomFolder = options.playRandomFromFolder && playableTrackCount > 0`; `shouldPersistSession = !sleepFolderSession`; `shouldHandOverToWakeAlarm = sleepFolderSession && hasSnapshot`; `isLocalPlayback = track != null && (track.id.startsWith("local_") || !track.localFilePath.isNullOrBlank() || track.streamUrl.startsWith("content://") || track.streamUrl.startsWith("file://"))`.

- [ ] **Step 4: Run the tests**

Run: `sh ./gradlew :app:testDebugUnitTest --tests com.labix.SleepTimerPlaybackPolicyTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/labix/navirom/player/SleepTimerPlaybackPolicy.kt app/src/test/java/com/labix/SleepTimerPlaybackPolicyTest.kt
git commit -m "feat: add sleep timer playback policies"
```

### Task 5: Add Device Admin screen locking

**Files:**
- Create: `app/src/main/java/com/labix/navirom/player/NaviromDeviceAdminReceiver.kt`
- Create: `app/src/main/java/com/labix/navirom/player/DeviceAdminManager.kt`
- Create: `app/src/main/res/xml/device_admin.xml`
- Modify: `app/src/main/AndroidManifest.xml`

**Interfaces:**
- Produces: `DeviceAdminManager(context).isActive(): Boolean`
- Produces: `DeviceAdminManager(context).activationIntent(): Intent`
- Produces: `DeviceAdminManager(context).lockNow(): Boolean`

- [ ] **Step 1: Add the receiver, policy XML and manifest entry**

`NaviromDeviceAdminReceiver` extends `DeviceAdminReceiver` with no extra behavior. `device_admin.xml` declares `<uses-policies><force-lock /></uses-policies>`. Register the receiver with `android:permission="android.permission.BIND_DEVICE_ADMIN"`, `android:exported="true"`, the `android.app.action.DEVICE_ADMIN_ENABLED` intent filter, and `android.app.device_admin` metadata pointing at `@xml/device_admin`.

- [ ] **Step 2: Implement the manager**

`isActive()` checks `DevicePolicyManager.isAdminActive(ComponentName(context, NaviromDeviceAdminReceiver::class.java))`. `activationIntent()` builds `ACTION_ADD_DEVICE_ADMIN` with `EXTRA_DEVICE_ADMIN` and `EXTRA_ADD_EXPLANATION`; callers add `FLAG_ACTIVITY_NEW_TASK`. `lockNow()` returns false unless active, calls `dpm.lockNow()` inside try/catch, and returns whether it was invoked.

- [ ] **Step 3: Compile and verify the manifest merge**

Run: `sh ./gradlew :app:compileDebugKotlin :app:processDebugMainManifest`
Expected: BUILD SUCCESSFUL and the merged manifest contains `NaviromDeviceAdminReceiver`.

- [ ] **Step 4: Commit**

```bash
git add app/src/main/java/com/labix/navirom/player/NaviromDeviceAdminReceiver.kt app/src/main/java/com/labix/navirom/player/DeviceAdminManager.kt app/src/main/res/xml/device_admin.xml app/src/main/AndroidManifest.xml
git commit -m "feat: add device admin screen lock"
```

### Task 6: Wire the expiry routine into playback and radio shutdown

**Files:**
- Modify: `app/src/main/java/com/labix/navirom/player/AudioPlayerController.kt`
- Modify: `app/src/main/java/com/labix/navirom/player/DeviceConnectionManager.kt`

**Interfaces:**
- Consumes: `SleepFolderSelection`, `SleepTimerPlaybackPolicy`, `DeviceAdminManager`.
- Produces: manual and night expiry both pass `startRandomFolderPlayback`, `lockScreen`, and `openSettingsOnFailure = !options.lockScreen`.
- Produces: `DeviceConnectionManager.executeSleepTimerActions(options, openSettingsOnFailure: Boolean = true)`.

- [ ] **Step 1: Add controller dependencies and session state**

Add `private val localAudioRepository = LocalAudioRepository(context.applicationContext)`, `private val deviceAdminManager = DeviceAdminManager(context)`, and `private var sleepFolderPlaybackActive = false`.

- [ ] **Step 2: Implement random folder playback**

Add `private suspend fun startRandomFolderPlayback(options: SleepTimerOptions): Boolean`. Load `localAudioRepository.getLocalAudioTracks()` on `Dispatchers.IO`, group with `groupTracksIntoFolders`, call `SleepFolderSelection.shuffledQueue`, and return false when `SleepTimerPlaybackPolicy.shouldStartRandomFolder` is false. On success set `sleepFolderPlaybackActive = true`, set `originalQueueList` and `_queue` to the shuffled list, set `_currentIndex = 0`, and call `playCurrentTrack()` without calling `persistQueueToRoom`.

- [ ] **Step 3: Keep the sleep session transient**

Set `sleepFolderPlaybackActive = false` in `playTrackList`, `playQueueIndex`, and `playAlarmQueue` so any normal playback resumes persistence. In the `init` collector that writes `last_track_id`, `last_queue_index`, and `last_position_ms`, skip the write while `sleepFolderPlaybackActive` is true. Do not call `persistQueueToRoom` from the sleep-folder start path.

- [ ] **Step 4: Hand the wake alarm back to its snapshot and ignore network loss for local playback**

At the start of the `when` in `startWakeAlarm`, before the existing `state.isPlaying` branch, add a branch for `SleepTimerPlaybackPolicy.shouldHandOverToWakeAlarm(sleepFolderPlaybackActive, snapshot != null)`: clear the flag, set `pendingWakeAlarmSeekMs = snapshot.positionMs`, and call `playAlarmQueue(snapshot.track, snapshot.queue.ifEmpty { listOf(snapshot.track) })`.

In `networkCallback.onLost`, after setting `networkAvailable = false`, return early when `SleepTimerPlaybackPolicy.isLocalPlayback(_playbackState.value.currentTrack)` so turning off Wi-Fi does not mark local playback as waiting for network.

- [ ] **Step 5: Add the lock callback and pass the new callbacks at both expiry sites**

Add `private suspend fun lockScreenFromSleepTimer(): Boolean` that calls `deviceAdminManager.lockNow()` on the main dispatcher and, when false, shows the existing-style toast telling the user to activate Device Admin in the Sleep Timer settings. In both `setSleepTimer` and `startNightSleepTimer`, pass:

```kotlin
startRandomFolderPlayback = ::startRandomFolderPlayback,
lockScreen = { lockScreenFromSleepTimer() },
```

and call `deviceConnectionManager.executeSleepTimerActions(options, openSettingsOnFailure = !options.lockScreen)`.

- [ ] **Step 6: Suppress Settings fallbacks when locking**

Add `openSettingsOnFailure: Boolean = true` to `disableBluetooth`, `disableWifi`, `disableMobileData`, `disableGps`, and `executeSleepTimerActions`. Wrap only the existing `Handler(...).post { startActivity(...) }` fallback blocks in `if (openSettingsOnFailure)`. Keep verification, reflection, and failure reporting unchanged.

- [ ] **Step 7: Run the unit tests and compile**

Run: `sh ./gradlew :app:testDebugUnitTest :app:compileDebugKotlin`
Expected: BUILD SUCCESSFUL, zero test failures.

- [ ] **Step 8: Commit**

```bash
git add app/src/main/java/com/labix/navirom/player/AudioPlayerController.kt app/src/main/java/com/labix/navirom/player/DeviceConnectionManager.kt
git commit -m "feat: start sleep folder and lock at timer expiry"
```

### Task 7: Add the Sleep Timer UI controls and strings

**Files:**
- Modify: `app/src/main/java/com/labix/navirom/ui/components/FullPlayerModal.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromApp.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromStrings.kt`
- Create: `app/src/test/java/com/labix/SleepTimerStringsTest.kt`

**Interfaces:**
- Consumes: `DeviceAdminManager`, `LocalMusicFolder`, `viewModel.scanLocalAudio()`.
- Produces: `FullPlayerModal(availableLocalFolders: List<LocalMusicFolder> = emptyList(), onRequestLocalFoldersScan: () -> Unit = {})`.

- [ ] **Step 1: Write the failing strings test**

```kotlin
class SleepTimerStringsTest {
    private val keys = listOf(
        "sleep_timer_lock_screen", "sleep_timer_lock_screen_desc",
        "sleep_timer_random_folder", "sleep_timer_random_folder_desc",
        "sleep_timer_choose_folder", "sleep_timer_no_folders",
        "sleep_timer_scan_folders", "sleep_timer_device_admin_inactive",
        "sleep_timer_device_admin_active"
    )

    @Test fun everySleepTimerKeyExistsInEveryLanguage() {
        AppLanguage.entries.forEach { language ->
            keys.forEach { key ->
                assertTrue("Missing $key in $language", NaviromStrings.contains(key, language))
            }
        }
    }
}
```

- [ ] **Step 2: Run it and confirm it fails**

Run: `sh ./gradlew :app:testDebugUnitTest --tests com.labix.SleepTimerStringsTest`
Expected: FAIL with missing keys.

- [ ] **Step 3: Add English, Albanian and German strings**

Add the nine keys in all three maps with wording consistent with the existing sleep-timer copy. English values: "Lock screen", "Locks the device after the timer ends", "Play random from folder", "Starts a random local song when the timer ends", "Choose folder", "No local folders found", "Scan for folders", "Activate Device Admin to enable locking", "Device Admin active".

- [ ] **Step 4: Add the dialog controls**

In `FullPlayerModal`, add the `availableLocalFolders` and `onRequestLocalFoldersScan` parameters. Add local state for `lockScreen`, `playRandomFromFolder`, `randomFolderPath`, `showFolderPicker`, initialized from both `playbackState.sleepTimerOptions` and the `sleepTimerOptions` parameter like the existing switches. Include all three new fields in both `SleepTimerOptions(...)` constructions so every `copy(...)` preserves them.

Add two cards after the GPS card:

- Lock screen card: switch bound to `lockScreen`; when turned on and Device Admin is inactive, launch `DeviceAdminManager(context).activationIntent()` with `FLAG_ACTIVITY_NEW_TASK` and show the inactive status text. Track activation with `var isDeviceAdminActive by remember(showSleepTimerDialog) { mutableStateOf(DeviceAdminManager(context).isActive()) }` and refresh it from a `LifecycleEventObserver` on `LocalLifecycleOwner` when the event is `ON_RESUME`, so returning from the activation screen updates the card.
- Random folder card: switch bound to `playRandomFromFolder`; the card shows the selected folder name (last path segment) or "Choose folder"; tapping it opens a folder picker and calls `onRequestLocalFoldersScan()`. The picker is an `AlertDialog` listing `availableLocalFolders` by `name` and `displayPath`; selecting one sets `playRandomFromFolder = true`, sets `randomFolderPath` to the folder `id`, and updates the saved options. When the list is empty show "No local folders found" and a "Scan for folders" button.

- [ ] **Step 5: Wire the new parameters in `NaviromApp`**

Pass `availableLocalFolders = allDiscoveredLocalFolders` and `onRequestLocalFoldersScan = { viewModel.scanLocalAudio() }` to the full-player `FullPlayerModal` call.

- [ ] **Step 6: Run the strings test and compile**

Run: `sh ./gradlew :app:testDebugUnitTest --tests com.labix.SleepTimerStringsTest :app:compileDebugKotlin`
Expected: PASS and BUILD SUCCESSFUL.

- [ ] **Step 7: Commit**

```bash
git add app/src/main/java/com/labix/navirom/ui/components/FullPlayerModal.kt app/src/main/java/com/labix/navirom/ui/NaviromApp.kt app/src/main/java/com/labix/navirom/ui/NaviromStrings.kt app/src/test/java/com/labix/SleepTimerStringsTest.kt
git commit -m "feat: add sleep timer folder and lock controls"
```

### Task 8: Bump, verify, and install

**Files:**
- Modify: `gradle/libs.versions.toml`

- [ ] **Step 1: Bump the version**

Set `appVersionCode = "80"` and `appVersionName = "1.65.15"` (the previous install is code 79 / 1.65.14).

- [ ] **Step 2: Run the full fresh test suite and build**

Run: `sh ./gradlew :app:testDebugUnitTest --rerun-tasks --no-build-cache :app:assembleDebug`
Expected: BUILD SUCCESSFUL; every test XML reports zero failures/errors.

- [ ] **Step 3: Verify the APK values**

Run: `"$HOME/Library/Android/sdk/build-tools/36.0.0/aapt2" dump badging app/build/outputs/apk/debug/app-debug.apk | head -1`
Expected: `versionCode='80' versionName='1.65.15'`.

- [ ] **Step 4: Install and verify on the connected USB device**

Run: `adb devices -l`, choose the USB serial, then:

```bash
adb -s <serial> install -r app/build/outputs/apk/debug/app-debug.apk
adb -s <serial> shell dumpsys package com.labix.navirom.audiom | grep -E 'versionCode=|versionName='
```

Expected: `Success`, then 80 / 1.65.15.

- [ ] **Step 5: Manual device smoke test**

Open the Sleep Timer, select a local folder, enable Lock screen and activate Device Admin when prompted, set a 1-minute timer, and let it expire. Verify the chosen folder starts playing, the selected radios attempt to turn off, the screen locks, no Settings page steals focus, and the wake alarm still restores the saved snapshot if it fires while the sleep track plays.

- [ ] **Step 6: Commit**

```bash
git add gradle/libs.versions.toml
git commit -m "chore: release 1.65.15 (versionCode 80)"
```
