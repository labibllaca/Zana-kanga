# Landscape Player Layout Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Recompose the wide full player with the vinyl on the left, playback controls on the right, and a one-line lyric preview plus existing utility actions below.

**Architecture:** Keep the existing `FullPlayerModal` API and state. In its artwork mode, use the current `usesWidePlayerLayout` decision to select a landscape/expanded composition; preserve the existing compact column. Keep the current Dual Audio deck in the preview area when enabled.

**Tech Stack:** Kotlin, Jetpack Compose, Material 3, Compose UI instrumentation tests.

**Spec:** `docs/superpowers/specs/2026-11-24-landscape-player-layout-design.md`

## Global Constraints

- Apply the two-column composition wherever the existing `usesWidePlayerLayout` rule selects the wide player; do not add an orientation lock or a separate device-model check.
- Keep the current top action header (back, queue position, favorite).
- Preserve the current color/theme treatment, vinyl scratching and rotation gestures, touch-target semantics, window insets, and portrait composition.
- Keep the existing full lyrics mode unchanged.
- When Dual Audio is enabled, preserve the existing behavior in which the secondary deck occupies the preview area instead of the lyric preview.

## Review Focus

- **Wide-layout selection:** the existing 600×400 dp and 840×900 dp cases must continue to select wide layout, while 599×900 dp and 800×601 dp remain compact; `ResponsiveContentFrameTest` already pins these thresholds.
- **Visual order at a wide size:** at 1000×600 dp, artwork must be left of controls, with the lyric and utility rows below; verify with Compose semantics bounds and a rendered capture.
- **Lyric content extremes:** a synced preview shows only the current line, an absent current line reserves no empty row, and long text does not expand the row; verify the current/next and empty cases in the UI test and inspect long text in the rendered capture.
- **Dual Audio:** its secondary deck remains available in place of the lyric preview, with the utility actions still reachable; verify in the UI test.
- **Compact portrait and short windows:** portrait retains the current vertical order, while wide short-window controls remain reachable and respect insets; verify portrait by test and short-window/inset behavior in the rendered capture.

---

### Task 1: Recompose and verify the wide full player

**Files:**
- Modify: `app/src/main/java/com/labix/navirom/ui/components/FullPlayerModal.kt`
- Create: `app/src/androidTest/java/com/labix/FullPlayerLandscapeLayoutTest.kt`
- Reference only: `app/src/main/java/com/labix/navirom/ui/layout/ResponsiveContentFrame.kt` (`usesWidePlayerLayout`; no threshold change)

**Interfaces:**
- Keep the `FullPlayerModal` parameter list and playback callbacks unchanged.
- Use the existing `playbackState`, `track`, `lyricPreviewPair`, `isDualAudioEnabled`, and player action callbacks.
- Add test tags to the wide artwork, control group, play/pause control, and lyric preview: `wide_player_artwork`, `wide_player_controls`, `wide_player_play_pause`, and `wide_player_lyric_preview`.

- [x] **Step 1: Write failing Compose UI tests** in `FullPlayerLandscapeLayoutTest.kt`. Use `DeviceConfigurationOverride.ForcedSize` with a 1000×600 dp size and a `PlaybackState` containing a fixture `NaviromTrack`. Add these tests:
  - `wideLandscapePlacesArtworkLeftOfControlsAndLyricsBelow`: assert the artwork bounds are left of the control group, the lyric preview is below both, and tapping `wide_player_play_pause` still invokes its existing callback.
  - `wideLandscapeShowsOnlyCurrentSyncedLyric`: provide current and next `LyricLine`s and assert the current line is shown while the next line is absent from the preview; tapping the preview opens the existing full-lyrics screen, confirmed by its “Back to Player” action.
  - `wideLandscapeOmitsEmptyLyricPreview`: provide no lyric preview text and assert the preview row is absent.
  - `dualAudioShowsDeckInsteadOfLyricPreview`: enable Dual Audio and assert `secondary_player_deck` is shown, `wide_player_lyric_preview` is absent, and the Queue action remains displayed.
  - `shortWideWindowKeepsPlaybackAndUtilityActionsReachable`: force 600×400 dp and assert play/pause and Queue actions remain displayed.
  - `compactPortraitKeepsArtworkAboveTrackDetails`: force 400×800 dp and assert the existing cover remains above the track title and no wide-layout tags are present.

- [x] **Step 2: Run the focused instrumentation tests and confirm they fail for the missing wide layout/tags.**

  Run: `bash ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.labix.FullPlayerLandscapeLayoutTest`

  Expected: the new layout assertions fail against the current vertically stacked wide player.

- [x] **Step 3: Recompose the artwork-mode content in `FullPlayerModal.kt`.** Keep the header and bottom action row, and branch the middle content on `widePlayerLayout`: wide mode uses artwork on the left and a control column on the right; compact mode keeps its current column. Reuse the existing seek, transport, repeat, and shuffle callbacks rather than changing their behavior. Add the four wide-layout test tags.

- [x] **Step 4: Add the wide one-line lyric preview.** In wide mode, render only `lyricPreviewPair.first` in the existing clickable lyrics surface with one line and ellipsis; retain the existing compact preview behavior. Do not render the row for blank preview text. Keep `SecondaryPlayerDeckView` in the preview area when Dual Audio is enabled.

- [x] **Step 5: Run the focused instrumentation tests and unit tests.**

  Run: `bash ./gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.labix.FullPlayerLandscapeLayoutTest`

  Run: `bash ./gradlew :app:testDebugUnitTest`

  Expected: both commands pass, including the existing responsive-layout threshold tests.

- [x] **Step 6: Build and inspect representative renders.**

  Run: `bash ./gradlew :app:assembleDebug`

  On an available emulator/device, inspect a wide landscape player and a compact portrait player in light and dark themes. Include a long title/lyric, a short landscape window, and increased font scale; confirm controls and bottom actions remain reachable and no content is clipped. If no suitable emulator/device is available, report that limitation and rely on the passing Compose tests and build.
