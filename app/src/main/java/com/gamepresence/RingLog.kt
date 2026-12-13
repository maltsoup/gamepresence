package com.gamepresence

/**
 * Fixed-size in-memory log with a change listener, so the service and the UI can
 * share one timeline without a database.
 */
class RingLog(private val capacity: Int = 250) {

    private val lines = ArrayDeque<String>()
    var listener: ((List<String>) -> Unit)? = null

    fun add(message: String) {
        val stamp = android.text.format.DateFormat.format("HH:mm:ss", System.currentTimeMillis())
        synchronized(lines) {
            lines.addLast("$stamp  $message")
            while (lines.size > capacity) lines.removeFirst()
            val snapshot = lines.toList()
            listener?.invoke(snapshot)
        }
    }

    fun snapshot(): List<String> = synchronized(lines) { lines.toList() }

    fun clear() {
        synchronized(lines) { lines.clear() }
        listener?.invoke(emptyList())
    }
}
