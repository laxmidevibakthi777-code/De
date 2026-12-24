package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.util.Pbkdf2Hasher
import com.example.util.PinLockoutState
import java.security.MessageDigest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.simBindingDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "sim_binding_prefs")

object PinSecurity {
  fun hashPin(deviceId: String, phoneNumber: String, rawPin: String): String {
    return Pbkdf2Hasher.hash(
      secret = rawPin.trim(),
      contextBinding = "$deviceId|$phoneNumber",
    )
  }

  internal fun legacySha256Hash(deviceId: String, phoneNumber: String, rawPin: String): String {
    val input = "$deviceId|$phoneNumber|${rawPin.trim()}"
    val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
    return digest.joinToString("") { byte -> "%02x".format(byte) }
  }

  fun needsUpgrade(storedHash: String): Boolean {
    return storedHash.isNotBlank() && !storedHash.startsWith("${Pbkdf2Hasher.PREFIX}$")
  }

  fun verifyPin(
    deviceId: String,
    phoneNumber: String,
    candidatePin: String,
    storedHash: String,
  ): Boolean {
    if (candidatePin.length != 4 || !candidatePin.all { it.isDigit() }) return false
    if (storedHash.isBlank()) return false
    return if (storedHash.startsWith("${Pbkdf2Hasher.PREFIX}$")) {
      Pbkdf2Hasher.verify(
        secret = candidatePin,
        contextBinding = "$deviceId|$phoneNumber",
        encodedHash = storedHash,
      )
    } else {
      val computed = legacySha256Hash(deviceId, phoneNumber, candidatePin)
      MessageDigest.isEqual(
        computed.toByteArray(Charsets.UTF_8),
        storedHash.toByteArray(Charsets.UTF_8),
      )
    }
  }
}

data class SimBindingRecord(
  val phoneNumber: String,
  val fullName: String = "",
  val selfieBase64: String = "",
  val appPinHash: String = "",
  val biometricEnabled: Boolean = false,
  val boundSubscriptionId: Int,
  val deviceId: String,
  val carrierName: String,
  val isEmulatorSim: Boolean = false,
  val role: String = "rider",
  val userId: String = "",
) {
  fun maskedPhoneNumber(): String {
    val digits = phoneNumber.filter { it.isDigit() }.takeLast(10)
    return if (digits.length == 10) {
      "+91 XXXXXX${digits.takeLast(4)}"
    } else {
      phoneNumber
    }
  }
}

data class LocalConsentMetadata(
  val userId: String,
  val role: String,
  val termsVersion: String,
  val privacyPolicyVersion: String,
  val acceptedAtMillis: Long,
)

interface SimBindingStore {
  val bindingRecordFlow: Flow<SimBindingRecord?>

  suspend fun getBindingRecord(): SimBindingRecord?

  suspend fun saveBinding(record: SimBindingRecord)

  suspend fun clearBinding()

  suspend fun getPinLockoutState(): PinLockoutState = PinLockoutState()

  suspend fun savePinLockoutState(state: PinLockoutState) {}

  suspend fun saveConsentMetadata(metadata: LocalConsentMetadata) {}

  suspend fun getConsentMetadata(): LocalConsentMetadata? = null
}

class DataStoreSimBindingStore(context: Context) : SimBindingStore {
  private val dataStore = context.applicationContext.simBindingDataStore

  override val bindingRecordFlow: Flow<SimBindingRecord?> =
    dataStore.data.map { prefs ->
      val phone = prefs[KEY_PHONE_NUMBER]
      val subId = prefs[KEY_BOUND_SUBSCRIPTION_ID]
      val deviceId = prefs[KEY_DEVICE_ID]
      val fullName = prefs[KEY_FULL_NAME]
      val pinHash = prefs[KEY_APP_PIN_HASH].orEmpty()
      if (phone.isNullOrBlank() ||
        subId == null ||
        deviceId.isNullOrBlank() ||
        fullName.isNullOrBlank()
      ) {
        null
      } else {
        SimBindingRecord(
          phoneNumber = phone,
          fullName = fullName,
          selfieBase64 = prefs[KEY_SELFIE_BASE64].orEmpty(),
          appPinHash = pinHash,
          biometricEnabled = prefs[KEY_BIOMETRIC_ENABLED] ?: false,
          boundSubscriptionId = subId,
          deviceId = deviceId,
          carrierName = prefs[KEY_CARRIER_NAME].orEmpty(),
          isEmulatorSim = prefs[KEY_IS_EMULATOR_SIM] ?: false,
          role = prefs[KEY_ROLE] ?: "rider",
          userId = prefs[KEY_USER_ID].orEmpty(),
        )
      }
    }

  override suspend fun getBindingRecord(): SimBindingRecord? = bindingRecordFlow.first()

  override suspend fun saveBinding(record: SimBindingRecord) {
    dataStore.edit { prefs ->
      prefs[KEY_PHONE_NUMBER] = record.phoneNumber
      prefs[KEY_FULL_NAME] = record.fullName
      prefs[KEY_SELFIE_BASE64] = record.selfieBase64
      prefs[KEY_APP_PIN_HASH] = record.appPinHash
      prefs[KEY_BIOMETRIC_ENABLED] = record.biometricEnabled
      prefs[KEY_BOUND_SUBSCRIPTION_ID] = record.boundSubscriptionId
      prefs[KEY_DEVICE_ID] = record.deviceId
      prefs[KEY_CARRIER_NAME] = record.carrierName
      prefs[KEY_IS_EMULATOR_SIM] = record.isEmulatorSim
      prefs[KEY_ROLE] = record.role
      prefs[KEY_USER_ID] = record.userId
    }
  }

  override suspend fun clearBinding() {
    dataStore.edit { prefs ->
      prefs.remove(KEY_PHONE_NUMBER)
      prefs.remove(KEY_FULL_NAME)
      prefs.remove(KEY_SELFIE_BASE64)
      prefs.remove(KEY_APP_PIN_HASH)
      prefs.remove(KEY_BIOMETRIC_ENABLED)
      prefs.remove(KEY_BOUND_SUBSCRIPTION_ID)
      prefs.remove(KEY_DEVICE_ID)
      prefs.remove(KEY_CARRIER_NAME)
      prefs.remove(KEY_IS_EMULATOR_SIM)
      prefs.remove(KEY_ROLE)
      prefs.remove(KEY_USER_ID)
      prefs.remove(KEY_PIN_FAILED_ATTEMPTS)
      prefs.remove(KEY_PIN_LOCKOUT_UNTIL_MS)
    }
  }

  override suspend fun getPinLockoutState(): PinLockoutState {
    val prefs = dataStore.data.first()
    return PinLockoutState(
      failedAttempts = prefs[KEY_PIN_FAILED_ATTEMPTS] ?: 0,
      lockoutUntilMs = prefs[KEY_PIN_LOCKOUT_UNTIL_MS] ?: 0L,
    )
  }

  override suspend fun savePinLockoutState(state: PinLockoutState) {
    dataStore.edit { prefs ->
      if (state.failedAttempts <= 0 && state.lockoutUntilMs <= 0L) {
        prefs.remove(KEY_PIN_FAILED_ATTEMPTS)
        prefs.remove(KEY_PIN_LOCKOUT_UNTIL_MS)
      } else {
        prefs[KEY_PIN_FAILED_ATTEMPTS] = state.failedAttempts
        prefs[KEY_PIN_LOCKOUT_UNTIL_MS] = state.lockoutUntilMs
      }
    }
  }

  override suspend fun saveConsentMetadata(metadata: LocalConsentMetadata) {
    dataStore.edit { prefs ->
      prefs[KEY_CONSENT_USER_ID] = metadata.userId
      prefs[KEY_CONSENT_ROLE] = metadata.role
      prefs[KEY_CONSENT_TERMS_VERSION] = metadata.termsVersion
      prefs[KEY_CONSENT_PRIVACY_VERSION] = metadata.privacyPolicyVersion
      prefs[KEY_CONSENT_ACCEPTED_AT_MS] = metadata.acceptedAtMillis
    }
  }

  override suspend fun getConsentMetadata(): LocalConsentMetadata? {
    val prefs = dataStore.data.first()
    val uid = prefs[KEY_CONSENT_USER_ID] ?: return null
    val ts = prefs[KEY_CONSENT_ACCEPTED_AT_MS] ?: return null
    return LocalConsentMetadata(
      userId = uid,
      role = prefs[KEY_CONSENT_ROLE].orEmpty(),
      termsVersion = prefs[KEY_CONSENT_TERMS_VERSION].orEmpty(),
      privacyPolicyVersion = prefs[KEY_CONSENT_PRIVACY_VERSION].orEmpty(),
      acceptedAtMillis = ts,
    )
  }

  private companion object {
    val KEY_PHONE_NUMBER = stringPreferencesKey("verified_phone_number")
    val KEY_FULL_NAME = stringPreferencesKey("user_full_name")
    val KEY_SELFIE_BASE64 = stringPreferencesKey("user_selfie_base64")
    val KEY_APP_PIN_HASH = stringPreferencesKey("app_pin_hash")
    val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
    val KEY_BOUND_SUBSCRIPTION_ID = intPreferencesKey("bound_subscription_id")
    val KEY_DEVICE_ID = stringPreferencesKey("device_id")
    val KEY_CARRIER_NAME = stringPreferencesKey("bound_carrier_name")
    val KEY_IS_EMULATOR_SIM = booleanPreferencesKey("is_emulator_sim")
    val KEY_ROLE = stringPreferencesKey("account_role")
    val KEY_USER_ID = stringPreferencesKey("firebase_user_id")
    val KEY_PIN_FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
    val KEY_PIN_LOCKOUT_UNTIL_MS = longPreferencesKey("pin_lockout_until_ms")
    val KEY_CONSENT_USER_ID = stringPreferencesKey("consent_user_id")
    val KEY_CONSENT_ROLE = stringPreferencesKey("consent_role")
    val KEY_CONSENT_TERMS_VERSION = stringPreferencesKey("consent_terms_version")
    val KEY_CONSENT_PRIVACY_VERSION = stringPreferencesKey("consent_privacy_version")
    val KEY_CONSENT_ACCEPTED_AT_MS = longPreferencesKey("consent_accepted_at_ms")
  }
}
