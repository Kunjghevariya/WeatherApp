package com.example.data.repository

// If the clock moved backwards, refresh first and keep the offline result marked stale.
internal fun isForecastFresh(fetchedAt: Long, now: Long): Boolean =
    fetchedAt > 0L && fetchedAt <= now && now - fetchedAt < 30 * 60_000L
