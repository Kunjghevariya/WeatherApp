package com.example.data.local

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocationTransactionTest {
    @Test fun failedPreferenceWriteRollsBackCityAndCanRetry() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, WeatherDatabase::class.java)
            .allowMainThreadQueries().build()
        try {
            val dao = db.weatherDao()
            val city = SavedCityEntity("oslo", "Oslo", "Norway", 59.91, 10.75)
            val prefs = UserPreferencesEntity(isOnboardingCompleted = true)
            val sql = db.openHelper.writableDatabase
            sql.execSQL("CREATE TRIGGER reject_preferences BEFORE INSERT ON user_preferences BEGIN SELECT RAISE(ABORT, 'test storage failure'); END")
            val failure = runCatching { dao.saveLocationChoice(city, prefs) }.exceptionOrNull()
            assertNotNull(failure)
            assertTrue(dao.getSavedCities().first().isEmpty())
            assertNull(dao.getUserPreferences().first())
            sql.execSQL("DROP TRIGGER reject_preferences")
            dao.saveLocationChoice(city, prefs)
            assertEquals(listOf(city), dao.getSavedCities().first())
            assertEquals(prefs, dao.getUserPreferences().first())
        } finally {
            db.close()
        }
    }
}
