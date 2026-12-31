package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import io.github.lozza.tellygrid.update.AppUpdateRelease
import io.github.lozza.tellygrid.update.AppUpdateState
import io.github.lozza.tellygrid.update.AppUpdater
import kotlinx.coroutines.launch

/** For the Settings row that opens [AppUpdateScreen]. */
fun appUpdateRowDetail(): String = when (val state = AppUpdater.state) {
    is AppUpdateState.Checking -> "Checking…"
    is AppUpdateState.UpToDate -> "Up to date"
    is AppUpdateState.Downloading -> "Downloading ${state.release.version}…"
    else -> AppUpdater.availableUpdate?.let { "${it.version} is out" } ?: "See if there's a newer one"
}

@Composable
fun AppUpdateScreen(onOpenPage: (TopPage) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = AppUpdater.state
    val release = AppUpdater.availableUpdate

    // Opening the page always asks GitHub again, unless an update is already in hand.
    LaunchedEffect(Unit) {
        if (release == null) AppUpdater.check(context)
    }
    // Coming back from Android's installer or settings means the user cancelled or backed out.
    LifecycleResumeEffect(Unit) {
        AppUpdater.returnedToApp()
        onPauseOrDispose {}
    }

    SubPage("App updates", "You have ${AppUpdater.installedVersion}.", onOpenPage) {
        TwoColumns(
            left = {
                if (release != null) SettingsRow(
                    "Install ${release.version}",
                    if (state is AppUpdateState.Downloading) downloadProgress(state) else "Your settings are kept. It's ${sizeLabel(release)}.",
                    onClick = { if (state !is AppUpdateState.Downloading) scope.launch { AppUpdater.downloadAndInstall(context, release) } },
                    requestInitialFocus = true,
                )
                SettingsRow("Check for updates", "New versions come from TellyGrid's GitHub page", onClick = { scope.launch { AppUpdater.check(context) } }, requestInitialFocus = release == null)
                Text(statusLine(state), color = Paper, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp))
                val message = (state as? AppUpdateState.Failed)?.message ?: (state as? AppUpdateState.Installing)?.message
                if (message != null) Text(message, color = PaperSoft, fontSize = 12.sp, lineHeight = 17.sp)
            },
            right = if (release == null || release.notes.isBlank()) null else ({ WhatsNew(release) }),
        )
    }
}

/** The release notes, which are written in Markdown, as headings and points. */
@Composable
private fun WhatsNew(release: AppUpdateRelease) {
    val lines = remember(release) {
        release.notes.replace("\r\n", "\n").replace("**", "").replace("`", "").lines()
            .map { it.trim() }.filter { it.isNotEmpty() }
    }
    Column(Modifier.fillMaxWidth().optionFill(false).padding(horizontal = 24.dp, vertical = 20.dp)) {
        Text("What's new in ${release.version}", color = Paper, fontSize = 19.sp, letterSpacing = (-0.5).sp, fontWeight = FontWeight.Light)
        lines.take(16).forEach { line ->
            when {
                line.startsWith("#") -> Text(line.trimStart('#', ' '), color = Paper, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 11.dp, bottom = 3.dp))
                line.startsWith("- ") || line.startsWith("* ") -> Row(Modifier.padding(top = 4.dp)) {
                    Box(Modifier.padding(top = 7.dp, end = 9.dp).size(3.5.dp).clip(CircleShape).background(Violet))
                    Text(line.drop(2), color = Color(0xFFE3DCEE), fontSize = 12.5.sp, lineHeight = 18.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                else -> Text(line, color = Color(0xFFE3DCEE), fontSize = 12.5.sp, lineHeight = 18.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
            }
        }
    }
}

private fun statusLine(state: AppUpdateState): String = when (state) {
    is AppUpdateState.Idle, is AppUpdateState.Checking -> "Checking for updates…"
    is AppUpdateState.UpToDate -> "You're on the latest version." +
        (state.latest?.let { " (Newest release: ${it.version})" } ?: "")
    is AppUpdateState.Available -> "TellyGrid ${state.release.version} is available."
    is AppUpdateState.Downloading -> "Downloading TellyGrid ${state.release.version}…"
    is AppUpdateState.Installing -> "Installing TellyGrid ${state.release.version}"
    is AppUpdateState.Failed -> if (state.release != null) "Couldn't install TellyGrid ${state.release.version}" else "Couldn't check for updates"
}

private fun downloadProgress(state: AppUpdateState.Downloading): String {
    val done = state.downloadedBytes / (1024 * 1024)
    return if (state.totalBytes > 0) {
        "Downloading… ${(state.downloadedBytes * 100 / state.totalBytes).coerceIn(0, 100)}% (${done} of ${state.totalBytes / (1024 * 1024)} MB)"
    } else {
        "Downloading… ${done} MB"
    }
}

private fun sizeLabel(release: AppUpdateRelease): String =
    if (release.apkSizeBytes > 0) "%.1f MB".format(release.apkSizeBytes / (1024.0 * 1024.0)) else "the update"
