package com.example.ui

import com.example.domain.FreshnessStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForecastViewsTest {
    private val views = ForecastViews()

    @Test fun resumeOrRecompositionCannotDuplicateAnObservation() {
        assertNull(views.take(0, true, false, null))
        assertEquals("live", views.take(1, true, false, FreshnessStatus.LIVE))
        assertNull(views.take(1, true, false, FreshnessStatus.LIVE))
        assertEquals("cached", views.take(2, true, false, FreshnessStatus.CACHED))
        assertEquals("stale", views.take(3, true, false, FreshnessStatus.STALE))
        assertNull(views.take(2, true, false, FreshnessStatus.CACHED))
    }

    @Test fun consentChangesNeverReplayPastResults() {
        assertNull(views.take(1, false, false, FreshnessStatus.LIVE))
        assertNull(views.take(1, true, false, FreshnessStatus.LIVE))
        views.discardThrough(2)
        assertNull(views.take(2, true, false, FreshnessStatus.LIVE))
        assertNull(views.take(3, false, true, null))
    }

    @Test fun failedRefreshDoesNotCountRetainedData() {
        assertEquals("failed", views.take(1, true, true, FreshnessStatus.LIVE))
        assertNull(views.take(2, true, false, null))
        assertNull(views.take(3, true, false, FreshnessStatus.REFRESHING))
    }
}
