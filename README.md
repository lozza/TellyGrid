# TellyGrid

TellyGrid is a free TV guide and home screen for Android TV and Google TV in the UK. It shows you what's on now, puts Freeview and your apps in one guide, and opens shows from your apps without you having to dig around for them. There are no adverts and you don't need an account.

## Download

[Get the latest version](https://github.com/lozza/TellyGrid/releases/latest)

It works on Android 8 or later.

![TellyGrid Home on Android TV](docs/screenshots/home.jpg)

| TV guide | Guide over live TV |
| --- | --- |
| ![TV guide](docs/screenshots/guide.jpg) | ![The guide over live TV](docs/screenshots/guide-over-live-tv.jpg) |
| **Further down Home** | **Watchlist** |
| ![Films on now and shows from your apps](docs/screenshots/home-rows.jpg) | ![Watchlist](docs/screenshots/watchlist.jpg) |

You can choose how Home looks:

![The six Home screens](docs/screenshots/home-choices.jpg)

TellyGrid isn't connected with any of the channels or apps shown. Screen images are simulated.

## What you can do with it

- **See what's on.** Home shows what's on now and later tonight, along with your apps and shows from them.
- **Use a proper TV guide.** Type a channel number to jump to it, or hold OK on a programme to read more. If you're watching Freeview through your aerial, press OK to bring the guide up over the picture.
- **Save things for later.** Press red to add a show to your Watchlist, or green to get a reminder. If your remote hasn't got those buttons, hold OK. It can't record programmes.

It's still a beta, and I've only got one TV to test it on, a Philips running Android 11. Some things might not work the same on yours. Some channels open the app they're in rather than going straight to the channel.

BBC One and ITV1 show London listings for now. If you're in Scotland or Wales, set that in **Settings → Where you live** to get the right channel numbers.

## Setting it up

1. [Download the APK](https://github.com/lozza/TellyGrid/releases/latest) and open it on your TV. If Android asks, let it install apps from wherever you opened it.
2. Tell it where you live, untick any apps you don't use, and pick the Home screen you like. You can change all of this later in Settings.
3. If you want your remote's **Home** button to open TellyGrid, switch on **TellyGrid** in Accessibility when it asks. If you'd rather keep your TV's own home screen, choose **Skip for now**.

**Updating:** on alpha 8 or later, go to **Settings → App updates**. If Android asks, allow **Install unknown apps** for TellyGrid. On anything older, download the new version and install it over the top.

**If the Accessibility switch keeps turning itself off:** this happens on Android 13 and later. In your TV's settings, go to **Apps → TellyGrid**, open the **⋮** menu and choose **Allow restricted settings**, then try again. If there's no **⋮** menu and you know your way around ADB, run this from a computer:

```sh
adb shell appops set io.github.lozza.tellygrid ACCESS_RESTRICTED_SETTINGS allow
```

## Something not working?

Try **Settings → Get help** first, as it has fixes for the usual problems. If that doesn't sort it, [report it here](https://github.com/lozza/TellyGrid/issues) or ask on [r/TellyGrid](https://www.reddit.com/r/TellyGrid/). Tell me which TV or box you've got and which version of TellyGrid you're on.

One I know about: someone with a Google TV Streamer gets [green tiles instead of Plex pictures](https://github.com/lozza/TellyGrid/issues/20).

You can read what TellyGrid does and doesn't collect on the [privacy page](PRIVACY.md).

## Build it yourself

Use JDK 17 and Android SDK 35.

```sh
./gradlew test assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

There's more detail in the [technical notes](docs/TECHNICAL.md).
