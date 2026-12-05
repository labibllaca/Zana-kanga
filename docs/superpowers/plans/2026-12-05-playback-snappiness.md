# Playback Update Efficiency Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Reduce main-thread playback polling and UI progress-state churn without harming seek feedback or dual-deck synchronization.

**Architecture:** Extract ticker cadence selection into a small pure Kotlin policy and use it from `AudioPlayerController`. Keep immediate event-driven updates (especially seeking) and the faster cadence during active dual-deck sync; do not restructure the Compose tree without evidence.

**Tech Stack:** Kotlin, kotlinx.coroutines, JUnit 4, Gradle.

**Spec:** `docs/superpowers/specs/2026-12-05-battery-snappiness-design.md`

## Global Constraints

- No security, manifest permission, TLS, or WLAN casting changes.
- No promise of a fixed 50× improvement and no synthetic battery claims.
- No broad playback-engine migration, visual redesign, or behavior changes to audio quality and background playback.
- Do not remove features or reduce useful feedback merely to lower update counts.
- Keep existing playback and download features and public behavior intact.
- Keep immediate event-driven updates such as seek feedback; retain a faster sync cadence only while synchronization is active.
- Run fresh full JVM tests and compile/build checks. Do not claim battery or UI latency gains without a repeatable device comparison.

## Review Focus

- Active dual-deck sync must retain 100 ms polling; `PlaybackTickerPolicyTest.activeDualDeckSyncUsesFastCadence` pins this.
- Normal playback must reduce polling from the current 250 ms to 500 ms; `PlaybackTickerPolicyTest.normalPlaybackUsesReducedCadence` pins this.
- Paused or non-synchronized secondary playback must not accidentally use the sync cadence; `PlaybackTickerPolicyTest.syncCadenceRequiresBothDecksPlaying` pins this.
- Seek UI feedback must remain immediate despite the slower periodic cadence; preserve the existing event-driven update in `AudioPlayerController.seekTo` and verify that the immediate update remains before the platform seek request in review.
- Any state without active dual-deck synchronization must use the 500 ms normal cadence; `PlaybackTickerPolicyTest.inactiveSyncUsesNormalCadence` pins this.

---

### Task 1: Make normal playback ticker less chatty

**Files:**
- Create: `app/src/main/java/com/labix/navirom/player/PlaybackTickerPolicy.kt`
- Modify: `app/src/main/java/com/labix/navirom/player/AudioPlayerController.kt` (`startTicker` cadence selection)
- Create: `app/src/test/java/com/labix/PlaybackTickerPolicyTest.kt`

**Interfaces:**
- Consumes: Existing primary/secondary player state and sync predicate in `AudioPlayerController.startTicker()`.
- Produces: `internal object PlaybackTickerPolicy` with `fun intervalMillis(syncActive: Boolean, primaryPlaying: Boolean, secondaryPlaying: Boolean): Long`; returns `100L` only when sync is active and both players are playing, otherwise `500L`.

- [x] **Step 1: Write failing cadence policy tests**

Add `normalPlaybackUsesReducedCadence`, `activeDualDeckSyncUsesFastCadence`, `syncCadenceRequiresBothDecksPlaying`, and `inactiveSyncUsesNormalCadence` to `PlaybackTickerPolicyTest`. Assert the exact intervals above.

- [x] **Step 2: Run the focused test and confirm it fails**

Run: `sh gradlew :app:testDebugUnitTest --tests com.labix.PlaybackTickerPolicyTest --rerun-tasks --no-build-cache`
Expected: compilation/test failure because `PlaybackTickerPolicy` does not yet exist.

- [x] **Step 3: Implement and wire the policy**

Add the pure policy with the specified signature and values. Replace the inline `tickInterval` expression in `AudioPlayerController.startTicker()` with a call to the policy, using the existing `isSyncActive`, `p1Playing`, and `p2Playing` values. Leave `seekTo`'s immediate state update and its order unchanged.

- [x] **Step 4: Run focused tests and compile**

Run: `sh gradlew :app:testDebugUnitTest --tests com.labix.PlaybackTickerPolicyTest --rerun-tasks --no-build-cache`
Expected: all four policy tests pass.

Run: `sh gradlew :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

- [x] **Step 5: Commit the playback optimization**

```bash
git add app/src/main/java/com/labix/navirom/player/PlaybackTickerPolicy.kt app/src/main/java/com/labix/navirom/player/AudioPlayerController.kt app/src/test/java/com/labix/PlaybackTickerPolicyTest.kt
git commit -m "perf: reduce normal playback polling"
```

### Task 2: Run full JVM verification

**Files:**
- Verify: playback changes from Task 1

**Interfaces:**
- Consumes: `PlaybackTickerPolicy.intervalMillis` from Task 1.
- Produces: Fresh full JVM test evidence for the playback optimization.

- [x] **Step 1: Run the full JVM test suite fresh**

Run: `sh gradlew :app:testDebugUnitTest --rerun-tasks --no-build-cache`
Expected: task succeeds; inspect XML results for zero failures and errors.

- [x] **Step 2: Build debug sources**

Run: `sh gradlew :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

- [x] **Step 3: Record device-only limitation**

Confirm `adb devices -l` before reporting. If no device is attached, explicitly state that battery and interaction-latency changes remain unverified on-device.
