package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.themeDataStore by preferencesDataStore(name = "telegram_finder_prefs")

class ThemePreferences(private val context: Context) {
    private val themeKey = stringPreferencesKey("preferred_theme")

    val themePreference: Flow<ThemePreference> = context.themeDataStore.data.map { prefs ->
        ThemePreference.fromRaw(prefs[themeKey])
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.themeDataStore.edit { prefs ->
            prefs[themeKey] = preference.name
        }
    }
}
