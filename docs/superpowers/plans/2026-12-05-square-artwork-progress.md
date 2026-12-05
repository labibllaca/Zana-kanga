# Square Artwork Progress Indicator Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Keep playback progress visible when Vinyl is off, but render it as a rounded rectangle matching the square cover.

**Architecture:** Add a pure policy that selects circular progress for Vinyl mode and rounded-rectangle progress otherwise. In `FullPlayerModal`, draw the existing circular platter canvas only in Vinyl mode, and draw a rounded-rectangle track plus progress stroke over the cover otherwise; preserve seek controls and time labels.

**Tech Stack:** Kotlin, Jetpack Compose Canvas, JUnit 4, Gradle.

**Spec:** `docs/superpowers/specs/2026-12-05-square-artwork-progress-design.md`

## Global Constraints

- Keep the existing circular vinyl platter, progress arc, and needle when Vinyl is enabled.
- When Vinyl is disabled, replace the circular progress treatment with a rounded-rectangle stroke following the cover's bounds.
- Preserve playback seeking and the existing elapsed/remaining time labels.
- Keep changes local to the player artwork and add a focused regression test for selecting the progress treatment.

## Review Focus

- Vinyl enabled must select and retain circular progress; `ArtworkProgressShapePolicyTest.vinylModeUsesCircularProgress` pins this.
- Vinyl disabled must select rounded-rectangle progress, not the circle; `ArtworkProgressShapePolicyTest.squareArtworkUsesRoundedRectangleProgress` pins this.
- Zero progress must produce an empty progress segment; `ArtworkProgressShapePolicyTest.zeroProgressProducesEmptySegment` pins this.
- Progress at or above 100% must stop exactly at the path end; `ArtworkProgressShapePolicyTest.progressSegmentIsClampedToPathLength` pins this.
- Negative progress must not produce a negative segment; the same clamping test pins this boundary.
- Seek controls and elapsed/remaining time labels must remain outside the shape-specific drawing branch; verify their existing bindings remain unchanged in diff review.

---

### Task 1: Match artwork progress shape to the Vinyl setting

**Files:**
- Create: `app/src/main/java/com/labix/navirom/ui/components/ArtworkProgressShapePolicy.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/components/FullPlayerModal.kt` (artwork progress canvas around lines 2046–2170 and cover overlay around lines 2330–2425)
- Test: `app/src/test/java/com/labix/ArtworkProgressShapePolicyTest.kt`

**Interfaces:**
- Consumes: `isVinylEffectEnabled` and normalized `currentTrackProgress` already computed by `FullPlayerModal`.
- Produces: `internal enum class ArtworkProgressShape { CIRCULAR, ROUNDED_RECTANGLE }` and `internal object ArtworkProgressShapePolicy` with `fun shape(vinylEnabled: Boolean): ArtworkProgressShape` and `fun segmentLength(progress: Float, pathLength: Float): Float`.

- [x] **Step 1: Write the failing policy test**

Add `vinylModeUsesCircularProgress` and `squareArtworkUsesRoundedRectangleProgress`, asserting the enum returned for `true` and `false` respectively. Add `zeroProgressProducesEmptySegment` and `progressSegmentIsClampedToPathLength`, covering zero, negative, full, and over-full progress.

- [x] **Step 2: Run the focused test and confirm it fails**

Run: `ANDROID_HOME=/Users/notib/android-cl/sdk sh gradlew :app:testDebugUnitTest --tests com.labix.ArtworkProgressShapePolicyTest --rerun-tasks --no-build-cache`
Expected: compile failure because `ArtworkProgressShapePolicy` does not yet exist.

- [x] **Step 3: Add the policy and draw progress in the selected shape**

Implement the pure policy with the specified enum mapping and clamp `segmentLength` to `pathLength * progress.coerceIn(0f, 1f)`. In `FullPlayerModal`, keep the current circular canvas and pulse only for `CIRCULAR`. For `ROUNDED_RECTANGLE`, draw a subtle rounded-rectangle outline and a progress segment along its perimeter over the square cover using a Compose `Path` and `PathMeasure`; use the policy's clamped segment length. Keep the existing timer badge, seek slider, and time labels unchanged.

- [x] **Step 4: Run focused tests and compile**

Run: `ANDROID_HOME=/Users/notib/android-cl/sdk sh gradlew :app:testDebugUnitTest --tests com.labix.ArtworkProgressShapePolicyTest --rerun-tasks --no-build-cache`
Expected: both policy tests pass.

Run: `ANDROID_HOME=/Users/notib/android-cl/sdk sh gradlew :app:compileDebugKotlin`
Expected: `BUILD SUCCESSFUL`.

- [x] **Step 5: Run the full JVM suite and review the diff**

Run: `ANDROID_HOME=/Users/notib/android-cl/sdk sh gradlew :app:testDebugUnitTest --rerun-tasks --no-build-cache`
Expected: `BUILD SUCCESSFUL`, with zero test failures and errors in the XML results.

Run: `git diff --check`
Expected: no whitespace errors. Review the diff to ensure time labels and seeking remain unchanged and unrelated working-tree changes are untouched.
