package io.github.lozza.tellygrid.data

import java.time.Instant

/** What the coloured buttons do for a programme, in the order they're shown. */
enum class ProgrammeAction(
    val label: String,
    /** Along the bottom of the screen, where there's less room. */
    val short: String = label,
) {
    ADD_TO_WATCHLIST("Add to Watchlist", "Watchlist"),
    REMOVE_FROM_WATCHLIST("Remove from Watchlist"),
    REMIND("Remind me"),
    CANCEL_REMINDER("Cancel reminder"),
    MORE("More, or hold OK", "More"),
}

/** Only what would do something for this programme. */
fun programmeActions(programme: Programme?, now: Instant, onWatchlist: Boolean, hasReminder: Boolean): List<ProgrammeAction> =
    if (programme == null || !programme.isListed) emptyList() else buildList {
        add(if (onWatchlist) ProgrammeAction.REMOVE_FROM_WATCHLIST else ProgrammeAction.ADD_TO_WATCHLIST)
        if (programme.startsAt.isAfter(now)) add(if (hasReminder) ProgrammeAction.CANCEL_REMINDER else ProgrammeAction.REMIND)
        add(ProgrammeAction.MORE)
    }
