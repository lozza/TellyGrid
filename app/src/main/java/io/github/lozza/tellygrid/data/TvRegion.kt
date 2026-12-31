package io.github.lozza.tellygrid.data

/**
 * Freeview gives a few channels different numbers in Scotland and Wales, where 9 is BBC Scotland
 * and 4 is S4C. The tuner is asked for a number, so the wrong region opens the wrong channel.
 */
enum class TvRegion(val label: String, private val numbers: Map<String, Int> = emptyMap()) {
    ENGLAND_NI("England or Northern Ireland"),
    SCOTLAND("Scotland", mapOf("bbc-four" to 24)),
    WALES("Wales", mapOf("channel-4" to 7)),
    ;

    val next: TvRegion get() = entries[(ordinal + 1) % entries.size]

    fun applyTo(channels: List<GuideChannel>): List<GuideChannel> {
        if (numbers.isEmpty()) return channels.sortedBy { it.number }
        return channels.map { channel ->
            val number = numbers[channel.id] ?: return@map channel
            val playback = channel.playback as? PlaybackTarget.ProviderHandoff ?: return@map channel
            channel.copy(number = number, playback = playback.copy(terrestrialLcn = number))
        }.sortedBy { it.number }
    }
}

/** The next channel to try when channel up ([step] 1) or down (-1) is pressed on the TV tuner, nearest first. */
fun tunerChannelsFrom(channels: List<GuideChannel>, current: GuideChannel, step: Int): List<GuideChannel> {
    val tuner = channels.filter { it.freeviewNumber != null }.sortedBy { it.freeviewNumber }
    val from = tuner.indexOfFirst { it.id == current.id }
    if (from < 0) return emptyList()
    return (1 until tuner.size).map { tuner[Math.floorMod(from + it * step, tuner.size)] }
}

val GuideChannel.freeviewNumber: Int?
    get() = (playback as? PlaybackTarget.ProviderHandoff)?.terrestrialLcn

/** The number Freeview has the HD version on, for the few that have one. */
val GuideChannel.hdNumber: Int?
    get() = HD_NUMBERS[freeviewNumber]

/** By the ordinary number. 7 is Channel 4 in Wales and 24 is BBC Four in Scotland. */
private val HD_NUMBERS = mapOf(
    1 to 101, 2 to 102, 3 to 103, 4 to 104, 5 to 105, 9 to 106, 23 to 107, 24 to 108, 7 to 110, 201 to 203, 202 to 204,
)

/** Whether [number] typed on the remote means this channel. We list a channel once, so its HD number counts too. */
fun GuideChannel.isOnNumber(number: Int): Boolean = this.number == number || hdNumber == number
