# Navirom — Product and Architecture Context

This document records Navirom's product domain, agreed behavior, and a snapshot of the current codebase. Product goals come from product discussion; architecture notes describe the repository as it exists today, not a prescribed design.

## Product purpose

Navirom is an Android music player for people who listen to both music stored on their phone and music from a Navidrome server. Local and server music are equally important. The app aims to make a large music library easy to browse and playback simple, while offering useful features such as a sleep countdown timer in a clean, modern, stylistic interface.

## Users and music sources

- **Local music:** audio files already stored on the Android device. Browsing and playback should work without an internet connection or an available Navidrome server.
- **Server music:** tracks and library content provided by the user's Navidrome server. This is the preferred term; do not call it “cloud music.” Server music depends on server availability unless separately available offline.
- A playback queue may contain both local and server tracks.
- The library should support browsing all sources together as well as focusing on local music or server music separately.

## Library and playback behavior

- The library is the main place to discover and browse music.
- The Overview should prioritize **Recently played** and **Most played** collections. **Recently added** is also a useful collection to consider.
- Server music should be browseable by **Songs**, **Albums**, and **Artists**, and its displayed lists should reflect current server content.
- The current server lists/navigation are a usability concern: content can feel out of date, and the existing categories and tabs need review.
- The final library tabs/slides, their grouping, and whether categories differ by source are not yet decided. Explore these with the user before treating a structure as settled.
- Navirom includes a sleep countdown timer that stops playback when the timer expires.

## Current product focus and open decisions

- **Current focus:** improve library browsing and usability; also explore whether Settings navigation/usability needs improvement.
- No specific Settings usability problem has been identified yet.
- The preferred refresh behavior for server lists, and how refresh status or failures should be communicated, still need clarification.
- The exact Overview contents beyond Recently played and Most played remain open.
- The exact library navigation model (tabs, slides, source filters, and category placement) remains open.

## Current architecture snapshot

These are observations from the current repository and may change:

- Gradle currently includes a single Android application module, `:app` (`settings.gradle.kts`). There are no separate Gradle modules enforcing package-level separation.
- The app uses Kotlin and Jetpack Compose. Its application dependencies include Compose UI, Room, Kotlin coroutines, OkHttp, and other Android integrations (`app/build.gradle.kts`).
- Packages under `app/src/main/java/com/labix/navirom/` organize code broadly by area, including `ui`, `data`, `player`, `update`, and `diagnostics`.
- UI entry and coordination are centered around `ui/NaviromApp.kt` and `ui/NaviromViewModel.kt`; the ViewModel coordinates UI state and access to several data and playback objects.
- Data code includes Navidrome networking (`data/api/NaviromSubsonicClient.kt`), local persistence (`data/local/`), and offline caching (`data/cache/`). Room databases and DAOs are in `data/local/`.
- Playback is centered around `player/AudioPlayerController.kt`, with Android media-session and service integration in `player/NaviromPlaybackService.kt`.
- Pure playback and policy logic has unit tests under `app/src/test`; Android and UI integration tests live under `app/src/androidTest`.

This snapshot is descriptive. It does not require preserving the current structure or imply that an architectural refactor is already chosen.

## Domain vocabulary

| Term | Meaning |
| --- | --- |
| Local music | Music files stored on the Android device. |
| Server music | Music provided by the configured Navidrome server. |
| Library | Navirom's browsing and discovery experience across local and server music. |
| Overview | A library area for high-value collections such as Recently played and Most played; its final layout is undecided. |
| Sleep countdown timer | A timer that stops playback when it expires. |
