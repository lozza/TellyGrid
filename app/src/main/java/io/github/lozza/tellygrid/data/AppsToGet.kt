package io.github.lozza.tellygrid.data

/** An app offered on "What do you watch?" to anyone who hasn't got it. */
data class AppToGet(
    val name: String,
    val about: String,
    val packageName: String,
    /** Whose channels it adds to the Guide, if any. */
    val provider: ProviderId? = null,
    val free: Boolean = false,
)

private val appsToGet = listOf(
    AppToGet("Pluto TV", "Free channels, no sign-in", "tv.pluto.android", ProviderId.PLUTO_TV, free = true),
    AppToGet("BBC iPlayer", "BBC channels and shows", "bbc.iplayer.android", ProviderId.BBC_IPLAYER, free = true),
    AppToGet("ITVX", "ITV channels and shows", "air.ITVMobilePlayer", ProviderId.ITVX, free = true),
    AppToGet("Channel 4", "Channel 4, E4 and Film4", "com.channel4.ondemand", ProviderId.CHANNEL_4, free = true),
    AppToGet("5", "5, 5USA and 5STAR", "com.channel5.my5", ProviderId.FIVE, free = true),
    AppToGet("U", "U&Dave and U&Drama", "uk.co.uktv.dave", ProviderId.U, free = true),
    AppToGet("YouTube", "Videos and music", "com.google.android.youtube.tv", free = true),
    AppToGet("Plex", "Your own films and shows", "com.plexapp.android", free = true),
    AppToGet("Jellyfin", "Your own films and shows", "org.jellyfin.androidtv", free = true),
    AppToGet("NOW", "Sky channels and sport", "com.bskyb.nowtv.beta", ProviderId.NOW),
    AppToGet("discovery+", "Discovery, Quest and DMAX", "com.discovery.dplay", ProviderId.DISCOVERY_PLUS),
    AppToGet("HBO Max", "HBO and TNT Sports", "com.wbd.stream", ProviderId.HBO_MAX),
    AppToGet("Netflix", "Films and shows", "com.netflix.ninja"),
    AppToGet("Prime Video", "Films and shows", "com.amazon.amazonvideo.livingroom"),
    AppToGet("Disney+", "Films and shows", "com.disney.disneyplus"),
    AppToGet("Apple TV", "Films and shows", "com.apple.atve.androidtv.appletv"),
    AppToGet("Paramount+", "Films and shows", "com.cbs.ca"),
    AppToGet("Stremio", "Films and shows", "com.stremio.one"),
    AppToGet("TiviMate", "Channels from your own playlist", "ar.tvplayer.tv"),
)

/** TV apps to recognise whatever they're called, including one that isn't on the Play Store. */
val knownTvPackages: Set<String> = appsToGet.map { it.packageName }.toSet() + "com.teamsmart.videomanager.tv"

/**
 * The ones this TV hasn't got. [have] is the services that already open in an app, and [labels]
 * catches a TV maker's own version under another package name.
 */
fun appsToGet(have: Set<ProviderId>, packages: Set<String>, labels: Set<String>): List<AppToGet> =
    appsToGet.filter { app -> app.provider !in have && app.packageName !in packages && labels.none { it.equals(app.name, ignoreCase = true) } }
