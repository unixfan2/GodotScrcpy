package technology.lse.godotscrcpy

import android.content.res.AssetManager
import android.graphics.Point
import android.graphics.SurfaceTexture
import android.util.Size
import android.view.Surface
import dadb.AdbKeyPair
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import technology.lse.godotscrcpy.scrcpy.ServerConfiguration
import technology.lse.godotscrcpy.scrcpy.State
import technology.lse.godotscrcpy.scrcpy.TouchEvent
import technology.lse.godotscrcpy.scrcpy.scrcpy
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

internal class Scrcpy(
    assetManager: AssetManager,
    host: String,
    port: Int,
    private val scope: CoroutineScope,
    keys: AdbKeyPair,
    configuration: ServerConfiguration,
    private val externalTextureId: Int
) : AutoCloseable {

    @Volatile var size: Size? = null
        private set

    @Volatile var state: State = State.CONNECTING
        private set

    private var texture: SurfaceTexture? = null
    private val surface = CompletableDeferred<Surface>()
    private var createdSurface: Surface? = null
    private val frameAvailable = AtomicBoolean(false)

    private val events = Channel<TouchEvent>(Channel.BUFFERED)

    private val job = scope.scrcpy(assetManager, host, port, keys, events, configuration, { state = it }) {
        size = it
        surface.await()
    }

    fun event(action: Int, x: Float, y: Float, finger: Int) =
        size?.let { size ->
            val xPixels = (x * size.width).roundToInt().coerceIn(0, size.width - 1)
            val yPixels = (y * size.height).roundToInt().coerceIn(0, size.height - 1)

            scope.launch {
                events.trySend(TouchEvent(Point(xPixels, yPixels), finger, action))
            }
        }

    fun renderTick() =
        size?.let { size ->
            if (texture == null) {
                texture = SurfaceTexture(externalTextureId).apply {
                    setDefaultBufferSize(size.width, size.height)
                    setOnFrameAvailableListener { frameAvailable.set(true) }
                }.also {
                    surface.complete(Surface(it).also { surface -> createdSurface = surface })
                }
            }
            if (frameAvailable.getAndSet(false)) {
                texture?.updateTexImage()
            }
        }

    override fun close() {
        events.close()
        surface.cancel()
        job.cancel()
        createdSurface?.release()
        texture?.release()
    }
}
