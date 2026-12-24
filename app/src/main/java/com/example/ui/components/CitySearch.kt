package com.example.ui.components

import com.example.domain.CityItem
import com.example.domain.CuratedCities

// Each edit (including clearing, backing out or retrying the same query)
// invalidates both in-flight results and click handlers from older rows.
internal data class CitySearch(
    private val suggestions: List<CityItem> = CuratedCities.defaultList.take(8),
    val revision: Long = 0,
    val query: String = "",
    val results: List<CityItem> = suggestions,
    val loading: Boolean = false,
) {
    fun edit(text: String): CitySearch =
        copy(
            revision = revision + 1,
            query = text,
            results = if (text.isBlank()) suggestions else emptyList(),
            loading = text.isNotBlank(),
        )

    fun complete(request: Long, cities: List<CityItem>): CitySearch {
        if (request != revision || !loading) return this
        return copy(loading = false, results = cities.distinctBy { it.id })
    }

    fun canSelect(request: Long, city: CityItem): Boolean =
        !loading && request == revision && city in results
}
