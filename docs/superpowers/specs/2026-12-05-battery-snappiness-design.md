# Battery and Snappiness Optimization — Design

## Intent

Make Navirom feel more responsive and avoid unnecessary background work and battery use. The user's “50×” is an aspiration, not a measurable or promised multiplier. This work is limited to battery and responsiveness; security changes are explicitly out of scope.

## Goals

- Reduce needless playback polling and state emissions while preserving accurate seeking, track progress, crossfade, wake alarm, and dual-deck synchronization.
- Reduce excess coroutine, I/O, and UI update work during bulk offline downloads without breaking download status/progress or cache correctness.
- Improve responsiveness only where the current code shows an identifiable source of avoidable work.
- Verify source-level behavior with fresh JVM tests and builds; report on-device battery and latency results as unverified until a device is available.

## Non-goals and anti-goals

- No security, manifest permission, TLS, or WLAN casting changes.
- No promise of a fixed 50× improvement and no synthetic battery claims.
- No broad playback-engine migration, visual redesign, or behavior changes to audio quality and background playback.
- Do not remove features or reduce useful feedback merely to lower update counts.

## Current evidence and constraints

- `AudioPlayerController.startTicker()` polls playback every 250 ms, or 100 ms during active dual-deck synchronization, and emits playback state on each primary-player tick.
- `NaviromApp` collects many state flows near the app root. This is a candidate for excess recomposition, but actual impact must be established before restructuring UI ownership.
- `OfflineDownloadManager.downloadTracks()` starts each download independently, and download progress is updated during each 8 KiB read. Bulk downloads can therefore create avoidable coroutine and state-update churn.
- Coil already has memory/disk caching configured in `MainActivity`.
- No Android device is connected. Local build/test verification is possible; physical-device battery and interaction measurements are not currently possible.

## Approaches considered

1. **Measure first, then optimize (not selected):** add baseline instrumentation and defer changes until device measurements are available. Strongest attribution, but blocks likely source-level improvements on hardware access.
2. **Target visible work hotspots (selected):** make conservative changes to playback polling/state emissions and download scheduling/progress reporting, and inspect UI state observation only for demonstrable avoidable work. Faster path; improvements must be described as source/test verified, not device-measured.
3. **Replace or broadly restructure playback/UI architecture (rejected):** high regression risk and too broad for the evidence. It could alter playback/sync behavior without proving that those systems are the bottleneck.

## Design decisions

- Keep existing playback and download features and public behavior intact.
- Make ticker lifetime and state publication do no more work than necessary; retain the faster sync cadence only while synchronization is active.
- Bound or serialize bulk download work and coalesce progress updates so UI progress remains useful without publishing on every small read.
- Avoid broad Compose restructuring unless code-level evidence identifies a localized, low-risk state-observation fix.
- Add or adjust focused tests around pure scheduling/throttling decisions where practical.
- Run fresh full JVM tests and compile/build checks. Do not claim battery or UI latency gains without a repeatable device comparison.

## Open to the implementer

Choose the smallest changes that satisfy the goals, preserve existing interfaces where practical, and record any unresolved device-only checks in the completion report.
