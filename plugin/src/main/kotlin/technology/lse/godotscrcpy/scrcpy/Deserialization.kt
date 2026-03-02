package technology.lse.godotscrcpy.scrcpy

import android.util.Size
import java.io.DataInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal fun InputStream.readDummyByte() = apply { read() }

internal data class Header(
    val config: Boolean,
    val ptsUs: Long,
    val packetSize: Int
)

internal fun InputStream.readCodecMetadata(): Size {
    val codecMeta = ByteArray(12)
    DataInputStream(this).readFully(codecMeta, 0, 12)
    val cw = readInt(codecMeta, 4)
    val ch = readInt(codecMeta, 8)
    return Size(cw, ch)
}

private fun readInt(buffer: ByteArray, offset: Int) =
    ByteBuffer.wrap(buffer, offset, 4).order(ByteOrder.BIG_ENDIAN).int

private fun readLong(buffer: ByteArray, offset: Int) =
    ByteBuffer.wrap(buffer, offset, 8).order(ByteOrder.BIG_ENDIAN).long

internal fun InputStream.readHeader(): Header {
    val header = ByteArray(12)
    DataInputStream(this).readFully(header, 0, 12)
    val flags = readLong(header, 0)
    return Header(
        (flags ushr 63) != 0L,
        flags and ((1L shl 62) - 1),
        readInt(header, 8)
    )
}
