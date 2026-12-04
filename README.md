# Margin

Margin is an Android notes app with a calendar that builds itself.
You write notes in plain Markdown files. Margin finds the dates in the notes
and shows them in a calendar.

| Home | Calendar | Editor | Themes |
|---|---|---|---|
| ![Home](docs/screenshots/dashboard.png) | ![Calendar](docs/screenshots/calendar.png) | ![Editor](docs/screenshots/editor.png) | ![Themes](docs/screenshots/themes.png) |

## What it does

- **Notes are files.** Each note is a `.md` file in a folder that you
  choose. Obsidian can open the same folder. The files are the source of
  truth. The app index is only a cache.
- **Dates make the calendar.** A rule parser finds dates in English and
  Albanian with no network. An optional ML Kit model finds more dates on the
  device. A plan score keeps dates such as birthdays in the past out of the
  calendar.
- **Corrections stay.** Confirm, move, rename or dismiss an entry. The note
  does not change unless you ask Margin to write the new date into it.
- **Reminders.** Exact alarms at the time or before it, a morning summary,
  and a guide for phones that stop background apps.
- **Customization.** A theme engine with an editor, eight bundled fonts,
  imported fonts, backgrounds, icon packs, launcher icons and a dashboard
  that you arrange.
- **Widgets.** Today, month, quick capture and pinned notes.
- **Private.** No account, no analytics. The only network use is the
  optional ML Kit model download.

## Install

Margin is not on Google Play. See [docs/INSTALL.md](docs/INSTALL.md) for the
install, the update and the release key.

## Build

You need JDK 25 and the Android SDK with platform 37.2.

```bash
./gradlew assembleDebug
```

```bash
./gradlew :app:assembleRelease
```

The release build uses R8. It makes one APK for each processor type and one
universal APK. Without a release key it uses the debug key. See
[docs/INSTALL.md](docs/INSTALL.md).

## Test

```bash
./gradlew ktlintCheck check testDebugUnitTest :extraction:test :core:model:test
```

```bash
sh scripts/test-summary.sh
```

The second command counts the tests from the result files.
The device tests need an emulator or a phone:

```bash
./gradlew connectedDebugAndroidTest
```

The parser has a table of cases in
`extraction/src/test/resources/margin/cases.tsv`.
`scripts/gen_extraction_cases.py` writes that table.

## Modules

| Module | Contents |
|---|---|
| `:app` | The activity, navigation, onboarding and the app shell. |
| `:core:model` | The data classes that all modules share. |
| `:core:data` | Storage (SAF), the Room index, settings, mentions, reminders, backup. |
| `:core:theme` | The theme engine: `ThemeSpec`, presets, fonts, color math. |
| `:core:ui` | Shared Compose components. |
| `:feature:notes` | The note browser, the editor, the reader, search and trash. |
| `:feature:calendar` | The month, week, day and agenda views, the inbox and the detail sheet. |
| `:feature:dashboard` | The dashboard cards. |
| `:feature:settings` | Settings, the theme gallery and editor, backup and the About page. |
| `:extraction` | The date parser and the plan score. It is pure Kotlin with no Android code. |
| `:extraction-mlkit` | The optional ML Kit date extractor. |
| `:widget` | The Glance widgets. |

## Add a language to the date parser

The rules for each language are a JSON file in
`extraction/src/main/resources/margin/lang/`. Copy `en.json`, translate the
words and the templates, and add cases to the case table. The parser runs all
languages on each note.

## Rules for contributors

Read [AGENTS.md](AGENTS.md). Write in ASD-STE100 Simplified Technical
English. Make one change in each commit.

## Progress and decisions

[PROGRESS.md](PROGRESS.md) records each phase, its evidence, and each
decision that is different from the spec.

## Licenses

The bundled fonts use the SIL Open Font License 1.1. The license files are in
`core/theme/src/main/assets/licenses/`. The app shows the libraries and the
licenses in **Settings > About and privacy**.
