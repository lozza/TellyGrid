package io.github.lozza.tellygrid.data

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

class XmlTvGuideParser {
    fun parse(input: InputStream, now: Instant = Instant.now()): List<GuideChannel> =
        guideChannels(parseProgrammes(input, now), now)

    /** Programmes that haven't finished, by XMLTV channel id. */
    fun parseProgrammes(input: InputStream, now: Instant = Instant.now()): Map<String, List<Programme>> {
        // The Guide starts at the last half hour, so what finished since then still has a place in it.
        val keepFrom = halfHourOf(now)
        val programmes = mutableMapOf<String, MutableList<Programme>>()
        val parser = XmlPullParserFactory.newInstance().newPullParser().apply {
            setInput(input, "UTF-8")
        }

        var event = parser.eventType
        var activeChannel: String? = null
        var activeStart: Instant? = null
        var activeStop: Instant? = null
        var title = "Programme information unavailable"
        var description = ""
        var imageUri: String? = null
        var episodeLabel: String? = null
        var contentUri: String? = null

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "programme" -> {
                        activeStart = parseTime(parser.getAttributeValue(null, "start"))
                        activeStop = parseTime(parser.getAttributeValue(null, "stop"))
                        // Finished programmes are skipped whole, without reading what's inside.
                        activeChannel = parser.getAttributeValue(null, "channel")
                            ?.takeIf { activeStart != null && activeStop?.isAfter(keepFrom) == true }
                        title = "Programme information unavailable"
                        description = ""
                        imageUri = null
                        episodeLabel = null
                        contentUri = null
                    }
                    "title" -> if (activeChannel != null) title = tidyTitle(parser.nextText().trim())
                    "desc" -> if (activeChannel != null) description = withoutBroadcastTags(parser.nextText().trim())
                    "icon" -> if (activeChannel != null && imageUri == null) {
                        imageUri = parser.getAttributeValue(null, "src")?.trim()?.takeIf { it.startsWith("https://") }
                    }
                    "image" -> if (activeChannel != null && imageUri == null) {
                        imageUri = parser.nextText().trim().takeIf { it.startsWith("https://") }
                    }
                    "episode-num" -> if (activeChannel != null) {
                        val system = parser.getAttributeValue(null, "system")
                        val value = parser.nextText().trim()
                        when (system) {
                            "onscreen" -> episodeLabel = value.takeIf { it.isNotBlank() }
                            "discoveryplus" -> contentUri = value
                        }
                    }
                    "url" -> if (activeChannel != null) contentUri = parser.nextText().trim()
                }
                XmlPullParser.END_TAG -> if (parser.name == "programme") {
                    val channelId = activeChannel
                    val startsAt = activeStart
                    val endsAt = activeStop
                    if (channelId != null && startsAt != null && endsAt != null && endsAt.isAfter(keepFrom)) {
                        programmes.getOrPut(channelId) { mutableListOf() }.add(
                            Programme(
                                id = "$channelId-${startsAt.epochSecond}",
                                title = title.ifBlank { "Programme information unavailable" },
                                synopsis = description,
                                startsAt = startsAt,
                                endsAt = endsAt,
                                imageUri = imageUri,
                                episodeLabel = episodeLabel,
                                contentUri = DiscoveryProgrammeLink.verifiedOrNull(channelId, contentUri)
                                    ?: BbcIplayerProgrammeLink.verifiedOrNull(contentUri.takeIf {
                                        ChannelCatalog.byXmlTvId[channelId]?.provider?.id == ProviderId.BBC_IPLAYER
                                    }),
                            ),
                        )
                    }
                    activeChannel = null
                }
            }
            event = parser.next()
        }

        return programmes
    }

    /** Every channel TellyGrid knows, with its listings where there are any. */
    fun guideChannels(programmes: Map<String, List<Programme>>, now: Instant = Instant.now()): List<GuideChannel> =
        ChannelCatalog.channels.map { catalog ->
            val listedSchedule = programmes[catalog.xmlTvId]
                ?.distinctBy { it.id }
                ?.sortedBy { it.startsAt }
                // Keep enough of the feed to cover the complete seven-day
                // date strip. Short EPG slices made later dates look empty
                // even though the provider had listings for them.
                ?.take(96)
                .orEmpty()
            val schedule = listedSchedule.ifEmpty {
                listOf(listingsUnavailable(catalog.xmlTvId, catalog.providerLabel, now))
            }

            GuideChannel(
                id = catalog.id,
                number = catalog.number,
                name = catalog.displayName,
                providerLabel = catalog.providerLabel,
                accentArgb = catalog.accentArgb,
                logoUri = catalog.logoUri,
                category = catalog.category,
                playback = PlaybackTarget.ProviderHandoff(
                    provider = catalog.provider,
                    channelId = catalog.id,
                    channelUri = catalog.channelUri,
                    terrestrialLcn = catalog.terrestrialLcn,
                ),
                programmes = schedule,
            )
        }

    private fun parseTime(value: String?): Instant? {
        if (value.isNullOrBlank()) return null
        return parseXmlTvTime(value.trim())
    }
}

/**
 * Reads "20261230175000 +0000" digit by digit. There are over 12,000 of these in each feed, and
 * a pattern and a date formatter for each took longer than the rest of the file put together.
 */
internal fun parseXmlTvTime(value: String): Instant? {
    fun number(from: Int, length: Int): Int {
        var result = 0
        for (index in from until from + length) {
            val digit = value.getOrNull(index)?.minus('0') ?: return -1
            if (digit !in 0..9) return -1
            result = result * 10 + digit
        }
        return result
    }
    val fields = intArrayOf(number(0, 4), number(4, 2), number(6, 2), number(8, 2), number(10, 2), number(12, 2))
    if (fields.any { it < 0 }) return null
    var zone = 14
    while (value.getOrNull(zone)?.isWhitespace() == true) zone++
    val sign = when (value.getOrNull(zone)) { '+' -> 1; '-' -> -1; else -> return null }
    val offsetHours = number(zone + 1, 2)
    val offsetMinutes = number(zone + 3, 2)
    if (offsetHours < 0 || offsetMinutes < 0) return null
    return runCatching {
        LocalDateTime.of(fields[0], fields[1], fields[2], fields[3], fields[4], fields[5])
            .toInstant(ZoneOffset.ofTotalSeconds(sign * (offsetHours * 3600 + offsetMinutes * 60)))
    }.getOrNull()
}

/** Drops the "[S] [HD]" some channels put on the end, which means nothing to anyone watching. */
internal fun withoutBroadcastTags(text: String): String {
    var end = text.length
    while (end > 0 && text[end - 1] == ']') {
        val open = text.lastIndexOf('[', end - 1)
        if (open < 0 || end - open > 10 || !(open + 1 until end - 1).all { text[it].isUpperCase() || text[it] == ',' }) break
        end = open
        while (end > 0 && text[end - 1].isWhitespace()) end--
    }
    // Pluto TV's way of saying nothing.
    return text.substring(0, end).takeUnless { it.equals("no info available", ignoreCase = true) }.orEmpty()
        .let { if (" '" in it) it.replace(STRAY_SPACE, "'$1") else it }
}

/** "they 're", as some listings have it. */
private val STRAY_SPACE = Regex(" '(re|ve|ll|s|d|t)\\b")

/** "..programmes start at 7.00pm" is how some channels fill a gap. */
internal fun tidyTitle(text: String): String =
    if (text.startsWith(".") && text.endsWith("m") && "programmes start" in text) {
        text.trimStart('.', ' ').replaceFirstChar(Char::uppercase)
    } else {
        text
    }
