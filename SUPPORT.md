<div align="center">
  <a href="README.md"><img src="docs/assets/icon.svg" alt="Margin" height="44"></a>
</div>

# Getting help

## Read first

- [README.md](README.md) says what Margin is and how to install it.
- [docs/INSTALL.md](docs/INSTALL.md) has the install, the update, and the
  release key.
- [docs/architecture.md](docs/architecture.md) explains how the parts fit
  together.
- [docs/decisions.md](docs/decisions.md) and [PROGRESS.md](PROGRESS.md) say
  why the app works the way it does. Look there before you report that a
  feature is missing.

## Functions that are easy to miss

Open **Settings > Tips**. It lists each gesture and function that a screen
does not show at once: the actions of a note, links and tags, dates in a note,
moving an entry in the calendar, the dashboard cards, widgets, and themes.

## Make your own theme

1. Open **Settings > Themes**, and tap **New theme**. The new theme starts as a
   copy of the theme in use. To start from a different theme, touch and hold
   it and choose **Edit a copy**.
2. Change the colors, the text, the shapes, the backgrounds, and the icons.
   The preview at the top shows each change.
3. Tap **Save and use**.

Touch and hold a theme to save it as a file or to share it as text. **From a
file** and **From text** add a theme that another person sent.

## A date is not in the calendar

- Margin skips a date that is not a plan, such as "she was born on 3 March
  1990". A date with low confidence goes to the Inbox. Open it from the
  calendar.
- Margin skips a date in a code block or in `inline code`.
- A relative date such as "tomorrow" counts from the time when you wrote the
  line, not from today.
- The rules know English and Albanian. For other languages, download the ML
  Kit model in Settings, Date finder.

If a plain date phrase is still missing, open an issue with the sentence and
the date that you expected.

## A date is in the calendar, but it is wrong

Tap the entry and change the date or the title, or dismiss it. Margin keeps
your correction when the note changes. "Change the note text too" changes
the text of the note as well, when you want that.

## A reminder came late, or not at all

Some phone makers stop apps in the background to save battery. Open Settings,
Reliable reminders, and do the steps for your phone. Also check that the app
can send notifications and set exact alarms.

## The notes folder is empty, or the app lost the folder

Android gives an app access to a folder that you choose, and the access can
end, for example after a restore of the phone. Choose the folder again in
Settings, Notes folder and daily notes. The notes are still in the folder,
because Margin never moves them.

## The update does not install

Android installs an update only when it has the same signature as the
installed app, and a `versionCode` that is not lower. See
[docs/INSTALL.md](docs/INSTALL.md).

## Ask a question or report a fault

- Look through the
  [issues](https://github.com/Stiven-Gjekaj/Margin/issues) first.
- Open a bug report for a fault, or a feature request for something new.

Say which version you use, on which device and Android version, what you did,
and what happened. Do not paste a note that has private text in it.

Do not use the issue tracker for a security problem. See
[SECURITY.md](SECURITY.md).

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md).
