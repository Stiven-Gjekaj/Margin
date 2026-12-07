<div align="center">

<img src="docs/assets/banner.svg" alt="Margin" width="100%">

### Markdown notes with a calendar that builds itself

_Write as usual. Margin finds the dates in your notes and puts them in the calendar._

![Android 8+](https://img.shields.io/badge/android_8+-3a5ba0?style=for-the-badge&logo=android&logoColor=f4efe4)
![Kotlin](https://img.shields.io/badge/kotlin-3a5ba0?style=for-the-badge&logo=kotlin&logoColor=f4efe4)
![Jetpack Compose](https://img.shields.io/badge/jetpack_compose-3a5ba0?style=for-the-badge&logo=jetpackcompose&logoColor=f4efe4)
![English and Albanian](https://img.shields.io/badge/english_%C2%B7_shqip-c2410c?style=for-the-badge&logoColor=f4efe4)
[![GPL-3.0 licence](https://img.shields.io/badge/gpl--3.0_licence-1a1b1d?style=for-the-badge&logoColor=f4efe4)](LICENSE)

<p align="center">
  <a href="https://github.com/Stiven-Gjekaj/Margin/releases/latest"><img src="https://img.shields.io/github/v/release/Stiven-Gjekaj/Margin?style=for-the-badge&color=c2410c&labelColor=1a1b1d&label=Download" alt="Download the newest release"/></a>
  <a href="https://github.com/Stiven-Gjekaj/Margin/actions/workflows/ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/Stiven-Gjekaj/Margin/ci.yml?branch=main&style=for-the-badge&label=ci&labelColor=1a1b1d&color=3a5ba0" alt="CI"/></a>
</p>

<p align="center">
  <a href="#overview"><b>Overview</b></a> |
  <a href="#screenshots"><b>Screenshots</b></a> |
  <a href="#features"><b>Features</b></a> |
  <a href="#install"><b>Install</b></a> |
  <a href="#build"><b>Build</b></a> |
  <a href="PROGRESS.md"><b>Decisions</b></a>
</p>

</div>

---

## Overview

Margin is an Android notes app with a calendar that builds itself.

Each note is a plain Markdown file in a folder that you choose. Obsidian and
other Markdown apps can open the same folder. When a note says "call the
dentist next Friday at 3pm" or "takim të hënën në orën 9", Margin finds the
date and shows the note in the calendar. You do not fill in a form.

The files are the source of truth. The index of the app is only a cache.
There is no account and no analytics.

## Screenshots

<p align="center">
  <img src="docs/screenshots/dashboard.png" alt="Home" width="200">
  <img src="docs/screenshots/calendar.png" alt="Calendar" width="200">
  <img src="docs/screenshots/editor.png" alt="Editor" width="200">
  <img src="docs/screenshots/themes.png" alt="Themes" width="200">
</p>

## Features

**Notes**
- Plain `.md` files in your folder, with links in double brackets, tags,
  tasks, and backlinks
- An editor with Markdown styling, a toolbar, undo, and a read mode
- Search of all notes, a trash, and pinned notes

**Calendar from your notes**
- Month, week, day, and agenda views
- A rule parser finds dates in English and Albanian on the device, with no
  network
- An optional ML Kit model finds more dates in more languages, also on the
  device
- A plan score keeps dates such as a birthday in the past out of the
  calendar. A date in `inline code` stays out too
- Confirm, move, rename, or dismiss an entry. The note does not change unless
  you ask Margin to write the new date into it
- Drag an entry to a different day
- Your device calendars can show next to your notes. Margin only reads them

**Reminders**
- Exact alarms at the time or before it, and a morning summary
- A guide for phones that stop apps in the background

**Make it yours**
- A theme editor for colors, fonts, shapes, backgrounds, and icons, with a
  live preview and contrast checks
- Eight bundled fonts, or your own `.ttf` and `.otf` files
- A color, a gradient, a picture, or an animated GIF or WebP as the
  background of each screen, with blur, dim, tint, and tilt
- Share a theme as a file or as a short text
- A dashboard with cards that you choose and arrange
- Widgets for today, the month, quick capture, and pinned notes
- Icon packs and four launcher icons

**Private**
- No account, no analytics, no advertisements
- The network use is the optional ML Kit model download, and a daily check of
  GitHub for a newer version, which you can turn off
- Backup and restore of the settings, themes, date corrections, and
  reminders in one file

## Install

Margin is not on Google Play. Download the APK from the
[newest release](https://github.com/Stiven-Gjekaj/Margin/releases/latest):

| File | Use it for |
|---|---|
| `app-arm64-v8a-release.apk` | Most phones. Use this file if you are not sure. |
| `app-universal-release.apk` | All devices. Use it if the phone says "App not installed". |
| `app-armeabi-v7a-release.apk` | Old 32-bit phones. |
| `app-x86_64-release.apk` | Emulators and some Chromebooks. |

Open the file on the phone, and let the app that opened it install unknown
apps. From version 1.0.3, Margin finds a newer release by itself and offers
to install it. [docs/INSTALL.md](docs/INSTALL.md) has each step, the update, and the
release key.

## Build

You need JDK 25 and the Android SDK with platform 37.2.

```bash
./gradlew assembleDebug
```

```bash
./gradlew :app:assembleRelease
```

The release build uses R8 and makes one APK for each processor type and one
universal APK. CI builds the signed release APKs after each push to `main`,
and makes a GitHub release for each tag such as `v1.0.1`.

### Test

```bash
./gradlew ktlintCheck check testDebugUnitTest :extraction:test :core:model:test
```

```bash
sh scripts/test-summary.sh
```

The second command counts the tests from the result files. The device tests
need an emulator or a phone:

```bash
./gradlew connectedDebugAndroidTest
```

### Modules

| Module | Contents |
|---|---|
| `:app` | The activity, navigation, onboarding, and the app shell |
| `:core:model` | The data classes that all modules share |
| `:core:data` | Storage (SAF), the Room index, settings, mentions, reminders, backup |
| `:core:theme` | The theme engine: `ThemeSpec`, presets, fonts, color math |
| `:core:ui` | Shared Compose components |
| `:feature:notes` | The note browser, the editor, the reader, search, and trash |
| `:feature:calendar` | The calendar views, the inbox, and the detail sheet |
| `:feature:dashboard` | The dashboard cards |
| `:feature:settings` | Settings, the theme gallery and editor, backup, and About |
| `:extraction` | The date parser and the plan score, in pure Kotlin |
| `:extraction-mlkit` | The optional ML Kit date extractor |
| `:widget` | The Glance widgets |

### Add a language to the date parser

The rules for each language are a JSON file in
`extraction/src/main/resources/margin/lang/`. Copy `en.json`, translate the
words and the templates, and add cases to
`extraction/src/test/resources/margin/cases.tsv`. The parser runs all
languages on each note.

## Documentation

- [docs/INSTALL.md](docs/INSTALL.md): install, update, and the release key
- [docs/architecture.md](docs/architecture.md): how the parts fit together
- [docs/decisions.md](docs/decisions.md): each choice of the owner, and its reason
- [PROGRESS.md](PROGRESS.md): each build phase, its evidence, and each engineering decision
- [docs/releasing.md](docs/releasing.md): how to cut a release
- [docs/LISTING.md](docs/LISTING.md): the text for a download page
- [CHANGELOG.md](CHANGELOG.md): what changed, and when
- [CONTRIBUTING.md](CONTRIBUTING.md), [SUPPORT.md](SUPPORT.md), [SECURITY.md](SECURITY.md), and [TERMS.md](TERMS.md)
- [AGENTS.md](AGENTS.md): the rules for an agent that works here

## License

GNU General Public License, version 3 or later. See [LICENSE](LICENSE).
You can use, study, share, and change Margin. A changed version that you share
must also be free software under the GPL, with its source code. The releases
v1.0.0 and v1.0.1 are MIT. The bundled fonts use the SIL Open Font License
1.1, in [core/theme/src/main/assets/licenses/](core/theme/src/main/assets/licenses/).
The app shows each library and its license in
**Settings > About and privacy**.
