package io.github.lozza.tellygrid.ui

import android.view.KeyEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.ProgrammeAction
import io.github.lozza.tellygrid.playback.RemoteButtonStore

private val ProgrammeAction.keyCode: Int
    get() = when (this) {
        ProgrammeAction.ADD_TO_WATCHLIST, ProgrammeAction.REMOVE_FROM_WATCHLIST -> KeyEvent.KEYCODE_PROG_RED
        ProgrammeAction.REMIND, ProgrammeAction.CANCEL_REMINDER -> KeyEvent.KEYCODE_PROG_GREEN
        ProgrammeAction.MORE -> KeyEvent.KEYCODE_PROG_BLUE
    }

private val ProgrammeAction.colour: Color
    get() = when (this) {
        ProgrammeAction.ADD_TO_WATCHLIST, ProgrammeAction.REMOVE_FROM_WATCHLIST -> Color(0xFFE8173A)
        ProgrammeAction.REMIND, ProgrammeAction.CANCEL_REMINDER -> Color(0xFF22A05A)
        ProgrammeAction.MORE -> Color(0xFF3D7BFF)
    }

/** The action a coloured button stands for here, or null when it has nothing to do. */
internal fun List<ProgrammeAction>.forKey(keyCode: Int): ProgrammeAction? = firstOrNull { it.keyCode == keyCode }

internal fun isColouredButton(keyCode: Int): Boolean =
    keyCode in KeyEvent.KEYCODE_PROG_RED..KeyEvent.KEYCODE_PROG_BLUE

/** Which coloured button does what, along the bottom of the Guide and live TV. */
@Composable
internal fun ButtonBar(actions: List<ProgrammeAction>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    // A button given another job in Settings never gets here, so it shouldn't be promised.
    val taken = remember { RemoteButtonStore.all(context).keys }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
        actions.forEach { action ->
            if (action.keyCode !in taken) Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp, 9.dp).clip(RoundedCornerShape(3.dp)).background(action.colour))
                Text(
                    action.label, color = ScreenPaper, fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, modifier = Modifier.padding(start = 7.dp),
                )
            }
        }
    }
}
