package technology.lse.godotscrcpy.scrcpy

import android.media.MediaCodec
import android.media.MediaFormat
import android.util.Size
import android.view.Surface
import dadb.Dadb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import java.io.DataInputStream
import java.io.InputStream
import kotlin.use

internal suspend fun CoroutineScope.setupClient(
    adb: Dadb,
    events: Channel<TouchEvent>,
    socketName: String,
    surfaceProvider: suspend (Size) -> Surface,
    stateCallback: (State) -> Unit
): Nothing =
    retry {
        adb.open("${ADB_LOCAL_ABSTRACT}:$socketName")
    }.use { videoStream ->
        adb.connectControlStream(socketName).let { controlStream ->
            videoStream.source.inputStream().use { it ->
                it
                    .readDummyByte()
                    .readCodecMetadata()
                    .also { size -> setupControl(controlStream, events, size) }
                    .setupCodec(surfaceProvider)
                    .processVideoStream(it, stateCallback)
            }
        }
    }

private suspend fun Size.setupCodec(surfaceProvider: suspend (Size) -> Surface) =
    MediaCodec.createDecoderByType("video/avc").apply {
        configure(
            MediaFormat.createVideoFormat("video/avc", width, height),
            surfaceProvider(this@setupCodec),
            null,
            0
        )
    }.also {
        it.start()
    }

private fun MediaCodec.drain(info: MediaCodec.BufferInfo) {
    var i: Int
    do {
        i = dequeueOutputBuffer(info, 0)
        if (i >= 0) releaseOutputBuffer(i, true)
    } while (i >= 0)
}

private fun MediaCodec.processVideoStream(input: InputStream, stateCallback: (State) -> Unit): Nothing {
    var buffer = ByteArray(1024 * 1024)
    val codecBufferInfo = MediaCodec.BufferInfo()

    while (true) {
        input.readHeader().takeIf { it.packetSize > 0 }?.let { header ->
            if (header.packetSize > buffer.size) {
                buffer = ByteArray(header.packetSize.coerceAtLeast(buffer.size * 2))
            }
            DataInputStream(input).readFully(buffer, 0, header.packetSize)

            while (true) {
                val inputBufferIndex = dequeueInputBuffer(0)
                if (inputBufferIndex >= 0) {
                    val inputBuffer = getInputBuffer(inputBufferIndex) ?: continue
                    inputBuffer.clear()
                    inputBuffer.put(buffer, 0, header.packetSize)

                    val flags = if (header.config) MediaCodec.BUFFER_FLAG_CODEC_CONFIG else 0
                    queueInputBuffer(inputBufferIndex, 0, header.packetSize, header.ptsUs, flags)
                    break
                } else {
                    drain(codecBufferInfo)
                }
            }
            stateCallback(State.CONNECTED)
            drain(codecBufferInfo)
        }
    }
}
