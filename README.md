# TellyGrid

TellyGrid is an Android TV and Google TV app for browsing UK TV listings and recommendations from your apps.

## Download

[Get the latest APK and release notes](https://github.com/lozza/TellyGrid/releases/latest)

You'll need Android TV or Google TV running Android 8 or later.

![TellyGrid Home on Android TV](docs/screenshots/home.jpg)

| TV guide | Guide over live TV |
| --- | --- |
| ![TV guide](docs/screenshots/guide.jpg) | ![The guide over live TV](docs/screenshots/guide-over-live-tv.jpg) |
| **Further down Home** | **Watchlist** |
| ![Films on now and shows from your apps](docs/screenshots/home-rows.jpg) | ![Watchlist](docs/screenshots/watchlist.jpg) |

There are six Home screens to choose from:

![The six Home screens](docs/screenshots/home-choices.jpg)

TellyGrid isn't connected with any of the channels or apps shown. Screen images are simulated.

## What’s in the app

- **Home and Watch Next** use recommendations and recent programmes that installed apps share with Android TV.
- **Guide** shows UK listings for the channels your TV can open. Type a channel number on the remote to jump to it, or hold OK on a programme for its details. While you watch through the aerial, OK brings the guide up over the picture. TellyGrid uses the TV tuner or a link to the provider app where the device and app support it. Some choices open the provider's home screen.
- **Watchlist** keeps the shows you want to watch, and your reminders. In the Guide or live TV, press red to add a show or green for a reminder. If your remote has no coloured buttons, hold OK. TellyGrid doesn't record.

TellyGrid is in beta. It's tested by hand on one TV, a Philips Freeview Play set running Android 11. Playback links, tuner support and remote shortcuts can behave differently on other TVs and boxes. The [technical notes](docs/TECHNICAL.md) list what has been checked.

BBC One and ITV1 listings are for London. **Settings → Where you live** changes the channel numbers for Scotland and Wales.

## Setup

1. [Download the APK](https://github.com/lozza/TellyGrid/releases/latest) from Releases and open it on your TV or box to install it. Allow installs from the app you used to open the APK if Android asks.
2. Open TellyGrid, choose where you live, and untick any apps you don't use. It offers a few free ones too, like Pluto TV. You can change this later in **Settings → What you watch on**. Then pick how Home looks: channels first or apps first, with the menu down the side or along the top. If you want the remote's **Home** button to open TellyGrid, switch on **TellyGrid** in Accessibility. Choose **Skip for now** to keep using the TV's Home button as usual. You can change it later in **Settings → Home button**.
3. To update from alpha 8 or later, go to **Settings → App updates** and follow Android's install prompt. If Android asks, allow **Install unknown apps** for TellyGrid. For an earlier build, download the APK from Releases and open it directly.

On Android 13 or later, the TellyGrid switch in Accessibility can turn itself straight back off after sideloading. In the TV's settings, open **Apps → TellyGrid**, use the **⋮** menu to choose **Allow restricted settings**, then try again. If your TV has no **⋮** menu and you already use ADB, run this from a connected computer:

```sh
adb shell appops set io.github.lozza.tellygrid ACCESS_RESTRICTED_SETTINGS allow
```

## Known issues

- **Plex artwork:** A Google TV Streamer user reports green tiles in place of Plex thumbnails. [Plex report](https://github.com/lozza/TellyGrid/issues/20)

There's help for common problems in **Settings → Get help**, and codes to scan if you'd rather ask someone. What TellyGrid does and doesn't collect is in [Privacy](PRIVACY.md).

If you find a problem, include your TV or box model, Android version and TellyGrid version. [Report an issue](https://github.com/lozza/TellyGrid/issues)

## Build it yourself

Use JDK 17 and Android SDK 35.

```sh
./gradlew test assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

[Technical notes](docs/TECHNICAL.md) · [September 2026 development handoff](docs/HANDOFF-2026-09-27.md)
