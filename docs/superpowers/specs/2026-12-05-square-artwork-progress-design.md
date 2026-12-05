# Square Artwork Playback Progress — Design

## Intent

When the Vinyl effect is disabled, retain current-track progress feedback but make its geometry match the square artwork instead of rendering circular progress around it.

## Scope and constraints

- Keep the existing circular vinyl platter, progress arc, and needle when Vinyl is enabled.
- When Vinyl is disabled, replace the circular progress treatment with a rounded-rectangle stroke following the cover's bounds.
- Preserve playback seeking and the existing elapsed/remaining time labels.
- Keep changes local to the player artwork and add a focused regression test for selecting the progress treatment.

## Approaches

1. Hide all circular artwork progress when Vinyl is off. Simplest, but removes the visual progress feedback the user asked to keep.
2. **Use a rounded-rectangle progress stroke when Vinyl is off (selected).** Preserves feedback while matching the square artwork; adds limited shape-specific drawing logic.

## Implementation call

Use one shared artwork-progress renderer with a vinyl mode that draws the current circular platter treatment and a non-vinyl mode that draws progress around a rounded rectangle. The non-vinyl mode must not draw circular framing rings or a circular needle. Keep the time labels and controls unchanged.
