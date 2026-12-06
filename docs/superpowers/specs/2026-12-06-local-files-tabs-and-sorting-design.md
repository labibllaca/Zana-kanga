# Local Files tabs and sorting — design

**Date:** 2026-12-06
**Status:** awaiting approval
**Scope:** Android app, `LibraryScreen`, local audio scanning, library strings

## Intent

The library top bar currently has eight tabs: Overview, Songs, Albums, Artists, Local Files,
Newest, Quick Mix, Recent. The user only browses local device music and finds the three
collection tabs unnecessary at the top level. They want those tabs moved into Local Files and a
single sort control beside the existing local/cloud/both button.

The result should be:

- Top bar: **Overview · Local Files · Newest · Quick Mix · Recent**
- Inside Local Files: **Folders · Songs · Albums · Artists**
- A sort button immediately left of the local/cloud/both button (top right), sorting the
  currently visible local list.

Everything inside Local Files is **on-device only**. Server music stays available through the
Overview, Newest and Quick Mix tabs and through the existing local/cloud/both filter.

## Goals

- Remove Songs, Albums and Artists from the top-level library navigation.
- Add a Local Files secondary tab row for Folders, Songs, Albums and Artists.
- Derive local albums and artists from the scanned local tracks; no server calls.
- Keep search, play all, shuffle, smart shuffle and long-press queue selection in the moved views.
- Add a sort menu with newest added, oldest added, A–Z, Z–A (plus artist/duration for songs).
- Make "added" sorting truthful by storing MediaStore `DATE_ADDED` (file-modified fallback) on
  each local track during the scan.

## Non-goals

- No redesign of Overview, Newest, Quick Mix or Recent.
- No changes to server browsing or the source filter behaviour.
- No new playlist management or tag editing.
- No sorting controls outside Local Files.

## UX

### Navigation

`LIBRARIES` remains the Local Files top tab. Its content gets a compact secondary row using the
existing editorial tab style:

`Folders (n) · Songs (n) · Albums (n) · Artists (n)`

The previously separate Songs/Albums/Artists top tabs are removed from `LibrarySubTab`, along
with their old full-library views. Quick Mix's Albums shortcut now opens Local Files → Albums.

The top-level library search field is removed because its only consumers were the removed tabs.
Local Files keeps one search field that filters whatever local sub-tab is active:

- Folders: folder name and display path
- Songs: title, artist, album
- Albums: album name, artist
- Artists: artist name

### Sort control

`GreetingHeader` shows a circular sort button next to the source-filter button whenever the
Local Files tab is active. Tapping opens a `DropdownMenu` with the options for the active
sub-tab; the current option is checked.

| Sub-tab | Options |
| --- | --- |
| Folders | Newest added, Oldest added, Name A–Z, Name Z–A |
| Songs | Newest added, Oldest added, Title A–Z, Title Z–A, Artist A–Z, Longest first, Shortest first |
| Albums | Newest added, Oldest added, Name A–Z, Name Z–A, Artist A–Z |
| Artists | Newest added, Oldest added, Name A–Z, Name Z–A |

Each sub-tab remembers its own choice for the session (`rememberSaveable`). Default is
Name A–Z for folders, albums and artists, and Newest added for songs.

For "added" sorting:

- Track date = MediaStore `DATE_ADDED`, falling back to file `lastModified()` for files found
  only by the directory fallback.
- Album / folder date = newest track date (oldest option uses the oldest track date).
- Artist date = newest track date.

### Lists

- **Folders**: existing on-device folder banner and expandable folder cards, unchanged apart
  from sorting and the shared search field.
- **Songs**: flat list of tracks from enabled local folders, with cover, favorite, download and
  queue actions; play all, shuffle and smart shuffle; long-press multi-select adds selected
  tracks to the queue.
- **Albums**: adaptive grid of albums derived by local `albumId` (folder). Clicking opens the
  existing album detail screen with local tracks. Long-press multi-select adds the selected
  albums' local tracks to the queue.
- **Artists**: adaptive grid derived from the local artist credit (same credit splitting as
  `LocalArtistCatalog`). Clicking opens the existing artist detail screen; long-press
  multi-select adds the selected artists' local tracks to the queue.

Empty states: each tab shows a short "nothing here yet" line with the existing local scan action
where sensible.

## Technical notes

- `NaviromTrack` gains `dateAddedSeconds: Long = 0L`. Server mappings are unaffected; local
  scanning fills it.
- A small pure helper (`LocalLibrarySort.kt`) owns the ordering logic so it can be unit-tested
  without Compose.
- Local albums are `NaviromAlbum` values built from active local tracks; local artists are
  `NaviromArtist` values. Both reuse existing cards.
- `NaviromViewModel.loadAlbumDetails` gets a first branch that resolves an album id against
  active local tracks before calling Subsonic.
- Local artist taps pass the artist name to `onSelectArtist`, which already routes through
  `LocalArtistCatalog.find`.
- All new labels are added to the English, Albanian and German string maps.
- The user's uncommitted change hiding the top search on Local Files is kept in spirit; the top
  search field is removed entirely instead of conditionally hidden.

## Testing

- Unit tests for newest/oldest/name/artist/duration ordering and album/artist aggregation.
- `./gradlew test` and a debug assemble must pass.
- Manual check of the five top tabs, four local sub-tabs, sort menu per sub-tab, local album and
  artist detail navigation, search filtering and long-press queue add.
