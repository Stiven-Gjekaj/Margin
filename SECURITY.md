<div align="center">
  <a href="README.md"><img src="docs/assets/icon.svg" alt="Margin" height="44"></a>
</div>

# Security Policy

## Versions that get a fix

A security fix goes to the newest release. No older version is maintained.

## How to report a problem

Report a security problem in private. Do not open a public issue.

- Best: open a private advisory with the "Report a vulnerability" button on the
  Security tab of the repository.
- Or write to the maintainer at stivenagostingjekaj@gmail.com.

Say how to make the problem happen again, which version you used, on which
device, and what you believe the effect is. You can expect a first answer
within a few days. Your report is named in the fix unless you ask to stay
anonymous.

## What is in scope

Margin reads files that other people can write: Markdown notes, theme files,
theme share text, font files, background pictures, and backup files. These are
in scope:

- A file of these kinds that makes the app run code, read a file outside its
  own storage or the chosen notes folder, or stop the app every time that it
  starts.
- A write outside the chosen notes folder, or a lost note. A save writes a
  temporary file first and keeps a backup copy until the rename, so a crash
  must not lose a note.
- A restore that changes data from a file that is not a Margin backup.
- A fault that sends note text, settings, or calendar data off the device. The
  network use of the app is the optional ML Kit model download and the update
  check.
- A fault in the update inside the app. It asks GitHub only for the newest
  release of this repository, and downloads an APK only from the releases of
  this repository. Android installs it only when its signature is the same as
  the installed app.
- A widget, a notification, or a shortcut that shows note text on the lock
  screen against the settings of the device.
- A write to a device calendar. Margin only reads them.

## What is out of scope

- Other apps that the user lets read the same notes folder, such as a sync
  app. The folder is the choice of the user.
- The ML Kit model and its download. They are a service of Google.
- A rooted device, or a person with physical access to the unlocked device.
