package com.example.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreloadQueueTest {
    @Test fun visibleTodayContentStartsBeforeBackgroundInventory() {
        val queue = PreloadQueue(3)
        val calls = mutableListOf<String>()
        for (key in listOf("fs_APP_OPEN", "native_PLAN_VIDEO", "fs_REWARDED",
                "banner_TODAY_MID_BANNER", "native_TODAY_PRIMARY_NATIVE")) {
            queue.put(key, if (key.endsWith("PRIMARY_NATIVE")) 2 else 3) { calls.add(key) }
        }
        repeat(3) { queue.take(it)?.invoke() }
        assertEquals(listOf("native_TODAY_PRIMARY_NATIVE", "banner_TODAY_MID_BANNER", "fs_REWARDED"), calls)
        assertNull(queue.take(3))
        queue.screen = "PLAN"
        queue.take(2)?.invoke()
        assertEquals("native_PLAN_VIDEO", calls.last())
    }

    @Test fun duplicateUsesLatestWidthAndClearDropsQueuedWork() {
        val queue = PreloadQueue(1)
        var width = 0
        queue.put("banner_YOU_BANNER", 2) { width = 300 }
        queue.put("banner_YOU_BANNER", 2) { width = 340 }
        queue.take(0)?.invoke()
        assertEquals(340, width)
        assertNull(queue.take(0))
        queue.put("fs_REWARDED", 2) { error("stale request") }
        queue.clear()
        assertNull(queue.take(0))
    }
}
