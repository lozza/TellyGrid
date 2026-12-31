package io.github.lozza.tellygrid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.lozza.tellygrid.data.GuideReminder
import io.github.lozza.tellygrid.data.Programme

/** In the corner of whatever is on, just before something with a reminder starts. */
@Composable
internal fun ReminderCard(reminder: GuideReminder, programme: Programme?, onWatch: () -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.align(Alignment.TopEnd).padding(top = 36.dp, end = Edge).width(380.dp).clip(LookShape).background(PanelBackground).padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (programme?.imageUri != null) Box(Modifier.padding(end = 14.dp).size(144.dp, 81.dp).clip(LookShape)) { PanelPicture(programme.imageUri) }
                    Column {
                        Text("About to start on ${reminder.channelName}", color = VioletSoft, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val title = reminder.programmeTitle.ifBlank { programme?.title.orEmpty() }
                        val size = if (title.length <= 12) 25 else 17
                        Text(
                            title, color = Paper, fontSize = size.sp, lineHeight = (size + 5).sp, letterSpacing = (-0.6).sp, fontWeight = FontWeight.Light,
                            maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 2.dp),
                        )
                        if (programme != null) Text("${timeOfDay(programme.startsAt)} to ${timeOfDay(programme.endsAt)}", color = PaperSoft, fontSize = 12.sp, lineHeight = 15.sp)
                    }
                }
                Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    OptionRow("Watch", onWatch, Modifier.weight(1f), height = 39.dp, initialFocus = true)
                    OptionRow("Not now", onDismiss, Modifier.weight(1f), height = 39.dp)
                }
            }
        }
    }
}
