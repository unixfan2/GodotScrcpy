package technology.lse.godotscrcpy.scrcpy

import android.content.res.AssetManager
import android.graphics.Point
import android.util.Size
import android.view.Surface
import dadb.AdbKeyPair
import dadb.Dadb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

const val LOG_TAG = "GodotScrcpy"
const val ADB_LOCAL_ABSTRACT = "localabstract"

data class ServerConfiguration(
    val id: Int,
    val maxSize: Int,
    val videoBitRate: Int,
    val maxFps: Int,
    val displayId: Int
)

enum class State {
    DISCONNECTED,
    CONNECTING,
    RETRYING_AFTER_ERROR,
    CONNECTED
}

data class TouchEvent(
    val position: Point,
    val contactId: Int,
    val action: Int
)

fun CoroutineScope.scrcpy(
    assetManager: AssetManager,
    host: String,
    port: Int,
    keys: AdbKeyPair,
    events: Channel<TouchEvent>,
    configuration: ServerConfiguration,
    stateCallback: (State) -> Unit,
    surfaceProvider: suspend (Size) -> Surface
) = launch {
    Dadb.create(host, port, keys).use { adb ->
        retry({ stateCallback(State.RETRYING_AFTER_ERROR) }) {
            coroutineScope {
                setupServer(adb, assetManager, configuration, stateCallback)
                setupClient(adb, events, "scrcpy_%08d".format(configuration.id), surfaceProvider, stateCallback)
            }
        }
    }
}
