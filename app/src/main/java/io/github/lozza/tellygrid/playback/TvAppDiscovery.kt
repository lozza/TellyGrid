package io.github.lozza.tellygrid.playback

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import io.github.lozza.tellygrid.data.ProviderApp
import io.github.lozza.tellygrid.data.ProviderId

data class InstalledTvApp(
    val packageName: String,
    val label: String,
    /** The app calls itself a video app, and somebody chose to install it. */
    val isVideo: Boolean = false,
)

data class TvApps(
    val installed: List<InstalledTvApp> = emptyList(),
    val suggested: Map<ProviderId, List<InstalledTvApp>> = emptyMap(),
    /** False until the TV has answered, so nothing is hidden for want of an app too early. */
    val loaded: Boolean = false,
)

/** Android falls back to the package or class name, such as org.droidtv.devicesetup. */
internal fun hasNoName(label: String, packageName: String): Boolean = label.isBlank() || label.startsWith(packageName)

class TvAppDiscovery(private val context: Context) {
    private val packageManager = context.packageManager

    @Suppress("DEPRECATION")
    fun installedApps(): List<InstalledTvApp> {
        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
        )
        return intents
            .flatMap { packageManager.queryIntentActivities(it, PackageManager.MATCH_ALL) }
            .filter { it.activityInfo.packageName != context.packageName }
            // Bits of the TV's own system that were never given a name, and aren't meant to be opened.
            .filterNot { hasNoName(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
            .map {
                val info = it.activityInfo.applicationInfo
                InstalledTvApp(
                    packageName = it.activityInfo.packageName,
                    label = it.loadLabel(packageManager).toString(),
                    isVideo = info.category == ApplicationInfo.CATEGORY_VIDEO && info.flags and ApplicationInfo.FLAG_SYSTEM == 0,
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    /**
     * Everything the app needs to know about what's installed, asking Android as little as
     * possible: this used to list every app on the TV ten times over, holding up the screen.
     */
    fun load(providers: List<ProviderApp>): TvApps {
        val launchable = installedApps()
        val suggested = providers.associate { it.id to suggestedApps(it, launchable) }
        return TvApps(
            installed = (launchable + suggested.values.flatten()).distinctBy { it.packageName }.sortedBy { it.label.lowercase() },
            suggested = suggested,
            loaded = true,
        )
    }

    fun suggestedApps(provider: ProviderApp, launchable: List<InstalledTvApp> = installedApps()): List<InstalledTvApp> {
        val terms = provider.discoveryTerms.map(String::lowercase)
        return (launchable + provider.discoveryUris.flatMap(::appsHandlingUri))
            .distinctBy { it.packageName }
            .filter { app ->
                val searchable = "${app.label} ${app.packageName}".lowercase()
                terms.any(searchable::contains)
            }
    }

    @Suppress("DEPRECATION")
    fun appsHandlingUri(uri: String): List<InstalledTvApp> {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addCategory(Intent.CATEGORY_BROWSABLE)
        return packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .filter { it.activityInfo.packageName != context.packageName }
            .map {
                InstalledTvApp(
                    packageName = it.activityInfo.packageName,
                    label = it.loadLabel(packageManager).toString().ifBlank { it.activityInfo.packageName },
                )
            }
            .distinctBy { it.packageName }
    }

    @Suppress("DEPRECATION")
    fun canHandle(packageName: String, uri: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).apply {
            setPackage(packageName)
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
        return packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL).isNotEmpty()
    }
}
