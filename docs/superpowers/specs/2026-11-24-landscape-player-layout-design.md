# Landscape Player Layout — Design

Date: 2026-11-24
Status: Approved

## Intent

Make the full player easier to scan and use in landscape by using the available width instead of stacking artwork, playback controls, lyrics, and utility actions in one vertical column.

## Goals

- Put the album artwork/vinyl on the left and track information plus playback controls on the right.
- Place a one-line current-lyric preview below the main player area, followed by the existing secondary actions.
- Keep playback, seeking, vinyl interaction, and utility actions working as they do today.
- Preserve the existing compact/portrait player layout.

## Non-goals

- Redesigning the visual identity, colors, typography, vinyl artwork, or full lyrics screen.
- Changing playback behavior or the set of player actions.
- Reworking Dual Audio's secondary deck.

## Approaches

1. **A — Direct translation (chosen):** artwork/vinyl on the left; title, artist, seek bar, transport controls, repeat, and shuffle on the right; a single current-lyric line and the existing utility actions below. This most closely follows the requested arrangement. Its tradeoff is that track identity sits with the controls rather than directly under the artwork.
2. **B — Identity-led grouping:** artwork and title/artist on the left, playback controls on the right, then the same lyric and utility rows. This makes the artwork and track identity one group, but is less literal to the requested composition.
3. **Keep the vertical stack:** retain the current order and scroll it on short landscape windows. This requires the least change but does not solve the landscape scan/space problem, so it is not selected.

## Design direction

- Apply the two-column composition wherever the existing `usesWidePlayerLayout` rule selects the wide player. Do not add an orientation lock or a separate device-model check.
- Keep the current top action header (back, queue position, favorite).
- In the main area, show artwork/vinyl at left. On the right, show title and artist above the seek bar/time labels, with primary transport controls and repeat/shuffle grouped together.
- Below the main area, show only the current lyric line in the wide layout; keep it clickable to open the full lyrics view. Do not show the next lyric line there. If no preview text is available, do not reserve an empty lyric row.
- Keep the existing bottom utility actions (lyrics, artist/album, timer, audio routing/cast, queue, and applicable deck actions) in their current order and make them reachable when they exceed the available width.
- When Dual Audio is enabled, preserve the existing behavior in which the secondary deck occupies the preview area instead of the lyric preview. Keep the bottom utility actions available.
- Preserve the current color/theme treatment, vinyl scratching and rotation gestures, touch-target semantics, window insets, and portrait composition.
- Keep the existing full lyrics mode unchanged.

## Constraints and verification

- Native Kotlin/Jetpack Compose implementation centered in `FullPlayerModal.kt`; use the current adaptive width predicate and current callbacks/state.
- Preserve the current phone layout and all player interactions.
- Verify the build and relevant tests, then inspect representative wide-landscape and compact-portrait renders in light/dark themes. Check that controls remain reachable on short windows and that a long title or lyric does not break the layout.

## Implementation calls left to the builder

- Choose the exact artwork size and spacing within the current wide bounds while retaining usable controls and respecting insets.
- Decide whether the utility row needs horizontal scrolling or a compact wrap at narrower wide-window sizes, preserving its current order.
