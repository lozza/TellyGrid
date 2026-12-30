package io.github.lozza.tellygrid.data

import android.content.Context
import io.github.lozza.tellygrid.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

data class GuideLoadResult(
    val channels: List<GuideChannel>,
    val status: String,
    /** False when the hosted feed could not be reached and older listings, or none, are shown. */
    val refreshed: Boolean,
)

/** Shown on Home only when it's something else, as there's nothing to say when all is well. */
const val GUIDE_UP_TO_DATE = "TV guide up to date"

class SkyGuideRepository(private val context: Context) {
    private val parser = XmlTvGuideParser()
    private val feedFile = File(context.filesDir, "sky-guide.xml")
    private val cache = GuideCache(File(context.filesDir, "sky-guide.bin"))
    private val plutoGuide = PlutoGuideRepository(context)

    private fun isFeedFresh(now: Long): Boolean =
        feedFile.exists() && now - feedFile.lastModified() in 0 until 30 * 60 * 1000L

    /** The last saved listings, however old, unless there's nothing left in them to show. */
    private fun saved(): List<GuideChannel>? {
        if (!feedFile.exists()) return null
        val now = Instant.now()
        val programmes = cache.read(feedFile)?.mapValues { (_, schedule) -> schedule.filter { it.endsAt > now } }
            ?: runCatching { feedFile.inputStream().use { parser.parseProgrammes(it, now) } }.getOrNull()
                ?.also { cache.write(feedFile, it) }
            ?: return null
        return parser.guideChannels(programmes, now).takeIf(::hasUsableSkyListings)
    }

    /**
     * [force] skips the recently saved copy, for a refresh the viewer asked for.
     * [onListings] gets listings as soon as there are any, while slower sources are still loading.
     */
    suspend fun load(force: Boolean = false, onListings: suspend (List<GuideChannel>) -> Unit = {}): GuideLoadResult {
        val saved = saved()?.also { onListings(it) }
        val base = if (saved != null && !force && isFeedFresh(System.currentTimeMillis())) {
            GuideLoadResult(saved, GUIDE_UP_TO_DATE, refreshed = true)
        } else {
            downloaded()?.let { GuideLoadResult(it, GUIDE_UP_TO_DATE, refreshed = true) }
                ?: saved?.let {
                    GuideLoadResult(it, "Couldn't update the TV guide, so some listings may be out of date", refreshed = false)
                }
                // Keep the channels on screen, as most can still be opened, but never invent listings.
                ?: GuideLoadResult(
                    parser.guideChannels(emptyMap()),
                    "Couldn't load the TV guide. Check the TV's internet connection.",
                    refreshed = false,
                )
        }
        if (base.channels !== saved) onListings(base.channels)
        return base.copy(channels = plutoGuide.enrich(base.channels).channels)
    }

    private fun downloaded(): List<GuideChannel>? = runCatching {
        val bytes = download(BuildConfig.EPG_URL)
        val now = Instant.now()
        // A cut-off download fails here, before it can replace the saved listings.
        val programmes = bytes.inputStream().use { parser.parseProgrammes(it, now) }
        parser.guideChannels(programmes, now).takeIf(::hasUsableSkyListings)?.also {
            feedFile.writeBytes(bytes)
            cache.write(feedFile, programmes)
        }
    }.getOrNull()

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
