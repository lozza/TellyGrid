package io.github.lozza.tellygrid.data

import android.content.Context
import io.github.lozza.tellygrid.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class GuideLoadResult(
    val channels: List<GuideChannel>,
    val status: String,
    /** False when the hosted feed could not be reached and older listings, or none, are shown. */
    val refreshed: Boolean,
)

class SkyGuideRepository(private val context: Context) {
    private val parser = XmlTvGuideParser()
    private val cacheFile = File(context.filesDir, "sky-guide.xml")
    private val plutoGuide = PlutoGuideRepository(context)

    /**
     * The last saved listings, to show straight away while [load] waits for the network.
     * Null when [load] will use the saved copy itself, or it has nothing left to show.
     */
    fun savedWhileLoading(): List<GuideChannel>? {
        if (!cacheFile.exists() || isCacheFresh(System.currentTimeMillis())) return null
        return runCatching { cacheFile.inputStream().use(parser::parse) }.getOrNull()
            ?.takeIf(::hasUsableSkyListings)
    }

    private fun isCacheFresh(now: Long): Boolean =
        cacheFile.exists() && now - cacheFile.lastModified() < 30 * 60 * 1000L

    /** [force] skips the recently saved copy, for a refresh the viewer asked for. */
    fun load(force: Boolean = false): GuideLoadResult {
        val bundled by lazy { context.assets.open("sky-guide.xml").use(parser::parse) }
        val now = System.currentTimeMillis()
        val cachedFresh = !force && isCacheFresh(now)
        val cachedResult = if (cachedFresh) {
            runCatching { cacheFile.inputStream().use(parser::parse) }.getOrNull()
                ?.takeIf(::hasUsableSkyListings)
                ?.let { channels ->
                    GuideLoadResult(
                        mergeGuideSchedules(channels, bundled),
                        "Saved Sky listings",
                        refreshed = true,
                    )
                }
        } else null
        val base = if (BuildConfig.EPG_URL.isNotBlank()) {
            cachedResult ?: runCatching {
                // Parse inside the guard: a cut-off download must fall back to saved listings.
                download(BuildConfig.EPG_URL).let { it to it.inputStream().use(parser::parse) }
            }.getOrNull()?.let { (bytes, channels) ->
                if (hasUsableSkyListings(channels)) {
                    cacheFile.writeBytes(bytes)
                    GuideLoadResult(
                        mergeGuideSchedules(channels, bundled),
                        "Live Sky listings",
                        refreshed = true,
                    )
                } else {
                    null
                }
            }
        } else {
            null
        } ?: if (cacheFile.exists()) {
            runCatching { cacheFile.inputStream().use(parser::parse) }.getOrNull()?.let { channels ->
                if (hasUsableSkyListings(channels)) {
                    GuideLoadResult(
                        mergeGuideSchedules(channels, bundled),
                        "Saved Sky listings — refresh unavailable",
                        refreshed = false,
                    )
                } else {
                    null
                }
            }
        } else {
            null
        } ?: if (hasUsableSkyListings(bundled)) {
            GuideLoadResult(
                bundled,
                "Sky listings bundled with this build",
                refreshed = false,
            )
        } else {
            // Keep the channels on screen, as most can still be opened, but never invent listings.
            GuideLoadResult(bundled, "TV guide unavailable. Check the TV's internet connection.", refreshed = false)
        }

        val pluto = plutoGuide.enrich(base.channels)
        return base.copy(
            channels = pluto.channels,
            status = if (pluto.refreshedChannelCount > 0) {
                "${base.status} · Pluto TV listings updated"
            } else {
                base.status
            },
        )
    }

    private fun download(feedUrl: String): ByteArray {
        val connection = URL(feedUrl).openConnection() as HttpURLConnection
        return try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("Accept", "application/xml, text/xml")
            check(connection.responseCode in 200..299) { "EPG server returned ${connection.responseCode}" }
            connection.inputStream.use { it.readBytes() }
        } finally {
            connection.disconnect()
        }
    }
}

internal fun hasUsableListings(channels: List<GuideChannel>): Boolean =
    channels.any { channel ->
        channel.programmes.any { programme ->
            programme.isListed
        }
    }

/**
 * A feed is only a valid Sky guide when it contains current data for the
 * main terrestrial rows. Pluto/FAST rows can refresh independently and must
 * not make a mostly-empty Sky feed look healthy.
 */
internal fun hasUsableSkyListings(channels: List<GuideChannel>): Boolean {
    val coreIds = setOf("bbc-one", "bbc-two", "itv1", "channel-4", "five")
    val core = channels.filter { it.id in coreIds }
    return core.size >= 3 && core.count { channel ->
        channel.programmes.any { it.isListed }
    } >= 3
}

/** Keeps a fresh hosted feed authoritative while filling newly-added rows from the APK. */
internal fun mergeGuideSchedules(
    primary: List<GuideChannel>,
    bundledFallback: List<GuideChannel>,
): List<GuideChannel> {
    val bundledById = bundledFallback.associateBy { it.id }
    return primary.map { channel ->
        val hasListings = channel.programmes.any { it.isListed }
        val bundled = bundledById[channel.id]
        val bundledHasListings = bundled?.programmes?.any { it.isListed } == true
        when {
            hasListings -> channel
            bundledHasListings -> channel.copy(programmes = bundled!!.programmes)
            else -> channel
        }
    }
}
