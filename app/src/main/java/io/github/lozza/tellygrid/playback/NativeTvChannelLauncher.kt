package io.github.lozza.tellygrid.playback

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.net.Uri

data class NativeTvChannel(
    val lcn: Int,
    val inputId: String,
    val channelUri: Uri,
)

/** The TV's aerial tuner: whether it has one, and what is tuned in. */
data class Tuner(
    val exists: Boolean = false,
    val channels: List<TunedChannel> = emptyList(),
    /** False until the TV has answered. */
    val checked: Boolean = false,
)

/**
 * Lists the channels in the TV's own tuner database and works out what to give a TvView to show one.
 *
 * The Android TV channel database cannot normally be enumerated by third-party
 * apps. Philips Freeview Play sets expose a read-only EPG index containing the
 * corresponding TvContract channel IDs, so that is used when available. The
 * external launcher remains a fallback if a TvView session cannot be created.
 */
class NativeTvChannelLauncher(private val context: Context) {
    /** What the TV has tuned in, asked for in one go. */
    fun tuner(): Tuner {
        val philips = philipsChannels()
        return Tuner(
            exists = philips.isNotEmpty() || findTunerInputId() != null,
            channels = philips.ifEmpty { standardChannels() },
            checked = true,
        )
    }

    /** [number] is the one we show for it, which may not be the one the TV has it on. */
    fun open(channel: TunedChannel, number: Int): NativeTvChannel? {
        val inputId = channel.inputId ?: findTunerInputId() ?: return null
        return NativeTvChannel(number, inputId, TvContract.buildChannelUri(channel.id))
    }

    private fun philipsChannels(): List<TunedChannel> = runCatching {
        // The same list holds satellite and app channels, whose numbers mean something else.
        val aerial = mutableListOf<TunedChannel>()
        val all = mutableListOf<TunedChannel>()
        context.contentResolver.query(PHILIPS_CHANNEL_INDEX, PHILIPS_COLUMNS, "browsable = 1", null, null)?.use { rows ->
            while (rows.moveToNext()) {
                if ((rows.intOrNull("sid") ?: 0) <= 0) continue
                val number = (rows.intOrNull("presetnumber") ?: continue) / PHILIPS_LCN_SCALE
                val channel = TunedChannel(rows.longOrNull("presetid") ?: continue, number, rows.textOrNull("channelname").orEmpty())
                all += channel
                if (rows.intOrNull("onid") == UK_DTT_ORIGINAL_NETWORK_ID) aerial += channel
            }
        }
        aerial.ifEmpty { all }
    }.getOrNull().orEmpty()

    /**
     * Android's own channel list, for TVs without the Philips one. It's empty unless the owner has
     * let TellyGrid read TV listings, and some makers keep their channels out of it.
     */
    private fun standardChannels(): List<TunedChannel> = runCatching {
        val columns = arrayOf(
            TvContract.Channels._ID, TvContract.Channels.COLUMN_INPUT_ID, TvContract.Channels.COLUMN_DISPLAY_NUMBER,
            TvContract.Channels.COLUMN_TYPE, TvContract.Channels.COLUMN_DISPLAY_NAME,
        )
        context.contentResolver.query(TvContract.Channels.CONTENT_URI, columns, null, null, null)?.use { rows ->
            buildList {
                while (rows.moveToNext()) {
                    if (rows.getString(3) !in AERIAL_TYPES) continue
                    val number = rows.getString(2)?.toIntOrNull() ?: continue
                    add(TunedChannel(rows.getLong(0), number, rows.getString(4).orEmpty(), rows.getString(1) ?: continue))
                }
            }
        }
    }.getOrNull().orEmpty()

    fun launchExternal(channel: NativeTvChannel): LaunchResult? {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(channel.channelUri, CHANNEL_MIME_TYPE)
            putExtra("channel_id", channel.channelUri.lastPathSegment?.toIntOrNull())
            putExtra("zap_method", 2)
            putExtra("method_id", 9)
            putExtra("source_id", 0)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            context.startActivity(intent)
            LaunchResult.Opened("Freeview channel ${channel.lcn}")
        } catch (_: ActivityNotFoundException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    private fun findTunerInputId(): String? {
        val manager = context.getSystemService(TvInputManager::class.java) ?: return null
        return manager.tvInputList
            .filter { it.type == TvInputInfo.TYPE_TUNER }
            .sortedByDescending { it.id.contains("TunerInputService/HW0", ignoreCase = true) }
            .firstOrNull()
            ?.id
    }

    private fun Cursor.intOrNull(column: String): Int? {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getInt(index) else null
    }

    private fun Cursor.textOrNull(column: String): String? {
        val index = getColumnIndex(column)
        return if (index >= 0) getString(index) else null
    }

    private fun Cursor.longOrNull(column: String): Long? {
        val index = getColumnIndex(column)
        return if (index >= 0 && !isNull(index)) getLong(index) else null
    }

    private companion object {
        val PHILIPS_CHANNEL_INDEX: Uri =
            Uri.parse("content://org.droidtv.epgdvb/antenna/indextable")
        val PHILIPS_COLUMNS = arrayOf("presetid", "presetnumber", "sid", "onid", "channelname")
        val AERIAL_TYPES = setOf(TvContract.Channels.TYPE_DVB_T, TvContract.Channels.TYPE_DVB_T2)
        const val CHANNEL_MIME_TYPE = "vnd.android.cursor.item/channel"
        const val PHILIPS_LCN_SCALE = 100
        const val UK_DTT_ORIGINAL_NETWORK_ID = 9018
    }
}
