package technology.lse.godotscrcpy

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.godotengine.godot.Godot
import org.godotengine.godot.plugin.GodotPlugin
import org.godotengine.godot.plugin.UsedByGodot
import technology.lse.godotscrcpy.scrcpy.ServerConfiguration
import technology.lse.godotscrcpy.scrcpy.State
import technology.lse.godotscrcpy.scrcpy.setupAdbKeys
import java.lang.Integer.max

@Suppress("unused")
class GodotScrcpy(godot: Godot) : GodotPlugin(godot), AutoCloseable {

    private var nextId = 0
    private val mutex = Any()
    private val keys by lazy { context.setupAdbKeys() }
    private val connections = mutableMapOf<Long, Scrcpy>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun getPluginName() = "GodotScrcpy"

    @UsedByGodot
    fun connect(
        godotObjectId: Long,
        textureId: Int,
        host: String,
        port: Int,
        maxSize: Int,
        videoBitRate: Int,
        maxFps: Int,
        displayId: Int
    ) = synchronized(mutex) {
        connections.put(
            godotObjectId, Scrcpy(
                context.assets,
                host,
                port,
                scope,
                keys,
                ServerConfiguration(nextId(), maxSize, videoBitRate, maxFps, displayId),
                textureId
            )
        )?.close()
    }

    @UsedByGodot
    fun disconnect(godotObjectId: Long) = synchronized(mutex) {
        connections.remove(godotObjectId)?.close()
    }

    @UsedByGodot
    fun renderTick(godotObjectId: Long) = synchronized(mutex) {
        connections[godotObjectId]?.renderTick()
    }

    @UsedByGodot
    fun getWidth(godotObjectId: Long) = synchronized(mutex) {
        connections[godotObjectId]?.size?.width ?: -1
    }

    @UsedByGodot
    fun getState(godotObjectId: Long) = synchronized(mutex) {
        (connections[godotObjectId]?.state ?: State.DISCONNECTED).ordinal
    }

    @UsedByGodot
    fun getHeight(godotObjectId: Long) = synchronized(mutex) {
        connections[godotObjectId]?.size?.height ?: -1
    }

    @UsedByGodot
    fun sendTouchEvent(godotObjectId: Long, action: Int, contactId: Int, xf: Float, yf: Float) = synchronized(mutex) {
        connections[godotObjectId]?.event(action, xf, yf, contactId)
    }

    override fun close() = synchronized(mutex) {
        connections.values.forEach { it.close() }
    }

    override fun onMainDestroy() = super.onMainDestroy().also { close() }

    private fun nextId() = nextId.also { nextId = max(++nextId, 0) }
}
