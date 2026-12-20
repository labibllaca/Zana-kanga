# Paged Server Library — Design

## Intent

Make the Library easier to navigate by removing standalone **Newly Added** and **Recently Played** tabs, adding a focused **Server** browser parallel to **Local Files**, and avoiding an up-front download of the server's entire music catalog.

## Current behavior

- The top-level Library navigation is Overview, Local Files, Newly Added, Quick Mix, and Recently Played.
- Overview already contains recently played and newly-added sections.
- Local Files provides Folders, Songs, Albums, and Artists; it scans phone-stored music and derives album/artist groups locally.
- `LibraryScreen` currently cycles an All / Local / Server source filter.
- `NaviromViewModel.syncLibrary()` currently requests a fixed 300-song random sample through `getLibrarySongs()` (which delegates to `getRandomTracks()`), while albums and artists use separate requests. It does not provide a paged all-songs browser.
- `NaviromSubsonicClient` has no offset parameters on its current album or song-list methods. Navidrome's `search3` supports empty-query browsing and independent artist/album/song offsets; `getAlbumList2` supports size and offset.

## Goals

- Top-level Library destinations become **Overview**, **Local Files**, **Server**, and **Quick Mix**.
- Remove the standalone Newly Added and Recently Played tabs, while keeping their existing Overview content.
- Remove the All / Local / Server source filter. Overview and Quick Mix show combined local and server music; Local Files and Server remain source-specific.
- Server contains **Songs**, **Albums**, and **Artists** (no Folders subtab).
- Preserve local browsing behavior and controls.
- The Server view provides search, server-supported sorting where available, and applicable playback, favorite, download, and queue actions.
- Request an initial server page and fetch subsequent pages as the user scrolls near the end. Do not fetch the full catalog just to open the tab.
- Search follows the active view:
  - Local Files searches the scanned local catalog on-device.
  - Server searches Navidrome across the server catalog, not merely already-loaded pages; results are paged within the selected Songs, Albums, or Artists category.
  - Overview and Quick Mix search both local and server songs.
- Preserve the existing selected Navidrome music-folder scope, including multi-library selections, and avoid duplicate entities when aggregating results.

## Non-goals

- Remove Recently Played or Newly Added content from Overview.
- Redesign the Overview cards, Local Files categories, Quick Mix behavior, or playback controls.
- Download or cache the entire server catalog in the background.
- Offer client-only sorting that would appear to sort the full server library while only sorting the loaded pages.
- Add server Folders browsing.

## UX

### Navigation

Top-level: `Overview · Local Files · Server · Quick Mix`.

The source-filter toggle is removed. Overview and Quick Mix present the combined library. Local Files retains its existing `Folders · Songs · Albums · Artists` categories and behavior. Server uses `Songs · Albums · Artists`.

### Search

- Keep the existing search affordance, scoped to the active destination/category.
- Local Files filters its scanned tracks as it does today.
- Server sends a debounced query to Navidrome `search3`, requests only the active entity type, and paginates matching results using the corresponding offset.
- An empty Server query browses the active category using paginated requests.
- Overview and Quick Mix search the combined song catalog: local results are filtered on-device and server results come from paged Navidrome search. Mark each result's source so local/server matches are distinguishable.
- Clearing a query returns to the normal browse list. A response for a superseded query or library selection must not replace newer results.

### Server loading and sorting

- Use a modest fixed initial page (implementation default: 50 entities) and request the next page only when the list approaches its end.
- Use `search3` with empty query plus the selected category's count/offset for full-catalog Songs, Albums, and Artists pages; for unfiltered Albums, `getAlbumList2` is also suitable when applying its server-side sort modes. Use `search3` offsets for text search. Navidrome returns no matches for one-character search terms, so show a clear minimum-length hint instead of a misleading empty server result.
- Treat a short page as the end of results. Deduplicate by server entity ID when merging selected music folders.
- For partial multi-folder selections, request and track pages independently per selected folder, then append results in the existing selected-folder order and deduplicate IDs. Do not imply that the concatenated multi-folder stream is globally sorted across folders.
- Keep fetched pages for the current list/query so scrolling remains stable; do not prefetch all remaining pages.
- Offer only globally correct server-supported ordering. Albums can expose the `getAlbumList2` alphabetical-by-name and alphabetical-by-artist modes. Songs and Artists use the paged `search3` order and do not expose unsupported client-only sorting. Do not sort only the currently loaded page and imply that the whole catalog was sorted.
- Show initial loading, append loading, empty results, and inline retryable errors. Keep already-loaded results visible if appending the next page fails.

## Approaches

- **Extend LocalFilesContent to handle both local and server sources:** rejected because local scanning and remote paging have different data lifecycles, and combining them would increase regression risk in the existing local experience.
- **Dedicated Server browser with shared presentation elements (selected):** keep Local Files intact; add a server-focused screen that reuses existing track, album, and artist cards, with separate Navidrome paging/search state. This fits the existing source differences and keeps the implementation focused, accepting some screen-level wiring duplication.

## Constraints and calls

- Use existing Kotlin, Jetpack Compose, coroutines, and Subsonic/Navidrome client; add no dependency.
- Follow the existing visual language and typography.
- Support the user's current Navidrome server-library selection.
- Page size 50 is an implementation default and can be adjusted after device/server testing.
- Combined search results will be songs only in Overview and Quick Mix; server category search returns the selected entity type.
- Search debounce and pagination requests must be cancellable or guarded against stale results.
- Navidrome documents `search3` offsets and empty-query browsing, and `getAlbumList2` `size`/`offset` plus alphabetical ordering: [OpenSubsonic search3](https://opensubsonic.github.io/docs/endpoints/search3/) and [getAlbumList2](https://opensubsonic.github.io/docs/endpoints/getalbumlist2/).

## Acceptance criteria

- Top-level Library shows Overview, Local Files, Server, Quick Mix; Newly Added and Recently Played are absent there but their Overview sections remain.
- No All / Local / Server source-filter control remains in Library.
- Local Files behavior remains unchanged.
- Server has Songs, Albums, Artists and the applicable existing actions.
- Opening Server fetches only the first page for its active category; scrolling requests the next page, with no duplicate or skipped entities across page boundaries.
- Searching in Server finds matches beyond the loaded browse page and loads more matches on scroll; changing the query or server-library selection cannot show stale results.
- Overview and Quick Mix search matching songs from both sources.
- The screen remains usable for loading, empty, error, and append-failure states.
