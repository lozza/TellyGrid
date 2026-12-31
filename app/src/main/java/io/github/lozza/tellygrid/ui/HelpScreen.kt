package io.github.lozza.tellygrid.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.data.HelpLinks
import io.github.lozza.tellygrid.data.QrCode
import io.github.lozza.tellygrid.update.AppUpdater

/** Where OK on a problem goes to put it right. */
enum class HelpFix { UPDATE_GUIDE, CHANNELS, WATCHING, OPENS_WITH, HOME_BUTTON }

private enum class HelpTopic(val title: String, val answer: String, val ok: String? = null, val fix: HelpFix? = null) {
    EMPTY_GUIDE(
        "The TV guide is empty",
        "Check your TV is online, as the listings are downloaded. Then update the guide and give it a minute.",
        "Press OK to update it now", HelpFix.UPDATE_GUIDE,
    ),
    MISSING_CHANNELS(
        "Some channels are missing",
        "The guide only shows channels your TV can open. Freeview ones need tuning in first, in your TV's own settings. You can also choose to see every channel.",
        "Press OK for Channels", HelpFix.CHANNELS,
    ),
    MISSING_APP(
        "One of my apps isn't on Home",
        "Make sure it's ticked in What you watch on. Some apps, like NOW, don't tell other apps what you've been watching, so they won't be in Watch next.",
        "Press OK for What you watch on", HelpFix.WATCHING,
    ),
    WRONG_APP(
        "A channel opens the wrong app",
        "Under Opens with in Settings, find who the channel belongs to and pick the app you want.",
        "Press OK to go there", HelpFix.OPENS_WITH,
    ),
    HOME_BUTTON(
        "The Home button stopped working",
        "TellyGrid may have been switched off in Android's Accessibility settings. Pick TellyGrid for the Home button again and it takes you to the switch.",
        "Press OK to go there", HelpFix.HOME_BUTTON,
    ),
    ASK("Ask on Reddit", "Scan this with your phone to open r/TellyGrid."),
    REPORT("Report a problem", "Scan this with your phone. It fills in your TV and TellyGrid version, and nothing is sent until you post it. You'll need a free GitHub account."),
    PRIVACY("Your privacy", "TellyGrid has no accounts or adverts, and doesn't tell anyone what you watch. Scan this to read more."),
}

/** Settings > Get help: common problems and how to fix them, then where to ask. */
@Composable
internal fun HelpScreen(rowFocus: RowFocus, updatingGuide: Boolean, tried: String?, onFix: (HelpFix, String) -> Unit, onOpenPage: (TopPage) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    var shown by rememberSaveable { mutableStateOf(HelpTopic.EMPTY_GUIDE) }
    SubPage("Get help", "Things that can go wrong, and where to ask if you're stuck.", onOpenPage) {
        TwoColumns(
            left = {
                HelpTopic.entries.forEach { topic ->
                    if (topic == HelpTopic.ASK) SettingsSection("Still stuck?")
                    SettingsRow(
                        topic.title, null, onClick = { topic.fix?.let { rowFocus.returnTo(topic.title); onFix(it, topic.title) } },
                        modifier = Modifier.onFocusChanged { if (it.hasFocus) shown = topic }, rowFocus = rowFocus, height = 40.dp,
                    )
                }
            },
            right = { Answer(shown, if (updatingGuide && shown.fix == HelpFix.UPDATE_GUIDE) "Updating…" else shown.ok, tried) },
        )
    }
}

@Composable
private fun Answer(topic: HelpTopic, next: String?, tried: String?) {
    val link = remember(topic, tried) {
        when (topic) {
            HelpTopic.ASK -> HelpLinks.REDDIT
            HelpTopic.REPORT -> HelpLinks.report(tvName(), Build.VERSION.RELEASE, AppUpdater.installedVersion, tried)
            HelpTopic.PRIVACY -> HelpLinks.PRIVACY
            else -> null
        }
    }
    Column(Modifier.fillMaxWidth().optionFill(false).padding(24.dp)) {
        Text(topic.title, color = Paper, fontSize = 19.sp, lineHeight = 24.sp, letterSpacing = (-0.5).sp, fontWeight = FontWeight.Light)
        Text(topic.answer, color = Color(0xFFE3DCEE), fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 9.dp))
        next?.let { Text(it, color = VioletSoft, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 14.dp)) }
        if (topic.fix != null) Text("Still not working? Report it below.", color = PaperSoft, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        if (link != null) Code(link, topic.title, Modifier.padding(top = 18.dp))
    }
}

/** Dark on white, with the clear edge a phone needs to find it. */
@Composable
private fun Code(link: String, name: String, modifier: Modifier) {
    val code = remember(link) { QrCode(link) }
    Spacer(
        modifier.size(190.dp).semantics { contentDescription = "Code for $name" }.drawWithCache {
            // Whole pixels, so there are no hairlines between squares.
            val square = (size.width / (code.size + 8)).toInt().coerceAtLeast(1).toFloat()
            val start = ((size.width - square * code.size) / 2).toInt().toFloat()
            onDrawBehind {
                drawRoundRect(Color.White, cornerRadius = CornerRadius(LookCorner.toPx()))
                for (y in 0 until code.size) for (x in 0 until code.size) {
                    if (code.isDark(x, y)) drawRect(Color.Black, Offset(start + x * square, start + y * square), Size(square, square))
                }
            }
        },
    )
}

private fun tvName(): String =
    if (Build.MODEL.startsWith(Build.MANUFACTURER, ignoreCase = true)) Build.MODEL else "${Build.MANUFACTURER} ${Build.MODEL}"
