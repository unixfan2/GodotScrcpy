package technology.lse.godotscrcpy.scrcpy

import android.content.res.AssetManager
import dadb.AdbShellPacket.Exit
import dadb.AdbShellPacket.StdError
import dadb.AdbShellPacket.StdOut
import dadb.Dadb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import okio.source
import java.io.InputStream
import kotlin.use

private const val SCRCPY_SERVER_JAR = "scrcpy-server.jar"
private const val REMOTE_SCRCPY_SERVER_JAR_PREFIX = "/data/local/tmp/scrcpy-server"
private const val REMOTE_SCRCPY_SERVER_JAR_SUFFIX = ".jar"
private const val SCRCPY_SERVER_FILE_MODE = (6 shl 6) or (4 shl 3) or 4
private const val SCRCPY_SERVER = "com.genymobile.scrcpy.Server 3.3.4"

internal fun CoroutineScope.setupServer(
    adb: Dadb,
    assetManager: AssetManager,
    configuration: ServerConfiguration,
    stateCallback: (State) -> Unit
) = launch {
    assetManager.open(SCRCPY_SERVER_JAR).use {
        adb.installScrcpyServer(it, configuration.id, stateCallback)
    }
    launch {
        adb.startScrcpyServer(
            configuration.maxSize,
            configuration.id,
            configuration.videoBitRate,
            configuration.maxFps,
            configuration.displayId
        )
    }
}

private fun createRemoteJarPath(id: Int) = "$REMOTE_SCRCPY_SERVER_JAR_PREFIX-$id$REMOTE_SCRCPY_SERVER_JAR_SUFFIX"

private suspend fun Dadb.installScrcpyServer(scrcpyServer: InputStream, id: Int, stateCallback: (State) -> Unit) =
    retry({ stateCallback(State.RETRYING_AFTER_ERROR) }) {
        push(
            scrcpyServer.source(),
            createRemoteJarPath(id),
            SCRCPY_SERVER_FILE_MODE,
            System.currentTimeMillis()
        )
    }

private fun Dadb.startScrcpyServer(maxSize: Int, id: Int, videoBitRate: Int, maxFps: Int, displayId: Int): Nothing {
    openShell(
        "CLASSPATH=${createRemoteJarPath(id)} " +
                "app_process / $SCRCPY_SERVER " +
                "scid=$id " +
                "audio=false " +
                "max_size=$maxSize " +
                "video_bit_rate=$videoBitRate " +
                "max_fps=$maxFps " +
                "tunnel_forward=true " +
                "display_id=$displayId " +
                "send_device_meta=false"
    ).use { stream ->
        val builder = StringBuilder()
        val errorBuilder = StringBuilder()

        while (true) {
            when (val packet = stream.read()) {
                is StdOut -> {
                    val received = String(packet.payload)
                    builder.append(received)
                    if (received.contains('\n')) {
                        builder.clear()
                    }
                }

                is StdError -> {
                    val received = String(packet.payload)
                    errorBuilder.append(received)
                    if (received.contains('\n')) {
                        throw IllegalStateException("scrcpy server error: ${errorBuilder.trim()}")
                    }
                }

                is Exit -> {
                    val exitCode = packet.payload[0].toInt()
                    throw IllegalStateException("scrcpy server returned with exit code $exitCode, current error string: ${errorBuilder.trim()}")
                }
            }
        }
    }
}
