# Obsidian

A matte black home screen for Android 13 and later, made for the Galaxy A55.

## Working in this version

- Matte black home screen with 16 of your real apps, and a light that follows your finger
- Swipe up for all apps, with search. Swipe down to close
- Press and hold a home icon to change it. Press and hold an app in the list for its settings
- Real notifications open the wall while you are on the home screen. Other apps show a glowing dot
- Press and hold the clock to see a sample notification

## Install

Every push to the `obsidian-launcher` branch builds the app. Open **Releases** on your phone, tap `Obsidian.apk`, then follow the button at the bottom of the home screen.

If notification access is greyed out: Settings > Apps > Obsidian > three dots > Allow restricted settings.

To switch back or uninstall: swipe up, tap **Options**. Or use Settings > Apps > Choose default apps > Home app > One UI Home.

## Privacy

The app has no internet permission. Notifications are read on the phone, shown, and not stored.

The signing key is created by the first build and kept in the GitHub Actions cache, not in this repository. If the cache expires, a new key is made and the old app must be uninstalled before the new one installs.

## Not built yet

Control dial, music player, charging screen, Focus and Silent, then the call screens.

The Urbanist font is used under its Open Font License (`app/src/main/assets/Urbanist-LICENSE.txt`).
