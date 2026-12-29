# DAB Drive

A DAB+ radio app for an Android car screen with a USB DAB+ stick.

**Status: demo only.** The app runs with made-up stations and produces no sound.
The driver for the USB stick is not written yet.

## What works

- Station grid or list, favorites, sorting, previous/next, steering wheel media keys
- UI settings: theme, accent color, text size, corners, panel position and size,
  button size, tile width, and which details are shown
- Android Auto media integration (browse, play, next/previous, voice search)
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

So the app refreshes the station list only while playback is paused. All stations
on the current frequency block (ensemble) arrive together, so a real driver can
keep that block's list current while playing.
