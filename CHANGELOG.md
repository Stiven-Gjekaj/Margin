<div align="center">
  <a href="README.md"><img src="docs/assets/icon.svg" alt="Margin" height="44"></a>
</div>

# Changelog

Every release is written here, newest first. A version is `MAJOR.MINOR.PATCH`.
A fix raises the patch number, a new function raises the minor number, and a
change that breaks the backup file or the notes folder raises the major
number.

A tag such as `v1.0.1` builds the signed APKs and attaches them to a release
on GitHub. [docs/releasing.md](docs/releasing.md) has the steps.

## 1.0.4 (2026-12-31)

- The update check works again. Margin moved to the organization ZeroWarnings on
  GitHub, and the check refused the new address of the APK. It now accepts the
  new address and the old one, and no other address.
- Version 1.0.3 cannot find this release by itself. Download the APK from the
  release page one time and install it over the old version.
- Time ranges that cross noon or midnight, and ranges in 24-hour time, now read
  correctly. Thanks to Paarth Jawalkar.

## 1.0.3 (2026-12-07)

- Updates inside the app. Once a day, Margin asks GitHub for a newer release
  and offers it in a dialog. Tap Update, then Install. Settings, About and
  privacy has a "Check for updates" button and a switch for the daily check.
- The privacy text names the update check as the second use of the network.

## 1.0.2 (2026-12-07)

- Margin is now under the GNU General Public License, version 3 or later.
  The releases 1.0.0 and 1.0.1 stay under the MIT licence.
- Settings, About and privacy shows the licence notice, with a link to the
  full text.

## 1.0.1 (2026-12-04)

- A new app icon and a README banner: a letter M whose first stroke is the
  margin rule, with one calendar day in the margin. All four launcher icons
  and the themed icon use it.
- A New theme button in Themes. A new theme starts as a copy of the theme in
  use.
- Settings, Tips lists the gestures and functions that are easy to miss.
- Hints under the theme grid and the note list tell how to reach the actions
  that a touch and hold opens. TalkBack names these actions too.
- The splash screen keeps a light background behind the new icon.

## 1.0.0 (2026-12-04)

The first release.

- Notes as plain Markdown files in a folder that you choose. Links in double
  brackets, tags, tasks, backlinks, search, a trash, and pinned notes.
- An editor with Markdown styling, a toolbar, undo, and a read mode.
- A calendar that the dates in the notes build: month, week, day, and agenda
  views, an inbox to confirm or dismiss dates, and drag to move an entry.
- A rule parser for dates in English and Albanian, on the device. An optional
  ML Kit model for more dates in more languages.
- Device calendars next to the notes, read only.
- Reminders with exact alarms, a morning summary, and a guide for phones that
  stop background apps.
- A theme engine: colors, fonts, shapes, backgrounds, and icons, with a live
  preview and contrast checks. Eight bundled fonts and imported fonts.
- Backgrounds of a color, a gradient, a picture, or an animated GIF or WebP.
- A dashboard with cards that you arrange, and widgets for today, the month,
  quick capture, and pinned notes.
- Icon packs and four launcher icons.
- Onboarding with sample notes in English or Albanian.
- Backup and restore of the settings, themes, date corrections, and
  reminders.
- A note list and the open note side by side on a tablet or an open foldable.
