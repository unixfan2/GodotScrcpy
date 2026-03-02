package technology.lse.godotscrcpy.scrcpy

import android.util.Size
import android.view.MotionEvent.ACTION_UP
import dadb.AdbStream
import dadb.Dadb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch

private const val TYPE_INJECT_TOUCH_EVENT: Int = 2

private fun AdbStream.sendTouch(event: TouchEvent, size: Size) {
    sink.writeByte(TYPE_INJECT_TOUCH_EVENT)
    sink.writeByte(event.action and 0xff)
    sink.writeLong(event.contactId.toLong())
    sink.writeInt(event.position.x)
    sink.writeInt(event.position.y)
    sink.writeShort(size.width)
    sink.writeShort(size.height)
    sink.writeShort(if (event.action == ACTION_UP) 0 else 0xffff)
    sink.writeInt(0)
    sink.writeInt(0)
    sink.flush()
}

fun Dadb.connectControlStream(socketName: String) =
    open("${ADB_LOCAL_ABSTRACT}:$socketName")

fun CoroutineScope.setupControl(stream: AdbStream, events: Channel<TouchEvent>, size: Size) = launch {
    stream.use {
        for (e in events) {
            it.sendTouch(e, size)
        }
    }
}
