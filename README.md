# TellyGrid

TellyGrid is a free TV guide and home screen for Android TV and Google TV that I've been making for people in the UK. It brings Freeview and your streaming apps together in one place, so you can see what's on and open it without having to dig through each app to find it. There aren't any adverts and you don't need to make an account.

Freeview comes through the aerial in your TV, so if you're using a box or stick that doesn't have one, you'll just see the channels that your apps can open instead.

You can [download the latest version here](https://github.com/lozza/TellyGrid/releases/latest), and it should run on anything with Android 8 or newer.

[![A quick look around TellyGrid](docs/screenshots/tellygrid.webp)](https://github.com/lozza/TellyGrid/releases/download/v0.9.0-beta.1/tellygrid-beta1-video-github.mp4)

If you'd like to see more of it, you can [download the full video](https://github.com/lozza/TellyGrid/releases/download/v0.9.0-beta.1/tellygrid-beta1-video-github.mp4), which is about 45 seconds long.

![TellyGrid Home on Android TV](docs/screenshots/home.jpg)

| TV guide | Guide over live TV |
| --- | --- |
| ![TV guide](docs/screenshots/guide.jpg) | ![The guide over live TV](docs/screenshots/guide-over-live-tv.jpg) |
| **Further down Home** | **Watchlist** |
| ![Films on now and shows from your apps](docs/screenshots/home-rows.jpg) | ![Watchlist](docs/screenshots/watchlist.jpg) |

You can choose how you want your home screen to look, depending on whether you're more into live TV or your apps:

![The six Home screens](docs/screenshots/home-choices.jpg)

TellyGrid isn't connected with any of the channels or apps shown, and the screen images are simulated.

## What it's like to use

When you turn it on you'll see what's on now and later tonight, along with your apps and some of the shows from them.

The TV guide works a lot like the one on a Sky or Virgin box, so you can type in a channel number to go straight to it, or hold OK on a programme if you want to read more about it. If you're watching Freeview in TellyGrid, you can press OK to bring the guide up and see what else is on while your programme carries on behind it. You can do the same over apps like NOW, but you'll need to switch TellyGrid on in your TV's Accessibility settings first, and then choose a button for it in Settings, under Remote buttons.

If you spot something you want to watch another time, the red button adds it to your Watchlist and the green one sets a reminder, and you can hold OK instead if your remote doesn't have those buttons. It can't record anything though.

It's still in beta and I've only got my own Philips TV to test it on, so there might be a few things that don't work quite the same on yours. Some channels will also open the app they're in instead of going straight to the channel, because not every app lets me do that.

BBC One and ITV1 only have London listings at the moment. If you're in Scotland or Wales you can still get the right channel numbers by choosing where you live in Settings.

## Setting it up

1. You'll need to get [the APK](https://github.com/lozza/TellyGrid/releases/latest) onto your TV and open it, and the easiest way to do that is with an app like Downloader or Send Files to TV. Android might ask if you're happy to install apps from wherever you opened it, and you'll need to say yes to that.
2. The first time you open TellyGrid it'll ask where you live, which apps you use and how you want your home screen to look. You can change any of it later in Settings, so don't worry too much about getting it right.
3. If you'd like the Home button on your remote to open TellyGrid, you'll need to turn TellyGrid on in your TV's Accessibility settings when it asks. If you'd rather keep your TV's own home screen you can just skip that bit.

If you're already on alpha 8 or newer, you can update by going to **Settings → App updates**. Android might ask you to allow TellyGrid to install unknown apps the first time you do it. If you're on anything older than that, you can download the new version and install it over the top of the old one.

On Android 13 and newer, you might find that the Accessibility switch keeps turning itself back off. If that happens, go to **Apps → TellyGrid** in your TV's settings, open the **⋮** menu and choose **Allow restricted settings**, and it should stay on when you try it again. Some TVs don't have that menu, so if yours doesn't and you know how to use ADB, you can run this from a computer instead:

```sh
adb shell appops set io.github.lozza.tellygrid ACCESS_RESTRICTED_SETTINGS allow
```

## If something isn't working

It's worth having a look in **Settings → Get help** first, as that covers most of the usual problems. If it doesn't help, you can [report it here](https://github.com/lozza/TellyGrid/issues) or ask on [r/TellyGrid](https://www.reddit.com/r/TellyGrid/), and it really helps if you can tell me which TV or box you've got and which version of TellyGrid you're using.

I already know that someone with a Google TV Streamer was getting [green tiles where their Plex pictures should be](https://github.com/lozza/TellyGrid/issues/20), so if that's happening to you as well, please let me know on there.

If you're wondering what TellyGrid does with your information, it's all on the [privacy page](PRIVACY.md).

## Building it yourself

You'll need JDK 17 and Android SDK 35.

```sh
./gradlew test assembleRelease
adb install -r app/build/outputs/apk/release/app-release.apk
```

There's more about how it all works in the [technical notes](docs/TECHNICAL.md).
