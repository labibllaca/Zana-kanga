# NFC Sticker Command Writing — Design

## Intent

When a user assigns a music folder to an NFC sticker, write a Navirom command onto the sticker so tapping it opens Navirom and starts shuffled playback from that selected folder. Existing NDEF data is replaced by the new command.

## Goals

- Write a versioned Navirom NDEF command containing the selected folder path and `play_random_folder` action.
- Replace existing NDEF records when writing; do not claim success unless writing succeeds.
- Read the command in the existing NFC trigger flow and start the requested folder playback.
- Continue to support already-registered stickers that have no Navirom command, using their UID-to-folder database mapping.
- Retain sticker registration, management, playback history, and current random-folder queue behavior.

## Non-goals

- Write executable code, arbitrary Android intents, or operating-system commands to tags; NDEF carries only a validated Navirom action and folder identifier.
- Change the existing 30-minute NFC playback session, sleep timer, or wake-alarm policies.
- Remove compatibility with old UID-only stickers or redesign sticker-management UI beyond the write/confirmation/error states needed for reliable registration.

## Constraints and Current Behavior

- `NfcStickersScreen` uses reader mode, captures a tag UID, and currently saves a UID → folder mapping without writing NDEF.
- `NfcTriggerActivity` handles `ACTION_TECH_DISCOVERED`, looks up the UID, and starts `NaviromPlaybackService`.
- `NaviromPlaybackService.runNfcTrigger` resolves the folder and builds a shuffled local-track queue.
- `LocalMusicFolder.id` is currently the folder path. The command will carry this path so playback can work from the tag even if the local sticker mapping is unavailable; the database record remains for management, labels, and history.
- NFC writes require an NDEF-capable, writable tag. Unsupported/read-only tags and I/O/capacity failures must be reported without saving a successful sticker registration.

## Approaches Considered

1. **Folder command in NDEF (recommended and selected):** Write a versioned Navirom MIME record with action `play_random_folder` and the selected folder path; replace the previous NDEF message. The trigger reads and validates the command, then starts playback. The existing UID mapping remains as fallback for old stickers. This makes the tag carry its intended action while preserving compatibility.
2. **Navirom marker plus UID database lookup:** Replace NDEF contents with an app marker but keep the folder only in the database. Smaller trigger change, but does not satisfy the requirement that the sticker itself specify what to start.
3. **Raw UID-only registration:** Keep current behavior. No tag data is written, so it does not meet the request.

## Proposed Format and Flow

- NDEF MIME type: `application/vnd.navirom.nfc-command+json`.
- Payload: JSON with a schema version, action `play_random_folder`, and selected folder path. Parse only supported versions/actions and reject blank or malformed paths.
- During sticker setup, after the user chooses a folder and presents a tag, inspect NDEF support and writeability. Write one Navirom record using `Ndef.writeNdefMessage`; that operation replaces the existing NDEF message. Then save/update the UID mapping only after successful write. Handle an existing registered UID as replacement of its command/mapping.
- If an existing sticker's folder is changed in management, require the user to present that same sticker and rewrite its command before updating the stored mapping; changing only its label does not require tag I/O.
- On tag tap, read the supported Navirom command and pass the validated folder path to the service. If no supported Navirom command exists, retain the current UID lookup path. Do not treat arbitrary NDEF text as a command.
- The service resolves tracks for the requested folder, uses the existing shuffled queue and policies, and records history using the tag UID when available.

## Open Implementation Calls

- Define the payload codec in a small NFC data-layer type with unit tests for valid, unsupported, malformed, and blank-folder payloads.
- Keep tag I/O off the main thread and surface actionable localized failures for unsupported, read-only, too-small, and write/I/O failure cases.
- Add tests for record replacement semantics at the NDEF-message construction boundary, command-first trigger dispatch, and UID fallback. Hardware-specific write/read validation requires a physical writable NFC tag; Compose/UI tests alone cannot prove physical tag I/O.
