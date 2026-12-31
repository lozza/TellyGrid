package io.github.lozza.tellygrid.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.lozza.tellygrid.data.GuideFilter
import io.github.lozza.tellygrid.data.GuideSettings
import io.github.lozza.tellygrid.data.ProviderId

/** Picks which channels the Guide shows, by type, by app, or both together, over the Guide itself. */
@Composable
internal fun GuideFilterPanel(
    settings: GuideSettings,
    /** Only the types and apps that have something to show. */
    filters: List<GuideFilter>,
    providers: List<Pair<ProviderId, String>>,
    onFilterSelected: (GuideFilter) -> Unit,
    onProviderSelected: (ProviderId?) -> Unit,
    onBack: () -> Unit,
) {
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color(0x9E0E0916))) {
            Column(Modifier.width(500.dp).fillMaxHeight().background(PanelBackground).padding(start = 32.dp, end = 32.dp, top = 48.dp)) {
                PageTitle("What do you want to see?", "Pick a type of channel, an app, or both.")
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Choices(Modifier.weight(1f)) {
                        filters.forEach { filter ->
                            OptionRow(filter.label, { onFilterSelected(filter) }, ticked = settings.filter == filter, height = 39.dp, initialFocus = settings.filter == filter)
                        }
                    }
                    Choices(Modifier.weight(1f)) {
                        OptionRow("Any app", { onProviderSelected(null) }, ticked = settings.providerFilter == null, height = 39.dp)
                        providers.forEach { (id, name) ->
                            val picked = settings.providerFilter == id
                            OptionRow(name, { onProviderSelected(if (picked) null else id) }, ticked = picked, height = 39.dp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Choices(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.focusGroup().verticalScroll(rememberScrollState()).padding(start = 3.dp, end = 3.dp, top = 4.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp), content = content,
    )
}
