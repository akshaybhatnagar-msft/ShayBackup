# Ripple Home

A minimal Android home screen. Slide a thumb down the right edge, the alphabet
waves out, and the apps for that letter appear. Tap one to open it.

## Install

1. On the phone, open **Releases** and download the Ripple Home APK.
2. Open it and allow installs from your browser. On Samsung phones, Auto Blocker
   may need to be turned off first, and can be turned back on afterwards.
3. Open Ripple Home, hold an empty spot, and choose **Set as default home app**.

To go back, choose One UI Home in the same settings screen.

## Use

- **Slide the right edge**: jump to a letter. The star is the home page.
- **Briefcase**: every work profile app in one list. They also appear under their
  own letters, marked "Work".
- **Tap an app**: open it.
- **Hold an app**: add to or remove from home, reorder, hide, app info, uninstall.
- **Hold an empty spot**: choose home screen apps, sort order, icon style,
  theme and clock (swipe sideways for themes, up or down for clocks, tap to keep), hidden apps, settings.

**UTC and New Delhi time** show under the local time, and can be switched off in
the same menu.

**Lock screen**, in the same menu, can keep your own picture or match the theme.

**Weather** shows beside the local and New Delhi times. The same menu sets it to use
your location or a city you type, switches units, or turns it off.

The app goes online only for weather. It sends a location rounded to about 10 km, or
the city name you type, to Open-Meteo.com. Nothing else leaves the phone.

## Credits

[Weather data by Open-Meteo.com](https://open-meteo.com/), under
[CC BY 4.0](https://creativecommons.org/licenses/by/4.0/).

The scenes are drawn in code. The clock fonts are Anton, Archivo Black and Caveat,
under the SIL Open Font License (see `app/src/main/assets/fonts/OFL.txt`).

## Build

This branch holds a separate app from the one on `main`. It reuses the
repository's existing workflow, which builds every branch and publishes
`app-debug.apk` as a release.

Each build is signed with that run's own debug key, so uninstall the old version
before installing a newer one.
