# Offline Download Efficiency Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Reduce work and state-update churn during bulk offline downloads while keeping progress useful and all tracks downloadable.

**Architecture:** Add a small coroutine semaphore wrapper to cap simultaneous downloads at two, and a pure progress-emission policy that coalesces frequent 8 KiB read updates by byte and time thresholds. Integrate both in `OfflineDownloadManager`; preserve its public methods and status flows.

**Tech Stack:** Kotlin, kotlinx.coroutines, JUnit 4, OkHttp, Gradle.

**Spec:** `docs/superpowers/specs/2026-12-05-battery-snappiness-design.md`

## Global Constraints

- No security, manifest permission, TLS, or WLAN casting changes.
- No promise of a fixed 50× improvement and no synthetic battery claims.
- No broad playback-engine migration, visual redesign, or behavior changes to audio quality and background playback.
- Do not remove features or reduce useful feedback merely to lower update counts.
- Keep existing playback and download features and public behavior intact.
- Bound or serialize bulk download work and coalesce progress updates so UI progress remains useful without publishing on every small read.
- Add or adjust focused tests around pure scheduling/throttling decisions where practical.
- Run fresh full JVM tests and compile/build checks. Do not claim battery or UI latency gains without a repeatable device comparison.

## Review Focus

- A bulk request larger than the concurrency limit must never run more than two transfers at once; `DownloadWorkLimiterTest.limitsConcurrentWorkToTwo` pins this.
- Completed or cancelled work must release permits and not permanently block later downloads; `DownloadWorkLimiterTest.releasesPermitAfterCompletionOrCancellation` pins this.
- Unknown or zero content lengths must still publish occasional useful progress; `DownloadProgressPolicyTest.unknownLengthPublishesByTime` pins this.
- Small reads must be coalesced, but the final completion value must always publish; `DownloadProgressPolicyTest.coalescesSmallReadsAndPublishesCompletion` pins this.
- Failed transfers must continue to leave no partial final cache file and report `FAILED`; retain and review the existing temporary-file cleanup path in `OfflineDownloadManager.downloadTrack`.

---

### Task 1: Bound concurrent download work

**Files:**
- Create: `app/src/main/java/com/labix/navirom/data/cache/DownloadWorkLimiter.kt`
- Modify: `app/src/main/java/com/labix/navirom/data/cache/OfflineDownloadManager.kt`
- Create: `app/src/test/java/com/labix/DownloadWorkLimiterTest.kt`

**Interfaces:**
- Consumes: Existing `OfflineDownloadManager.downloadTrack` coroutine launch.
- Produces: `internal class DownloadWorkLimiter(maxConcurrent: Int)` with `suspend fun <T> run(block: suspend () -> T): T`; `OfflineDownloadManager` owns one limiter configured with `maxConcurrent = 2` and runs each download's network/write/database work through it.

- [ ] **Step 1: Write failing limiter tests**

Add `limitsConcurrentWorkToTwo` using `runTest`, five concurrent jobs, and an active-job counter; assert the observed maximum is exactly two and all jobs finish. Add `releasesPermitAfterCompletionOrCancellation`; assert a later job proceeds after normal completion and after a job holding a permit is cancelled.

- [ ] **Step 2: Run the focused tests and confirm they fail**

Run: `sh gradlew :app:testDebugUnitTest --tests com.labix.DownloadWorkLimiterTest --rerun-tasks --no-build-cache`
Expected: compilation/test failure because `DownloadWorkLimiter` does not yet exist.

- [ ] **Step 3: Implement the limiter and integrate it**

Implement the wrapper with `kotlinx.coroutines.sync.Semaphore` and `withPermit`. In `OfflineDownloadManager`, create one limiter with capacity `2` and wrap the download operation so concurrent calls to `downloadTrack` and `downloadTracks` share the same limit. Preserve the current early “already downloaded” check and all status/failure cleanup behavior.

- [ ] **Step 4: Run the focused tests**

Run: `sh gradlew :app:testDebugUnitTest --tests com.labix.DownloadWorkLimiterTest --rerun-tasks --no-build-cache`
Expected: both limiter tests pass.

### Task 2: Coalesce download progress updates

**Files:**
- Create: `app/src/main/java/com/labix/navirom/data/cache/DownloadProgressPolicy.kt`
- Modify: `app/src/main/java/com/labix/navirom/data/cache/OfflineDownloadManager.kt`
- Create: `app/src/test/java/com/labix/DownloadProgressPolicyTest.kt`

**Interfaces:**
- Consumes: Bytes-read loop and `downloadProgressMap` in `OfflineDownloadManager.downloadTrack`.
- Produces: `internal object DownloadProgressPolicy` with `const val MIN_BYTES_DELTA = 262_144L`, `const val MIN_INTERVAL_MS = 250L`, and `fun shouldPublish(downloadedBytes: Long, totalBytes: Long, lastPublishedBytes: Long, nowMs: Long, lastPublishedAtMs: Long): Boolean`.

- [ ] **Step 1: Write failing progress policy tests**

Add `coalescesSmallReadsAndPublishesAtByteThreshold`, `publishesByTimeForUnknownLength`, `publishesByTimeForSlowKnownLength`, and `alwaysPublishesCompletion`. Assert no update before either threshold, update at/after 250 ms or 262,144 new bytes, and update when `totalBytes > 0 && downloadedBytes >= totalBytes`.

- [ ] **Step 2: Run focused tests and confirm they fail**

Run: `sh gradlew :app:testDebugUnitTest --tests com.labix.DownloadProgressPolicyTest --rerun-tasks --no-build-cache`
Expected: compilation/test failure because `DownloadProgressPolicy` does not yet exist.

- [ ] **Step 3: Implement the policy and wire the byte loop**

Implement the pure policy with the specified thresholds. In the download read loop, publish progress only when the policy allows it; track last-published byte count and elapsed realtime per download. Keep the initial progress value, and always publish `1.0f` after successful completion. Use `SystemClock.elapsedRealtime()` for monotonic elapsed time.

- [ ] **Step 4: Run focused tests and compile**

Run: `sh gradlew :app:testDebugUnitTest --tests com.labix.DownloadProgressPolicyTest --rerun-tasks --no-build-cache`
Expected: all four progress policy tests pass.

Run: `sh gradlew :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

### Task 3: Full verification

**Files:**
- Verify: changes from Tasks 1–2

**Interfaces:**
- Consumes: `DownloadWorkLimiter` and `DownloadProgressPolicy` from Tasks 1–2.
- Produces: Fresh full JVM test evidence and a successful debug Kotlin compile.

- [ ] **Step 1: Run the full JVM test suite fresh**

Run: `sh gradlew :app:testDebugUnitTest --rerun-tasks --no-build-cache`
Expected: task succeeds; inspect XML results for zero failures and errors.

- [ ] **Step 2: Compile debug Kotlin**

Run: `sh gradlew :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: Record device-only limitation**

Confirm `adb devices -l` before reporting. If no device is attached, explicitly state that battery and interaction-latency changes remain unverified on-device.
