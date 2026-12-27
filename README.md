# Obsidian

A matte black home screen for Android 13 and later, made for the Galaxy A55.

## Working in this version

- Matte black home screen with 16 of your real apps, and a light that follows your finger
- Swipe up for all apps, with search. Swipe down to close
- Press and hold a home icon to change it. Press and hold an app in the list for its settings
- Vault lock: black doors above the phone's own lock. Hold the stone, then use your fingerprint or PIN as usual
- Black liquid on the vault while charging
- Swipe down for the control dial: volume, brightness, Focus, Vibrate, Torch, Internet
- Options: black wallpapers, vault on or off, Samsung notification settings
- Press and hold the clock to see the notification wall with a sample message

## Install

Every push to the `obsidian-launcher` branch builds the app. Open **Releases** on your phone, tap `Obsidian.apk`, then follow the button at the bottom of the home screen.

To switch back or uninstall: swipe up, tap **Options**. Or use Settings > Apps > Choose default apps > Home app > One UI Home.

## Privacy

The app has no internet permission. This version does not read notifications: Google Play Protect in India blocks apps installed from a browser that ask for that access.

The signing key is created by the first build and kept in the GitHub Actions cache, not in this repository. If the cache expires, a new key is made and the old app must be uninstalled before the new one installs.

## Not built yet

Real notifications (needs a Play Store testing release), Music player and the call screens.

The Urbanist font is used under its Open Font License (`app/src/main/assets/Urbanist-LICENSE.txt`).
