package com.example.ui.components

import com.example.domain.CityItem
import com.example.domain.CuratedCities

// Each edit (including clearing, backing out or retrying the same query)
// invalidates both in-flight results and click handlers from older rows.
internal data class CitySearch(
    val revision: Long = 0,
    val query: String = "",
    val results: List<CityItem> = CuratedCities.defaultList.take(8),
    val loading: Boolean = false,
) {
    fun edit(text: String): CitySearch =
        if (text.isBlank()) CitySearch(revision + 1, text)
        else CitySearch(revision + 1, text, emptyList(), true)

    fun complete(request: Long, cities: List<CityItem>): CitySearch {
        if (request != revision || !loading) return this
        return copy(loading = false, results = cities.distinctBy { it.id })
    }

    fun canSelect(request: Long, city: CityItem): Boolean =
        !loading && request == revision && city in results
}
