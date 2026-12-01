package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.LocalUserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pengaduan_prefs")

class LocalPreferencesRepository(private val context: Context) {
    private object Keys {
        val REPORTER_NAME = stringPreferencesKey("reporter_name")
        val PHONE = stringPreferencesKey("phone")
    }

    val preferencesFlow: Flow<LocalUserPreferences> = context.applicationContext.dataStore.data
        .map { prefs ->
            LocalUserPreferences(
                reporterName = prefs[Keys.REPORTER_NAME] ?: "",
                phone = prefs[Keys.PHONE] ?: ""
            )
        }

    suspend fun updateProfile(reporterName: String, phone: String?) {
        val cleanName = reporterName.trim().take(80)
        val cleanPhone = phone?.trim()?.take(25).orEmpty()
        context.applicationContext.dataStore.edit { prefs ->
            prefs[Keys.REPORTER_NAME] = cleanName
            prefs[Keys.PHONE] = cleanPhone
        }
    }
}
