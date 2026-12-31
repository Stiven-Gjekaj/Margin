<div align="center">
  <a href="README.md"><img src="docs/assets/icon.svg" alt="Margin" height="44"></a>
</div>

# Contributing to Margin

Thank you for your interest. Margin is an Android notes app. It keeps notes as
plain Markdown files and builds a calendar from the dates in them. Reports of a
fault, new date phrases for the parser, corrections to the documents, and new
code are all welcome.

Read the [rules of the organization](https://github.com/ZeroWarnings/.github/blob/main/CONTRIBUTING.md)
before you open a pull request.

## What this project is, and what it is not

Margin is local first. The files in the folder of the user are the source of
truth, and the app index is only a cache. The app has no account, no
analytics, and no server of its own.

A pull request that adds an account, analytics, advertising, or a network
service is refused. The only network uses are the optional ML Kit model and
the update check on GitHub. So is a change that keeps a note somewhere other than the
folder of the user. The reasons are in [docs/decisions.md](docs/decisions.md).

## Ways to help

- Report a fault or ask for a feature. Open an issue.
- Report a date phrase that Margin does not find, or finds wrong. Give the
  sentence, the language, and the date that you expected.
- Add a language to the date parser. See "Add a language" below.
- Correct the documents or the readme.

Open an issue before you start a large piece of work, so that we agree on the
way to do it before you write it.

## Development setup

You need JDK 25 and the Android SDK with platform 37.2. On macOS:

    brew install openjdk@25
    brew install --cask android-commandlinetools
    sdkmanager "platforms;android-37.2" "platform-tools" "build-tools;37.0.0"

Then:

    git clone https://github.com/ZeroWarnings/Margin
    cd Margin
    ./gradlew testDebugUnitTest assembleDebug

Put the path of the SDK in `local.properties` as `sdk.dir`, or set
`ANDROID_HOME`.

## Run it on an emulator

    sdkmanager "system-images;android-36;google_apis;arm64-v8a" "emulator"
    avdmanager create avd -n margin_api36 -k "system-images;android-36;google_apis;arm64-v8a" -d pixel_6
    emulator -avd margin_api36
    ./gradlew installDebug

Push a few Markdown files to the emulator, and choose their folder in the
onboarding:

    adb push my-notes /sdcard/Documents/

## Where a change lives

| Change | Files |
| ------ | ----- |
| A date phrase in English or Albanian | `extraction/src/main/resources/margin/lang/`, then `extraction/src/test/resources/margin/cases.tsv` |
| How the parser reads dates and times | `extraction/.../extraction/rules/` |
| Which dates are plans | `extraction/.../extraction/PlanClassifier.kt` |
| How a note is read and written | `core/data/.../core/data/storage/` |
| The index of the notes | `core/data/.../core/data/notes/` and `core/data/.../core/data/db/` |
| Dates in the index, and user corrections | `core/data/.../core/data/mentions/` |
| Reminders | `core/data/.../core/data/reminders/` |
| Backup and restore | `core/data/.../core/data/backup/` |
| A theme value, a font, or a preset | `core/theme/` |
| A shared component | `core/ui/` |
| The note list, the editor, or search | `feature/notes/` |
| A calendar view | `feature/calendar/` |
| A dashboard card | `feature/dashboard/` |
| A settings page | `feature/settings/` |
| A widget | `widget/` |
| Navigation, onboarding, and the app shell | `app/.../ui/` |

The `...` is `src/main/kotlin/io/github/stivengjekaj/margin`.

## Add a language

The rules for each language are a JSON file in
`extraction/src/main/resources/margin/lang/`. Copy `en.json`, translate the
words and the templates, and add cases for the language to
`extraction/src/test/resources/margin/cases.tsv`. The parser runs all
languages on each note, so a new file needs no other change.

## Rules that this project holds to

- **Code and its tests go in one commit. Documents go in their own.**
- **A commit carries no version prefix and changes no version.** The version
  in `app/build.gradle.kts` moves only when something is released.
- **No hard-coded color, font, or shape outside `core/theme`.** The
  `checkThemeTokens` task refuses them.
- **Each owner choice goes into [docs/decisions.md](docs/decisions.md).** Each
  engineering decision goes into [PROGRESS.md](PROGRESS.md). Add a new entry.
  Do not remove an old one; mark it as replaced.
- **A test builds its own state.** It does not read a file that a person edits.
- **Run it. Do not conclude that it works.** Say so plainly when a measurement
  does not support the conclusion.

## Before you open a pull request

Run these, exactly as the workflow does:

    ./gradlew ktlintCheck check testDebugUnitTest :extraction:test :core:model:test assembleDebug

Add tests for what you change. Ktlint, Android lint, and the theme check must
pass. Run `./gradlew ktlintFormat` to fix the style.

## Style

- Match the code around you. Small functions and clear names.
- Add a dependency only with a reason.
- Write documents and comments in ASD-STE100 Simplified Technical English:
  short sentences, the active voice, the present tense. Use no em-dash and no
  emoji in source, documents, commit messages, or examples.

## Commit messages and pull requests

- Write a present-tense subject that describes the change.
- Keep one logical change in one commit. Split a feature into steps.
- In the pull request, say what changed, why, and how you tested it, and on
  which device.

## Reporting a security problem

Do not open a public issue. See [SECURITY.md](SECURITY.md).

## Code of conduct

By taking part you agree to the [Code of Conduct](CODE_OF_CONDUCT.md).
