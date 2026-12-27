# Obsidian

A matte black home, lock and phone app for Android 13 and later, made for the Galaxy A55.

## What it does

- **Home:** three pages, drag to arrange, app shortcuts, search with an A to Z strip, hidden apps, light that follows your finger
- **Wall:** opens for charging, low battery, missed calls and new apps
- **Controls:** a dial for volume, ringtone and brightness, music buttons, Focus, Vibrate, Torch and more
- **Vault lock:** black doors above the phone's own lock, with music, torch, camera and next alarm. Black liquid while charging. Optional one-touch fingerprint mode
- **Calls:** black incoming and outgoing screens, keypad, hold, second call, join calls, Bluetooth, SIM choice, decline with a message
- **Phone:** recent calls, contacts and a keypad that finds names
- **Settings:** set up, change, fix or undo everything

## Install

Pushing to `obsidian-launcher` builds the app and adds it to **Releases**. Pushing to `obsidian-dev` runs `tools/device-test.sh` on a virtual phone and saves photos to the `obsidian-shots` branch.

If a permission is greyed out: Settings > Apps > Obsidian > three dots > Allow restricted settings.

## Limits

- Does not read notifications: Play Protect in India blocks browser installs that ask for that access
- The phone's own PIN screen, notification shade and WhatsApp calls cannot be replaced by any app
- Samsung call recording and spam labels only work in Samsung's phone app

## Privacy

No internet permission. Contacts and call history are read on the phone and never stored or sent. The signing key lives in the GitHub Actions cache, not in this repository.

The Urbanist font is used under its Open Font License (`app/src/main/assets/Urbanist-LICENSE.txt`).
