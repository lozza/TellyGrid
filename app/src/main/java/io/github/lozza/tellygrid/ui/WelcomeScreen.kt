package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.R
import io.github.lozza.tellygrid.data.TvRegion

/** The first thing anyone sees. One question, then on to what they watch. */
@Composable
fun WelcomeScreen(onRegionChosen: (TvRegion) -> Unit) {
    BackHandler {}
    MaterialTheme(typography = TellyGridTypography) { ClearHighlights {
        Column(
            Modifier.fillMaxSize().background(ScreenBackground).padding(horizontal = 72.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Image(painterResource(R.drawable.logo_full), "TellyGrid", Modifier.height(34.dp))
            Spacer(Modifier.height(26.dp))
            Text("Hello!", color = ScreenPaper, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("TellyGrid puts your channels and apps in one guide, so you can see what's on.", color = ScreenPaper, fontSize = 18.sp)
            Spacer(Modifier.height(30.dp))
            Text("Where do you live?", color = ScreenPaper, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                "A few channels have different numbers around the UK, so this makes sure the right one opens. " +
                    "You can change it later in Settings.",
                color = ScreenMuted,
                fontSize = 16.sp,
                lineHeight = 23.sp,
                modifier = Modifier.widthIn(max = 640.dp),
            )
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                TvRegion.entries.forEach { region ->
                    SetupButton(region.label, { onRegionChosen(region) }, primary = region == TvRegion.entries.first())
                }
            }
        }
    } }
}
