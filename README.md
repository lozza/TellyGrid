# TellyGrid

TellyGrid is an Android TV and Google TV app for browsing UK TV listings and recommendations from your apps.

## Download alpha 8.4

[Download the APK](https://github.com/lozza/TellyGrid/releases/download/v0.8.4-alpha.8.4/TellyGrid-0.8.4-alpha.8.4.apk) · [Release notes](https://github.com/lozza/TellyGrid/releases/tag/v0.8.4-alpha.8.4)

You'll need Android TV or Google TV running Android 8 or later. This alpha changes how focus returns from the Guide's date strip to the programme grid, where pressing Down could crash the app.

![TellyGrid Home on Android TV](docs/screenshots/home.png)

| Home rows | Guide |
| --- | --- |
| ![Watch next and app rows](docs/screenshots/home-rows.png) | ![TV guide](docs/screenshots/guide.png) |
| **Apps** | **Settings** |
| ![Installed apps](docs/screenshots/apps.png) | ![Settings](docs/screenshots/settings.png) |

## What’s in the app

- **Home and Watch Next** use recommendations and recent programmes that installed apps share with Android TV.
- **Guide** shows UK listings. TellyGrid uses the TV tuner or a link to the provider app where the device and app support it. Some choices open the provider's home screen.
- **Favourites** is a list of saved shows. In the Guide, look for **Add to Favourites** in the programme details.

The [alpha 8.4 source passed its GitHub build and tests](https://github.com/lozza/TellyGrid/actions/runs/44911565040). The hands-on Philips Android 11 Freeview Play checks were on earlier builds. Playback links, tuner support and remote shortcuts still need checking on the released 8.4 APK.

## Setup

1. [Download the APK](https://github.com/lozza/TellyGrid/releases/latest) from Releases and open it on your TV or box to install it. Allow installs from the app you used to open the APK if Android asks.
2. Open TellyGrid. If you want the remote's **Home** button to open TellyGrid, turn on **TellyGrid Home button override** in Accessibility. Choose **Skip for now** to keep using the TV's Home button as usual. You can return to this in **Settings → Home override**.
3. To update from alpha 8 or later, go to **Settings → App updates** and follow Android's install prompt. If Android asks, allow **Install unknown apps** for TellyGrid. For an earlier build, download the APK from Releases and open it directly.

On Android 13 or later, the Home override switch can turn itself straight back off after sideloading. In the TV's settings, open **Apps → TellyGrid**, use the **⋮** menu to choose **Allow restricted settings**, then try again. If your TV has no **⋮** menu and you already use ADB, run this from a connected computer:

```sh
adb shell appops set io.github.lozza.tellygrid ACCESS_RESTRICTED_SETTINGS allow
```

## Known issues

- **Plex artwork:** A Google TV Streamer user reports green tiles in place of Plex thumbnails. [Plex report](https://github.com/lozza/TellyGrid/issues/20)

If you find a problem, include your TV or box model, Android version and TellyGrid version. [Report an issue](https://github.com/lozza/TellyGrid/issues)

## Build it yourself

Use JDK 17 and Android SDK 35.

```sh
./gradlew test assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

[Technical notes](docs/TECHNICAL.md) · [September 2026 development handoff](docs/HANDOFF-2026-09-27.md)
