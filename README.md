# TellyGrid

TellyGrid brings UK TV listings and recommendations from your apps together on Android TV and Google TV. You can browse what's on, save shows to Favourites and open the channel or programme through the app or tuner that carries it.

## Download alpha 8.4

[Download the APK](https://github.com/lozza/TellyGrid/releases/download/v0.8.4-alpha.8.4/TellyGrid-0.8.4-alpha.8.4.apk) · [Release notes](https://github.com/lozza/TellyGrid/releases/tag/v0.8.4-alpha.8.4)

You'll need Android TV or Google TV running Android 8 or later. Alpha 8.4 fixes a crash when you press Down from the Guide's date strip and adds TiviMate support.

![TellyGrid Home on Android TV](docs/screenshots/home.png)

| Home rows | Guide |
| --- | --- |
| ![Watch next and app rows](docs/screenshots/home-rows.png) | ![TV guide](docs/screenshots/guide.png) |
| **Apps** | **Settings** |
| ![Installed apps](docs/screenshots/apps.png) | ![Settings](docs/screenshots/settings.png) |

## What works

- **Home and Watch Next** use recommendations and recent programmes from apps that share them with Android TV. You can choose which apps appear.
- **Guide** brings UK listings into a grid. Freeview can use the TV's tuner on supported sets. A compatible app can open a channel or programme directly. On other setups TellyGrid opens the provider app for you to choose what to watch there.
- **Favourites** lets you save shows by holding **OK** on a Home card or pressing **Record**. In the Guide, use **Add to Favourites** in the programme details to follow a series.
- **TiviMate** can show its channels on Home and in the Guide when it shares them with Android TV. If it doesn't share channel rows, you'll see a single Guide entry that opens TiviMate and a **Resume TiviMate** card in Watch Next after opening it through TellyGrid.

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
- **Playback and the Home button vary by device.** The Philips Android 11 Freeview Play TV is the main test device. For other TVs and boxes, direct tuning, provider links, and remote button handling depend on what the device and installed apps support.

If you find a problem, include your TV or box model, Android version and TellyGrid version. [Report an issue](https://github.com/lozza/TellyGrid/issues)

## Build it yourself

Use JDK 17 and Android SDK 35.

```sh
./gradlew test assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

[Technical notes](docs/TECHNICAL.md) · [September 2026 development handoff](docs/HANDOFF-2026-09-27.md)
