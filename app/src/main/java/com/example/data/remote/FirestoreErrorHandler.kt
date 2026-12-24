package com.example.data.remote

import com.example.util.SafeLogger
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import org.json.JSONObject

enum class OperationType(val value: String) {
  CREATE("create"),
  UPDATE("update"),
  DELETE("delete"),
  LIST("list"),
  GET("get"),
  WRITE("write"),
}

fun handleFirestoreError(
  exception: Throwable,
  operationType: OperationType,
  path: String?,
): String {
  val causes = generateSequence(exception) { it.cause }
  val rootError =
    causes.firstOrNull { it is FirebaseFirestoreException }
      ?: causes.firstOrNull { it !is CancellationException }
      ?: exception

  val currentUser =
    try {
      Firebase.auth.currentUser
    } catch (_: Exception) {
      null
    }

  val errorCode = (rootError as? FirebaseFirestoreException)?.code?.name ?: "UNKNOWN"
  val errorInfoJson =
    JSONObject().apply {
      put("code", errorCode)
      put("error", SafeLogger.redactPii(rootError.message ?: rootError.javaClass.simpleName))
      put("operationType", operationType.value)
      put("path", SafeLogger.redactPii(path))
      put("authenticated", currentUser != null)
    }

  val jsonString = errorInfoJson.toString()
  SafeLogger.e("FirestoreError", "Firestore Error: $jsonString")
  return jsonString
}
