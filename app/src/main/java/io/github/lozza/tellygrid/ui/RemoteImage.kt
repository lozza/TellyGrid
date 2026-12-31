package io.github.lozza.tellygrid.ui

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Shader
import android.graphics.Rect
import android.graphics.PorterDuffXfermode
import android.graphics.PorterDuff
import android.graphics.Paint
import android.graphics.LinearGradient
import android.graphics.Canvas
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * A picture from the web, an app or TellyGrid itself. One seen recently is there from the first
 * frame, so nothing blinks when scrolling back to it.
 *
 * [maxWidth] is the widest it will be drawn, in pixels on a 1080p TV. [fallback] is tried when
 * [url] has no picture. [settleMillis] waits before loading, for pictures that follow the
 * highlight, so running down a list doesn't download one for every row passed.
 */
@Composable
internal fun rememberRemoteImage(
    url: String?,
    maxWidth: Int = 960,
    fallback: String? = null,
    settleMillis: Long = 0,
): State<ImageBitmap?> {
    val context = LocalContext.current.applicationContext
    val width = pictureWidth(maxWidth, LocalDensity.current.density)
    val image = remember(url, fallback, width) { mutableStateOf(RemoteImages.cached(url, width) ?: RemoteImages.cached(fallback, width)) }
    LaunchedEffect(image) {
        if (image.value == null && (url != null || fallback != null)) {
            if (settleMillis > 0) delay(settleMillis)
            image.value = RemoteImages.load(context, url, width) ?: RemoteImages.load(context, fallback, width)
        }
    }
    return image
}

/** What [maxWidth] on a 1080p TV comes to on this one. */
internal fun pictureWidth(maxWidth: Int, density: Float): Int = (maxWidth * density / 2f).toInt().coerceIn(1, 1920)

@OptIn(ExperimentalCoroutinesApi::class)
internal object RemoteImages {
    private const val RETRY_FAILED_AFTER_MILLIS = 60 * 1000L

    /** By size, not by count: one banner picture takes as much room as sixty cards. */
    private val memory = object : LruCache<String, ImageBitmap>(
        minOf(Runtime.getRuntime().maxMemory() / 4, 64L * 1024 * 1024).toInt(),
    ) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }
    private val failedAt = ConcurrentHashMap<String, Long>()

    // A page of cards all asking at once used to hold up everything else the TV was doing.
    private val fetching = Dispatchers.IO.limitedParallelism(6)
    private val decoding = Dispatchers.Default.limitedParallelism(2)

    fun cached(url: String?, width: Int): ImageBitmap? = url?.let { memory.get("$width|$it") }

    suspend fun load(context: Context, url: String?, width: Int): ImageBitmap? {
        if (url.isNullOrBlank()) return null
        cached(url, width)?.let { return it }
        failedAt[url]?.let { if (SystemClock.elapsedRealtime() - it < RETRY_FAILED_AFTER_MILLIS) return null }
        val saved = withContext(fetching) { ImageDiskCache.read(context, url) }
        val image = saved?.let { decode(it, width) } ?: withContext(fetching) { fetch(context, url, width) }?.let { bytes ->
            decode(bytes, width)?.also { withContext(fetching) { if (!url.startsWith("asset:")) ImageDiskCache.write(context, url, bytes) } }
        }
        if (image == null) {
            failedAt[url] = SystemClock.elapsedRealtime()
        } else {
            failedAt.remove(url)
            memory.put("$width|$url", image)
        }
        return image
    }

    private suspend fun decode(bytes: ByteArray, width: Int): ImageBitmap? = withContext(decoding) {
        runCatching { decodeImage(bytes, width) }.getOrNull()
    }

    private fun fetch(context: Context, uri: String, width: Int): ByteArray? = when {
        uri.startsWith("asset:///") -> runCatching {
            context.assets.open(uri.removePrefix("asset:///")).use { it.readBytes() }
        }.getOrNull()
        uri.startsWith("content://") || uri.startsWith("android.resource://") -> {
            // Jellyfin's TV image provider fetches the full-size original and takes several seconds
            // per card; its public server URL returns a resized copy almost instantly.
            jellyfinSourceUrl(uri)?.let { download("$it&fillWidth=${maxOf(width, 960)}&quality=85") }
                ?: runCatching { context.contentResolver.openInputStream(Uri.parse(uri))?.use { it.readBytes() } }.getOrNull()
        }
        else -> download(uri)
    }

    private fun download(url: String): ByteArray? = runCatching {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 8_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "TellyGrid/0.4")
            // Not AVIF: Plex sends it when asked, and some TVs decode it to a solid green picture.
            setRequestProperty("Accept", "image/webp,image/png,image/jpeg,image/*;q=0.8")
        }
        // Not disconnected afterwards: the next picture usually comes from the same place, and
        // setting up a secure connection takes longer than the download.
        connection.inputStream.use { it.readBytes() }
    }.getOrNull()
}

private fun jellyfinSourceUrl(uri: String): String? {
    if (!uri.startsWith("content://org.jellyfin.androidtv.integration.provider.ImageProvider")) return null
    val source = runCatching { Uri.parse(uri).getQueryParameter("src") }.getOrNull()
    return source?.takeIf { it.startsWith("https://") && "/Images/" in it && '?' in it }
}

/** Shrinks to the width it is drawn at while decoding, which saves memory and time on screen. */
private fun decodeImage(bytes: ByteArray, width: Int): ImageBitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0) return null
    val options = BitmapFactory.Options()
    if (bounds.outWidth > width) {
        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= width) sampleSize *= 2
        options.inSampleSize = sampleSize
        options.inScaled = true
        options.inDensity = bounds.outWidth
        options.inTargetDensity = width * sampleSize
    }
    val bitmap: Bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options) ?: return null
    bitmap.density = Bitmap.DENSITY_NONE
    // Hands it to the graphics chip now, not in the middle of the first scroll that shows it.
    bitmap.prepareToDraw()
    return bitmap.asImageBitmap()
}

private object ImageDiskCache {
    private const val MAX_BYTES = 60L * 1024 * 1024
    private const val MAX_AGE_MILLIS = 7L * 24 * 60 * 60 * 1000

    private val writes = AtomicInteger()

    private fun dir(context: Context) = File(context.cacheDir, "artwork-2").apply {
        // The first cache can hold AVIF pictures that some TVs show as solid green.
        if (mkdirs()) File(context.cacheDir, "artwork").deleteRecursively()
    }

    private fun file(context: Context, key: String): File {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
        return File(dir(context), digest.joinToString("") { "%02x".format(it) })
    }

    fun read(context: Context, key: String): ByteArray? = runCatching {
        file(context, key).takeIf { it.isFile && System.currentTimeMillis() - it.lastModified() < MAX_AGE_MILLIS }
            ?.readBytes()
    }.getOrNull()

    fun write(context: Context, key: String, bytes: ByteArray) {
        runCatching {
            val target = file(context, key)
            val temp = File(target.path + ".tmp")
            temp.writeBytes(bytes)
            temp.renameTo(target)
            // Sizing up the whole folder is slow, so not after every picture.
            if (writes.getAndIncrement() % 50 == 0) trim(context)
        }
    }

    private fun trim(context: Context) {
        val files = dir(context).listFiles()?.sortedByDescending { it.lastModified() } ?: return
        var total = 0L
        files.forEach { f -> total += f.length(); if (total > MAX_BYTES) f.delete() }
    }
}

/** Pluto TV lists a square poster with the title written on it. It also has a clean, wide picture. */
private val PLUTO_POSTER = Regex("^(https://images\\.pluto\\.tv/series/[0-9a-f]+)/tile[^/]*$")

/** The wide version of a programme's picture, no bigger than a card needs. */
internal fun cardArtworkUri(uri: String?): String? = uri?.replace(PLUTO_POSTER, "$1/featuredImage.jpg?fm=jpg&w=480&q=75")

private val LARGER_ARTWORK = listOf(
    PLUTO_POSTER to "$1/featuredImage.jpg?fm=jpg&w=1600&q=75",
    Regex("^(https://images\\.metadata\\.sky\\.com/pd-image/[^/]+/16-9)/\\d+$") to "$1/1920",
    // Stremio: landscape backdrop instead of the small portrait poster.
    Regex("^(https://images\\.metahub\\.space)/poster/(small|medium)/") to "$1/background/large/",
    Regex("^(https://m\\.media-amazon\\.com/images/.+\\._V1_)[^/]*?(\\.jpg)$") to "$1SX1920$2",
    Regex("^(https://image\\.tmdb\\.org/t/p/)w\\d+/") to "$1w1280/",
    Regex("^(https://ichef\\.bbci\\.co\\.uk/images/ic/)\\d+x\\d+/") to "$11280x720/",
    Regex("([?&]w=)\\d{2,3}(&|$)") to "$11920$2",
    Regex("^(https://disney\\.images\\.edge\\.bamgrid\\.com/.+[?&])height=\\d+&width=\\d+") to "$1height=1080&width=1920",
    Regex("^(https://www\\.crunchyroll\\.com/imgsrv/display/thumbnail/)\\d+x\\d+/") to "$11280x720/",
    Regex("^(https://i\\.ytimg\\.com/vi/[^/]+/)(sd|hq|mq)default\\.jpg") to "$1maxresdefault.jpg",
)

/**
 * A larger copy of well-known artwork CDN images, for the full-width banner. Apps often
 * publish thumbnail-sized URLs; these CDNs serve the same picture at other sizes by URL.
 * Returns null when there is no known larger version.
 */
internal fun largerArtworkUri(uri: String?): String? {
    if (uri == null) return null
    return LARGER_ARTWORK.fold(uri) { url, (small, large) -> small.replace(url, large) }.takeIf { it != uri }
}

/** The big pictures, already faded, for the last few looked at. */
private val fadedPictures = object : LruCache<String, ImageBitmap>(16 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

/**
 * A picture cropped to [aspect] and faded out to the left and along the bottom. Done once, away from
 * the screen, so that showing it costs a TV no more than any other picture.
 */
@Composable
internal fun rememberFadedImage(uri: String?, aspect: Float, settleMillis: Long): State<ImageBitmap?> {
    val source by rememberRemoteImage(largerArtworkUri(uri) ?: uri, maxWidth = 1280, fallback = uri, settleMillis = settleMillis)
    val picture = source
    val key = "$aspect|$uri|${picture?.width}"
    return produceState(if (picture == null) null else fadedPictures.get(key), key) {
        value = if (picture == null) null else fadedPictures.get(key)
            ?: withContext(Dispatchers.Default) { runCatching { fade(picture.asAndroidBitmap(), aspect).asImageBitmap() }.getOrNull() }?.also { fadedPictures.put(key, it) }
    }
}

private fun fade(source: Bitmap, aspect: Float): Bitmap {
    // Cropped from the bottom or both sides, as faces are usually near the top.
    val width = minOf(source.width, (source.height * aspect).toInt()).coerceAtLeast(1)
    val height = minOf(source.height, (source.width / aspect).toInt()).coerceAtLeast(1)
    val left = (source.width - width) / 2
    val made = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(made)
    canvas.drawBitmap(source, Rect(left, 0, left + width, height), Rect(0, 0, width, height), Paint(Paint.FILTER_BITMAP_FLAG))
    fun keep(shader: Shader) = canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), Paint().apply {
        this.shader = shader
        isDither = true
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    })
    keep(LinearGradient(0f, 0f, width.toFloat(), 0f, intArrayOf(0, 0x29000000, 0xE6000000.toInt(), 0xFF000000.toInt()), floatArrayOf(0f, 0.22f, 0.58f, 1f), Shader.TileMode.CLAMP))
    keep(LinearGradient(0f, 0f, 0f, height.toFloat(), intArrayOf(0xFF000000.toInt(), 0xFF000000.toInt(), 0x4D000000, 0), floatArrayOf(0f, 0.48f, 0.82f, 1f), Shader.TileMode.CLAMP))
    made.prepareToDraw()
    return made
}
