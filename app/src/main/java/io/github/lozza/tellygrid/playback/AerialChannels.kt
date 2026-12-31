package io.github.lozza.tellygrid.playback

import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.freeviewNumber
import io.github.lozza.tellygrid.data.hdNumber

/** One channel as the TV has it tuned in. */
data class TunedChannel(
    /** The TV's own ID for it, for opening it. */
    val id: Long,
    val number: Int,
    val name: String,
    val inputId: String? = null,
)

/**
 * Finds each of our channels among the ones the TV has tuned in, by channel ID.
 *
 * It goes by name first, because numbers move: depending on the area, a retune can leave BBC One on
 * 101 with nothing on 1. The number is only used for a channel whose name isn't recognised, which
 * covers renamed channels and local versions.
 */
fun matchAerialChannels(channels: List<GuideChannel>, tuned: List<TunedChannel>): Map<String, TunedChannel> {
    val ours = channels.filter { it.freeviewNumber != null }
    val byName = tuned.groupBy { aerialName(it.name) }
    val known = ours.map { aerialName(it.name) }.toSet()
    val byNumber = tuned.filter { aerialName(it.name) !in known }.associateBy { it.number }
    return ours.mapNotNull { channel ->
        val number = channel.freeviewNumber
        val named = byName[aerialName(channel.name)].orEmpty()
        // The better picture, or else its usual number, or else the lowest number.
        val found = named.minWithOrNull(compareBy({ !it.isHd(channel) }, { it.number != number }, { it.number }))
            ?: byNumber[number]
        found?.let { channel.id to it }
    }.toMap()
}

/** By its number as well, as some areas leave HD out of the name. */
private fun TunedChannel.isHd(channel: GuideChannel): Boolean = name.trim().endsWith("HD", ignoreCase = true) || number == channel.hdNumber

/** A channel's name without the parts that differ between areas, such as "BBC ONE N West HD". */
internal fun aerialName(name: String): String {
    val plain = name.lowercase().replace("&", "").replace(Regex("""[^a-z0-9+ ]"""), " ").replace(Regex("""\s+"""), " ").trim().removeSuffix(" hd").trim()
    val main = AREA_NAMES.firstOrNull { plain == it || plain.startsWith("$it ") } ?: plain
    return main.replace(" ", "").let { SAME_CHANNEL[it] ?: it }
}

/** The channels that put the area after their name. */
private val AREA_NAMES = listOf("bbc one", "bbc two", "itv1")

/** Other names the same channel goes by on some TVs. */
private val SAME_CHANNEL = mapOf(
    "channel5" to "5", "channel5+1" to "5+1", "talkingpicturestv" to "talkingpictures", "talkingpicstv" to "talkingpictures",
    "itv" to "itv1", "itv+1" to "itv1+1",
)
