package io.github.lozza.tellygrid.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.lozza.tellygrid.R
import io.github.lozza.tellygrid.data.HomeStyle
import io.github.lozza.tellygrid.data.TvRegion

/** The very first screen on a new install. The region decides which channel each number opens. */
@Composable
fun WelcomeScreen(
    /** Something that's on now, once the listings are in. */
    pictureUri: String?,
    onRegionChosen: (TvRegion) -> Unit,
) {
    // TellyGrid may already be the launcher, so Back has nowhere sensible to go from here.
    BackHandler {}
    MaterialTheme(typography = TellyGridTypography) { ClearHighlights {
        Box(Modifier.fillMaxSize().background(HomeBackground)) {
            FadedPicture(pictureUri, 750.dp, 540.dp, Modifier.align(Alignment.TopEnd).alpha(0.55f))
            Image(painterResource(R.drawable.logo_full), "TellyGrid", Modifier.offset(Edge, 46.dp).size(147.dp, 32.dp), alignment = Alignment.CenterStart)
            Column(Modifier.offset(Edge, 126.dp).width(450.dp)) {
                BigTitle("Hello!", 58f)
                Text(
                    "TellyGrid puts your channels and apps in one guide, so you can see what's on.",
                    color = Color(0xFFE3DCEE), fontSize = 16.sp, lineHeight = 23.sp, modifier = Modifier.padding(top = 9.dp),
                )
            }
            Column(Modifier.offset(Edge, 279.dp).width(380.dp)) {
                Text("Where do you live?", color = Paper, fontSize = 19.sp, letterSpacing = (-0.5).sp, fontWeight = FontWeight.Light)
                Column(Modifier.padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TvRegion.entries.forEachIndexed { index, region ->
                        OptionRow(region.label, { onRegionChosen(region) }, height = 54.dp, initialFocus = index == 0)
                    }
                }
                Text(
                    "A few channels have different numbers around the UK.", color = PaperMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 9.dp),
                )
            }
        }
    } }
}

/** A step of setting up: the logo, a big question, and room for the answers. */
@Composable
internal fun SetupPage(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    MaterialTheme(typography = TellyGridTypography) { ClearHighlights {
        Column(Modifier.fillMaxSize().background(GuideBackground).padding(top = 24.dp)) {
            Brand(Modifier.padding(start = Edge))
            Text(
                title, color = Paper, fontSize = 36.sp, lineHeight = 44.sp, letterSpacing = (-1.4).sp, fontWeight = FontWeight.Light,
                modifier = Modifier.padding(start = Edge, top = 28.dp),
            )
            Text(subtitle, color = PaperSoft, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(start = Edge, top = 3.dp))
            content()
        }
    } }
}

/** "How should Home look?", after picking the apps. */
@Composable
fun HomeStyleSetupScreen(current: HomeStyle, onPicked: (HomeStyle) -> Unit, onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    SetupPage("How should Home look?", "You can change this later in Settings.") {
        HomeStylePicker(current, showsCurrent = false, onPicked, Modifier.padding(top = 26.dp))
    }
}
