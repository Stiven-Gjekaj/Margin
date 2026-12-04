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
