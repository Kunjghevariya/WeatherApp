package com.example.data.repository

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForecastFreshnessTest {
    private val now = 1_800_000_000_000L

    @Test fun onlyUsesCacheWithinThirtyMinutes() {
        assertTrue(isForecastFresh(now, now))
        assertTrue(isForecastFresh(now - 1_799_999L, now))
        assertFalse(isForecastFresh(now - 1_800_000L, now))
    }

    @Test fun rejectsClockRollbackAndInvalidTimes() {
        assertFalse(isForecastFresh(now + 1L, now))
        assertFalse(isForecastFresh(0L, now))
        assertFalse(isForecastFresh(Long.MIN_VALUE, now))
    }
}
