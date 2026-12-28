package com.example.data.remote

import android.content.Context
import androidx.annotation.VisibleForTesting
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings

object FirestoreProvider {
  @Volatile private var configuredDatabaseId: String? = null

  @VisibleForTesting
  @Volatile
  internal var overrideFirebaseInitializedForTest: Boolean? = null

  fun isFirebaseInitialized(context: Context): Boolean {
    overrideFirebaseInitializedForTest?.let { return it }
    val appContext = context.applicationContext
    if (FirebaseApp.getApps(appContext).isNotEmpty()) return true
    return runCatching { FirebaseApp.initializeApp(appContext) != null }.getOrDefault(false)
  }

  fun getDatabase(context: Context): FirebaseFirestore {
    val appContext = context.applicationContext
    val databaseId = appContext.getString(R.string.firestore_database_id)
    val db = FirebaseFirestore.getInstance(databaseId)

    if (configuredDatabaseId != databaseId) {
      synchronized(this) {
        if (configuredDatabaseId != databaseId) {
          try {
            val settings = firestoreSettings {
              setLocalCacheSettings(
                persistentCacheSettings {
                  setSizeBytes(100L * 1024L * 1024L)
                }
              )
            }
            db.firestoreSettings = settings
          } catch (_: IllegalStateException) {
            // Firestore settings were already locked before this call; keep existing settings.
          }
          configuredDatabaseId = databaseId
        }
      }
    }

    return db
  }
}
