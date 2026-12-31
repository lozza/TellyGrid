package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.GuideChannel
import io.github.lozza.tellygrid.data.PlaybackTarget
import io.github.lozza.tellygrid.data.Programme
import io.github.lozza.tellygrid.data.ProviderId
import io.github.lozza.tellygrid.data.isOnAt
import java.time.Duration
import java.time.Instant

@Composable
fun ProgrammeDetailsScreen(
    channel: GuideChannel,
    programme: Programme,
    isFavourite: Boolean,
    isFavouriteShow: Boolean,
    onToggleFavouriteShow: () -> Unit,
    hasReminder: Boolean,
    now: Instant,
    canRemind: Boolean,
    notificationsAllowed: Boolean,
    onWatch: () -> Unit,
    onToggleFavourite: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onToggleReminder: () -> Unit,
    onHideChannel: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    Box(Modifier.fillMaxSize().background(ProgrammeBackground)) {
        FadedPicture(programme.imageUri, 850.dp, 478.dp, Modifier.align(Alignment.TopEnd))
        MenuShade()
        Row(Modifier.fillMaxWidth().padding(start = Edge, end = Edge, top = 24.dp)) {
            Brand()
            Spacer(Modifier.weight(1f))
            PageClock()
        }
        Column(Modifier.padding(start = Edge, top = 113.dp).width(430.dp)) {
            ProgrammeLine(
                channel,
                listOfNotNull(
                    if (!programme.hasTimes) null
                    else if (canRemind) "${dayAndTime(programme.startsAt, now)} to ${timeOfDay(programme.endsAt)}"
                    else "${timeOfDay(programme.startsAt)} to ${timeOfDay(programme.endsAt)}",
                    programme.episodeLabel?.takeIf(String::isNotBlank),
                ),
            )
            BigTitle(programme.title, 62f, Modifier.padding(top = 10.dp, bottom = 11.dp))
            Text(
                programme.synopsis.ifBlank { "There's no description for this one." },
                color = PaperSoft, fontSize = 14.sp, lineHeight = 21.sp, maxLines = if (programme.title.length > 13) 4 else 5, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.width(380.dp),
            )
            if (programme.hasTimes && programme.isOnAt(now)) Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                val length = Duration.between(programme.startsAt, programme.endsAt).toMillis().coerceAtLeast(1)
                ProgressLine(Duration.between(programme.startsAt, now).toMillis() / length.toFloat(), Modifier.size(170.dp, 3.dp))
                Text(timeLeft(programme, now), color = PaperSoft, fontSize = 12.sp, modifier = Modifier.padding(start = 11.dp))
            }
        }
        Row(
            Modifier.padding(start = Edge, end = Edge, top = 398.dp).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Not on yet: the reminder is the useful button, and watching means the channel as it is now.
            if (canRemind) {
                LookButton(if (hasReminder) "Cancel reminder" else "Remind me", onToggleReminder, initialFocus = true, mark = ButtonGreen)
                if (!notificationsAllowed) LookButton("Turn on alerts", onRequestNotificationPermission)
            }
            if (channel.playback !is PlaybackTarget.Unavailable) LookButton(detailWatchLabel(channel, programme, later = canRemind), onWatch, initialFocus = !canRemind)
            // Saves this show (any airing of it) to the Watchlist.
            LookButton(if (isFavouriteShow) "Remove from Watchlist" else "Add to Watchlist", onToggleFavouriteShow, mark = ButtonRed, initialFocus = !canRemind && channel.playback is PlaybackTarget.Unavailable)
            LookButton(if (isFavourite) "Unfavourite channel" else "Favourite channel", onToggleFavourite)
            LookButton("Hide channel", onHideChannel)
        }
        Text(
            when {
                canRemind && hasReminder && notificationsAllowed -> "Reminder set. You'll get a message on screen just before it starts."
                canRemind && hasReminder -> "Reminder set. Turn on alerts to be told when you're in another app too."
                canRemind -> "Set a reminder and you'll get a message on screen just before it starts."
                else -> detailAvailability(channel, programme)
            },
            color = PaperSoft, fontSize = 12.sp, modifier = Modifier.padding(start = Edge, top = 472.dp),
        )
    }
}

private fun detailWatchLabel(channel: GuideChannel, programme: Programme, later: Boolean): String = when (val target = channel.playback) {
    is PlaybackTarget.ProviderHandoff -> when {
        programme.contentUri != null -> "Watch in ${target.provider.displayName}"
        target.terrestrialLcn != null -> if (later) "Watch the channel" else "Watch"
        else -> "Open ${target.provider.displayName}"
    }
    is PlaybackTarget.PublishedChannel -> "Watch in ${target.appLabel}"
    is PlaybackTarget.Unavailable -> ""
}

private fun detailAvailability(channel: GuideChannel, programme: Programme): String = when (val target = channel.playback) {
    is PlaybackTarget.ProviderHandoff -> when {
        programme.contentUri != null -> "Opens in ${target.provider.displayName}. You may need to sign in there."
        target.terrestrialLcn != null -> if (target.provider.id == ProviderId.FREEVIEW) "Plays through your aerial."
        else "Plays through your aerial, or in the ${target.provider.displayName} app if it can't."
        else -> "Opens ${target.provider.displayName}. You might have to find the channel once you're there."
    }
    is PlaybackTarget.PublishedChannel -> "Opens this channel in ${target.appLabel}."
    is PlaybackTarget.Unavailable -> target.reason
}
