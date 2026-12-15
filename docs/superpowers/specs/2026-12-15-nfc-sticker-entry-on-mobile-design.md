# NFC Sticker Entry on Mobile — Design

## Intent

Make NFC sticker setup reachable on phones. The current entry is attached to the separate primary Folders screen, but compact layouts do not expose primary navigation; the hamburger drawer is empty.

## Goals

- Add an **NFC stickers** entry to the existing **Music → Local Files → Folders** screen, which is reachable on the phone.
- Open the existing sticker management screen and preserve its current add/edit/delete behavior.
- Keep the existing primary Folders entry for expanded layouts; avoid changing global navigation.

## Non-goals

- Implement compact navigation for every primary screen.
- Move NFC setup into Settings or duplicate the sticker-management screen.
- Change sticker storage, NFC dispatch, playback, or sleep history behavior.

## Approaches

1. **Add the entry to Local Files → Folders (recommended).** Reuse the current management screen and view-model state; add a callback at the reachable local-folders screen. Small, phone-accessible change.
2. Add compact primary navigation. Makes all primary tabs reachable but is a broader navigation redesign unrelated to sticker setup.

## Chosen approach

The user selected approach 1. Place a clearly labeled NFC stickers action within the local Folders screen, where users can find their music folders. Reuse the existing `NfcStickersScreen`, saved sticker flow, and persistence. Do not remove the existing entry from the separate Folders screen.

## Verification

- Add a regression test or UI-level assertion that the local Folders screen exposes the NFC action and invokes navigation.
- Build and run the relevant tests.
- Install the incremented APK and confirm the action is visible and opens sticker management on the connected phone.
