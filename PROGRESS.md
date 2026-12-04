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
