package com.projetonirvana.meuremedio.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalTime

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Minutos entre o aviso no horário e o 2º aviso. */
    val firstReminderMin: Int = 3,
    /** Minutos entre o 2º e o 3º (último) aviso. */
    val secondReminderMin: Int = 5,
    val defaultFirstDose: LocalTime = LocalTime.of(8, 0),
    val avoidNight: Boolean = false,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val theme = stringPreferencesKey("theme")
        val firstReminder = intPreferencesKey("first_reminder_min")
        val secondReminder = intPreferencesKey("second_reminder_min")
        val firstDose = stringPreferencesKey("default_first_dose")
        val avoidNight = booleanPreferencesKey("avoid_night")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setTheme(mode: ThemeMode) = context.dataStore.edit { it[Keys.theme] = mode.name }
    suspend fun setFirstReminder(min: Int) = context.dataStore.edit { it[Keys.firstReminder] = min.coerceIn(1, 30) }
    suspend fun setSecondReminder(min: Int) = context.dataStore.edit { it[Keys.secondReminder] = min.coerceIn(1, 30) }
    suspend fun setDefaultFirstDose(time: LocalTime) = context.dataStore.edit { it[Keys.firstDose] = time.toString() }
    suspend fun setAvoidNight(value: Boolean) = context.dataStore.edit { it[Keys.avoidNight] = value }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            theme = this[Keys.theme]?.let { v -> ThemeMode.entries.firstOrNull { it.name == v } } ?: defaults.theme,
            firstReminderMin = this[Keys.firstReminder] ?: defaults.firstReminderMin,
            secondReminderMin = this[Keys.secondReminder] ?: defaults.secondReminderMin,
            defaultFirstDose = this[Keys.firstDose]?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
                ?: defaults.defaultFirstDose,
            avoidNight = this[Keys.avoidNight] ?: defaults.avoidNight,
        )
    }
}
