# DAB Drive

A DAB+ radio app for an Android car screen with a USB DAB+ stick.

**Status: not yet tried with a real stick.** It builds and its tests pass, but
nothing has been run on a device. Needs Android 8 or newer.

Supported sticks (the drivers come from
[DABplay+](https://github.com/jvspier/dabplayplus), MIT, see
`third_party/dabplay/`):

| USB ID | Stick | State according to DABplay+ |
|---|---|---|
| 16c0:05dc | wRadio C100 family | tested (DTR-100) |
| 1a86:5537 | Si4684 modules | untested |
| 187f:0700, 0800, 0802 | Siano with firmware on board | untested |

Plug the stick in and allow USB access; the first start scans the band. Without a
stick, turn on "Demo stations" in Settings and restart the app (no sound).

## What works

- Station grid or list, favorites, sorting, previous/next, steering wheel media keys
- UI settings: theme, accent color, text size, corners, panel position and size,
  button size, tile width, and which details are shown
- Android Auto media integration (browse, play, next/previous, voice search)
- On next/previous from another app, the radio screen appears on top for a few
  seconds (needs "display over other apps")
- Own radio volume, to balance it against navigation and other apps
- DAB and DAB+ playback, radio text and station pictures
- "Show connected USB devices" in Settings, to identify the stick

## Install

Build with `./gradlew assembleDebug` (JDK 17+, Android SDK 35); the APK is in
`app/build/outputs/apk/debug/`. For Android Auto, enable developer mode in
Android Auto's settings, then turn on "Unknown sources".

Android Auto draws its own screen, so the UI settings apply to the app only.

## Scanning while listening

The stick has one receiver, and DAB is broadcast in real time: nothing arrives
ahead of time. Buffering only delays playback, so whatever is on air while the
receiver is tuned elsewhere is lost. A retune and resync is expected to take far
longer than the short pauses in a song or between songs.

According to DABplay+'s notes on a DTR-100 stick, a full band scan takes about
20 seconds, and going back to a station takes nearly 2 seconds to make sound.

So the app refreshes the station list only while playback is paused, or while the
sound is muted (at most every 5 minutes; unmuting goes straight back to the station). All stations
on the current frequency block (ensemble) arrive together, so a real driver can
keep that block's list current while playing.

## Releasing

Raise `versionCode` and `versionName` in `app/build.gradle.kts`, push to `main`,
then run **Actions → Release → Run workflow**. It needs one repository secret,
`SIGNING_KEY`: the signing keystore, base64-encoded. Keep a copy of it; without
the same key a new APK cannot be installed over an old one.

## Licence

MIT, see `LICENSE`. The code under `third_party/dabplay/` is © 2026 jvspier,
also MIT, see the licence file there.
