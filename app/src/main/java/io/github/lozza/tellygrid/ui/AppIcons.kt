package io.github.lozza.tellygrid.ui

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/** An app's TV banner, or its icon when it hasn't got one. */
internal data class AppPicture(val image: ImageBitmap, val isBanner: Boolean)

/** App pictures, read once each and off the main thread: drawing them on it made Apps stutter. */
@OptIn(ExperimentalCoroutinesApi::class)
internal object AppIcons {
    private val loaded = ConcurrentHashMap<String, AppPicture>()
    private val loading = Dispatchers.IO.limitedParallelism(2)
    private var updates by mutableIntStateOf(0)

    /** An app was installed, updated or removed, so its picture may have changed. */
    fun forget(packageName: String) {
        if (loaded.remove(packageName) != null) updates++
    }

    /** Has it ready before the row it's in comes into view. */
    suspend fun prepare(context: Context, packageName: String) {
        if (!loaded.containsKey(packageName)) withContext(loading) { load(context.applicationContext, packageName) }
    }

    @Composable
    fun remember(packageName: String): State<AppPicture?> {
        val context = LocalContext.current.applicationContext
        val picture = remember(packageName, updates) { mutableStateOf(loaded[packageName]) }
        LaunchedEffect(picture) {
            if (picture.value == null) picture.value = withContext(loading) { load(context, packageName) }
        }
        return picture
    }

    private fun load(context: Context, packageName: String): AppPicture? = loaded[packageName] ?: runCatching {
        val packages = context.packageManager
        val banner = packages.getLeanbackLaunchIntentForPackage(packageName)?.component
            ?.let { runCatching { packages.getActivityBanner(it) }.getOrNull() }
            ?: packages.getApplicationBanner(packageName)
        val bitmap = banner?.toBitmap(356, 200) ?: packages.getApplicationIcon(packageName).toBitmap(160, 160)
        bitmap.prepareToDraw()
        AppPicture(bitmap.asImageBitmap(), banner != null)
    }.getOrNull()?.also { loaded[packageName] = it }
}
