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
- A direct external `ACTION_NFC_TRIGGER` must not start a bedtime session; Task 3 tests the one-use process-local request gate.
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

- [x] **Step 1: Write failing UID tests** for byte sequence `00 0a ff` → `000AFF`, empty bytes → null, and a stable UID round-trip.
- [x] **Step 2: Run** `sh ./gradlew testDebugUnitTest --tests com.labix.NfcTagUidTest`; observed expected unresolved `NfcTagUid` before implementation.
- [x] **Step 3: Implement** `NfcTagUid.normalize(bytes: ByteArray?): String?` with uppercase two-digit hex encoding; reject null/zero-length UIDs.
- [x] **Step 4: Add Room entities/DAOs/database** with `nfc_stickers.uid` primary key, `sleep_trigger_events.id` auto-generated, and an index on `tappedAt`.
- [ ] **Step 5: Run the instrumented Room test** that inserts/reads a sticker and event, deletes the sticker, and verifies the event's label/path snapshot remains. It compiles, but execution awaits a connected Android device.
- [x] **Step 6: Add backup exclusions** for `navirom_sleep.db` in cloud-backup and device-transfer rules, preserving backup behavior for `navirom_music.db`.
- [x] **Step 7: Verify** UID tests, `sh ./gradlew :app:assembleDebug`, Android-test resource/Kotlin compilation; merged APK confirms existing `NaviromDatabase` remains version 5 and unchanged.
- [x] **Step 8: Commit** as `feat: add local NFC sticker and sleep log storage`.

### Task 2: Sleep-night aggregation

**Files:**
- Create: `app/src/main/java/com/labix/navirom/data/stats/SleepStats.kt`
- Test: `app/src/test/java/com/labix/SleepStatsTest.kt`

**Interfaces:**
- Produces `SleepLogEntry(tappedAt: Long, stickerLabel: String, folderPath: String)`.
- Produces `SleepDate(year: Int, month: Int, day: Int)`, `SleepNight(nightDate: SleepDate, bedtimeAt: Long?, bedtimeLabel: String?, tapCount: Int)`, and `SleepPeriodStats(startDate: SleepDate, endDate: SleepDate, nights: List<SleepNight>, averageBedtimeMinute: Int?, earliestBedtimeMinute: Int?, latestBedtimeMinute: Int?)`.
- Produces pure `SleepStats.nightDate(tappedAt: Long, timeZone: TimeZone): SleepDate` and `SleepStats.aggregate(entries, startDate, endDate, timeZone): SleepPeriodStats`; use `Calendar` so minSdk 24 needs no Java-time desugaring.

- [x] **Step 1: Write failing tests** for evening and post-midnight attribution, noon boundary, first event, repeat count, gaps, calendar boundaries, and cross-midnight averages.
- [x] **Step 2: Run** focused tests; observed missing API before implementation and corrected two test expectations to reflect first-tap-wins.
- [x] **Step 3: Implement** timezone-explicit night attribution and aggregation with `Calendar`; post-midnight times map to the following part of the same night-axis.
- [x] **Step 4: Run** focused tests and full JVM suite; all pass.
- [x] **Step 5: Commit** as `feat: aggregate sticker bedtime history`.

### Task 3: Durable trigger orchestration and NFC playback timer

**Files:**
- Create: `app/src/main/java/com/labix/navirom/player/NfcTriggerPolicy.kt`
- Create: `app/src/main/java/com/labix/navirom/player/NfcTriggerRequestGate.kt`
- Modify: `app/src/main/java/com/labix/navirom/player/AudioPlayerController.kt`
- Modify: `app/src/main/java/com/labix/navirom/player/NaviromPlaybackService.kt`
- Modify: `app/src/main/java/com/labix/navirom/player/DeviceConnectionManager.kt` only if the existing action API needs a no-settings-on-failure option for this trigger.
- Test: `app/src/test/java/com/labix/NfcTriggerPolicyTest.kt`
- Test: `app/src/test/java/com/labix/NfcStopTimerTest.kt`
- Test: `app/src/test/java/com/labix/NfcTriggerRequestGateTest.kt`

**Interfaces:**
- Produces `NfcTriggerPolicy.decide(isRegistered, folderPlayable, wakeAlarmRinging, sameFolderAlreadyPlaying): NfcTriggerDecision` with explicit `IGNORE`, `NO_PLAYABLE_TRACKS`, `START`, and `CONTINUE` outcomes.
- Adds service action `NaviromPlaybackService.ACTION_NFC_TRIGGER` and a private result action containing status plus display-ready folder/sticker fields; use a package-scoped broadcast so only the app receives it.
- Adds `AudioPlayerController.startNfcFolderSession(tracks: List<NaviromTrack>)` and `AudioPlayerController.startNfcStopTimer(durationMinutes: Int = 30)`; timer expiry pauses only if the same NFC session remains active.
- Adds `NfcTriggerRequestGate.issue(uid)` and one-use `consume(token, uid)` so the exported media service rejects forged NFC action intents.
- Service-owned orchestration loads `navirom_prefs` options through `SleepTimerOptionsPreferences`, resolves tracks/folder once, logs every valid registered tap, starts playback/timer, applies only the saved radio actions, and requests lock only after the greeting duration. It must not call `SleepTimerCompletion`.

- [x] **Step 1: Write failing policy/timer/token tests** for unknown tag, unusable folder, ringing alarm, start/continue, timer restart/stop expiry, and valid/invalid/reused one-use tokens.
- [x] **Step 2: Run** focused tests; observed missing policy, timer and request-gate APIs.
- [x] **Step 3: Implement** the pure decision policy, dedicated NFC session timer and one-use request gate separate from general sleep expiry. A new tap cancels/replaces any manual/night sleep timer; expiry only pauses the NFC session.
- [x] **Step 4: Add service orchestration**: resolve the registered sticker's folder once, log the tap, start/continue transient playback, start the timer, and apply saved radio actions without invoking general timer completion.
- [x] **Step 5: Handle lock and lifecycle** with service-owned work and Device Admin after the greeting delay; ignore while wake alarm is ringing.
- [x] **Step 6: Run** focused tests and full unit suite; all pass.
- [x] **Step 7: Commit** as `feat: orchestrate NFC bedtime playback` (plus same-folder timer follow-up).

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

- [x] **Step 1: Add failing string tests** asserting NFC setup, warning, empty, duplicate, greeting and sleep-stat labels exist in English, Albanian and German.
- [x] **Step 2: Run** focused string test; observed missing keys before adding translations.
- [x] **Step 3: Add manifest support**: NFC permission, optional hardware feature, NFC technology dispatch, and translucent no-history trigger activity; verify the merged manifest.
- [x] **Step 4: Implement greeting activity** with existing greeting/name/language settings, service-result receiver, three-second fade, back suppression, and silent unknown-tag exit.
- [x] **Step 5: Implement sticker management** under Folders: list, register, reassign, rename, remove, duplicate handling, no-NFC state, and NDEF warning.
- [x] **Step 6: Add all strings** in English, Albanian and German; preserve the profile-name fallback.
- [x] **Step 7: Run** focused strings tests, full JVM suite, debug assemble and Android-test compile; merged manifest keeps NFC optional.
- [x] **Step 8: Commit** as `feat: add NFC sticker setup and greeting`.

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

- [x] **Step 1: Write failing tests** for week/month navigation across calendar boundaries.
- [x] **Step 2: Run** focused tests; observed missing API before implementation.
- [x] **Step 3: Wire** sleep event observation and compute current/adjacent Week or Month summaries with the pure aggregator.
- [x] **Step 4: Implement** Sleep section, Week/Month toggle, navigation, night rows, averages, monthly range times, and clear confirmation.
- [x] **Step 5: Add localized labels** in English, Albanian and German.
- [x] **Step 6: Run** focused/full tests and assemble debug APK.
- [x] **Step 7: Commit** as `feat: show weekly and monthly sleep history`.

### Task 6: Device verification, data-safety checks, and release version

**Files:**
- Modify: `gradle/libs.versions.toml`
- Verify: manifest, backup rules, NFC setup/trigger, playback and stats.

- [x] **Step 1: Bump** versionCode to 81 and versionName to 1.65.16.
- [x] **Step 2: Run full checks**: `sh ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:compileDebugAndroidTestKotlin --rerun-tasks --no-build-cache`; all passed.
- [x] **Step 3: Verify backup configuration** in packaged XML; `navirom_sleep.db` and WAL/SHM are excluded from cloud backup and device transfer while `navirom_music.db` remains unaffected.
- [ ] **Step 4: Install/update on a physical NFC Android device**; register a blank tag and test app-open/app-closed trigger, unknown tag, NDEF warning, folder missing/empty, all three greeting languages, saved radio actions, lock after greeting, and 30-minute timer restart/stop-only behavior (use a test-duration override in debug or a controlled clock rather than waiting 30 minutes).
- [ ] **Step 5: Confirm upgrade from v80** preserves playlists, favorites, playback history, cached tracks and the existing database; confirm NFC sleep DB is not restored through Android backup/device transfer.
- [ ] **Step 6: Exercise Week/Month UI** on a device with empty/one/repeated taps, midnight crossing, and month/year navigation; pure aggregation/navigation tests pass, visual device check remains pending.
- [ ] **Step 7: Commit** as `chore: release NFC bedtime trigger 1.65.16`.
