# Progress

This file records what is done, what is next, and each decision that is
different from the spec. Each phase lists the evidence: the commands that ran
and the screens that were checked.

## Decisions

- D1. The app is for general use. It is not for Google Play. The release is a
  signed APK that a user installs by hand. The Play Store rules do not apply,
  so the app uses `USE_EXACT_ALARM` and reads icon packs with a `<queries>`
  block.
- D2. Phase 9 keeps a short store listing text, because the spec asks for it.
  It also adds an install guide for a manual install.
- D3. Each phase has many small commits, one step in each commit. AGENTS.md
  asks for this. The spec asks for one commit at the end of a phase, so this
  is a deviation.
- D4. All text in the repository is in ASD-STE100 Simplified Technical
  English, as AGENTS.md asks. The Albanian UI strings are translations.
- D5. Toolchain: Gradle 9.8.1, AGP 9.4.1 (built-in Kotlin), Kotlin 2.4.21,
  KSP 2.3.15, Hilt 2.61, compile SDK 37.2, target SDK 37, min SDK 26.
  The Compose BOM 2026.12.00 needs compile SDK 37.1 or newer, so the project
  uses 37.2.
- D6. Detekt is not used. The detekt 1.x release line does not support
  Kotlin 2.4, and detekt 2 is an alpha. Ktlint 1.8.0 checks the style. A
  Gradle task, `checkThemeTokens`, does the "no hard-coded theme values" check
  that the spec asks for. `./gradlew check` runs it.
- D7. Launcher icon colors are XML resources in `:app`. The launcher cannot
  read the theme engine. The theme guard checks Kotlin code only.

## Phase 1: Foundation

Plan:
1. Gradle project, version catalog, the twelve modules of the spec.
2. Core model types.
3. Theme engine: `ThemeSpec` JSON with `schemaVersion`, migrations, share
   string, presets, Compose `MarginTheme`, WCAG contrast math.
4. Shared themed components in `:core:ui`.
5. Settings in DataStore, themes in app storage.
6. App shell: Hilt, single activity, edge to edge, splash screen, type-safe
   navigation, bottom bar or navigation rail.
7. Lint, theme guard, CI workflow.

Status: done.

Evidence:
- `./gradlew :core:model:test :core:theme:testDebugUnitTest`: 12 tests, 0
  failures (counted with `scripts/test-summary.sh`). The tests include a
  check that all preset text colors pass WCAG AA on their backgrounds.
- `./gradlew ktlintCheck checkThemeTokens`: pass. The theme guard found one
  real fault (a black dim layer) before it passed.
- `./gradlew :app:installDebug` on the emulator `margin_api36` (Pixel 6,
  API 36, Google APIs, arm64). The app starts. `am start -W` gave
  TotalTime 1425 ms for this first debug build.
- Screen checked: the dashboard placeholder with the bottom bar. Material You
  colors show.

## Phase 2: Notes

Plan:
1. Storage: a `NoteStore` interface, a SAF version with crash-safe writes
   (temp file, backup, rename, and recovery after a crash), and a plain
   folder version for tests.
2. Index: Room tables for notes, FTS4 search, tags, links, blocks with stable
   ids and edit times, mentions, reminders, and phrase feedback.
3. Scan: read only changed files, detect renames by content hash, remove
   deleted notes. Scan on start, on each return to the app, and every hour
   with WorkManager.
4. UI: folder picker (use a folder, or make a new folder inside one), tree
   and list browser, sort, pin, create, rename, move, trash with restore.
5. Editor: live Markdown styling, toolbar, undo and redo, autosave after
   800 ms, list continue on Enter, word count, wikilink suggestions,
   backlinks, conflict dialog (keep mine, keep theirs, save as copy).
6. Read mode with commonmark, with checkable tasks and links.
7. Search with highlighted results.

Decisions:
- D8. The Android folder picker does not allow the root of the storage. So
  "Make a new folder" lets the user pick a place, and the app makes a
  "Margin notes" folder in it. The app keeps the picked tree URI plus a
  `#sub=` fragment, because a persisted grant on a tree does not cover a
  child tree URI.
- D9. The app ignores folders whose name starts with a dot, such as
  `.obsidian`, `.git` and its own `.trash`.
- D10. The ktlint line limit is 160 characters, because Compose code has
  long lines.

Status: done. Date mention highlights in the editor come in phase 3.

Evidence:
- `./gradlew ktlintCheck checkThemeTokens :extraction:test :core:model:test
  testDebugUnitTest`: pass, 43 tests, 0 failures. The tests cover the block
  splitter, note parser, block tracker (LCS, moves, edits), crash recovery
  of the file store, and the indexer (first scan, changes, rename, delete)
  on an in-memory Room database with Robolectric.
- On the emulator, with sample notes pushed by adb to
  `/sdcard/Documents/TestNotes`:
  - The system folder picker gave a persistable grant. The tree showed
    `Projects` and `Welcome`.
  - The editor showed live styles. Typed text reached the file on disk
    after the autosave delay (`adb shell tail`). No temp file stayed.
  - Read mode showed tasks, links and tags. A tap on a task wrote `[x]` to
    the file. A tap on `[[Plans]]` opened `Projects/Plans.md`.
  - Search for "repo" found "report" with a highlight.
  - A file that adb wrote while the app was in the background showed after
    the app came back.
  - Long press, "Move to trash" moved the file to `.trash/`. Restore moved
    it back.

## Phase 3: Extraction

Plan:
1. `:extraction` API as in the spec (`DateExtractor`, `ExtractionContext`,
   `Candidate`), plus `ExtractionOptions` for the date order and the hours
   of day parts.
2. Rule parser. The words and templates of each language are JSON files in
   `extraction/src/main/resources/margin/lang/` (`en.json`, `sq.json`). The
   code holds the grammar only. A new language is a new JSON file.
3. A table of more than 300 test cases, written by
   `scripts/gen_extraction_cases.py` with expected values from Python date
   math, not from the Kotlin code.
4. ML Kit adapter in `:extraction-mlkit`, bound as an optional part.
5. Merge, plan classifier, sentences and titles.
6. Mention table, reconciliation after each index, user corrections.
7. Editor: underline mentions, chip with date and actions.

Decisions:
- D11. "next Friday" is the Friday of the next calendar week (weeks start on
  Monday). "Friday", "on Friday" and "this Friday" are the next Friday,
  today included. "last Friday" is the last Friday before today.
- D12. A date with no year is in this year, unless that is more than 60 days
  ago. Then it is in the next year. "the 12th" is in this month, or in the
  next month when the day has passed.
- D13. A bare hour from 1 to 6 ("at 3") means the afternoon. A time with a
  colon and no am or pm ("9:30", "15:00") is a 24-hour time.
- D14. Dotted dates (12.03) are always day first. Slash dates follow the
  setting, or the locale. A bare "1/2" or "3.5" is not a date, unless a date
  word such as "due", "by" or "afati" is in front of it.
- D15. "end of week" is Friday, or Sunday on Saturday and Sunday. "eod" is
  17:00. "tonight" is the evening hour (19:00 by default).
- D16. The plan classifier is a weighted sum of signals: future or past,
  time, plan verbs, unchecked task, imperative start, incidental words, and
  the confirm and dismiss history of the same phrase. The words are in the
  language files.
- D17. ML Kit has no Albanian model. Albanian text uses the rule parser
  only. ML Kit runs only when its model is on the device and the language
  of the block is supported. Every ML Kit call fails softly.
- D18. Mentions keep a `blockOffset`. When other blocks change, the app moves
  the span without a new scan of the block. Database version 2 adds this
  column with a migration.
- D19. A mention whose text leaves the note: AUTO is deleted. CONFIRMED,
  EDITED and DISMISSED stay as "not present". If the same text comes back,
  also in another block, the old user values come back. A dismissed text
  never comes back as a new mention.
- D20. Android uses the ICU regex engine. It refuses an unescaped `}` that
  the JVM accepts. A device test now runs the full parser table on Android.

Status: done. The model download UI is in phase 8 (onboarding). The on-device
LLM pass (spec item 7) is not built: it is optional, and the Gemini Nano APIs
are available on few devices. See "Open items" at the end of this file.

Evidence:
- `./gradlew :extraction:test :core:model:test testDebugUnitTest`: 509
  tests, 0 failures. They include 434 parser table cases (English and
  Albanian, fixed reference times, summer time changes, month and year
  rollover, leap years, day and month order, and 46 false positive traps),
  the plan classifier, the merge, the sentence and title helpers, and 11
  reconciliation tests on Room (edit, insert above, delete, dismiss then
  edit, user values win, moved text keeps the confirmation, rename, deleted
  note, feedback).
- `./gradlew :core:data:connectedDebugAndroidTest` on the emulator: 3 tests,
  0 failures. The full parser table passes on Android. The rule path took
  83 ms for 5,000 words (budget 150 ms). The Room migration from 1 to 2 keeps
  a user correction.
- JVM benchmark: 21 ms for 5,000 words (fastest of 5 runs).
- Screen checked: the editor underlines "next Friday at 3pm" in the accent
  color. A tap on it shows "Fri 11 Dec, 15:00, Suggestion" with calendar,
  edit, confirm and dismiss buttons.

## Phase 4: Calendar

Plan:
1. Month view with chips, a density color per day, and drag to another day.
2. Week and day timelines with an all-day section, and an agenda list.
3. Detail sheet: the source sentence with the date marked, open the note at
   that place, confirm, dismiss, change date, time and title.
4. Review inbox with swipe to confirm or dismiss.
5. Quick add writes to the daily note (`Daily/yyyy-MM-dd.md` by default).
6. Read-only device calendars, off by default.

Decisions:
- D21. In a daily note, each list item or task with no date of its own
  belongs to the day of the note. Relative dates in a daily note count from
  the date of the note. The heading of a daily note is not scanned.
- D22. The rule parser runs all languages for each block. ML Kit language
  detection called a mixed note "English", and that hid an Albanian date.
  The detected language now only selects the ML Kit model.
- D23. The plan classifier reads the line of the date, not the full block.
  A Markdown list item can hold many lines (lazy continuation).
- D24. A drag in the month view keeps the time of day. The snackbar offers to
  write the new date into the note as `yyyy-MM-dd` (with `HH:mm` when the
  entry has a time). The app writes only when the old date text is still at
  the same place in the file.
- D25. Headings score lower as plans, because "# This week" names a topic.

Status: done. The device calendar overlay was checked up to the permission
and the menu state. The emulator has no calendar account, so no device
events were shown.

Evidence:
- `./gradlew ktlintCheck checkThemeTokens :extraction:test :core:model:test
  testDebugUnitTest`: pass, 514 tests, 0 failures. New tests: daily note
  items and dates, mixed language tags, plan score by line, density levels.
- On the emulator, with a note of nine lines in English and Albanian:
  - Month view: chips on the right days, the workshop on 21 to 23 December,
    density colors.
  - Week view: "Team sync" at 09:00, "Lunch with Ana" at 12:00, "Takim me
    Bledin" on Thursday at 17:00, "Gym" on Tuesday at 18:00.
  - Detail sheet showed "Lunch with Ana next Wednesday at noon" with the date
    marked. Confirm worked. "Open the note" opened the editor at the date,
    and the editor chip said "Confirmed".
  - Inbox: a swipe to the right confirmed the item and removed it.
  - Quick add "Buy flowers at 5pm" wrote `- [ ] Buy flowers at 5pm` to
    `Daily/2026-12-04.md` (checked with `adb shell cat`).
  - Drag with `adb shell input draganddrop` moved the entry to another day.
    "Change the note text too" wrote `Buy flowers 2026-12-10 17:00` to the
    file.
  - "Show device calendars" asked for READ_CALENDAR. After Allow, the menu
    said "Hide device calendars".

## Phase 5: Reminders

Plan:
1. Reminder rows in Room (user data), with "at the time", "N minutes
   before" and "morning of the day".
2. AlarmManager: exact alarms when allowed, inexact alarms with a notice in
   the app when not.
3. Notifications with "Open" (opens the note at the date) and "Done"
   (confirms the entry).
4. Set all alarms again after boot, time change, zone change, app update,
   and after the dates of entries change.
5. Morning digest (off by default).
6. A guide against aggressive battery savers.

Decisions:
- D26. Android 13 and newer: `USE_EXACT_ALARM` (allowed for calendar apps,
  and there is no Play review here, see D1). Android 12 and 12L:
  `SCHEDULE_EXACT_ALARM` with `maxSdkVersion="32"`; when the user has not
  allowed it, the app uses inexact alarms and shows a notice with a button
  to the system setting. Android 11 and older: exact alarms always work.
- D27. A "before" reminder of an all-day entry counts from 09:00 of that day.
- D28. The app asks for POST_NOTIFICATIONS only when the user adds the first
  reminder.
- D29. The battery guide shows short steps per maker and a link to
  dontkillmyapp.com. The app opens the link in the browser. It does not read
  the site.

Status: done.

Evidence:
- `./gradlew ... testDebugUnitTest`: 519 tests, 0 failures. New: reminder
  time math (before a timed entry, all-day entry, morning of, across the
  summer time change, next digest).
- On the emulator:
  - A note with "Stretch break today at 02:47". In the detail sheet, "At the
    time" asked for the notification permission. After Allow,
    `dumpsys alarm` showed an RTC_WAKEUP alarm for 02:47:00 with
    `exactAllowReason=policy_permission`.
  - The app was reinstalled at 02:45:56. The alarm was still set.
  - At 02:47:04 `dumpsys notification` showed the notification on the
    "reminders" channel with the title "Stretch break".
  - A tap on the notification opened the note with the cursor at the date.

## Phase 6: Customization

Plan:
1. Settings with a small page stack: themes, layout, app icon, date finder,
   notes folder and daily notes, reminders, battery guide.
2. Theme gallery: presets and the themes of the user, apply, edit a copy,
   export as a `.margintheme` file, share as text, import from a file or a
   text with a preview first.
3. Theme editor with a live preview (notes list, editor, calendar) and five
   tabs: colors (with a WCAG AA check of eight text and background pairs),
   text (four font roles, size, line height, letter spacing), shape (radius,
   shadow, border, density), background (per screen: color, gradient,
   image, blur, dim, tint, parallax) and icons (style and icon pack).
4. Color picker: hue, saturation, brightness and opacity sliders, hex field,
   contrast against the matching background.
5. Eight bundled OFL font families, and import of .ttf and .otf files.
6. Icon packs that follow the ADW and Nova `appfilter.xml` convention.
7. Four launcher icons as `activity-alias`, and a pinned shortcut with a
   picture of the user.
8. Layout: start screen, bottom bar or side rail, tabs and their order, week
   start, 24-hour clock, follow the system dark mode.

Decisions:
- D30. Fonts: Inter, Lora, Nunito, Fraunces, Space Grotesk, Atkinson
  Hyperlegible, JetBrains Mono, IBM Plex Mono. All are SIL OFL 1.1. The
  license texts are in `core/theme/src/main/assets/licenses/`. Variable font
  files give each weight with a variation setting.
- D31. Android lets an app change its launcher icon only among icons in the
  app. The app ships four (Paper, Dark, Ink, Ember) as activity aliases, and
  says so on the app icon page. A pinned shortcut is the way to use any
  picture.
- D32. An icon pack replaces an in-app icon when the pack has an icon for a
  well-known app of the same kind, for example a calendar app for the
  calendar tab.
- D33. Parallax uses the gravity sensor, like a launcher wallpaper. The
  background sits behind the screen, so a scroll offset of the content does
  not reach it.
- D34. A tap on a theme shows it at once. With "follow the system", a theme
  that does not match the current mode turns that switch off.
- D35. The status bar and navigation bar icons follow the brightness of the
  theme, not of the system.

Status: done.

Evidence:
- Unit tests: 519, 0 failures. Lint and the theme guard pass.
- On the emulator:
  - The gallery showed each preset in its own colors and fonts (Paper in
    Lora, Lilac in Nunito).
  - A tap on "Fjord" made the calendar dark with Fjord colors. The status
    bar icons turned light.
  - "Edit a copy" opened the editor with the live preview and all eight
    contrast checks. A new accent (#7C3AED) changed the tag and the "Today"
    chip in the preview at once. A new code font changed the code sample.
    "Save and use" wrote `files/themes/user_62543e9e.json` with
    `"accent": "#7C3AED"` (read with `run-as`).
  - App icon "Ember": `dumpsys package` showed `.icon.Ember` enabled and the
    other aliases disabled. The home screen showed the Ember icon.
  - Layout, "Side rail": the navigation moved to a rail.
- Not checked on the device: icon pack icons (no icon pack on the
  emulator), font file import, background image import, pinned shortcut.

## Phase 7: Dashboard and widgets

Plan:
1. Dashboard of nine card kinds: today, next 7 days, review inbox count,
   recent notes, pinned notes, quick capture, mini month, tag cloud, this
   day last year. Edit mode: add, remove, change width (1 or 2 columns),
   move by drag and drop, and move with buttons for TalkBack. The layout is
   JSON in the settings.
2. Glance widgets: agenda (today and the next N days), month, quick
   capture (opens a small sheet that adds to the daily note), pinned note.
3. Widgets follow the app theme, or the wallpaper colors with the setting.
4. Updates: on mention changes, pinned changes and theme changes, and every
   hour with WorkManager.

Decisions:
- D36. A tap on a tag in the tag cloud opens search with that tag.
- D37. "This day last year" shows mentions on that date and notes that
  changed on that date or have that date in the path (daily notes).
- D38. Widgets can use only system fonts. They take the text sizes and the
  colors from the theme. The theme guard caught fixed sizes in the first
  version of the widgets.

Status: done.

Evidence:
- Unit tests: 522, 0 failures (new: dashboard layout move, resize, remove,
  add, JSON). Lint and theme guard pass.
- On the emulator:
  - The dashboard showed quick capture, today ("02:47 Stretch break"), the
    inbox count (11), the mini month with density colors, and the next 7
    days.
  - Edit mode, a drag of "This month" onto "Review inbox" swapped them. The
    first try crashed (the drag layer read a state that was gone). The fix
    reads the offset before the layer block.
  - The launcher widget picker listed four Margin widgets. The month widget
    showed the month with busy days in the theme colors (the first version
    showed one column, fixed). The agenda widget showed today and tomorrow.
  - The "+" of the agenda widget opened the capture sheet. "Water plants at
    6pm" went to `Daily/2026-12-04.md`, and the agenda widget showed
    "18:00 Water plants" without a manual refresh.

## Phase 8: Polish

Plan:
1. Backup and restore of settings, themes, date corrections, reminders and
   the dashboard layout in one JSON file.
2. An About and privacy page with the version, the privacy text and the
   licenses.
3. Onboarding: welcome, notes folder, optional ML Kit model, theme, sample
   notes.
4. Accessibility: 200% font scale, 48 dp targets, TalkBack labels.
5. Localization check for English and Albanian.
6. Tablet and foldable layout: the note list and the open note side by side.
7. Cold start under 1.2 s, measured on a release build.
8. Compose UI tests for the shared components.

Decisions:
- D39. A restore merges each date correction into the mention with the same
  date words in the same note. A correction for a note that is not indexed
  waits as a "not present" mention until a scan finds its words. A restore
  keeps the values that belong to the device: the notes folder, the
  onboarding state, the device calendar ids, the launcher icon and the index
  version.
- D40. ML Kit gives no download percentage. Onboarding shows an indeterminate
  progress bar, a ready state, and a "Try again" button after a failure. The
  rule parser works with no download, so the model is optional.
- D41. A date inside inline code (`` `next Friday` ``) is literal text, so the
  pipeline skips it. Code blocks were skipped before. The extraction version
  is now 5, so all notes are scanned again once.
- D42. The month grid and the calendar mode bar limit the font scale to 1.3.
  Their cells have a fixed size. All other text follows the system scale.
- D43. No app-specific baseline profile. The release build includes the
  profiles that Compose and the other libraries ship. The measured cold start
  is far below the target (see the evidence), so a benchmark module does not
  pay for its cost now.
- D44. On a screen of 840 dp or wider, the Notes tab shows the list and the
  open note side by side. The detail pane has its own back stack.
- D45. Predictive back: the manifest sets `enableOnBackInvokedCallback`, and
  all back handling uses Compose `BackHandler` or the navigation back stack.

Status: done.

Evidence:
- Unit tests: 535, 0 failures (new: backup round trip on a second install,
  restore twice, device values kept; sample notes in English and Albanian
  give the expected plan dates and no welcome-note dates; inline code;
  Compose UI tests for the capped font scale, the empty state, the list item
  semantics and "Just now"). `ktlintCheck check` passes, with Android lint in
  all modules.
- Lint found real faults: a notification call with no SecurityException
  handling, locale and string reads that do not follow a language change, and
  a context cast to an activity. All are fixed.
- On the emulator:
  - Backup: the file saved to Documents (5702 bytes). A restore asked for
    confirmation and reported the result.
  - About: the version, the privacy text, the libraries and the eight font
    licenses. A tap on Inter showed its OFL text.
  - Onboarding after `pm clear`: welcome, folder (the first try ended
    onboarding when the folder was set; the root now decides one time),
    model ("ready", because the emulator had the model), theme grid with a
    live preview (Fjord), then three sample notes. The dashboard showed
    "Call the dentist" tomorrow, "Pay the rent" in five days, "Team lunch"
    next Friday and the book club in two weeks. The first version also showed
    the example phrases of the welcome note; D41 fixed that.
  - 200% font scale: the month grid showed one digit of each two-digit day,
    and the mode bar cut its labels. Fixed with D42. Two dashboard rows were
    44 dp; now 48 dp. A scan of the clickable nodes on five screens found no
    node without a label.
  - Albanian (`cmd locale set-app-locales`): dashboard, calendar and settings
    in Albanian. No string is missing a translation in any module.
  - Wide screen (`wm size 2400x1600`): rail, note list and editor side by
    side. Back closed the note and showed "No note is open".
  - Cold start of the release build, `am start -W` after `force-stop`, with
    `ReportDrawn`: 216, 257, 259, 380, 398 and 460 ms. The first start after
    an install was 853 ms. This is an emulator on a fast Mac. A slow phone
    can take longer.

Open items:
- The downloading and the failed states of the model step were not seen on
  the device, because the model was already present.
- Icon pack, font import and background import were not checked on the
  device.
- The optional on-device LLM pass of the spec is not built.

## Phase 9: Release prep

Plan:
1. Release build with R8 and resource shrinking.
2. The release key from `keystore.properties` or environment variables.
3. One APK per processor type and one universal APK.
4. README, install and update guide, store listing text, screenshots.

Decisions:
- D46. With no release key, the release build uses the debug key, so that
  the APK installs. `docs/INSTALL.md` tells how to make a key and how to
  move a phone from the debug key to the release key. The agent did not make
  a key, because a signing key is an identity that the human must own.
- D47. ABI splits: the arm64 APK is 10.6 MB, the universal APK is 25.2 MB.
  Most of the size is the native ML Kit libraries for each processor type.
- D48. The screenshots are real captures from the emulator, not preview
  renders. They are in `docs/screenshots/`.

Status: done.

Evidence:
- `./gradlew :app:assembleRelease` makes four APKs: arm64-v8a 10,642,026
  bytes, armeabi-v7a 8,843,734, x86_64 11,638,910, universal 25,222,292.
- The arm64 release APK on the emulator: calendar, detail sheet, editor,
  theme gallery, backup save and the agenda widget worked. A reminder set an
  exact alarm for 09:45, 15 minutes before a 10:00 entry. The log showed no
  crash.
- `ktlintCheck check testDebugUnitTest :extraction:test :core:model:test
  assembleDebug`: pass, 535 tests, 0 failures.

## After phase 9: Animated backgrounds

The user asked for animated backgrounds.

Decisions:
- D49. A background picture can be a GIF or an animated WebP. Android 9 and
  newer play it with `AnimatedImageDrawable`. Android 8 shows the first
  frame. The decoder keeps the long side at 2048 pixels or less, as for a
  still image.
- D50. An animated background stops when the app is not on the screen, when
  battery saver is on, or when the user turns off animations in the system
  settings (animator duration scale 0). It then shows its current frame.
- D51. The tilt switch had the label "Move with scrolling". It follows the
  tilt of the phone, so the label is now "Move when the phone tilts".

Evidence:
- Unit tests: 539, 0 failures (new: the four cases of the animation
  policy). `ktlintCheck check` passes.
- On the emulator, with a 3-second GIF made by ffmpeg as the Home
  background: two screenshots 0.6 s apart showed the clock of the GIF at
  1.2 s and at 2.0 s. With battery saver on, two screenshots 1.2 s apart were
  identical files. With battery saver off, they were different. With
  animations off, identical. With animations on again, different.
- The arm64 release APK (10,642,770 bytes) played the background, and the
  log showed no crash.
