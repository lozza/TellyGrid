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
