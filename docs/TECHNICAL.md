# TellyGrid technical notes

For installation and current issues, see the [setup guide](../README.md#setup). This page records the available test results and describes the code paths in 0.9.0 beta 1.

## Test record

The physical TV in the release records is a 2021/22 Philips Freeview Play set running Android 11. The table lists the checks recorded for each build. Where the notes mention a TV check without saying what it covered, the scope is marked as unspecified.

| Build | What the records show |
|---|---|
| [Alpha 8.6](https://github.com/lozza/TellyGrid/releases/tag/v0.8.6-alpha.8.6) | The release build was installed over 8.5 on the Philips TV. Tuner picture and sound, and the Home button, were confirmed there. |
| [Alpha 8.4](https://github.com/lozza/TellyGrid/releases/tag/v0.8.4-alpha.8.4) | The tagged source passed GitHub's Android build and tests. A hands-on test of the released APK, including the Guide focus change, is still unrecorded. [Build and test run](https://github.com/lozza/TellyGrid/actions/runs/44911565040) |
| [Alpha 8.2](https://github.com/lozza/TellyGrid/releases/tag/v0.8.2-alpha.8.2) | The release addresses the Home override switch turning off after sideloading on Android 13 or later. The notes describe the symptom on a Xiaomi Mi Box running Android 14. A retest of the released APK on that box is still unrecorded. |
| [Alpha 8.1](https://github.com/lozza/TellyGrid/releases/tag/0.8.1-alpha.8.1) and [alpha 8](https://github.com/lozza/TellyGrid/releases/tag/v0.8.0-alpha.8) | The release notes record a Philips TV check for each build, with the full scope unspecified. The alpha 8 notes specifically describe the Home button going straight to TellyGrid on the test TV. |
| [Alpha 7](https://github.com/lozza/TellyGrid/releases/tag/v0.7.0-alpha.7) | The September handoff records checks on the Philips TV for Home banner navigation, Watch Next ordering and filtering, opening a BBC iPlayer episode after the profile prompt, a Disney+ title, and Guide focus and Back navigation. It also records selected live channel checks in Pluto TV and Discovery+. The handoff code passed a local build and unit tests. The notes do not tie every TV check to the downloaded APK. [September handoff](HANDOFF-2026-09-27.md) |
| [Alpha 4](https://github.com/lozza/TellyGrid/releases/tag/v0.4.0-alpha.4) | The notes record in-app Freeview tuner playback and one-press Back on the Philips TV. They also record a successful Sky Atlantic handoff in NOW with an eligible account. |
| [Alpha 3](https://github.com/lozza/TellyGrid/releases/tag/v0.3.0-alpha.3) | The notes record exact tuning through the Philips TV's native Live TV player for BBC One, Sky Mix and ITV2. |
| [Alpha 2](https://github.com/lozza/TellyGrid/releases/tag/v0.2.0-alpha.2) and [alpha 1](https://github.com/lozza/TellyGrid/releases/tag/v0.1.0-alpha.1) | The releases describe the guide and app handoff changes. The public notes have no device-by-device test results for those APKs. |

The earlier records also mention D-pad focus checks on a 1920×1080 Android TV API 34 emulator. The version of that APK is unspecified. The [green Plex thumbnails report](https://github.com/lozza/TellyGrid/issues/20) is from a Google TV Streamer user and predates 8.4.

## How playback is routed

These are routes the app attempts. The installed app, TV tuner, account and region can affect what opens. A successful Android launch only shows that an activity accepted the request. Playback needs a check on the TV.

| Route | What the code does |
|---|---|
| Freeview and broadcaster apps | The app discovers TV apps and lets the player choose one in **Settings**. The launcher can try a programme link, a live-channel link, a local tuner route or the provider app's home screen, depending on the listing and the device. BBC and ITV can use compatible retail apps or the local tuner on supported sets. |
| Discovery+ | The catalogue contains live-channel links. The September Philips TV record covers Discovery, Quest, Investigation Discovery, Animal Planet and Discovery History. It lists other URLs separately from those playback checks. Programme links can be read from XMLTV when the feed supplies the provider's episode ID. |
| NOW and Pluto TV | The catalogue includes provider channel links. The older TV records cover Sky Atlantic in NOW and selected channels in Pluto TV. |
| TNT Sports 1–4 | The Guide uses Sky listings and can hand off to the installed HBO Max app. Exact-channel playback and subscriber playback still need a device check. |

On the reference Philips TV, the manufacturer BBC and ITV wrappers rejected the attempted Freeview handoff with `FVP-05-017`. The recorded tuner checks used a different route through Android's `TvView`. Tuning on other manufacturers still needs physical TV testing. Where there is no Philips channel list, TellyGrid looks in Android's own one, which needs permission to read TV listings. That route hasn't been tried on a TV yet.

## Launcher and updates

- **Home button and remote mapping.** One optional accessibility service, listed as **TellyGrid**, handles the Home key and any buttons the player maps. **Settings → Home button** decides whether Home opens TellyGrid or the TV's own home screen, so remote buttons can be used without giving up Home. One of the things a button can open is a small guide drawn over the app that's playing (`playback/OverAppsGuide.kt`). It hasn't been tried on a TV yet, and it can't tell when the channel is changed inside the app. Which buttons the TV passes through still depends on the device. [Home button setup](../README.md#setup)
- **Watchlist and Apps.** The Watchlist page was called Favourites before 0.8.8, and the code still calls it that. Shows are stored under `favourite_shows_v1`. Guide shows match by title. `data/ProgrammeActions.kt` decides what the coloured buttons offer and `ui/ButtonBar.kt` draws them. The Apps screen listens for install, update and removal events. Remote shortcuts and app-list refresh still need a pass on the 8.4 APK.
- **Updates.** `AppUpdater.kt` reads published GitHub releases with an APK asset and hands a selected update to Android's installer. The release parser has unit tests. End-to-end installation from an older build to the 8.4 APK is still unrecorded. Android needs permission to install from TellyGrid and a compatible signing key.

## Guide design and source files

![Guide wireframe](guide-wireframe.svg)

The wireframe describes the intended remote navigation and playback flow. Use the test record above for the behaviours checked on a device.

| Area | Source |
|---|---|
| Guide listings | `data/GuideModels.kt`, `data/SkyGuideRepository.kt`, `data/XmlTvGuideParser.kt`, `data/GuideCache.kt` |
| App discovery and handoff | `playback/TvAppDiscovery.kt`, `playback/AppHandoffLauncher.kt`, `ui/SettingsScreen.kt`, `ui/WatchingSetupScreen.kt`, `data/AppsToGet.kt` |
| Tuner and player | `playback/NativeTvChannelLauncher.kt`, `ui/NativeTvPlayerScreen.kt`, `ui/LiveGuide.kt` |
| Home setup and shortcuts | `playback/HomeOverrideAccessibilityService.kt`, `ui/WelcomeScreen.kt`, `ui/HomeOverrideSetupScreen.kt`, `ui/RemoteButtonsScreen.kt` |
| Home, Apps and Watchlist pages | `ui/LauncherScreens.kt`, `ui/AppIcons.kt`, `ui/RemoteImage.kt` |
| Guide, favourites and updates | `ui/GuideScreen.kt`, `data/GuideCursor.kt`, `data/FavouriteShows.kt`, `update/AppUpdater.kt` |

The Guide is a single focusable grid. `data/GuideCursor.kt` decides where each press goes and `ui/GuideScreen.kt` draws it, so adding a key or changing how the arrows behave starts in the first of those. By default the Guide leaves out channels this TV has no way of opening: the number isn't tuned in, and its app isn't installed or was unticked under **Settings → What you watch on**. Channels with no app of their own, such as Challenge, use `ProviderRegistry.freeview` and only show when tuned in. **Guide preferences → Channels to show** brings them back. Live TV draws the same grid, four channels high, over the picture. It lists only channels the tuner can open, because TellyGrid can't draw over the picture in other apps.

The APK includes channel logos but no listings. The guide loader fetches the hosted XMLTV feed and saves it on the TV, along with a ready-parsed copy that opens faster, and uses those when the feed is unavailable. Without any usable listings, channels stay in the Guide marked **Listings unavailable** and can still be opened. While TellyGrid is open it fetches the feed again every two hours, checks when it returns to the screen, and retries after two minutes if a fetch fails. **Refresh** in the Guide fetches it immediately. The hosted feed is updated by GitHub Actions. The [EPG API contract](epg-api-contract.md) describes a proposed backend.

## Build and run

Use JDK 17 and Android SDK 35. To build locally and run unit tests:

```sh
./gradlew test assembleRelease
```

The APK to install or publish is `app/build/outputs/apk/release/app-release.apk`. It is optimised, so it runs faster than a debug build, and is signed with the debug key of the PC that built it. Published releases must come from the usual build PC, or updates will not install. Use an Android TV emulator for UI checks and a physical TV with the provider apps installed for tuner, remote and playback checks. Keep the APK version, TV model, Android version, provider app version and result with each test.

## Sky UK guide updates

`epg/sky-uk.channels.xml` is the curated lineup: the main terrestrial channels,
NOW Entertainment/Kids/Cinema/Sports channels (including Sky One, U&Gold, U&Alibi,
MTV, Comedy Central, Sky Kids and Sky Mix), and discovery+ channels. It avoids the
duplicate regions and non-UK services in Sky's full list.

`.github/workflows/guide.yml` makes a fresh two-day guide from it with a pinned
revision of `iptv-org/epg` and publishes it to GitHub Pages, where the app fetches it.

To use a guide hosted somewhere else, build with its HTTPS address:

```powershell
.\gradlew.bat assembleRelease -PEPG_URL=https://your-server.example/guide.xml
```

The app shows the last guide it saved straight away, then checks that address for a
newer one. Run the grabber on a server once or twice daily;
do not run the Sky scraper on every television.

To refresh the locally bundled channel artwork after changing its source map, run:

```powershell
.\scripts\update-channel-logos.ps1 -Force
```

The script validates each image, resizes it to a consistent transparent canvas and
writes the runtime assets under `app/src/main/assets/channel-logos`.

The EPG project's Unlicense covers its source code, not necessarily Sky's underlying
programme metadata, images or trademarks. Confirm permission and applicable terms
before distributing an app or republishing the generated listings commercially.

## Proposed delivery plan

### Phase 0 — commercial and device proof

- Choose launch territories and a device matrix (for example Chromecast with Google
  TV, Google TV Streamer, NVIDIA Shield, and selected Sony/Philips/TCL televisions).
- Obtain written EPG/logo usage rights. Ask each provider for its Android TV package,
  supported App Link/channel URI, attribution and certification requirements.
- Test automatic and manual app matching, channel URLs and app-home fallback on each
  physical TV family. Treat exact tuning as unavailable until it passes that test.

### Phase 1 — guide launcher MVP

- Build the EPG normalisation/cache service and regional lineup endpoint.
- Replace samples; add timeline navigation, loading/offline states, favourites,
  remote configuration, accessibility and basic telemetry.
- Ship an internal test build with app-level handoff only.

### Phase 2 — beta quality

- Add account-free onboarding (region, favourites, provider availability), reminders,
  search, parental metadata and robust time-zone handling.
- Test cold starts, Back/focus restoration, missing apps, expired subscriptions,
  network loss, 720p/1080p/4K displays and TalkBack.
- Complete privacy, TV Licence wording, store assets and Android TV quality checks.

### Phase 3 — deeper integrations (provider-dependent)

- Add provider-issued channel deep links behind per-device feature flags.
- Add in-app Media3 playback only for owned/licensed channels, including entitlement,
  geo controls, Widevine, advertising rules, captions and audio description.
- Consider Google TV Live tab integration only after meeting its partner and
  frictionless-playback requirements.

## Proposed release checks

These are checks for a future release. See the test record above for the checks already documented.

- No broadcaster manifest URL appears in source, sample data, logs or analytics.
- Every EPG field, logo and image has documented redistribution rights.
- Every deep link is provider-approved, tested, remotely disableable and has an app-
  home/store fallback.
- Users are told when selection leaves the guide and if a subscription is needed.
- Live-TV/BBC iPlayer TV Licence messaging is reviewed for a UK launch.
- Legal/content-rights review is complete before public distribution.

## References checked 27 August 2026

- [Android TV app setup and Compose recommendation](https://developer.android.com/training/tv/get-started/create)
- [Android TV navigation and Live tab requirements](https://developer.android.com/training/tv/get-started/navigation)
- [Android deep-link routing](https://developer.android.com/training/app-links/create-deeplinks)
- [Package-visibility launch guidance](https://developer.android.com/training/package-visibility/use-cases)
- [Media3 DRM support](https://developer.android.com/media/media3/exoplayer/drm)
- [ITVX supported TV platforms](https://help.itv.com/support/solutions/articles/204000073719-which-tvs-and-streaming-platforms-can-i-watch-itvx-on-)
- [5 supported devices](https://help.channel5.com/hc/en-gb/articles/206668809-How-can-I-access-My5)
- [NOW on Android TV](https://www.nowtv.com/gb/help/article/android-tv)
- [NOW Entertainment live-channel lineup](https://www.nowtv.com/gb/help/article/entertainment-membership)
- [Android `TvView`](https://developer.android.com/reference/android/media/tv/TvView)
- [discovery+ UK live-channel lineup](https://support.discoveryplus.com/gb-en/Answer/Detail/000004301)
- [HBO Max UK TNT Sports lineup](https://help.hbomax.com/gb/Answer/Detail/000002560)
- [HBO Max Android TV listing](https://play.google.com/store/apps/details?id=com.wbd.stream)
- [BBC iPlayer live-TV listing](https://play.google.com/store/apps/details?id=bbc.iplayer.android)
- [Channel 4 live-TV listing](https://play.google.com/store/apps/details?id=com.channel4.ondemand)
- [5 live-TV listing](https://play.google.com/store/apps/details?id=com.mobileiq.demand5)
- [discovery+ Android listing](https://play.google.com/store/apps/details?id=com.discovery.dplay)
- [UK TV Licence scope](https://www.tvlicensing.co.uk/check-if-you-need-one)
