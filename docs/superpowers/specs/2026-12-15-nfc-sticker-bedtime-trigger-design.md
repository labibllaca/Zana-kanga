# NFC Sticker Bedtime Trigger and Sleep Log — Design

Date: 2026-12-15
Status: Approved

## Intent

A sticker sits on the nightstand. Tapping it with the phone is the last gesture of the day: a
three-second "Gute Nacht, <name>" in the app's language appears over whatever is on screen,
random music from that sticker's local folder starts underneath, the shutdown actions already
saved in the app are applied, and the tap is recorded. Later the user can look back at their
bedtimes night by night, and per week and month.

The sticker is a trigger, not a container. It remembers one folder. Everything else — Bluetooth,
Wi-Fi, mobile data, location, lock screen — stays where it already lives, in the sleep timer's
saved options, so changing the bedtime routine never requires re-registering a sticker.

## Goals

- Register one or more NFC stickers, each bound to exactly one local music folder.
- Only registered stickers trigger; every other tag is ignored.
- On a registered tap, show a greeting for about three seconds: `greeting_night` plus the name
  already stored in the app (`user_custom_name`), in the app's language setting, falling back to
  `profile_default_name` when no name is set.
- Start shuffled playback from that sticker's folder using the existing scan, folder grouping and
  shuffle path, without overwriting the persisted queue or the saved last track and position.
- Apply the saved sleep-timer shutdown actions, with the screen lock (if enabled) happening after
  the greeting has faded.
- Record every trigger tap with time, sticker and folder.
- Show a sleep history: weekly view night by night first with the average underneath, monthly view
  with the month's nights and average.
- Add and manage stickers inside the app; change a sticker's folder without re-tapping when
  wanted, delete a sticker.
- Preserve existing local data (favorites, playlists, history, cached tracks) on upgrade.

## Non-goals

- Writing NDEF records to tags, cloning stickers, or encoding anything onto the sticker. Only the
  tag's identity is read; read-only and factory-locked tags work.
- Per-sticker shutdown actions, per-sticker greeting text, or per-sticker timers.
- Reacting to tags while the phone is locked or the screen is off.
- Widgets, Quick Settings tiles, voice triggers, or an automation/shortcut builder.
- Exporting, sharing, backing up or cloud-syncing the sleep log. It stays on the device.
- Deriving sleep duration, sleep quality or wake times; correlating with the wake alarm or Health
  Connect.
- Changing sleep timer, night timer, wake alarm, or random-folder-at-expiry behaviour.
- Multiple folders per sticker, folder groups, or playlists as sticker targets.

## Anti-goals

- Any NFC tag near the phone starting music.
- The tap leaving the user inside the app, or opening the library behind the greeting.
- Duplicating shutdown settings per sticker so they drift apart.
- Clearing local playlists/favorites/history when the new database version installs.
- Attaching a post-midnight tap to the wrong night.
- Turning the radios off when there is nothing to play.

## Approaches

1. **Everything through the main app.** The sticker tap opens `MainActivity`, which shows the
   greeting as a dialog and starts playback. One entry path and the least new machinery, but from
   the home screen the library flashes up behind the greeting and stays open afterwards. Rejected:
   it turns the tap into "open Navirom and it happens".
2. **A dedicated trigger screen (chosen).** A second activity with a translucent, no-history window
   receives the tag, shows only the greeting over whatever the user was doing, starts the playback
   service, applies the saved actions, and disappears after three seconds. With the app already
   open, the same activity sits over it and returns the user to it when it finishes — one code
   path, identical look in both cases.
3. **A background receiver with no screen.** Ruled out: Android 12+ forbids starting a media
   foreground service from a background broadcast receiver, and a receiver cannot show a
   three-second greeting anyway.

Folder selection reuses the app's already-scanned local folders (`localFolders`) and the existing
`SleepFolderSelection` / `LocalAudioRepository.groupTracksIntoFolders` path; a Storage Access
Framework picker is not needed and would duplicate discovery.

## Constraints

- `android.permission.NFC` is a normal install-time permission; add
  `<uses-feature android:name="android.hardware.nfc" android:required="false" />` so devices
  without NFC can still install, and hide/disable the sticker section when no adapter exists.
- Android delivers a tag to an app only with the screen on and the device unlocked. A tap at the
  lock screen does not reach the app; the setup screen says so plainly rather than promising
  otherwise.
- The trigger activity is in the foreground when it starts the playback service, which satisfies
  Android 12+ background foreground-service rules. The service must enter the foreground before
  playback, mirroring `ACTION_WAKE_ALARM`.
- Tag identity comes from `Tag.getId()` (UID), hex-encoded and compared case-insensitively. Cheap
  NTAG/Ultralight/Mifare stickers have stable UIDs; a tag that randomises its UID cannot be
  registered reliably and is documented as unsupported.
- `NaviromDatabase` is at version 5 with `fallbackToDestructiveMigration()`. Keep it untouched to
  preserve existing local data. Sticker configuration and sleep events live in a separate
  `navirom_sleep.db` Room database, version 1.
- Two greeting/trigger facts are read directly from the existing `navirom_prefs`
  SharedPreferences: `user_custom_name` and `app_language` (default `ALBANIAN`).
- No new third-party dependencies. minSdk 24, targetSdk 36. Version bump to versionCode 81 /
  versionName 1.65.16.
- Every new user-visible string exists in English, Albanian and German via `NaviromStrings`.

## Decisions taken with the user

- A specific registered sticker, not any tag.
- Multiple stickers, one folder each.
- Shutdown actions are the app's single saved set, applied by the trigger; not stored per sticker.
- Bedtime is the moment of the tap, not when the sleep timer later stops the music.
- Every sticker tap starts or restarts the existing 30-minute night timer; that timer's expiry
  only stops playback for the NFC session and must not re-run shutdown actions or start another
  random-folder queue.
- Greeting shows with the app both open and closed, always says good night, lasts about three
  seconds.
- Every sticker tap is logged and labelled with its sticker; nights without taps are gaps.
- Weekly view leads with the night-by-night pattern; the average comes underneath.
- Approach 2, the dedicated trigger screen.

## Calls made by the builder (adjustable without changing the feature)

- Unknown tag: the trigger activity finishes immediately and silently — no toast, no log.
- Taps between 00:00 and 11:59 belong to the previous calendar night. Within one night, the first
  tap is that night's bedtime; later taps are still stored but do not create a second night in the
  report.
- Week means the calendar week Monday–Sunday with previous/next navigation; month means the
  calendar month with previous/next navigation. Both start at the current one.
- If the sticker's folder is missing or has no playable tracks: show the greeting with a short
  "nothing to play" line, skip playback, skip the shutdown actions, and still log the tap.
- If the chosen folder is already the active queue and playing, a tap continues it rather than
  reshuffling.
- If the wake alarm is active, a tap does nothing (the alarm owns playback); the activity finishes
  silently.
- A valid tap starts/restarts a 30-minute playback countdown. Its expiry pauses the NFC folder
  session only; it must not call the existing general sleep-timer expiry routine, which would
  otherwise repeat shutdown actions and could start a second random folder.
- Sleep history lives as a new section in the existing Listening Stats screen, above the listening
  sections, with a Week/Month segmented toggle. A "Clear sleep log" action sits behind a confirm
  dialog.
- The sticker list lives under the Folders tab behind an "NFC stickers" row; the Add flow is
  choose folder → hold the tag, using NFC reader mode so the registration screen captures the tag
  instead of the trigger firing.

## Behaviour

### Setup and management

Folders tab → "NFC stickers" lists registered stickers: label (defaults to the folder name),
folder display path, last triggered time, and actions to change folder, rename and delete. Empty
state explains that without a sticker the app still works as before, with the sleep timer.

Add: pick a folder from `localFolders` (with the same "scan folders" affordance the sleep timer
uses when the list is empty), then a hold-to-scan sheet enables reader mode and waits for a tag. On
capture, the UID is stored with the folder. A UID that is already registered shows which sticker
holds it and offers to move it instead of silently duplicating. Sticker registration never writes
to the tag.

### Trigger

`NfcTriggerActivity` (translucent theme, no history, excluded from recents, not exported beyond
the NFC dispatch it needs) receives the tag dispatch and normalises the UID. A durable trigger
orchestrator owned by the playback service/application scope performs the lookup, one-time folder
resolution, log insert, playback start, saved shutdown actions and timer lifecycle; the activity
only renders the greeting and observes the result. This keeps work alive after the no-history
activity fades and avoids duplicate MediaStore scans.

- Not registered: finish immediately, silently.
- Registered: render the greeting overlay and ask the durable orchestrator to resolve that
  folder once. If playable, insert a sleep event, enter the foreground service, start the shuffled
  queue through `AudioPlayerController`, start/restart the 30-minute NFC playback countdown, and
  apply the saved `SleepTimerOptions` through the existing
  `DeviceConnectionManager.executeSleepTimerActions`, ignoring the timer's own
  `playRandomFromFolder` / `randomFolderPath` fields. After the greeting has faded, if the saved
  options include `lockScreen`, lock through the existing Device Admin path. The trigger work
  continues in its durable owner if the activity finishes; radio shutdown may outlast the greeting.
- Folder unusable (missing/empty/disabled): greeting plus the short line, no playback, no actions,
  no timer started, tap logged.
- Wake alarm active: finish silently.

The queue started this way is transient, like the sleep-timer folder playback: it does not
overwrite the persisted queue or the saved last-track/position, so leaving the app later returns
the user to their normal library state.

### Greeting

A full-screen translucent scrim with a centred card: `greeting_night` and the resolved name, for
3000 ms with ~200 ms fade in and out. No buttons; back press is swallowed; the activity does not
appear in recents. The name comes from `user_custom_name`, falling back to `profile_default_name`.
The language comes from `app_language`.

### Sleep log

Each trigger inserts a row: `tappedAt` epoch millis, sticker UID, sticker label at the time, folder
display path. A denied/failed tag is never logged.

Night attribution: a tap at 00:00–11:59 belongs to the previous calendar day's night; otherwise to
the calendar day. Every valid sticker tap is stored as its own event. Within a night the earliest
tap is bedtime; later taps are retained for the event count and sticker history but do not add
nights or change that night's bedtime. The report groups by the attributed night date, so a tap
after midnight and an evening tap can belong to the same night.

Weekly view: seven rows, Monday to Sunday, each with the night's weekday and date, the bedtime, a
visual marker relative to the week's spread, and "—" for nights without a tap. Footer: average
bedtime for the week and the number of nights recorded. Monthly view: the same row treatment for
every night of the month, with the month average, earliest night and latest night. Averages are
computed in minutes since a common reference so crossings of midnight do not skew them, and are
formatted back to HH:mm.

## Storage

New Room entities and DAOs in the separate `navirom_sleep.db` database, version 1:

- `nfc_stickers` — `uid` (primary key, normalised hex), `label`, `folderId`, `folderPath`,
  `createdAt`, `lastTriggeredAt`.
- `sleep_trigger_events` — auto-generated `id`, `tappedAt`, `stickerUid`, `stickerLabel`,
  `folderPath`, indexed by `tappedAt`.

The separate database is excluded from both cloud backup and device transfer; the existing
`navirom_music.db` retains its current backup policy. No migration of the version-5 music database
is required. Sticker rows are deleted with their sticker; sleep events keep their stored label and
path so deleting a sticker does not rewrite history.

NDEF compatibility: at registration, detect tags with existing NDEF records and explain that
Android may route them to another app; do not write or erase them. Recommend blank/unformatted
UID stickers for reliable dispatch. If a tag cannot be dispatched back to Navirom, show this
limitation during setup rather than claiming every read-only tag is compatible.

## Testing

Pure JVM unit tests (JUnit4, like the existing suite):

- Tag key normalisation: hex casing, byte formatting, empty/odd IDs rejected.
- Trigger decision policy: unknown tag, registered tag, missing folder, empty folder, wake alarm
  active, same-folder already playing.
- Night attribution: evening tap, post-midnight tap, exactly midnight, noon boundary.
- Aggregation: first-tap-wins per night, gaps, weekly average across midnight, monthly
  earliest/latest and average, empty history, single-night history, month/week boundaries.
- Name/greeting formatting fallbacks, including an empty name.

Manual verification on the device: register a real sticker, trigger with the app open and closed,
confirm the greeting looks right in all three languages, playback starts from the right folder, the
saved radios switch off, the lock happens after the greeting, and the sleep history shows the
night. Upgrade from version 80 to the new build and confirm playlists and favorites survive.

## Left to the builder

Layout and copy of the sticker list and registration sheet, the exact marker rendering in the
sleep rows, theme colours and spacing, haptics, accessibility labels, and how the "nothing to
play" line is worded in three languages.
