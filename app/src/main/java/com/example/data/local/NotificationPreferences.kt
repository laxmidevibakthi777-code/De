package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.PlaceLocation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.notificationDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "desiride_notification_prefs")

data class RecentRoute(
  val from: PlaceLocation,
  val to: PlaceLocation,
  val lastUsedAt: Long = 0L,
) {
  val routeKey: String
    get() = "${from.name.trim().lowercase()}->${to.name.trim().lowercase()}"
}

data class NotificationPrefs(
  val alertsEnabled: Boolean = true,
  val soundEnabled: Boolean = true,
  val vibrationEnabled: Boolean = true,
  val driverUpiId: String? = null,
  val isDarkTheme: Boolean = false,
  val emergencyContacts: List<String> = listOf("112"),
  val savedPlaces: List<PlaceLocation>? = null,
  val recentRoutes: List<RecentRoute> = emptyList(),
  val selectedLanguage: AppLanguage = AppLanguage.HINDI,
)

interface NotificationPreferencesStore {
  val prefsFlow: Flow<NotificationPrefs>

  suspend fun setAlertsEnabled(enabled: Boolean)

  suspend fun setSoundEnabled(enabled: Boolean)

  suspend fun setVibrationEnabled(enabled: Boolean)

  suspend fun setDriverUpiId(upiId: String)

  suspend fun setDarkTheme(enabled: Boolean) {}

  suspend fun setEmergencyContacts(contacts: List<String>) {}

  suspend fun setSavedPlaces(places: List<PlaceLocation>) {}

  suspend fun setRecentRoutes(routes: List<RecentRoute>) {}

  suspend fun setSelectedLanguage(language: AppLanguage) {}
}

class DataStoreNotificationPreferencesStore(context: Context) : NotificationPreferencesStore {
  private val dataStore = context.applicationContext.notificationDataStore

  override val prefsFlow: Flow<NotificationPrefs> =
    dataStore.data.map { prefs ->
      val savedContacts = prefs[KEY_EMERGENCY_CONTACTS]?.toList()?.sortedWith(
        compareBy<String> { if (it == "112") 0 else 1 }.thenBy { it }
      )
      val savedPlaces = prefs[KEY_SAVED_PLACES_JSON]?.let(::decodeSavedPlacesJson)
      val recentRoutes = prefs[KEY_RECENT_ROUTES_JSON]?.let(::decodeRecentRoutesJson).orEmpty()
      val savedLanguage =
        prefs[KEY_SELECTED_LANGUAGE]?.let { storedName ->
          AppLanguage.entries.firstOrNull { it.name == storedName }
        } ?: AppLanguage.HINDI
      NotificationPrefs(
        alertsEnabled = prefs[KEY_ALERTS_ENABLED] ?: true,
        soundEnabled = prefs[KEY_SOUND_ENABLED] ?: true,
        vibrationEnabled = prefs[KEY_VIBRATION_ENABLED] ?: true,
        driverUpiId = prefs[KEY_DRIVER_UPI_ID],
        isDarkTheme = prefs[KEY_DARK_THEME] ?: false,
        emergencyContacts = savedContacts?.takeIf { it.isNotEmpty() } ?: listOf("112"),
        savedPlaces = savedPlaces,
        recentRoutes = recentRoutes,
        selectedLanguage = savedLanguage,
      )
    }

  override suspend fun setAlertsEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_ALERTS_ENABLED] = enabled }
  }

  override suspend fun setSoundEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_SOUND_ENABLED] = enabled }
  }

  override suspend fun setVibrationEnabled(enabled: Boolean) {
    dataStore.edit { it[KEY_VIBRATION_ENABLED] = enabled }
  }

  override suspend fun setDriverUpiId(upiId: String) {
    dataStore.edit { it[KEY_DRIVER_UPI_ID] = upiId }
  }

  override suspend fun setDarkTheme(enabled: Boolean) {
    dataStore.edit { it[KEY_DARK_THEME] = enabled }
  }

  override suspend fun setEmergencyContacts(contacts: List<String>) {
    dataStore.edit { it[KEY_EMERGENCY_CONTACTS] = contacts.filter { c -> c.isNotBlank() }.toSet() }
  }

  override suspend fun setSavedPlaces(places: List<PlaceLocation>) {
    val encoded = encodeSavedPlacesJson(places)
    dataStore.edit { it[KEY_SAVED_PLACES_JSON] = encoded }
  }

  override suspend fun setRecentRoutes(routes: List<RecentRoute>) {
    val encoded = encodeRecentRoutesJson(routes)
    dataStore.edit { it[KEY_RECENT_ROUTES_JSON] = encoded }
  }

  override suspend fun setSelectedLanguage(language: AppLanguage) {
    dataStore.edit { it[KEY_SELECTED_LANGUAGE] = language.name }
  }

  companion object {
    val KEY_ALERTS_ENABLED = booleanPreferencesKey("notif_alerts_enabled")
    val KEY_SOUND_ENABLED = booleanPreferencesKey("notif_sound_enabled")
    val KEY_VIBRATION_ENABLED = booleanPreferencesKey("notif_vibration_enabled")
    val KEY_DRIVER_UPI_ID = stringPreferencesKey("driver_upi_id")
    val KEY_DARK_THEME = booleanPreferencesKey("is_dark_theme")
    val KEY_EMERGENCY_CONTACTS = stringSetPreferencesKey("emergency_contacts")
    val KEY_SAVED_PLACES_JSON = stringPreferencesKey("saved_places_json")
    val KEY_RECENT_ROUTES_JSON = stringPreferencesKey("recent_routes_json")
    val KEY_SELECTED_LANGUAGE = stringPreferencesKey("selected_language")
    const val MAX_RECENT_ROUTES = 5

    private fun placeToJson(place: PlaceLocation): JSONObject =
      JSONObject().apply {
        put("id", place.id)
        put("name", place.name)
        put("nameHindi", place.nameHindi)
        put("locality", place.locality)
        put("district", place.district)
        put("state", place.state)
        put("lat", place.latitude)
        put("lng", place.longitude)
      }

    private fun placeFromJson(obj: JSONObject?, fallbackId: String): PlaceLocation? {
      if (obj == null) return null
      val name = obj.optString("name", "").trim()
      if (name.isBlank()) return null
      val lat = obj.optDouble("lat", Double.NaN)
      val lng = obj.optDouble("lng", Double.NaN)
      if (!lat.isFinite() || !lng.isFinite()) return null
      return PlaceLocation(
        id = obj.optString("id", fallbackId),
        name = name,
        nameHindi = obj.optString("nameHindi", name).ifBlank { name },
        locality = obj.optString("locality", ""),
        district = obj.optString("district", ""),
        state = obj.optString("state", ""),
        latitude = lat,
        longitude = lng,
      )
    }

    fun encodeSavedPlacesJson(places: List<PlaceLocation>): String {
      val array = JSONArray()
      places.take(12).forEach { place -> array.put(placeToJson(place)) }
      return array.toString()
    }

    fun decodeSavedPlacesJson(json: String): List<PlaceLocation>? {
      if (json.isBlank()) return null
      return try {
        val array = JSONArray(json)
        buildList {
          for (i in 0 until array.length()) {
            placeFromJson(array.optJSONObject(i), "saved_$i")?.let(::add)
          }
        }
      } catch (_: Exception) {
        null
      }
    }

    fun encodeRecentRoutesJson(routes: List<RecentRoute>): String {
      val array = JSONArray()
      routes.take(MAX_RECENT_ROUTES).forEach { route ->
        array.put(
          JSONObject().apply {
            put("from", placeToJson(route.from))
            put("to", placeToJson(route.to))
            put("lastUsedAt", route.lastUsedAt)
          }
        )
      }
      return array.toString()
    }

    fun decodeRecentRoutesJson(json: String): List<RecentRoute> {
      if (json.isBlank()) return emptyList()
      return try {
        val array = JSONArray(json)
        buildList {
          for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val from = placeFromJson(obj.optJSONObject("from"), "recent_from_$i") ?: continue
            val to = placeFromJson(obj.optJSONObject("to"), "recent_to_$i") ?: continue
            add(
              RecentRoute(
                from = from,
                to = to,
                lastUsedAt = obj.optLong("lastUsedAt", 0L),
              )
            )
          }
        }.take(MAX_RECENT_ROUTES)
      } catch (_: Exception) {
        emptyList()
      }
    }
  }
}
