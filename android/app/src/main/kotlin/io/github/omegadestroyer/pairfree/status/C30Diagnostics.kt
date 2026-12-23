package io.github.omegadestroyer.pairfree.status

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/** Local, bounded diagnostics. Nothing is exported until the user copies it. */
object C30Diagnostics {
    private val frames = ArrayDeque<String>()
    private val events = ArrayDeque<String>()
    private val _lines = MutableStateFlow<List<String>>(emptyList())
    val lines = _lines.asStateFlow()
    private val clock = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")

    @Synchronized fun frame(direction: String, bytes: ByteArray) {
        frames.addLast("${LocalTime.now().format(clock)} $direction " + bytes.joinToString("") { "%02X".format(it) })
        while (frames.size > 50) frames.removeFirst()
        publish()
    }

    @Synchronized fun event(message: String) {
        events.addLast("${LocalTime.now().format(clock)} $message")
        while (events.size > 50) events.removeFirst()
        publish()
    }

    private fun publish() { _lines.value = (frames + events).sortedBy { it.substringBefore(' ') } }
}
