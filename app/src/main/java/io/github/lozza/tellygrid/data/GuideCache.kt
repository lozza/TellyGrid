package io.github.lozza.tellygrid.data

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.time.Instant

/**
 * The listings already read out of the feed, saved in a form that loads many times faster than
 * the 4 MB XML it came from. Only ever a copy: if it's missing or damaged, the XML is read again.
 */
class GuideCache(private val file: File) {
    /** Null unless it was made from [source] as it is now. */
    fun read(source: File): Map<String, List<Programme>>? = runCatching {
        DataInputStream(file.inputStream().buffered(BUFFER)).use { input ->
            if (input.readInt() != FORMAT || input.readLong() != source.lastModified() || input.readLong() != source.length()) return null
            buildMap {
                repeat(input.readInt()) {
                    val channel = input.readUTF()
                    put(
                        channel,
                        List(input.readInt()) {
                            Programme(
                                id = input.readUTF(),
                                title = input.readUTF(),
                                synopsis = input.readUTF(),
                                startsAt = Instant.ofEpochSecond(input.readLong()),
                                endsAt = Instant.ofEpochSecond(input.readLong()),
                                imageUri = input.readOptional(),
                                episodeLabel = input.readOptional(),
                                contentUri = input.readOptional(),
                            )
                        },
                    )
                }
            }
        }
    }.getOrNull()

    fun write(source: File, programmes: Map<String, List<Programme>>) {
        val temporary = File(file.path + ".tmp")
        runCatching {
            DataOutputStream(temporary.outputStream().buffered(BUFFER)).use { output ->
                output.writeInt(FORMAT)
                output.writeLong(source.lastModified())
                output.writeLong(source.length())
                output.writeInt(programmes.size)
                programmes.forEach { (channel, schedule) ->
                    output.writeUTF(channel)
                    output.writeInt(schedule.size)
                    schedule.forEach {
                        output.writeUTF(it.id)
                        output.writeUTF(it.title)
                        output.writeUTF(it.synopsis)
                        output.writeLong(it.startsAt.epochSecond)
                        output.writeLong(it.endsAt.epochSecond)
                        output.writeOptional(it.imageUri)
                        output.writeOptional(it.episodeLabel)
                        output.writeOptional(it.contentUri)
                    }
                }
            }
            check(temporary.renameTo(file))
        }.onFailure { temporary.delete() }
    }

    private fun DataInputStream.readOptional(): String? = if (readBoolean()) readUTF() else null

    private fun DataOutputStream.writeOptional(value: String?) {
        writeBoolean(value != null)
        if (value != null) writeUTF(value)
    }

    private companion object {
        /** Change this whenever what's saved, or how the feed is read, changes. */
        const val FORMAT = 1
        const val BUFFER = 64 * 1024
    }
}
