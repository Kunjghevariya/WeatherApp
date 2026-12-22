package com.example.ads

/** Main-thread queue. Pending SDK requests count against capacity until their callbacks. */
internal class PreloadQueue(private val limit: Int) {
    private data class Entry(val priority: Int, val run: () -> Unit)
    private val waiting = linkedMapOf<String, Entry>()
    var screen = "TODAY"

    fun put(key: String, priority: Int, run: () -> Unit) {
        waiting[key] = Entry(priority, run)
    }

    fun take(inFlight: Int): (() -> Unit)? {
        if (inFlight >= limit) return null
        val next = waiting.minByOrNull { (key, entry) ->
            when {
                key == "fs_REWARDED" && screen == "YOU" -> 0
                key.substringAfter('_').startsWith("${screen}_") && entry.priority <= 3 -> entry.priority
                key == "fs_REWARDED" -> 4
                key == "fs_INTERSTITIAL" -> 5
                key == "fs_APP_OPEN" -> 6
                key.substringAfter('_').startsWith("${screen}_") -> 7
                else -> 8 + entry.priority
            }
        } ?: return null
        return waiting.remove(next.key)?.run
    }

    fun clear() = waiting.clear()
}
