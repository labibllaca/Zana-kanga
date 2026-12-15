# NFC Sticker Bedtime Trigger Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let registered NFC stickers start shuffled local-folder playback, apply the app's saved bedtime actions, show a three-second localized greeting, restart a 30-minute stop-only timer, and record bedtime history.

**Architecture:** A translucent `NfcTriggerActivity` handles NFC dispatch and greeting UI; a foreground playback-service-owned orchestrator validates the sticker, resolves its folder once, logs the event, applies saved actions and starts/restarts an NFC-specific timer. NFC stickers and sleep events live in a small separate Room database so the sleep log can be excluded from backup without excluding the existing music database. A pure stats aggregator feeds a Week/Month section in Listening Stats.

**Tech Stack:** Kotlin, Android NFC/Activity APIs, Jetpack Compose, Room, coroutines, JUnit4.

**Spec:** `docs/superpowers/specs/2026-12-15-nfc-sticker-bedtime-trigger-design.md`

## Global Constraints

- No new third-party dependencies; minSdk 24, targetSdk 36.
- Add NFC as optional hardware; devices without NFC remain installable and hide/disable NFC UI.
- Android only delivers tag handling with screen on and device unlocked; say so during setup.
- Read stable tag UIDs only; never write or erase tag contents. Warn about existing NDEF records and recommend blank/unformatted tags.
- Each sticker maps to one folder; saved sleep-timer shutdown options are shared and not stored on stickers.
- A valid sticker tap starts/restarts a 30-minute timer; its expiry only stops that NFC playback session.
- Use strings in English, Albanian and German; use saved app language and user name with the existing fallback.
- Preserve `navirom_music.db` and all current local data; exclude the separate sleep database from cloud backup and device transfer.
- Bump versionCode 80 → 81 and versionName 1.65.15 → 1.65.16.

## Review Focus

- Empty, odd-length, or malformed UID input must not be registered or trigger playback; Task 1 tests normalization and rejection.
- A midnight/post-midnight multi-tap sequence must produce one bedtime per night and retain all event rows; Task 2 tests attribution and first-event aggregation.
- A valid tag whose folder disappeared or has no playable tracks must log and show the fallback, but must not start playback, timer, or shutdown actions; Task 3 tests the trigger decision.
- An existing sleep timer must be cancelled/replaced by the NFC-specific 30-minute timer, whose expiry cannot call shared sleep-timer completion or start another folder; Task 3 tests replacement and stop-only expiry.
- A tag containing NDEF data, an unknown tag, or a device without NFC must not cause wrong-app dispatch, accidental playback, or a crash; Tasks 4–5 cover registration warnings, manifest dispatch and no-adapter UI.

---

### Task 1: Local NFC storage, UID normalization, and backup exclusion

**Files:**
- Create: `app/src/main/java/com/labix/navirom/data/local/NfcStickerEntity.kt`
- Create: `app/src/main/java/com/labix/navirom/data/local/SleepTriggerEventEntity.kt`
- Create: `app/src/main/java/com/labix/navirom/data/local/NaviromSleepDatabase.kt`
- Create: `app/src/main/java/com/labix/navirom/data/local/NfcStickerDao.kt`
- Create: `app/src/main/java/com/labix/navirom/data/local/SleepTriggerEventDao.kt`
- Create: `app/src/main/java/com/labix/navirom/data/nfc/NfcTagUid.kt`
- Modify: `app/src/main/res/xml/backup_rules.xml`
- Modify: `app/src/main/res/xml/data_extraction_rules.xml`
- Test: `app/src/test/java/com/labix/NfcTagUidTest.kt`
- Test: `app/src/androidTest/java/com/labix/NaviromSleepDatabaseTest.kt`

**Interfaces:**
- Produces `NfcTagUid.normalize(bytes: ByteArray): String?`, returning uppercase, two-hex-digit-per-byte UID or null for empty input.
- Produces `NaviromSleepDatabase.getDatabase(context)` with `nfcStickers()` and `sleepTriggerEvents()` DAOs; database file name `navirom_sleep.db`, schema version 1.
- Sticker DAO supports observing/listing, lookup by normalized UID, insert/upsert, update label/folder/last-triggered time, and delete.
- Event DAO supports insert, observe/query by timestamp range, and clear-all. Events retain label/path snapshots after sticker deletion.

- [ ] **Step 1: Write failing UID tests** for byte sequence `00 0a ff` → `000AFF`, empty bytes → null, and a stable UID round-trip.
- [ ] **Step 2: Run** `sh ./gradlew testDebugUnitTest --tests com.labix.NfcTagUidTest`; expect missing symbol or failing assertions.
- [ ] **Step 3: Implement** `NfcTagUid.normalize(bytes: ByteArray): String?` with uppercase locale-independent two-digit hex encoding; reject zero-length UIDs.
- [ ] **Step 4: Add Room entities/DAOs/database** with `nfc_stickers.uid` primary key, `sleep_trigger_events.id` auto-generated, and an index on `tappedAt`.
- [ ] **Step 5: Add an instrumented Room test** that inserts/reads a sticker and event, deletes the sticker, and verifies the event's label/path snapshot remains.
- [ ] **Step 6: Add backup exclusions** for `navirom_sleep.db` in cloud-backup and device-transfer rules, preserving backup behavior for `navirom_music.db`.
- [ ] **Step 7: Verify** UID tests, `sh ./gradlew :app:assembleDebug`, and `sh ./gradlew :app:processDebugAndroidTestResources`; inspect generated manifest/resources and confirm existing `NaviromDatabase` remains version 5 and unchanged.
- [ ] **Step 8: Commit** as `feat: add local NFC sticker and sleep log storage`.

### Task 2: Sleep-night aggregation

**Files:**
- Create: `app/src/main/java/com/labix/navirom/data/stats/SleepStats.kt`
- Test: `app/src/test/java/com/labix/SleepStatsTest.kt`

**Interfaces:**
- Produces `SleepLogEntry(tappedAt: Long, stickerLabel: String, folderPath: String)`.
- Produces `SleepDate(year: Int, month: Int, day: Int)`, `SleepNight(nightDate: SleepDate, bedtimeAt: Long?, bedtimeLabel: String?, tapCount: Int)`, and `SleepPeriodStats(startDate: SleepDate, endDate: SleepDate, nights: List<SleepNight>, averageBedtimeMinute: Int?, earliestBedtimeMinute: Int?, latestBedtimeMinute: Int?)`.
- Produces pure `SleepStats.nightDate(tappedAt: Long, timeZone: TimeZone): SleepDate` and `SleepStats.aggregate(entries, startDate, endDate, timeZone): SleepPeriodStats`; use `Calendar` so minSdk 24 needs no Java-time desugaring.

- [ ] **Step 1: Write failing tests** for 23:59 and 00:00–11:59 attribution to the prior night, 12:00 attribution to the current date, first event winning within a night, tap count including repeats, empty nights represented with null bedtime, Monday–Sunday and calendar-month bounds, and averages across midnight using circular minute-of-day distance.
- [ ] **Step 2: Run** `sh ./gradlew testDebugUnitTest --tests com.labix.SleepStatsTest`; expect failures before implementation.
- [ ] **Step 3: Implement** timezone-explicit night attribution and aggregation with `Calendar`. For averages, map post-midnight times onto the following part of the same night-axis (add 1440 minutes to times before noon), average, then format modulo 1440; use the earliest tap within each attributed night and preserve all events.
- [ ] **Step 4: Run** the focused tests, then `sh ./gradlew testDebugUnitTest`; expect all tests pass.
- [ ] **Step 5: Commit** as `feat: aggregate sticker bedtime history`.

### Task 3: Durable trigger orchestration and NFC playback timer

**Files:**
- Create: `app/src/main/java/com/labix/navirom/player/NfcTriggerPolicy.kt`
- Modify: `app/src/main/java/com/labix/navirom/player/AudioPlayerController.kt`
- Modify: `app/src/main/java/com/labix/navirom/player/NaviromPlaybackService.kt`
- Modify: `app/src/main/java/com/labix/navirom/player/DeviceConnectionManager.kt` only if the existing action API needs a no-settings-on-failure option for this trigger.
- Test: `app/src/test/java/com/labix/NfcTriggerPolicyTest.kt`
- Test: `app/src/test/java/com/labix/NfcPlaybackTimerTest.kt`

**Interfaces:**
- Produces `NfcTriggerPolicy.decide(isRegistered, folderPlayable, wakeAlarmRinging, sameFolderAlreadyPlaying): NfcTriggerDecision` with explicit `IGNORE`, `NO_PLAYABLE_TRACKS`, `START`, and `CONTINUE` outcomes.
- Adds service action `NaviromPlaybackService.ACTION_NFC_TRIGGER` and a private result action containing status plus display-ready folder/sticker fields; use a package-scoped broadcast so only the app receives it.
- Adds `AudioPlayerController.startNfcFolderSession(tracks: List<NaviromTrack>)` and `AudioPlayerController.startNfcStopTimer(durationMinutes: Int = 30)`; timer expiry pauses only if the same NFC session remains active.
- Service-owned orchestration loads `navirom_prefs` options through `SleepTimerOptionsPreferences`, resolves tracks/folder once, logs every valid registered tap, starts playback/timer, applies only the saved radio actions, and requests lock only after the greeting duration. It must not call `SleepTimerCompletion`.

- [ ] **Step 1: Write failing tests** for unknown UID, unusable folder, ringing alarm, valid folder, and same-folder already-playing decisions; test that restarting NFC timer cancels prior countdown and that expiry pauses only the matching active NFC session.
- [ ] **Step 2: Run** focused tests; expect missing policy and timer behavior.
- [ ] **Step 3: Implement** the pure decision policy and add NFC-session state/timer separate from the general sleep-expiry completion path. A new valid trigger cancels/replaces any current manual/night sleep timer; a 30-minute NFC expiry does not execute saved actions or start another queue.
- [ ] **Step 4: Add the service orchestration**: promote to foreground before media playback, look up the registered UID, fetch local tracks once on IO, resolve the sticker folder via `SleepFolderSelection`, log with current timestamp and label/path snapshot, then start playback/timer or continue an already-playing same-folder session without reshuffling. Apply the saved Bluetooth/Wi-Fi/mobile-data/location actions. Ignore `playRandomFromFolder` and `randomFolderPath` from saved options. Do not apply actions or timer when the folder is unusable.
- [ ] **Step 5: Handle lock and life cycle**: wait until the 3000 ms greeting interval completes before `lockNow()` when enabled; ensure service-owned work is not cancelled when `NfcTriggerActivity` finishes. If alarm is currently ringing, return ignored without changing playback.
- [ ] **Step 6: Run** focused tests and `sh ./gradlew testDebugUnitTest`; expected PASS.
- [ ] **Step 7: Commit** as `feat: orchestrate NFC bedtime playback`.

### Task 4: NFC dispatch, greeting activity, and sticker management UI

**Files:**
- Create: `app/src/main/java/com/labix/NfcTriggerActivity.kt`
- Create: `app/src/main/java/com/labix/navirom/ui/screens/NfcStickersScreen.kt` (or a focused sheet/dialog embedded in `MusicFoldersScreen` if consistent with that screen's navigation)
- Modify: `app/src/main/AndroidManifest.xml`
- Modify: `app/src/main/java/com/labix/MainActivity.kt` only for activity/service dispatch integration if needed.
- Modify: `app/src/main/java/com/labix/navirom/ui/screens/MusicFoldersScreen.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromApp.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromViewModel.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromStrings.kt`
- Test: `app/src/test/java/com/labix/NfcStringsTest.kt`

**Interfaces:**
- Activity reads `NfcAdapter.EXTRA_TAG`, normalizes UID, registers its package-scoped result receiver before starting the service action, renders greeting/status for three seconds, then finishes.
- ViewModel exposes sticker rows and `addNfcSticker(uid, folderId, folderPath, label)`, `updateNfcSticker(...)`, `deleteNfcSticker(uid)`, and a `showNfcStickers`/navigation state.
- Registration screen uses `NfcAdapter.enableReaderMode` while visible; it selects a discovered folder before scanning, detects duplicate UID and existing NDEF records, and never writes to a tag.

- [ ] **Step 1: Add failing string tests** asserting new NFC setup, warning, empty, duplicate, greeting fallback, and sleep-stat labels exist in English, Albanian and German.
- [ ] **Step 2: Run** `sh ./gradlew testDebugUnitTest --tests com.labix.NfcStringsTest`; expect missing keys.
- [ ] **Step 3: Add manifest support**: NFC permission, optional `uses-feature`, and intent filters for tag/technology dispatch with explicit NFC tech-list metadata. Declare a translucent, no-history, excluded-from-recents `NfcTriggerActivity` with dispatch export status constrained to system NFC dispatch; verify Android's exported-activity requirements at build time.
- [ ] **Step 4: Implement greeting activity** using Compose, existing `greeting_night`, `profile_default_name`, `user_custom_name`, and `app_language`; register for the service result before starting service, render only the greeting and result, swallow back during the three-second display, then finish. Unknown/unregistered tags finish silently.
- [ ] **Step 5: Implement sticker management** under the Folders tab: list label/folder/last-triggered time; add flow choose folder → reader-mode hold-to-scan; change folder, rename, delete; empty/no-NFC-device states; duplicate UID resolution; warn if NDEF data can route dispatch elsewhere and recommend blank/unformatted tags.
- [ ] **Step 6: Add all user-visible strings** in the three language maps and verify fallback to `profile_default_name` when the custom name is blank.
- [ ] **Step 7: Run** focused strings tests, all JVM tests and `sh ./gradlew :app:assembleDebug`; verify no-NFC hardware is not excluded by the merged manifest.
- [ ] **Step 8: Commit** as `feat: add NFC sticker setup and greeting`.

### Task 5: Week/month sleep history UI

**Files:**
- Create: `app/src/main/java/com/labix/navirom/ui/components/SleepHistorySection.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/screens/ListeningStatsScreen.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromApp.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromViewModel.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromStrings.kt`
- Test: `app/src/test/java/com/labix/SleepHistoryPresentationTest.kt` (pure formatting/navigation behavior; Compose test if existing setup supports it)

**Interfaces:**
- ViewModel exposes `sleepEvents: StateFlow<List<SleepTriggerEventEntity>>` and `clearSleepLog()`.
- `SleepHistorySection` receives `SleepPeriodStats`, current Week/Month mode, period navigation callbacks, and clear-log callback.

- [ ] **Step 1: Write failing tests** for period navigation bounds and time formatting, including empty history and missing-night display as `—`.
- [ ] **Step 2: Run** focused tests and confirm failure.
- [ ] **Step 3: Wire** sleep event observation from the sleep database into the ViewModel; compute current and adjacent calendar Week (Monday–Sunday) or Month summaries with the pure Task 2 aggregator.
- [ ] **Step 4: Implement** a Sleep section above listening sections, Week/Month toggle, previous/next navigation, night-by-night rows, average below, monthly earliest/latest values, and clear confirmation dialog.
- [ ] **Step 5: Add localized labels** for the entire section in English, Albanian and German.
- [ ] **Step 6: Run** tests and assemble debug APK.
- [ ] **Step 7: Commit** as `feat: show weekly and monthly sleep history`.

### Task 6: Device verification, data-safety checks, and release version

**Files:**
- Modify: `gradle/libs.versions.toml`
- Verify: manifest, backup rules, NFC setup/trigger, playback and stats.

- [ ] **Step 1: Bump** versionCode to 81 and versionName to 1.65.16.
- [ ] **Step 2: Run full checks**: `sh ./gradlew testDebugUnitTest` and `sh ./gradlew :app:assembleDebug`; capture output and fix failures before proceeding.
- [ ] **Step 3: Verify backup configuration** by inspecting merged backup resources/manifest and confirm `navirom_sleep.db` is excluded from cloud backup and device transfer while `navirom_music.db` remains included under prior policy.
- [ ] **Step 4: Install/update on a physical NFC Android device**; register a blank tag and test app-open/app-closed trigger, unknown tag, NDEF warning, folder missing/empty, all three greeting languages, saved radio actions, lock after greeting, and 30-minute timer restart/stop-only behavior (use a test-duration override in debug or a controlled clock rather than waiting 30 minutes).
- [ ] **Step 5: Confirm upgrade from v80** preserves playlists, favorites, playback history, cached tracks and the existing database; confirm NFC sleep DB is not restored through Android backup/device transfer.
- [ ] **Step 6: Exercise Week/Month UI** with no events, one event, repeated taps, midnight crossing, and navigation across month/year boundaries.
- [ ] **Step 7: Commit** as `chore: release NFC bedtime trigger 1.65.16`.
