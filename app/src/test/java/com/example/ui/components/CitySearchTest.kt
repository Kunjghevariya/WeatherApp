package com.example.ui.components

import com.example.domain.CuratedCities
import org.junit.Assert.*
import org.junit.Test

class CitySearchTest {
    private val city = CuratedCities.defaultList.first()

    @Test fun editInvalidatesOldRowsAndQueuedClicksImmediately() {
        val old = CitySearch()
        assertTrue(old.canSelect(old.revision, city))
        val next = old.edit("Paris")
        assertTrue(next.loading)
        assertTrue(next.results.isEmpty())
        assertFalse(next.canSelect(old.revision, city))
    }

    @Test fun repeatedQueryRejectsEarlierCompletionAndDeduplicatesRows() {
        val a = CitySearch().edit("London")
        val b = a.edit("Paris").edit("London")
        assertSame(b, b.complete(a.revision, listOf(city)))
        val done = b.complete(b.revision, listOf(city, city))
        assertEquals(listOf(city), done.results)
        assertFalse(done.canSelect(a.revision, city))
        assertTrue(done.canSelect(b.revision, city))
        assertSame(done, done.complete(b.revision, emptyList()))
    }

    @Test fun emptyResponseCanRetryAndClearCancelsTheRetry() {
        val pending = CitySearch().edit("XX")
        val empty = pending.complete(pending.revision, emptyList())
        assertFalse(empty.loading)
        assertTrue(empty.results.isEmpty())
        val retry = empty.edit(empty.query)
        assertTrue(retry.loading)
        val cleared = retry.edit("  ")
        assertFalse(cleared.loading)
        assertEquals(CuratedCities.defaultList.take(8), cleared.results)
        assertSame(cleared, cleared.complete(retry.revision, emptyList()))
    }

    @Test fun placesRestoresAllSuggestionsAndRejectsQueuedActionsAfterClear() {
        val suggestions = CuratedCities.defaultList.take(12)
        val places = CitySearch(suggestions)
        val pending = places.edit("Lon")
        val rows = pending.complete(pending.revision, listOf(city))
        assertTrue(rows.canSelect(rows.revision, city))
        val retry = rows.edit("Lon")
        assertTrue(retry.results.isEmpty())
        assertFalse(retry.canSelect(rows.revision, city))
        val cleared = retry.edit("")
        assertEquals(suggestions, cleared.results)
        assertFalse(cleared.canSelect(rows.revision, city))
        assertSame(cleared, cleared.complete(retry.revision, listOf(city)))
    }
}
