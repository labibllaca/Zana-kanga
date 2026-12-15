# NFC Sticker Entry on Mobile Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Make NFC sticker management reachable from the phone’s Music → Local Files → Folders screen.

**Architecture:** Reuse the existing `NfcStickersScreen` and view-model state. Pass an open callback from `NaviromApp` through `LibraryScreen` into `LocalFilesContent`, render the NFC action only on the local Folders subtab, and let `TabContent` show sticker management regardless of which primary tab opened it. Keep the existing MusicFoldersScreen entry for expanded layouts.

**Tech Stack:** Kotlin, Jetpack Compose, Android app, Gradle unit tests and ADB/UIAutomator verification.

**Spec:** `docs/superpowers/specs/2026-12-15-nfc-sticker-entry-on-mobile-design.md`

## Global Constraints

- Preserve existing sticker registration, editing, removal, storage, and NFC trigger behavior.
- Do not add compact navigation for all primary tabs or duplicate sticker-management UI.
- Keep the existing NFC entry in the separate primary Folders screen.

## Review Focus

- Opening from Music → Local Files → Folders must render management while the primary tab remains Library; verify on-device that tapping the entry opens the NFC stickers screen.
- Opening from the existing primary Folders screen must continue to work; verify its existing entry remains wired.
- Returning from sticker management must return to the originating tab; verify on-device from both entry points.
- The action must not appear on Local Files sub-tabs other than Folders; verify the visible action appears on Folders and not Songs/Albums/Artists.
- Existing scanning and folder actions must remain usable; build and run the full JVM suite after wiring.

---

### Task 1: Expose sticker management from mobile Local Files → Folders

**Files:**
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromApp.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/screens/LibraryScreen.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/screens/LocalFilesContent.kt`
- Test: `app/src/androidTest/java/com/labix/LocalFilesNfcStickerEntryTest.kt`

**Interfaces:**
- `LibraryScreen` and `LocalFilesContent` consume `onOpenNfcStickers: () -> Unit` and pass it down to the local Folders subtab.
- `NaviromApp.TabContent` passes `viewModel::openNfcStickers`; when `showNfcStickers` is true, it displays the existing `NfcStickersScreen` with existing sticker/folder callbacks, independent of the active primary tab.

- [ ] **Step 1: Write an instrumented Compose test** that mounts `LocalFilesContent` on `LocalFilesSubTab.FOLDERS`, asserts `open_nfc_stickers` exists, taps it, and verifies `onOpenNfcStickers` was invoked.
- [ ] **Step 2: Run** `sh ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.labix.LocalFilesNfcStickerEntryTest`; the first run failed compilation because `LocalFilesContent` lacks the callback parameter.
- [ ] **Step 3: Wire `onOpenNfcStickers`** through `NaviromApp.TabContent` → `LibraryScreen` → `LocalFilesContent`; show a localized, tagged NFC action on the local Folders subtab and display `NfcStickersScreen` as a shared overlay while preserving the originating primary tab. Retain the existing separate Folders entry.
- [ ] **Step 4: Run** `sh ./gradlew :app:testDebugUnitTest :app:assembleDebug :app:compileDebugAndroidTestKotlin`; expect all tests/builds to pass.
- [ ] **Step 5: Increment** versionCode/versionName from 82 / 1.65.17 to 83 / 1.65.18, then build the final APK.
- [ ] **Step 6: Install only that incremented APK on the connected phone** and verify the NFC action is visible under Music → Local Files → Folders, opens sticker management, and Back returns to the originating screen. Also verify the existing Folders entry still works and the action is absent from other local sub-tabs.
- [ ] **Step 7: Commit** as `fix: expose NFC sticker setup on phones`.
