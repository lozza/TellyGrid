package io.github.lozza.tellygrid.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.lozza.tellygrid.data.FavouriteShow

/** Choices down the right-hand side, for whatever OK was held on, with the page dimmed behind. */
@Composable
internal fun OptionsPanel(
    title: String,
    onDismiss: () -> Unit,
    detail: String? = null,
    picture: (@Composable () -> Unit)? = null,
    options: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(PageDim)) {
            Column(
                Modifier.align(Alignment.CenterEnd).width(340.dp).fillMaxHeight().background(PanelBackground).focusGroup()
                    .padding(start = 32.dp, end = 32.dp, top = 44.dp, bottom = 22.dp),
            ) {
                if (picture != null) {
                    // Gives up some height when a long title and all the options need it.
                    Box(Modifier.weight(1f, fill = false).fillMaxWidth().height(155.dp).clip(LookShape)) { picture() }
                    Spacer(Modifier.height(18.dp))
                }
                Text(
                    title, color = Paper, fontSize = (if (title.length > 22) 21 else 28).sp, lineHeight = (if (title.length > 22) 26 else 33).sp,
                    letterSpacing = (-0.7).sp, fontWeight = FontWeight.Light, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                if (!detail.isNullOrBlank()) Text(detail, color = PaperSoft, fontSize = 12.5.sp, lineHeight = 17.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(7.dp), content = options)
            }
        }
    }
}

private val PageDim = Brush.horizontalGradient(0f to Color(0x9908060F), 0.6f to Color(0xC708060F), 1f to Color(0xE608060F))

@Composable
internal fun PanelPicture(uri: String?) {
    val image by rememberRemoteImage(cardArtworkUri(uri), maxWidth = 640, fallback = uri)
    image?.let { Image(it, null, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, contentScale = ContentScale.Crop) }
}

/** A show OK was held on: what to save, and how to play it straight away. */
internal data class ShowOptions(val show: FavouriteShow, val detail: String?, val artworkUri: String?, val onNow: Boolean = true, val onWatch: () -> Unit)

@Composable
internal fun ShowOptionsPanel(options: ShowOptions, saved: Boolean, onToggle: () -> Unit, onDismiss: () -> Unit) {
    OptionsPanel(
        options.show.title, onDismiss,
        detail = listOfNotNull(options.show.subtitle, options.detail).distinct().joinToString(", "),
        picture = options.artworkUri?.let { uri -> { PanelPicture(uri) } },
    ) {
        OptionRow(if (options.onNow) "Watch" else "More about this", { onDismiss(); options.onWatch() }, initialFocus = true)
        OptionRow(if (saved) "Remove from Watchlist" else "Add to Watchlist", { onToggle(); onDismiss() }, mark = ButtonRed)
    }
}
