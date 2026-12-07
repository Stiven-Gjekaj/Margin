# Install and update Margin

Margin is not on Google Play. You install it from an APK file.
This guide tells you how to install it, how to update it, and how to make
the release key.

## Which APK to use

The release build makes four APK files in
`app/build/outputs/apk/release/`:

| File | Use it for |
|---|---|
| `app-arm64-v8a-release.apk` | Most phones. Use this file if you are not sure. |
| `app-armeabi-v7a-release.apk` | Old 32-bit phones. |
| `app-x86_64-release.apk` | Emulators and some Chromebooks. |
| `app-universal-release.apk` | All devices. This file is the largest. |

If the phone shows "App not installed" for the arm64 file, use the universal
file.

## Install for the first time

1. Send the APK to the phone. Use a cable, a cloud drive or a message to
   yourself.
2. On the phone, open the APK file.
3. Android asks for permission to install unknown apps from that app (for
   example Files or Chrome). Tap **Settings**, turn on **Allow from this
   source**, and go back.
4. Tap **Install**.
5. Open Margin. The first screens help you choose a notes folder and a
   theme.

Google Play Protect can show a warning, because the app is not from Google
Play. Tap **More details**, then **Install anyway**.

## Make reminders reliable

Some phone makers stop apps in the background to save battery. Then a
reminder can come late or not at all. In Margin, go to
**Settings > Reliable reminders**. That page shows the steps for your phone.

## Update

From version 1.0.3, Margin updates itself. Once a day it asks GitHub for the
newest release. When there is one, a dialog offers it. Tap **Update**, and then
**Install**. The first time, Android asks you to let Margin install apps: turn
on **Allow from this source** and go back. Android then asks you to confirm
the update. You can also check by hand in **Settings > About and privacy >
Updates**, and turn off the daily check there.

To install an update by hand:

1. Build the new APK with the same release key as before.
2. Increase `versionCode` in `app/build.gradle.kts` by 1 before the build.
   Android does not install an APK with a lower `versionCode` over a higher
   one.
3. Open the new APK on the phone and tap **Update**.

The notes stay in their folder. The settings, the themes and the index stay
in the app. An update does not remove them.

Android installs an update only when the new APK has the same signature as
the installed APK. If the key changes, Android refuses the update. Then you
must remove the app and install it again. Before you do that, save a backup
in **Settings > Save a backup**. The notes are files in your folder and stay
there.

## The release key

### Without a key

If the project has no release key, the release build uses the debug key of
the computer that builds it. That APK installs and works. But only the same
computer can build updates for it. Make a release key before you give the app
to other people.

### Make a key one time

Run this command in the project folder. It asks for two passwords and your
name. Keep the passwords in a safe place.

```bash
keytool -genkeypair -v -keystore margin-release.jks -alias margin -keyalg RSA -keysize 4096 -validity 10000
```

Then make the file `keystore.properties` in the project folder:

```properties
storeFile=margin-release.jks
storePassword=the store password
keyAlias=margin
keyPassword=the key password
```

Git does not keep `keystore.properties` or `*.jks` files. The `.gitignore`
file stops them. Keep a copy of both files outside the computer. If you lose
the key, you cannot update the installed apps.

A build server can use environment variables in place of the file:
`MARGIN_STORE_FILE`, `MARGIN_STORE_PASSWORD`, `MARGIN_KEY_ALIAS` and
`MARGIN_KEY_PASSWORD`.

### Let GitHub build the release

The CI workflow builds the signed release APKs after each push, when the
repository has the release key in its secrets. Set the four secrets one
time. Run these commands in the project folder, after you make the key.
Each command asks for the value, so the password does not go into the shell
history.

```bash
base64 -i margin-release.jks | gh secret set MARGIN_KEYSTORE_BASE64
```

```bash
gh secret set MARGIN_STORE_PASSWORD
```

```bash
gh secret set MARGIN_KEY_PASSWORD
```

```bash
gh secret set MARGIN_KEY_ALIAS --body margin
```

Then:

- After a push to a branch, open the run in the **Actions** tab. The APKs
  are in the artifact `margin-release-apks`.
- After a push of a version tag, GitHub makes a release with the APKs.
  Raise `versionCode` first, then run:

```bash
git tag v1.0.1
```

```bash
git push origin v1.0.1
```

Without the secrets, the release job builds nothing and shows a warning. An
APK with a random CI key cannot update the app on a phone.

### Build the release

```bash
./gradlew :app:assembleRelease
```

### Change from the debug key to a release key

An APK with the release key cannot update an APK with the debug key. Do these
steps one time on each phone:

1. In Margin, save a backup in **Settings > Save a backup**.
2. Remove Margin.
3. Install the APK with the release key.
4. Choose the same notes folder.
5. Restore the backup in **Settings > Restore a backup**.
