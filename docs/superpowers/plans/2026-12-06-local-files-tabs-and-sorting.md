# Local Files Tabs and Sorting Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Move Songs, Albums and Artists from the library top bar into an on-device Local Files hub with Folders/Songs/Albums/Artists sub-tabs, and add a sort menu beside the source-filter button.

**Architecture:** A new pure helper file (`LocalLibrary.kt`) owns local track filtering, album/artist aggregation, search and sort ordering so it can be unit-tested. A new `LocalFilesContent` composable renders the four local views; `LibraryScreen` loses the old three tabs and hosts the shared sub-tab/sort state and the header sort menu. Local album detail resolution happens in the view model before any Subsonic call.

**Tech Stack:** Kotlin 2.2.10, Jetpack Compose (Material 3), Android MediaStore, JUnit 4

**Spec:** `docs/superpowers/specs/2026-12-06-local-files-tabs-and-sorting-design.md`

## Global Constraints

- Local Files content is on-device only: never read server albums, artists or tracks there.
- Library top row must be: Overview, Local Files, Newest, Quick Mix, Recent.
- Every new user-facing label must exist in English, Albanian and German maps in `NaviromStrings.kt`.
- Preserve pre-existing uncommitted work. Do not stage `docs/superpowers/plans/2026-12-05-download-efficiency.md`, `docs/superpowers/plans/2026-12-05-playback-snappiness.md` or `.superpowers/`.
- Run unit tests with `./gradlew testDebugUnitTest`; assemble with `./gradlew assembleDebug`.
- Stage and commit only the files named by the current task.

## Review Focus

- A MediaStore track with `DATE_ADDED == 0` or a failed scan must fall back to file modification time and still sort last as "unknown" in oldest-first order.
- Disabled local folders must not contribute songs, albums or artists anywhere in Local Files.
- Blank or duplicate album/artist metadata must group safely (album IDs disambiguate; artist credits split; blank album names fall back to a stable key).
- Tapping a local album must show its local tracks without a Subsonic request.
- Search must be case-insensitive, survive blank queries, and selection actions must act only on visible (searched) items.
- All new strings must exist in every language map.

---

### Task 1: Pure local library model

**Files:**
- Create: `app/src/main/java/com/labix/navirom/ui/util/LocalLibrary.kt`
- Create: `app/src/test/java/com/labix/LocalLibraryTest.kt`
- Modify: `app/src/main/java/com/labix/navirom/data/model/Models.kt`

**Interfaces:**
- Consumes: `NaviromTrack`, `NaviromAlbum`, `NaviromArtist`, `LocalMusicFolder`, `LocalArtistCatalog.artistNames`
- Produces:
  - `enum class LocalFilesSubTab(val labelKey: String) { FOLDERS, SONGS, ALBUMS, ARTISTS }`
  - `enum class LocalSortOrder(val labelKey: String) { NAME_ASC, NAME_DESC, DATE_NEWEST, DATE_OLDEST, ARTIST_ASC, DURATION_LONGEST, DURATION_SHORTEST }`
  - `data class LocalAlbumGroup(val album: NaviromAlbum, val tracks: List<NaviromTrack>)`
  - `data class LocalArtistGroup(val artist: NaviromArtist, val tracks: List<NaviromTrack>)`
  - `object LocalLibrarySort` with:
    - `fun enabledLocalFolders(folders: List<LocalMusicFolder>, disabledFolderIds: Set<String>): List<LocalMusicFolder>`
    - `fun enabledLocalTracks(folders: List<LocalMusicFolder>, disabledFolderIds: Set<String>): List<NaviromTrack>`
    - `fun buildAlbums(tracks: List<NaviromTrack>): List<LocalAlbumGroup>`
    - `fun buildArtists(tracks: List<NaviromTrack>): List<LocalArtistGroup>`
    - `fun sortTracks(tracks: List<NaviromTrack>, order: LocalSortOrder): List<NaviromTrack>`
    - `fun sortFolders(folders: List<LocalMusicFolder>, order: LocalSortOrder): List<LocalMusicFolder>`
    - `fun sortAlbums(albums: List<LocalAlbumGroup>, order: LocalSortOrder): List<LocalAlbumGroup>`
    - `fun sortArtists(artists: List<LocalArtistGroup>, order: LocalSortOrder): List<LocalArtistGroup>`
    - `fun tracksForAlbum(tracks: List<NaviromTrack>, albumId: String): List<NaviromTrack>`
  - `fun LocalFilesSubTab.sortOptions(): List<LocalSortOrder>`
  - `fun LocalFilesSubTab.defaultSortOrder(): LocalSortOrder`
  - `fun filterLocalFolders(folders: List<LocalMusicFolder>, query: String): List<LocalMusicFolder>`
  - `fun filterLocalTracks(tracks: List<NaviromTrack>, query: String): List<NaviromTrack>`
  - `fun filterLocalAlbums(albums: List<LocalAlbumGroup>, query: String): List<LocalAlbumGroup>`
  - `fun filterLocalArtists(artists: List<LocalArtistGroup>, query: String): List<LocalArtistGroup>`
- `NaviromTrack` gains `val dateAddedSeconds: Long = 0L` next to `sizeBytes`.

- [ ] **Step 1: Write the failing model tests**

Create `app/src/test/java/com/labix/LocalLibraryTest.kt` with a `localTrack(...)` helper that sets `artistId = "local_folder_1"`, `albumId = "local_folder_1"` by default, and `dateAddedSeconds` from a parameter. Write these tests (and any helper setup they need):

- `sortTracks_ordersByTitleBothWays`
- `sortTracks_ordersByAddedDateAndKeepsUnknownLast`
- `sortTracks_ordersByArtistThenDuration`
- `buildAlbums_groupsByAlbumIdAndFallsBackToAlbumName`
- `buildArtists_splitsCreditsAndCountsAlbums`
- `sortAlbums_ordersByNewestAndOldestTrackDate`
- `sortFolders_ordersByNameAndDate`
- `enabledLocalFolders_excludesDisabledAndEmptyFolders`
- `enabledLocalTracks_onlyReturnsEnabledFolderTracks`
- `filters_matchCaseInsensitiveTextAndIgnoreBlankQueries`
- `tracksForAlbum_matchesFallbackKeyForBlankAlbumId`
- `subTabDefaultsAndSortOptions_matchTheDesign`

Cover exactly these assertions:

```kotlin
sortTracks(NAME_ASC)  -> ["alpha", "Beta", "Gamma"]
sortTracks(NAME_DESC) -> ["Gamma", "Beta", "alpha"]

// dates: old=100, undated=0, new=300
sortTracks(DATE_NEWEST) -> ["new", "old", "undated"]
sortTracks(DATE_OLDEST) -> ["old", "new", "undated"]

// artists/titles: Alpha/C, Alpha/A, Zed/B
sortTracks(ARTIST_ASC).map { it.artist + "/" + it.title } -> ["Alpha/A", "Alpha/C", "Zed/B"]
sortTracks(DURATION_LONGEST) -> durations [300, 100, 50]

buildAlbums(two tracks albumId=local_folder_1, one albumId=local_folder_2, one blank albumId with album="Loose")
  -> 3 groups; local_folder_1 songCount=2 and duration=150;
     blank-album group id "local_album:loose"

buildArtists(tracks "Artist A feat. Artist B" on album 1, "Artist B" album 2, "Artist A" album 2)
  -> Artist A tracks=2 albums=2; Artist B tracks=2 albums=2

// album a has one track date=300; album b has tracks date=100 and 200
sortAlbums(DATE_NEWEST) -> [a, b]; sortAlbums(DATE_OLDEST) -> [b, a]

// folder Beta date=300, folder Alpha date=100
sortFolders(NAME_ASC) -> [Alpha, Beta]
sortFolders(DATE_NEWEST) -> [Beta, Alpha]
sortFolders(DATE_OLDEST) -> [Alpha, Beta]

enabledLocalFolders with folder "disabled" in the disabled set -> excludes it
enabledLocalTracks -> only tracks from enabled, non-empty folders

filterLocalTracks("  ") -> all; filterLocalTracks("ART") -> case-insensitive artist match;
filterLocalTracks("missing") -> empty
filterLocalFolders("second") -> matches displayPath; filterLocalAlbums/filterLocalArtists match name
tracksForAlbum(tracks with blank albumId + album "Loose", "local_album:loose") -> that track

SONGS.defaultSortOrder() == DATE_NEWEST
ALBUMS.defaultSortOrder() == NAME_ASC
SONGS.sortOptions() contains ARTIST_ASC and DURATION_LONGEST
ALBUMS.sortOptions() does not contain DURATION_LONGEST
```

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests com.labix.LocalLibraryTest`
Expected: compilation failure because `LocalLibrarySort`, `LocalSortOrder` and `dateAddedSeconds` do not exist.

- [ ] **Step 3: Implement the model and pure helper**

In `Models.kt`, add `val dateAddedSeconds: Long = 0L` to `NaviromTrack` after `sizeBytes`.

In `LocalLibrary.kt`:

- Album grouping key: `track.albumId.ifBlank { "local_album:${track.album.trim().lowercase()}" }`.
- Album value: first track's `album`, `artist`, `artistId`, `coverArtId`, `coverArtUrl`; `songCount`, summed `durationSeconds`, first non-null `year`, first non-blank `genre`.
- Artist grouping: `LocalArtistCatalog.artistNames(track.artist)` produces one entry per displayed name; distinct tracks by `id`; `albumCount` = distinct album keys; id = `"local_artist:${name.lowercase()}"`.
- Initial aggregation order: name ascending.
- Name sorts are lowercase comparisons with the other field as tie-breaker (artist then title for tracks; artist then name for albums).
- `DATE_NEWEST` uses `maxOfOrNull { it.dateAddedSeconds } ?: 0L` descending.
- `DATE_OLDEST` uses `minOfOrNull { it.dateAddedSeconds.takeIf { d -> d > 0 } } ?: Long.MAX_VALUE`; unknown dates sort last, tie-break by name.
- Duration sorts are descending/ascending with title/name tie-breakers.
- `sortOptions()`: Folders = newest, oldest, A–Z, Z–A; Songs adds artist, longest, shortest; Albums adds artist; Artists = newest, oldest, A–Z, Z–A.
- `defaultSortOrder()`: `DATE_NEWEST` only for SONGS, `NAME_ASC` otherwise.
- Search filters trim the query and return the input unchanged when blank; comparisons use `contains(..., ignoreCase = true)`.

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests com.labix.LocalLibraryTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/labix/navirom/ui/util/LocalLibrary.kt app/src/test/java/com/labix/LocalLibraryTest.kt app/src/main/java/com/labix/navirom/data/model/Models.kt
git commit -m "feat: add local library grouping and sorting"
```

---

### Task 2: Capture real added dates while scanning

**Files:**
- Modify: `app/src/main/java/com/labix/navirom/data/local/LocalAudioRepository.kt`
- Create: `app/src/test/java/com/labix/LocalTrackDateTest.kt`

**Interfaces:**
- Produces: `internal fun resolveDateAddedSeconds(mediaStoreSeconds: Long, lastModifiedMillis: Long): Long`
- `NaviromTrack.dateAddedSeconds` is populated for both MediaStore hits and directory-fallback files.

- [ ] **Step 1: Write the failing date tests**

Create `LocalTrackDateTest.kt` with these three tests:

- `usesMediaStoreDateWhenPresent`: `assertEquals(1_700_000_000L, resolveDateAddedSeconds(1_700_000_000L, 1L))`
- `fallsBackToFileModifiedTimeInSeconds`: `assertEquals(1_700_000_000L, resolveDateAddedSeconds(0L, 1_700_000_000_123L))`
- `keepsUnknownDatesAtZero`: `assertEquals(0L, resolveDateAddedSeconds(0L, 0L))`

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests com.labix.LocalTrackDateTest`
Expected: compilation failure because `resolveDateAddedSeconds` does not exist.

- [ ] **Step 3: Implement the resolver and scanner fields**

In `LocalAudioRepository.kt`:

- Add `MediaStore.Audio.Media.DATE_ADDED` to the projection and read it with `getColumnIndexOrThrow`.
- Set `dateAddedSeconds = resolveDateAddedSeconds(mediaStoreDateAdded, file?.lastModified() ?: 0L)` in the MediaStore branch.
- Set `dateAddedSeconds = resolveDateAddedSeconds(0L, audioFile.lastModified())` in the direct-scan fallback branch.
- Add the top-level function:

```kotlin
internal fun resolveDateAddedSeconds(mediaStoreSeconds: Long, lastModifiedMillis: Long): Long =
    if (mediaStoreSeconds > 0L) mediaStoreSeconds
    else (lastModifiedMillis / 1000L).coerceAtLeast(0L)
```

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests com.labix.LocalTrackDateTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/labix/navirom/data/local/LocalAudioRepository.kt app/src/test/java/com/labix/LocalTrackDateTest.kt
git commit -m "feat: record local track added dates"
```

---

### Task 3: Add local-files strings in all three languages

**Files:**
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromStrings.kt`
- Create: `app/src/test/java/com/labix/NaviromStringsLocalFilesTest.kt`

**Interfaces:**
- Produces: `internal fun NaviromStrings.contains(key: String, language: AppLanguage): Boolean`
- Keys: `local_tab_folders`, `local_files_search_hint`, `local_no_songs`, `local_no_albums`, `local_no_artists`, `sort_oldest`, `sort_name_desc`, `sort_duration_longest`, `sort_duration_shortest`, `sort_control`.

- [ ] **Step 1: Write the failing key test**

Create `NaviromStringsLocalFilesTest.kt` that iterates the ten keys above and asserts `NaviromStrings.contains(key, language)` is true for every `AppLanguage.entries` value.

- [ ] **Step 2: Run the test to verify it fails**

Run: `./gradlew testDebugUnitTest --tests com.labix.NaviromStringsLocalFilesTest`
Expected: compilation failure because `contains` does not exist.

- [ ] **Step 3: Add the function and the copy**

Add to `NaviromStrings`:

```kotlin
internal fun contains(key: String, language: AppLanguage): Boolean = when (language) {
    AppLanguage.GERMAN -> germanStrings.containsKey(key)
    AppLanguage.ALBANIAN -> albanianStrings.containsKey(key)
    AppLanguage.ENGLISH -> englishStrings.containsKey(key)
}
```

Add the keys with this exact copy:

| Key | English | Albanian | German |
| --- | --- | --- | --- |
| local_tab_folders | Folders | Dosjet | Ordner |
| local_files_search_hint | Search local files… | Kërko në skedarët lokalë… | Lokale Dateien durchsuchen… |
| local_no_songs | No local songs found | Nuk u gjetën këngë lokale | Keine lokalen Titel gefunden |
| local_no_albums | No local albums found | Nuk u gjetën albume lokale | Keine lokalen Alben gefunden |
| local_no_artists | No local artists found | Nuk u gjetën artistë lokalë | Keine lokalen Künstler gefunden |
| sort_oldest | Oldest added | Shtuar më herët | Älteste zuerst |
| sort_name_desc | Name (Z-A) | Emri (Z-A) | Name (Z-A) |
| sort_duration_longest | Longest first | Më të gjatat së pari | Längste zuerst |
| sort_duration_shortest | Shortest first | Më të shkurtrat së pari | Kürzeste zuerst |
| sort_control | Sort current list | Rendit listën aktuale | Aktuelle Liste sortieren |

- [ ] **Step 4: Run the test to verify it passes**

Run: `./gradlew testDebugUnitTest --tests com.labix.NaviromStringsLocalFilesTest`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/labix/navirom/ui/NaviromStrings.kt app/src/test/java/com/labix/NaviromStringsLocalFilesTest.kt
git commit -m "feat: add local files and sorting strings"
```

---

### Task 4: Build the Local Files content composable

**Files:**
- Create: `app/src/main/java/com/labix/navirom/ui/screens/LocalFilesContent.kt`
- Modify: `app/src/main/java/com/labix/navirom/ui/screens/LibraryScreen.kt` (visibility only: change `private fun SelectionActionBar` and `private fun EditorialSubTabItem` to `internal fun`)

**Interfaces:**
- Consumes: Task 1 helpers, Task 3 strings, `TrackListItem`, `AlbumCard`, `ArtistCard`, `SelectionActionBar`, `EditorialSubTabItem`.
- Produces:

```kotlin
@Composable
fun LocalFilesContent(
    subTab: LocalFilesSubTab,
    onSubTabSelected: (LocalFilesSubTab) -> Unit,
    sortOrder: LocalSortOrder,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    localTracks: List<NaviromTrack>,
    localFolders: List<LocalMusicFolder>,
    disabledLocalFolderIds: Set<String>,
    currentTrack: NaviromTrack?,
    isPlaying: Boolean,
    downloadStatuses: Map<String, DownloadStatus>,
    downloadProgresses: Map<String, Float>,
    favoriteIds: List<String>,
    appLanguage: AppLanguage,
    miniPlayerVisible: Boolean,
    isScanningLocalAudio: Boolean,
    onRequestLocalScan: () -> Unit,
    onGoToSettings: () -> Unit,
    onToggleLocalFolder: (String) -> Unit,
    onSelectAllLocalFolders: () -> Unit,
    onDeselectAllLocalFolders: () -> Unit,
    onSelectAlbum: (String) -> Unit,
    onSelectArtist: (String) -> Unit,
    onTrackClick: (NaviromTrack, List<NaviromTrack>) -> Unit,
    onPlayAll: (List<NaviromTrack>) -> Unit,
    onShuffleAll: (List<NaviromTrack>) -> Unit,
    onSmartShuffle: ((List<NaviromTrack>?) -> Unit)?,
    onPlayTracksNext: ((List<NaviromTrack>) -> Unit)?,
    onAddTracksToQueue: ((List<NaviromTrack>) -> Unit)?,
    onToggleFavorite: (String) -> Unit,
    onDownloadTrack: (NaviromTrack) -> Unit,
    onPlayNext: (NaviromTrack) -> Unit,
    onAddToQueue: (NaviromTrack) -> Unit,
    modifier: Modifier = Modifier
)
```

- [ ] **Step 1: Create the file with the four local views**

Layout: outer `Column(fillMaxSize())` containing a horizontally scrolling row of four `EditorialSubTabItem`s, a single `OutlinedTextField` (generic local search, clear button), then a `Box(fillMaxSize())` with the active view.

Counts in the sub-tab labels come from enabled folders, tracks, built albums and built artists. Search text uses `filterLocal*` on the sorted lists.

Folders view: move the existing on-device banner, expandable folder cards, play/shuffle/queue/play-next actions and empty-state card from `LibraryScreen.kt` (currently the `LibrarySubTab.LIBRARIES ->` body, banner + folder list). Remove the old search item; the shared search field above replaces it. Keep `remember { mutableStateOf(false) }` per folder for expansion, `onRequestLocalScan` for refresh/scan, `onGoToSettings` for the empty state.

Songs view: `LazyColumn` with a header row showing count, Play All, Shuffle and Smart Shuffle; then `TrackListItem` rows with cover art, favorite/download/queue actions and long-press selection. Selection stores track IDs and calls `onAddTracksToQueue` with the selected visible tracks.

Albums view: `LazyVerticalGrid(GridCells.Adaptive(160.dp))` over `LocalAlbumGroup`s, keyed by `album.id`. Click opens `onSelectAlbum(album.id)`. Long-press selection stores album IDs and queues the selected groups' tracks via `onAddTracksToQueue`.

Artists view: `LazyVerticalGrid(GridCells.Adaptive(140.dp))` over `LocalArtistGroup`s, keyed by `artist.id`. Click opens `onSelectArtist(artist.id)`. Long-press selection stores artist IDs and queues the selected groups' tracks via `onAddTracksToQueue`.

For both grids and the song list, use the same long-press ripple pattern as the removed tabs (`rippleTrigger`, `rippleOriginIndex`, `rippleVisibleIds`, reset after 4.4 s) and a `BackHandler` that clears selection. Reset all selections when `subTab` changes. Show `SelectionActionBar` only while the matching selection mode is active; `onSelectAll` uses only the visible/search-filtered list.

Empty Songs/Albums/Artists views show the matching `local_no_*` string plus a short text button using `str("scan_device_folders")` that calls `onRequestLocalScan`.

- [ ] **Step 2: Verify it compiles**

Run: `./gradlew compileDebugKotlin`
Expected: BUILD SUCCESSFUL (the composable is not wired yet).

- [ ] **Step 3: Commit**

```bash
git add app/src/main/java/com/labix/navirom/ui/screens/LocalFilesContent.kt app/src/main/java/com/labix/navirom/ui/screens/LibraryScreen.kt
git commit -m "feat: add local files songs albums and artists views"
```

---

### Task 5: Wire navigation and the header sort menu

**Files:**
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromViewModel.kt` (enum only)
- Modify: `app/src/main/java/com/labix/navirom/ui/screens/LibraryScreen.kt`

**Interfaces:**
- Consumes: Task 4 `LocalFilesContent`, Task 1 `LocalFilesSubTab` / `LocalSortOrder` / `sortOptions()` / `defaultSortOrder()`.
- Produces: `LibrarySubTab` order `OVERVIEW, LIBRARIES, NEWEST, QUICK_MIX, RECENT, GENRES`; `LibraryScreen` local state for sub-tab and four sort orders; `GreetingHeader(... showSortButton, sortOptions, selectedSortOrder, onSortSelected)`.

- [ ] **Step 1: Remove the three top-level tabs**

In `NaviromViewModel.kt`, replace the `LibrarySubTab` enum with:

```kotlin
enum class LibrarySubTab {
    OVERVIEW,
    LIBRARIES,
    NEWEST,
    QUICK_MIX,
    RECENT,
    GENRES
}
```

In `LibraryScreen.kt`:

- Delete the `LibrarySubTab.SONGS ->`, `LibrarySubTab.ALBUMS ->` and `LibrarySubTab.ARTISTS ->` when-branches entirely.
- Delete `albumsGridState`, `artistsGridState`, `songsListState`.
- Delete the old multi-select state block (`isAlbumSelectionMode` through the `BackHandler`, including ripple state/functions and the two `LaunchedEffect`s).
- Delete the global search field block and `isSearchVisible`.
- Delete `filteredAlbums`, `filteredArtists`, `artistMatchesSource`, `localArtistNames` and `searchQuery`.
- Keep `albumMatchesSource` and `localAlbumNames` for the Overview/Newest source filter.
- Remove now-unused `delay` import; keep `BackHandler` (still used by album detail in the same file).

- [ ] **Step 2: Add local state and the five-tab top row**

Inside `LibraryScreen` before the layout, replace the old `librarySearchQuery` declaration with:

```kotlin
var localSearchQuery by rememberSaveable { mutableStateOf("") }
var localSubTab by rememberSaveable { mutableStateOf(LocalFilesSubTab.FOLDERS) }
var localFolderSort by rememberSaveable { mutableStateOf(LocalFilesSubTab.FOLDERS.defaultSortOrder()) }
var localSongSort by rememberSaveable { mutableStateOf(LocalFilesSubTab.SONGS.defaultSortOrder()) }
var localAlbumSort by rememberSaveable { mutableStateOf(LocalFilesSubTab.ALBUMS.defaultSortOrder()) }
var localArtistSort by rememberSaveable { mutableStateOf(LocalFilesSubTab.ARTISTS.defaultSortOrder()) }
val activeLocalFolderCount = remember(localFolders, disabledLocalFolderIds) {
    localFolders.count { it.tracks.isNotEmpty() && !disabledLocalFolderIds.contains(it.id) }
}
val activeLocalSort = when (localSubTab) {
    LocalFilesSubTab.FOLDERS -> localFolderSort
    LocalFilesSubTab.SONGS -> localSongSort
    LocalFilesSubTab.ALBUMS -> localAlbumSort
    LocalFilesSubTab.ARTISTS -> localArtistSort
}
fun setActiveLocalSort(order: LocalSortOrder) {
    when (localSubTab) {
        LocalFilesSubTab.FOLDERS -> localFolderSort = order
        LocalFilesSubTab.SONGS -> localSongSort = order
        LocalFilesSubTab.ALBUMS -> localAlbumSort = order
        LocalFilesSubTab.ARTISTS -> localArtistSort = order
    }
}
```

Top row items: Overview, Local Files, Newest, Quick Mix, Recent. Keep the existing count suffixes for Local Files, Newest, Quick Mix and Recent; the Local Files count uses `activeLocalFolderCount`.

Replace the entire `LibrarySubTab.LIBRARIES ->` body with `LocalFilesContent(...)` passing every parameter from the interfaces block, `sortOrder = activeLocalSort`, `searchQuery = localSearchQuery`, `onSearchQueryChange = { localSearchQuery = it }`, `onRequestLocalScan = requestLocalPermission`, and `onSubTabSelected = { localSubTab = it }`.

In the Quick Mix albums card, replace the subtitle with `"$activeLocalFolderCount ${str("subtab_albums").lowercase()}"` and the click with:

```kotlin
onClick = {
    localSubTab = LocalFilesSubTab.ALBUMS
    onSubTabSelected(LibrarySubTab.LIBRARIES)
}
```

- [ ] **Step 3: Add the sort button to GreetingHeader**

At the `GreetingHeader(...)` call site, pass:

```kotlin
showSortButton = subTab == LibrarySubTab.LIBRARIES,
sortOptions = localSubTab.sortOptions(),
selectedSortOrder = activeLocalSort,
onSortSelected = ::setActiveLocalSort,
```

Extend `GreetingHeader` with those four parameters. Wrap the existing source-filter surface and the new sort control in a `Row(horizontalArrangement = Arrangement.spacedBy(8.dp))`. Render the sort control only when `showSortButton`:

- 40 dp circular `Surface`, `Icons.Filled.Sort`, content description `str("sort_control")`, testTag `greeting_sort_toggle`.
- A `DropdownMenu` anchored to it. One `DropdownMenuItem` per `sortOptions`, text `str(order.labelKey)`, trailing `Icons.Filled.Check` for the selected option, testTag `sort_option_${order.name.lowercase()}`.
- Selecting an option calls `onSortSelected(order)` and closes the menu.

- [ ] **Step 4: Verify compile and existing tests**

Run: `./gradlew testDebugUnitTest compileDebugKotlin`
Expected: BUILD SUCCESSFUL, no test failures.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/labix/navirom/ui/NaviromViewModel.kt app/src/main/java/com/labix/navirom/ui/screens/LibraryScreen.kt
git commit -m "feat: move songs albums and artists into local files"
```

---

### Task 6: Resolve local albums without the server

**Files:**
- Modify: `app/src/main/java/com/labix/navirom/ui/NaviromViewModel.kt`
- Modify: `app/src/main/java/com/labix/navirom/data/local/LocalArtistCatalog.kt`
- Modify: `app/src/test/java/com/labix/LocalArtistCatalogTest.kt`

**Interfaces:**
- Consumes: `LocalLibrarySort.tracksForAlbum`, `NaviromTrack.dateAddedSeconds` (not used here), `TrackOrderingHelper`.
- Produces: `LocalArtistCatalog.find` accepts both a plain artist name and a `local_artist:` id.

- [ ] **Step 1: Write the failing artist-id test**

Add to `LocalArtistCatalogTest.kt`:

```kotlin
@Test
fun findAcceptsLocalArtistId() {
    val tracks = listOf(localTrack(id = "local_1", title = "Song A", artist = "Artist A", album = "Album One"))
    assertEquals(1, LocalArtistCatalog.find("local_artist:artist a", tracks)?.songs?.size)
}
```

- [ ] **Step 2: Run it to verify it fails**

Run: `./gradlew testDebugUnitTest --tests com.labix.LocalArtistCatalogTest`
Expected: FAIL with 0 songs (or null).

- [ ] **Step 3: Implement local album and artist resolution**

In `LocalArtistCatalog.find`, derive the lookup name with:

```kotlin
val name = artistName.trim().removePrefix("local_artist:").trim()
```

In `NaviromViewModel.loadAlbumDetails`, before `subsonicClient.getAlbumDetails`:

```kotlin
val localAlbumTracks = LocalLibrarySort.tracksForAlbum(_localTracks.value, albumId)
if (localAlbumTracks.isNotEmpty()) {
    _currentAlbumTracks.value = TrackOrderingHelper.sortAlbumTracks(localAlbumTracks)
    return@launch
}
```

Add the `LocalLibrarySort` import. This branch must run before any Subsonic call.

- [ ] **Step 4: Run tests and compile**

Run: `./gradlew testDebugUnitTest --tests com.labix.LocalArtistCatalogTest compileDebugKotlin`
Expected: PASS and BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/labix/navirom/ui/NaviromViewModel.kt app/src/main/java/com/labix/navirom/data/local/LocalArtistCatalog.kt app/src/test/java/com/labix/LocalArtistCatalogTest.kt
git commit -m "feat: open local album and artist details offline"
```

---

### Task 7: Full verification

**Files:** none (verification only)

- [ ] **Step 1: Run the full unit-test suite**

Run: `./gradlew testDebugUnitTest`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 2: Assemble the debug app**

Run: `./gradlew assembleDebug`
Expected: BUILD SUCCESSFUL; APK at `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 3: Check the diff**

Run: `git diff --check && git status --short`
Expected: no whitespace errors; only intended files modified; pre-existing plan docs still unstaged.

- [ ] **Step 4: Manual UI check (emulator or device)**

Launch the existing `LandscapePlayerTest` AVD if no device is attached, install the APK and verify:

1. Top row shows exactly Overview, Local Files, Newest, Quick Mix, Recent.
2. Local Files shows Folders, Songs, Albums, Artists; counts are non-zero when music exists; empty tabs show the matching message.
3. Sort button appears only in Local Files, opens a menu whose options match the active sub-tab, and reorders immediately; the selected option has a check.
4. Search filters each sub-tab case-insensitively; clearing restores the list.
5. Long-press in Songs/Albums/Artists starts selection; "add to queue" adds the visible selection; Back cancels.
6. Tapping a local album opens detail with its songs even with the server unreachable; Back returns to Local Files → Albums.
7. Quick Mix's Albums card lands on Local Files → Albums.
8. Switch language to Albanian and German and confirm the new labels render translated.

Record any visual issue and fix it before declaring the task done.
