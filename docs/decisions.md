<div align="center">
  <a href="../README.md"><img src="assets/icon.svg" alt="Margin" height="44"></a>
</div>

# Decisions

This file records each choice that the owner makes for Margin.
Add a new choice at the end. Do not remove an old choice. Mark it as replaced.
The engineering decisions of each build phase are in
[PROGRESS.md](../PROGRESS.md), as D1, D2, and so on.

## 2026-12-03: Scope

- Margin follows the Margin build spec in nine phases: foundation, notes,
  extraction, calendar, reminders, customization, dashboard and widgets,
  polish, and release prep.
- The notes are plain Markdown files, compatible with Obsidian. The files are
  the source of truth.
- The calendar builds itself from the dates in the notes, in English and
  Albanian.

## 2026-12-03: Audience and distribution

- The app is for a friend of the owner, and for general use.
- It is not on Google Play. It is a signed APK that a person installs by hand.
- Reason: the Play Store rules do not apply, so the app can use exact alarms
  and read icon packs.

## 2026-12-03: General solution

- The app must work for any user, not only for one person. No setting, folder,
  or language is fixed to one user.

## 2026-12-04: Animated backgrounds

- A background picture can be a GIF or an animated WebP.
- It stops when the app is not on the screen, with battery saver, and when
  the system animations are off.

## 2026-12-04: Public repository

- The repository is public: `Stiven-Gjekaj/Margin`. (Moved on 2026-12-31, see
  "The ZeroWarnings organization".)
- The licence is MIT, as for the other projects of the owner. The agent chose
  it to match them. The owner can change it. (Replaced on 2026-12-07, see
  "Licence: GPL-3.0".)

## 2026-12-04: Releases

- The owner keeps the release key. Git never keeps it.
- CI signs the release APKs with the key from the repository secrets.
- A version tag such as `v1.0.0` makes a GitHub release with the APKs. The
  first release is 1.0.0.

## 2026-12-04: README and brand

- The README follows the style of the other projects of the owner: a centered
  header, badges, and a navigation row.
- The README header shows a banner in place of the icon and the title.
- The app icon and the banner are a new design, made with Fable 5.2.

## 2026-12-07: Licence: GPL-3.0

- The licence is the GNU General Public License, version 3 or later.
- The owner chose it. The releases v1.0.0 and v1.0.1 stay under the MIT
  licence that they were released with.
- The About page in the app shows the licence notice, as section 5(d) of the
  GPL asks for an interactive program.

## 2026-12-07: Updates inside the app

- Margin checks GitHub for a newer release once a day, and offers it in a
  dialog. The user can check by hand and turn off the daily check in
  Settings, About and privacy.
- It downloads the APK for the processor of the device, only from the
  releases of this repository, and opens the installer of Android. Android
  installs it only when the signature is the same.
- The owner chose this over Obtainium, a separate app that tracks releases.
- This is the second network use, after the ML Kit model. The privacy text in
  the app and the documents say so.

## 2026-12-31: The ZeroWarnings organization

- The repository is `ZeroWarnings/Margin`. GitHub redirects the old address.
- The application id and the signing key do not change.
- Reason: the owner puts the public projects together in one organization.
