<div align="center">
  <a href="../README.md"><img src="assets/icon.svg" alt="Margin" height="44"></a>
</div>

# Architecture

Margin is one Android app in twelve Gradle modules. The code is Kotlin with
Jetpack Compose. Hilt joins the parts. The date parser is a plain Kotlin
module with no Android code, so it runs and tests on any JVM.

## The path of a date

```
folder -> note store -> index -> blocks -> date pipeline -> mentions -> calendar, reminders, widgets
```

1. **The folder.** The user chooses a folder with the Storage Access
   Framework. `SafNoteStore` reads and writes the `.md` files in it. A save
   writes a temporary file, keeps a backup copy, and then renames, so a crash
   does not lose a note. `recover()` finishes a save that a crash stopped.
2. **The index.** `Indexer` scans the folder and compares each file by its
   time and its hash. A file with a new name and an old hash is a rename, so
   its data moves with it. `NoteParser` reads the title, the tags, the links,
   and the text for full-text search. Room keeps the result. The index is only
   a cache: a new install builds it again from the files.
3. **The blocks.** `BlockTracker` splits a note into blocks (paragraphs,
   list items, tasks, headings) and keeps a stable id for each block across
   edits, with a longest common subsequence match. Each block knows when it
   last changed.
4. **The date pipeline.** `MentionSync` sends each changed block to the
   `ExtractionPipeline` in `:extraction`:
   - `RuleDateExtractor` finds dates, times, and ranges with the rules of
     each language, from JSON files in `margin/lang/`. It runs all languages
     on each block.
   - The optional ML Kit extractor finds more dates. `MergingExtractor` joins
     the two results.
   - `PlanClassifier` scores the line of each date, so that "she was born on
     3 March 1990" is not a plan. Code blocks, front matter, and inline code
     are skipped.
   - A relative date such as "tomorrow" counts from the time when the block
     last changed, not from today.
5. **The mentions.** `MentionReconciler` matches the new dates with the old
   mentions of the note, by block and by text. A mention that the user
   confirmed, moved, renamed, or dismissed keeps that correction when the text
   around it changes. A corrected mention whose text is gone stays as "not
   present", and comes back if the text comes back.
6. **The users of the mentions.** `MentionRepository` gives flows to the
   calendar, the inbox, the dashboard, and the widgets. `ReminderSync` sets an
   exact alarm for each reminder with `AlarmManager`, and sets them again after
   a boot, a time change, or an update.

## The theme

A theme is a `ThemeSpec`: colors, typography, shapes, backgrounds, and icons,
kept as JSON with a schema version. `MarginTheme` turns it into
CompositionLocals (`Margin.colors`, `Margin.type`, `Margin.shapes`,
`Margin.spacing`) and a Material 3 color scheme. All UI code reads the theme
from there. The `checkThemeTokens` Gradle task refuses a hard-coded color,
font, shape, or text size outside `core/theme`.

A theme moves between devices as a file or as a short text: `margin1:`, then
the JSON compressed with deflate and written in base64url.

## The modules

| Module | Contents |
| ------ | -------- |
| `:app` | `MainActivity`, navigation, onboarding, the app shell |
| `:core:model` | The data classes that all modules share |
| `:core:data` | Storage, the Room index, settings, mentions, reminders, backup |
| `:core:theme` | The theme engine, presets, fonts, color math |
| `:core:ui` | Shared Compose components and the background layer |
| `:feature:notes` | The note browser, the editor, the reader, search, trash |
| `:feature:calendar` | The month, week, day, and agenda views, the inbox, the detail sheet |
| `:feature:dashboard` | The dashboard cards |
| `:feature:settings` | Settings, the theme gallery and editor, backup, About |
| `:extraction` | The date parser and the plan score, in pure Kotlin |
| `:extraction-mlkit` | The optional ML Kit extractor, bound with `@BindsOptionalOf` |
| `:widget` | The Glance widgets |

## Tests

- `:extraction` has a table of more than 400 date cases in
  `src/test/resources/margin/cases.tsv`, in English and Albanian.
  `scripts/gen_extraction_cases.py` writes it.
- `:core:data` tests the index, the block tracker, the mentions, the backup,
  and the sample notes with Robolectric and an in-memory Room database.
- The device tests run the case table on Android, test the database
  migrations, and measure the parser on a note of 5,000 words.
