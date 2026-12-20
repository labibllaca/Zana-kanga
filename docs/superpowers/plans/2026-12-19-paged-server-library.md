# Paged Server Library Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the standalone Newly Added and Recently Played Library tabs with a paged Server browser, while preserving those Overview sections and local-library behavior.

**Architecture:** Add typed paged Navidrome queries and a focused server-library browser that owns category pages, per-folder offsets, query cancellation, and append state. Keep Local Files intact; wire the browser into a dedicated Compose screen that reuses existing track, album, and artist presentation elements.

**Tech Stack:** Kotlin, Jetpack Compose, coroutines/StateFlow, OkHttp, existing Subsonic/Navidrome API client, JUnit, Compose UI tests.

**Spec:** `docs/superpowers/specs/2026-12-19-paged-server-library-design.md`

## Global Constraints

- Top-level Library destinations become Overview, Local Files, Server, and Quick Mix.
- Remove standalone Newly Added and Recently Played tabs but keep their existing Overview content.
- Remove the All / Local / Server source filter; Overview and Quick Mix show combined sources.
- Server categories are Songs, Albums, and Artists; do not add a Folders category.
- Use 50 items per request page.
- Server search must use Navidrome `search3` offsets and apply a two-character minimum for non-empty search terms.
- Keep each selected server music-folder's paging offset independent; merge in existing selected-folder order and deduplicate IDs.
- Only expose globally correct server-supported sorting: Albums by name or artist; Songs and Artists use paged server order.
- No new dependencies and no full catalog fetch when opening Server.

## Review Focus

- A one-character term must not appear to be a successful empty server search; test the minimum-length hint while local matches still appear.
- A final page shorter than 50 must stop pagination; a page of exactly 50 must allow one further request.
- Multiple selected music folders must advance independently and duplicate IDs must not appear twice.
- A slow response from a superseded query or folder selection must not replace current results.
- A failed append must retain already loaded rows and allow retry.

---

### Task 1: Add typed paged Navidrome requests

**Files:**
- Create: `app/src/main/java/com/labix/navirom/data/api/PagedResult.kt`
- Modify: `app/src/main/java/com/labix/navirom/data/api/NaviromSubsonicClient.kt`
- Test: `app/src/test/java/com/labix/NaviromSubsonicClientPagingTest.kt`

**Interfaces:**
- Produces:
  - `data class PagedResult<T>(val items: List<T>, val hasMore: Boolean)`
  - `enum class ServerAlbumSort { NAME, ARTIST }`
  - `suspend fun getServerSongsPage(query: String, offset: Int, size: Int, musicFolderId: String? = null): Result<PagedResult<NaviromTrack>>`
  - `suspend fun getServerAlbumsPage(query: String, offset: Int, size: Int, sort: ServerAlbumSort, musicFolderId: String? = null): Result<PagedResult<NaviromAlbum>>`
  - `suspend fun getServerArtistsPage(query: String, offset: Int, size: Int, musicFolderId: String? = null): Result<PagedResult<NaviromArtist>>`
- Request only the active result category from `search3` (`songCount`/`songOffset`, `albumCount`/`albumOffset`, or `artistCount`/`artistOffset`); use empty query for browse pages.
- For unfiltered Albums pages, use `getAlbumList2` with `alphabeticalByName` or `alphabeticalByArtist`, `size`, and `offset`. For non-empty album searches, use `search3`.
- `hasMore` is true only when the response contains exactly `size` items.

- [ ] **Step 1: Write request-contract tests** using an injected OkHttp interceptor and assert endpoint, category count/offset, query, folder ID, and album sort parameters.
- [ ] **Step 2: Run the focused test to verify it fails**

Run: `bash gradlew :app:testDebugUnitTest --tests com.labix.NaviromSubsonicClientPagingTest`
Expected: FAIL because the paged methods/types do not exist.

- [ ] **Step 3: Implement the paged result type and three typed client methods** in `PagedResult.kt` and `NaviromSubsonicClient.kt`, reusing existing response mapping where possible.
- [ ] **Step 4: Run the focused test to verify it passes**

Run: `bash gradlew :app:testDebugUnitTest --tests com.labix.NaviromSubsonicClientPagingTest`
Expected: PASS for request parameters, parsing, and short/full-page `hasMore` behavior.

### Task 2: Add cancellable server-library paging state

**Files:**
- Create: `app/src/main/java/com/labix/navirom/data/api/ServerLibraryBrowser.kt`
- Create: `app/src/test/java/com/labix/ServerLibraryBrowserTest.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromViewModel.kt`

**Interfaces:**
- Consumes: `PagedResult`, `ServerAlbumSort`, and the three typed page methods from Task 1.
- Produces:
  - `enum class ServerLibraryCategory { SONGS, ALBUMS, ARTISTS }`
  - `data class PagedListState<T>(val items: List<T> = emptyList(), val isLoading: Boolean = false, val isLoadingMore: Boolean = false, val error: String? = null, val hasMore: Boolean = true)`
  - `data class ServerLibraryBrowseState(val category: ServerLibraryCategory = ServerLibraryCategory.SONGS, val query: String = "", val songs: PagedListState<NaviromTrack> = PagedListState(), val albums: PagedListState<NaviromAlbum> = PagedListState(), val artists: PagedListState<NaviromArtist> = PagedListState())`
  - `fun open(category: ServerLibraryCategory, query: String, selectedFolderIds: List<String>)`
  - `fun loadMore()`
  - Expose browser state and browser methods through `NaviromViewModel`.
- Keep independent offsets and exhausted-folder state per selected music folder; cancel/supersede in-flight work on category, query, or folder-selection changes; merge results in selected-folder order and deduplicate by entity ID.

- [ ] **Step 1: Write browser tests** for initial 50-item load, next-page offset advancement, short-page exhaustion, per-folder cursors/deduplication, stale-query rejection, and append failure preserving loaded items.
- [ ] **Step 2: Run the focused test to verify it fails**

Run: `bash gradlew :app:testDebugUnitTest --tests com.labix.ServerLibraryBrowserTest`
Expected: FAIL because the browser/state API does not exist.

- [ ] **Step 3: Implement the browser state and ViewModel integration** with cancellable coroutines and per-folder page tracking.
- [ ] **Step 4: Run the focused test to verify it passes**

Run: `bash gradlew :app:testDebugUnitTest --tests com.labix.ServerLibraryBrowserTest`
Expected: PASS for all paging, multi-folder, cancellation, and retry contracts.

### Task 3: Wire the new Library navigation and Server UI

**Files:**
- Create: `app/src/main/java/com/labix/navirom/ui/screens/ServerFilesContent.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromViewModel.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromApp.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/screens/LibraryScreen.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromStrings.kt`
- Test: `app/src/androidTest/java/com/labix/LibraryServerNavigationTest.kt`

**Interfaces:**
- Consumes: `ServerLibraryBrowseState`, `ServerLibraryCategory`, `open`, and `loadMore` from Task 2.
- `ServerFilesContent` receives the active category/state plus existing playback, favorite, download, search, and queue callbacks; it renders Songs as a lazy list and Albums/Artists as lazy grids, requesting `loadMore()` near the visible end.
- `LibraryScreen` routes Overview, Local Files, Server, and Quick Mix; keep Overview's Recently Played and Newly Added sections.

- [ ] **Step 1: Write Compose navigation tests** asserting the four top-level destinations, absence of standalone Newly Added/Recently Played tabs and source-filter toggle, and Server subtabs Songs/Albums/Artists.
- [ ] **Step 2: Run the focused instrumentation test to verify it fails**

Run: `bash gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.labix.LibraryServerNavigationTest`
Expected: FAIL because the new Server destination and navigation are not implemented.

- [ ] **Step 3: Implement the Server screen and navigation wiring**; remove only the standalone tab branches and source filter, retaining Overview sections and existing Local Files behavior.
- [ ] **Step 4: Wire search by active view**: Local Files filters local tracks; Server queries the active category remotely; Overview and Quick Mix combine local matches with server song search. Debounce remote text search, show the minimum-two-character hint for server queries, and mark combined results by source.
- [ ] **Step 5: Run the focused instrumentation test to verify it passes**

Run: `bash gradlew :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.labix.LibraryServerNavigationTest`
Expected: PASS with the new top-level destinations/categories and no removed controls.

- [ ] **Step 6: Run full verification**

Run: `bash gradlew :app:testDebugUnitTest`
Expected: PASS with zero failures; run `bash gradlew :app:assembleDebug` and confirm the debug APK is produced.
