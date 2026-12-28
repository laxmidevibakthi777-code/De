package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.driverDutyDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "desiride_driver_duty_prefs")

interface DriverDutyPreferencesStore {
  fun observeDutyOnline(userId: String): Flow<Boolean>

  suspend fun setDutyOnline(userId: String, online: Boolean)
}

class DataStoreDriverDutyPreferencesStore(context: Context) : DriverDutyPreferencesStore {
  private val dataStore = context.applicationContext.driverDutyDataStore

  override fun observeDutyOnline(userId: String): Flow<Boolean> {
    val key = keyForUser(userId)
    return dataStore.data.map { prefs -> prefs[key] ?: false }
  }

  override suspend fun setDutyOnline(userId: String, online: Boolean) {
    val key = keyForUser(userId)
    dataStore.edit { it[key] = online }
  }

  private fun keyForUser(userId: String): Preferences.Key<Boolean> =
    booleanPreferencesKey("driver_duty_online_${userId.trim().ifBlank { "default" }}")
}
