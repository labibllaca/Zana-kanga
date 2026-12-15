# NFC Sticker Command Writing Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Write a Navirom command onto each NFC sticker so tapping it starts shuffled playback from the selected local folder.

**Architecture:** Encode a versioned Navirom MIME NDEF record containing `play_random_folder` and the folder path. Replace the current NDEF message when writing, and only save the UID/folder registration after a successful write. At trigger time, prefer a valid command from the tag, while preserving the current UID-to-folder database fallback for existing stickers.

**Tech Stack:** Kotlin, Android NFC (`Ndef`, `NdefRecord`, `NdefMessage`), Jetpack Compose, Room, Gradle/JUnit, Android instrumentation tests, ADB.

**Spec:** `docs/superpowers/specs/2026-12-15-nfc-sticker-command-writing-design.md`

## Global Constraints

- The NDEF payload is a validated Navirom action, never executable code or an arbitrary Android intent.
- Use MIME type `application/vnd.navirom.nfc-command+json`, schema version `1`, and action `play_random_folder`.
- Keep legacy UID-only registered stickers working through the existing lookup path.
- Do not change the existing shuffled queue, 30-minute NFC playback session, sleep timer, or wake-alarm policy.
- Do not save a successful sticker registration unless NDEF writing completed successfully.

## Review Focus

- **Existing arbitrary NDEF data:** a successful write replaces the complete old NDEF message with one Navirom command; test record construction and verify on a physical writable tag.
- **Unsupported, read-only, too-small, or failed tags:** show a localized failure and do not save registration; test write-result/error mapping and verify failure paths as feasible.
- **Malformed, blank, unknown-version, or unknown-action payloads:** do not dispatch a command or crash; test codec/parser rejection.
- **Existing UID-only stickers:** command absent means current UID lookup and folder playback continue; test fallback dispatch.
- **Valid command with no local sticker row:** use the command folder and still start playback; test command-first dispatch/service selection.

---

### Task 1: Define and test the Navirom NDEF command format

**Files:**
- Create: `app/src/main/java/com/labix/navirom/data/nfc/NfcStickerCommand.kt`
- Test: `app/src/test/java/com/labix/navirom/data/nfc/NfcStickerCommandTest.kt`

**Interfaces:**
- Produce `data class NfcStickerCommand(val folderPath: String)`.
- Produce `object NfcStickerCommandCodec` with `const val MIME_TYPE`, `fun encode(command: NfcStickerCommand): ByteArray`, and `fun decode(mimeType: String, payload: ByteArray): NfcStickerCommand?`.
- JSON fields are `version` (integer `1`), `action` (exactly `play_random_folder`), and `folderPath` (nonblank string). Unsupported or malformed values return `null`.

- [x] **Step 1: Write codec tests** for a round trip, wrong MIME type, malformed JSON, blank path, unsupported version, and unsupported action.
- [x] **Step 2: Run** `sh ./gradlew :app:testDebugUnitTest --tests 'com.labix.navirom.data.nfc.NfcStickerCommandTest'`; it failed first on the missing codec.
- [x] **Step 3: Implement** the codec with the project's existing JSON library; no dependency was added.
- [x] **Step 4: Run the focused test**; all codec cases passed.

### Task 2: Replace tag data and register only after a successful write

**Files:**
- Modify: `app/src/main/java/com/labix/navirom/ui/screens/NfcStickersScreen.kt`
- Modify: localized string resources used by `NaviromStrings` for unsupported/read-only/too-small/write-failed outcomes
- Test: `app/src/androidTest/java/com/labix/NfcStickerWriteFlowTest.kt` (or a focused JVM test for an extracted tag-write result mapper, if platform NFC APIs prevent isolation)

**Interfaces:**
- Add an internal NFC writer boundary accepting a scanned `Tag`, `NfcStickerCommand`, and returning a typed success/failure result.
- On the successful path call `Ndef.connect()`, check `isWritable` and `maxSize`, then call `writeNdefMessage(NdefMessage(NdefRecord.createMime(...)))`; writing one-record message replaces the old message.
- Perform tag I/O off the main thread. Invoke `onSave(uid, folder, label)` only after successful write.
- When changing an existing sticker's folder, require a scan of that same UID and call `onUpdate` only after the rewritten command succeeds; label-only edits remain database-only.

- [x] **Step 1: Add a failing test** proving an unsuccessful writer result does not register the sticker, and success registers exactly once after the write completes.
- [x] **Step 2: Run the focused test**; it failed first on the absent write/register flow.
- [x] **Step 3: Implement** typed writer outcomes for unsupported NDEF, read-only tag, insufficient capacity, and I/O/write failure; add localized feedback and a rescan retry. Keep reader mode and the screen active through the write. Changing a folder during edit requires rewriting that same sticker; label-only edits remain database-only.
- [x] **Step 4: Run focused tests**; success/failure registration ordering and edit selection tests passed.

### Task 3: Dispatch the NDEF folder command with UID fallback

**Files:**
- Modify: `app/src/main/java/com/labix/NfcTriggerActivity.kt`
- Modify: `app/src/main/java/com/labix/navirom/player/NaviromPlaybackService.kt`
- Test: `app/src/test/java/com/labix/navirom/player/NfcTriggerPolicyTest.kt` or a new focused trigger-command test beside it

**Interfaces:**
- `NfcTriggerActivity` reads NDEF from the discovered `Tag`, decodes only `NfcStickerCommandCodec` records, and passes the decoded folder path as an optional service extra alongside UID and existing request token.
- Extend the service trigger entry to accept an optional command folder path. Use it in preference to the saved sticker folder; when absent, retain UID database lookup. A valid command need not have a matching Room row. Preserve UID for duplicate-tap gating and history; use the saved label when present, otherwise the folder name/path.

- [x] **Step 1: Add failing tests** for valid command precedence, valid command without a sticker row, and no-command UID fallback.
- [x] **Step 2: Run the focused tests**; command target resolver cases failed first because the resolver was absent.
- [x] **Step 3: Implement** command-first parsing and optional folder-path service input; arbitrary records are ignored and playback policies remain unchanged.
- [x] **Step 4: Run the focused trigger tests**; command and fallback cases passed.

### Task 4: Full verification, device install, and commit

**Files:**
- Modify: `gradle/libs.versions.toml` (increment app version from the current uncommitted value)
- Verify: changes from Tasks 1–3

- [x] **Step 1: Run** `sh ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:compileDebugAndroidTestKotlin :app:connectedDebugAndroidTest`; 151 JVM tests and 12 connected instrumented tests pass.
- [x] **Step 2: Increment** versionCode/versionName from 83 / 1.65.18 to 84 / 1.65.19; APK metadata confirms the increment.
- [x] **Step 3: Install only the incremented APK** on `R5CR91R5MXY`; installed package metadata reports version 84 / 1.65.19. The connected Compose test verifies the Music → Local Files → Folders entry opens management.
- [x] **Step 4: Verify** command-first and legacy UID fallback using unit tests. A physical writable-tag write/tap test remains outstanding because no physical tag was available in this session.
- [x] **Step 5: Run** `git diff --check`, review the complete diff, and commit as `feat: write folder commands to NFC stickers`.
