package io.github.lozza.tellygrid.data

/** A free app with channels in the Guide, offered during setup to anyone who hasn't got it. */
data class FreeApp(val provider: ProviderId, val name: String, val about: String, val packageName: String)

private val freeApps = listOf(
    FreeApp(ProviderId.PLUTO_TV, "Pluto TV", "Free channels, no sign-in", "tv.pluto.android"),
    FreeApp(ProviderId.BBC_IPLAYER, "BBC iPlayer", "BBC channels and shows", "bbc.iplayer.android"),
    FreeApp(ProviderId.ITVX, "ITVX", "ITV channels and shows", "air.ITVMobilePlayer"),
    FreeApp(ProviderId.CHANNEL_4, "Channel 4", "Channel 4, E4 and Film4", "com.channel4.ondemand"),
    FreeApp(ProviderId.FIVE, "5", "5, 5USA and 5STAR", "com.channel5.my5"),
    FreeApp(ProviderId.U, "U", "Dave, Drama and Yesterday", "uk.co.uktv.dave"),
)

/** The first few this TV hasn't got. [have] is the services that already open in an app. */
fun freeAppsToGet(have: Set<ProviderId>, installedPackages: Set<String>): List<FreeApp> =
    freeApps.filter { it.provider !in have && it.packageName !in installedPackages }.take(4)
