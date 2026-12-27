package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.result.IntentSenderRequest
import androidx.core.content.ContextCompat
import com.example.data.model.GeoPointData
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

sealed interface LocationFetchResult {
  data class Success(
    val point: GeoPointData,
    val accuracyMeters: Float = 0f,
    val ageMillis: Long = 0L,
    val isApproximateOnly: Boolean = false,
  ) : LocationFetchResult

  data object PermissionDenied : LocationFetchResult

  data object GpsDisabled : LocationFetchResult

  data object Unavailable : LocationFetchResult
}

sealed interface LocationSettingsCheckResult {
  data object Satisfied : LocationSettingsCheckResult

  data class ResolutionRequired(val intentSenderRequest: IntentSenderRequest) :
    LocationSettingsCheckResult

  data object Unavailable : LocationSettingsCheckResult
}

data class ScoredLocationCandidate(
  val point: GeoPointData,
  val accuracyMeters: Float,
  val ageMillis: Long,
  val providerTag: String,
  val isGpsProvider: Boolean,
  val observedAtElapsedMs: Long = SystemClock.elapsedRealtime(),
)

object LocationHelper {
  // Neutral initial camera seed before any live GPS fix arrives (Madhubani Railway Station, Bihar)
  val DEFAULT_MADHUBANI_CENTER = GeoPointData(latitude = 26.3537, longitude = 86.0717)
  const val DEFAULT_ZOOM = 13.5

  const val MAX_FRESH_FIX_AGE_MS = 25_000L
  const val MAX_CACHED_FIX_AGE_MS = 120_000L
  const val MAX_FINE_ACCURACY_METERS = 250f
  const val MAX_COARSE_ACCURACY_METERS = 1_500f

  const val GOOD_FIX_ACCURACY_METERS = 35f
  const val WEAK_FIX_ACCURACY_METERS = 60f

  private const val CRISP_FINE_ACCURACY_METERS = 15f
  private const val CRISP_COARSE_ACCURACY_METERS = 250f
  private const val CRISP_FIX_MAX_AGE_MS = 5_000L
  private const val UNKNOWN_ACCURACY_PENALTY_METERS = 180.0
  private const val HARD_LOCATION_TIMEOUT_MS = 14_000L
  private const val LIVE_SETTLE_AFTER_GOOD_FIX_MS = 2_800L
  private const val LIVE_REFINE_AFTER_COARSE_FIX_MS = 7_500L
  private const val MIN_CLUSTER_ACCURACY_FLOOR_M = 3.0
  private const val DEFAULT_CLUSTER_RADIUS_M = 40.0
  private const val MIN_CLUSTER_SAMPLES_FOR_EARLY_EXIT = 2

  val LOCATION_PERMISSIONS: Array<String> =
    arrayOf(
      Manifest.permission.ACCESS_FINE_LOCATION,
      Manifest.permission.ACCESS_COARSE_LOCATION,
    )

  fun hasFineLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
      PackageManager.PERMISSION_GRANTED

  fun hasLocationPermission(context: Context): Boolean {
    val fine = hasFineLocationPermission(context)
    val coarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    return fine || coarse
  }

  /**
   * True on Android 12+ when the user granted "Approximate" location instead of "Precise".
   */
  fun isApproximateOnly(context: Context): Boolean =
    hasLocationPermission(context) && !hasFineLocationPermission(context)

  fun isCrispAccuracy(accuracyMeters: Float?): Boolean =
    accuracyMeters != null && accuracyMeters.isFinite() && accuracyMeters > 0f && accuracyMeters <= 25f

  fun isWeakAccuracy(accuracyMeters: Float?): Boolean =
    accuracyMeters != null && accuracyMeters.isFinite() && accuracyMeters > WEAK_FIX_ACCURACY_METERS

  fun isLocationEnabled(context: Context): Boolean {
    val manager =
      context.applicationContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        ?: return false
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      return manager.isLocationEnabled
    }
    return try {
      manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
        manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
    } catch (_: Exception) {
      false
    }
  }

  /**
   * Checks whether high-accuracy location (GPS + Wi-Fi + Cell fusion / Google Location Accuracy)
   * is enabled. When disabled, returns a [LocationSettingsCheckResult.ResolutionRequired] whose
   * [IntentSenderRequest] launches the official one-tap "Turn on Location Accuracy" dialog.
   */
  suspend fun checkHighAccuracySettings(context: Context): LocationSettingsCheckResult {
    if (Build.FINGERPRINT.equals("robolectric", ignoreCase = true)) {
      return LocationSettingsCheckResult.Unavailable
    }
    val appContext = context.applicationContext
    return withTimeoutOrNull(3_000L) {
      suspendCancellableCoroutine { continuation ->
        try {
          val highAccuracyReq =
            LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1_000L).build()
          val settingsRequest =
            LocationSettingsRequest.Builder()
              .addLocationRequest(highAccuracyReq)
              .setAlwaysShow(true)
              .build()
          LocationServices.getSettingsClient(appContext)
            .checkLocationSettings(settingsRequest)
            .addOnSuccessListener {
              if (continuation.isActive) {
                continuation.resume(LocationSettingsCheckResult.Satisfied)
              }
            }
            .addOnFailureListener { ex ->
              if (!continuation.isActive) return@addOnFailureListener
              if (ex is ResolvableApiException) {
                val senderRequest = IntentSenderRequest.Builder(ex.resolution.intentSender).build()
                continuation.resume(LocationSettingsCheckResult.ResolutionRequired(senderRequest))
              } else {
                continuation.resume(LocationSettingsCheckResult.Unavailable)
              }
            }
        } catch (_: Exception) {
          if (continuation.isActive) continuation.resume(LocationSettingsCheckResult.Unavailable)
        }
      }
    } ?: LocationSettingsCheckResult.Unavailable
  }

  fun openLocationSettings(context: Context) {
    try {
      val intent =
        Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).apply {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      context.startActivity(intent)
    } catch (_: Exception) {
      // Ignore if settings activity cannot be resolved on this device
    }
  }

  fun isValidCoordinate(latitude: Double, longitude: Double): Boolean {
    if (!latitude.isFinite() || !longitude.isFinite()) return false
    if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return false
    // Reject Null Island (0, 0) uninitialized sentinel fixes
    if (abs(latitude) < 0.0001 && abs(longitude) < 0.0001) return false
    return true
  }

  fun isUsableLocation(
    ageMillis: Long,
    accuracyMeters: Float,
    maxAgeMs: Long,
    maxAccuracyMeters: Float,
  ): Boolean {
    if (ageMillis < 0L || ageMillis > maxAgeMs) return false
    if (!accuracyMeters.isFinite() || accuracyMeters <= 0f) return true
    return accuracyMeters <= maxAccuracyMeters
  }

  /**
   * Lower score is better. Combines horizontal accuracy (meters), fix age penalty (1.5m/sec),
   * and a slight preference for true GNSS satellite locks over cell-tower triangulations.
   */
  fun computeLocationScore(
    accuracyMeters: Float,
    ageMillis: Long,
    isGpsProvider: Boolean,
  ): Double {
    val effectiveAccuracy =
      if (!accuracyMeters.isFinite() || accuracyMeters <= 0f) {
        UNKNOWN_ACCURACY_PENALTY_METERS
      } else {
        accuracyMeters.toDouble()
      }
    val agePenalty = (ageMillis.coerceAtLeast(0L) / 1000.0) * 1.5
    val providerBonus = if (isGpsProvider) -4.0 else 0.0
    return effectiveAccuracy + agePenalty + providerBonus
  }

  /**
   * Guards against noisy cell-tower teleport spikes jumping >2km right after a crisp GNSS fix.
   * Allows legitimate motion if the new fix itself is fresh and high-accuracy (<= 50m).
   */
  fun isImplausibleJump(
    previousBest: ScoredLocationCandidate,
    candidate: ScoredLocationCandidate,
  ): Boolean {
    val prevAcc = previousBest.accuracyMeters
    val candAcc = candidate.accuracyMeters
    if (prevAcc <= 0f || prevAcc > 65f) return false
    val candEffectiveAcc = if (candAcc <= 0f) UNKNOWN_ACCURACY_PENALTY_METERS.toFloat() else candAcc
    if (candEffectiveAcc <= 50f) return false
    val dtMs = abs(candidate.observedAtElapsedMs - previousBest.observedAtElapsedMs)
    if (dtMs > 12_000L) return false
    val distanceKm =
      haversineKm(
        previousBest.point.latitude,
        previousBest.point.longitude,
        candidate.point.latitude,
        candidate.point.longitude,
      )
    return distanceKm > 2.0 && candEffectiveAcc > (prevAcc * 2.5f + 40f)
  }

  fun chooseBetterCandidate(
    currentBest: ScoredLocationCandidate?,
    candidate: ScoredLocationCandidate,
    maxAgeMs: Long,
    maxAccuracyMeters: Float,
  ): ScoredLocationCandidate? {
    if (!isValidCoordinate(candidate.point.latitude, candidate.point.longitude)) return currentBest
    if (!isUsableLocation(candidate.ageMillis, candidate.accuracyMeters, maxAgeMs, maxAccuracyMeters)) {
      return currentBest
    }
    if (currentBest == null) return candidate
    if (isImplausibleJump(currentBest, candidate)) return currentBest

    val currentScore =
      computeLocationScore(
        accuracyMeters = currentBest.accuracyMeters,
        ageMillis = currentBest.ageMillis,
        isGpsProvider = currentBest.isGpsProvider,
      )
    val candidateScore =
      computeLocationScore(
        accuracyMeters = candidate.accuracyMeters,
        ageMillis = candidate.ageMillis,
        isGpsProvider = candidate.isGpsProvider,
      )
    return if (candidateScore < currentScore) candidate else currentBest
  }

  /**
   * Inverse-variance weighted centroid (`w = 1 / accuracy^2`) of fresh, measured fixes clustered
   * within [maxClusterRadiusMeters] of the highest-scoring anchor. Eliminates GNSS jitter on
   * stationary phones while ignoring outliers and uncalibrated fixes.
   */
  fun weightedClusterAverage(
    candidates: List<ScoredLocationCandidate>,
    maxClusterRadiusMeters: Double = DEFAULT_CLUSTER_RADIUS_M,
  ): ScoredLocationCandidate? {
    val valid =
      candidates.filter {
        isValidCoordinate(it.point.latitude, it.point.longitude) &&
          it.accuracyMeters.isFinite() &&
          it.accuracyMeters > 0f &&
          it.ageMillis in 0L..MAX_FRESH_FIX_AGE_MS
      }
    if (valid.isEmpty()) return null
    val anchor =
      valid.minByOrNull {
        computeLocationScore(it.accuracyMeters, it.ageMillis, it.isGpsProvider)
      } ?: return null

    val cluster =
      valid.filter { cand ->
        haversineKm(
          anchor.point.latitude,
          anchor.point.longitude,
          cand.point.latitude,
          cand.point.longitude,
        ) * 1000.0 <= maxClusterRadiusMeters
      }
    if (cluster.size < 2) return anchor

    var sumWeight = 0.0
    var weightedLat = 0.0
    var weightedLon = 0.0
    var minAccuracy = Float.MAX_VALUE
    var freshestAge = Long.MAX_VALUE

    for (cand in cluster) {
      val clampedAcc = max(cand.accuracyMeters.toDouble(), MIN_CLUSTER_ACCURACY_FLOOR_M)
      val weight = 1.0 / (clampedAcc * clampedAcc)
      sumWeight += weight
      weightedLat += cand.point.latitude * weight
      weightedLon += cand.point.longitude * weight
      if (cand.accuracyMeters < minAccuracy) minAccuracy = cand.accuracyMeters
      if (cand.ageMillis < freshestAge) freshestAge = cand.ageMillis
    }
    if (sumWeight <= 0.0) return anchor

    val fusedLat = weightedLat / sumWeight
    val fusedLon = weightedLon / sumWeight
    if (!isValidCoordinate(fusedLat, fusedLon)) return anchor

    val combinedAcc = (1.0 / sqrt(sumWeight)).toFloat().coerceAtLeast(minAccuracy * 0.8f)
    return anchor.copy(
      point = GeoPointData(latitude = fusedLat, longitude = fusedLon),
      accuracyMeters = combinedAcc,
      ageMillis = freshestAge,
      providerTag = "${anchor.providerTag}_avg",
    )
  }

  private fun ageMillisOf(location: Location): Long {
    val elapsedMs =
      if (location.elapsedRealtimeNanos > 0L) {
        (SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos) / 1_000_000L
      } else {
        System.currentTimeMillis() - location.time
      }
    return elapsedMs.coerceAtLeast(0L)
  }

  private fun toCandidateIfValid(
    location: Location?,
    providerTag: String,
    maxAgeMs: Long,
    maxAccuracyMeters: Float,
  ): ScoredLocationCandidate? {
    if (location == null) return null
    if (!isValidCoordinate(location.latitude, location.longitude)) return null
    val ageMs = ageMillisOf(location)
    if (!isUsableLocation(ageMs, location.accuracy, maxAgeMs, maxAccuracyMeters)) return null
    val resolvedProvider = location.provider?.ifBlank { providerTag } ?: providerTag
    val isHighConfidence =
      resolvedProvider.equals(LocationManager.GPS_PROVIDER, ignoreCase = true) ||
        (location.accuracy.isFinite() &&
          location.accuracy in 0.1f..25f &&
          (resolvedProvider.contains("fused", ignoreCase = true) ||
            resolvedProvider.equals(providerTag, ignoreCase = true)))
    return ScoredLocationCandidate(
      point = GeoPointData(location.latitude, location.longitude),
      accuracyMeters = location.accuracy,
      ageMillis = ageMs,
      providerTag = resolvedProvider,
      isGpsProvider = isHighConfidence,
    )
  }

  fun isCrispLock(
    candidate: ScoredLocationCandidate,
    desiredAccuracyMeters: Float,
    maxAgeMs: Long = CRISP_FIX_MAX_AGE_MS,
  ): Boolean =
    candidate.accuracyMeters.isFinite() &&
      candidate.accuracyMeters > 0f &&
      candidate.accuracyMeters <= desiredAccuracyMeters &&
      candidate.ageMillis <= maxAgeMs

  @SuppressLint("MissingPermission")
  private suspend fun collectLocationInternal(
    context: Context,
    forceFresh: Boolean,
    onIntermediate: ((LocationFetchResult.Success) -> Unit)?,
  ): LocationFetchResult {
    val appContext = context.applicationContext
    if (!hasLocationPermission(appContext)) return LocationFetchResult.PermissionDenied
    if (!isLocationEnabled(appContext)) return LocationFetchResult.GpsDisabled

    val hasFine = hasFineLocationPermission(appContext)
    val approxOnly = !hasFine
    val priority =
      if (hasFine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
    val maxAccuracy = if (hasFine) MAX_FINE_ACCURACY_METERS else MAX_COARSE_ACCURACY_METERS
    val crispAccuracy = if (hasFine) CRISP_FINE_ACCURACY_METERS else CRISP_COARSE_ACCURACY_METERS

    val client = LocationServices.getFusedLocationProviderClient(appContext)
    val locationManager =
      appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    var warmCandidate: ScoredLocationCandidate? = null
    var liveBest: ScoredLocationCandidate? = null
    val liveSamples = mutableListOf<ScoredLocationCandidate>()

    // Phase 1: Warm check of native LocationManager cached fixes (used as baseline/fallback ONLY
    // unless very crisp and !forceFresh). NEVER triggers the live settle timer!
    if (locationManager != null) {
      val warmProviders = buildList {
        if (hasFine) add(LocationManager.GPS_PROVIDER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        add(LocationManager.PASSIVE_PROVIDER)
      }
      for (provider in warmProviders) {
        val lastLoc =
          try {
            locationManager.getLastKnownLocation(provider)
          } catch (_: Exception) {
            null
          }
        val candidate =
          toCandidateIfValid(
            location = lastLoc,
            providerTag = provider,
            maxAgeMs = if (forceFresh) MAX_FRESH_FIX_AGE_MS else MAX_CACHED_FIX_AGE_MS,
            maxAccuracyMeters = maxAccuracy,
          )
        if (candidate != null) {
          warmCandidate =
            chooseBetterCandidate(
              currentBest = warmCandidate,
              candidate = candidate,
              maxAgeMs = MAX_CACHED_FIX_AGE_MS,
              maxAccuracyMeters = maxAccuracy,
            )
        }
      }
    }

    val fusedWarm =
      fetchFusedLastLocation(
        client = client,
        maxAgeMs = if (forceFresh) MAX_FRESH_FIX_AGE_MS else MAX_CACHED_FIX_AGE_MS,
        maxAccuracyMeters = maxAccuracy,
      )
    if (fusedWarm != null) {
      warmCandidate =
        chooseBetterCandidate(
          currentBest = warmCandidate,
          candidate = fusedWarm,
          maxAgeMs = MAX_CACHED_FIX_AGE_MS,
          maxAccuracyMeters = maxAccuracy,
        )
    }

    // Immediate short-circuit ONLY when !forceFresh and warm fix is genuinely crisp (<5s & <=15m)
    if (!forceFresh) {
      warmCandidate?.let { crisp ->
        if (isCrispLock(crisp, crispAccuracy)) {
          return LocationFetchResult.Success(
            point = crisp.point,
            accuracyMeters = crisp.accuracyMeters,
            ageMillis = crisp.ageMillis,
            isApproximateOnly = approxOnly,
          )
        }
      }
    }

    // Emit warm fix right away in progressive Flow mode so the map snaps off default seed quickly
    // while live GNSS continues locking in the background.
    var lastEmittedAcc = Float.MAX_VALUE
    var lastEmittedPoint: GeoPointData? = null
    if (onIntermediate != null && warmCandidate != null) {
      val warm = warmCandidate
      onIntermediate(
        LocationFetchResult.Success(
          point = warm.point,
          accuracyMeters = warm.accuracyMeters,
          ageMillis = warm.ageMillis,
          isApproximateOnly = approxOnly,
        )
      )
      lastEmittedAcc = if (warm.accuracyMeters > 0f) warm.accuracyMeters else Float.MAX_VALUE
      lastEmittedPoint = warm.point
    }

    // Phase 2: Race active Fused + native LocationManager providers concurrently
    val candidatesChannel = Channel<ScoredLocationCandidate>(Channel.UNLIMITED)
    val fusedTokenSource = CancellationTokenSource()
    var fusedCallback: LocationCallback? = null
    val nativeListeners = mutableListOf<LocationListener>()
    val cleanedUp = AtomicBoolean(false)

    fun cleanupAllProviders() {
      if (!cleanedUp.compareAndSet(false, true)) return
      try {
        fusedTokenSource.cancel()
      } catch (_: Exception) {}
      fusedCallback?.let { cb ->
        try {
          client.removeLocationUpdates(cb)
        } catch (_: Exception) {}
      }
      if (locationManager != null) {
        nativeListeners.forEach { listener ->
          try {
            locationManager.removeUpdates(listener)
          } catch (_: Exception) {}
        }
      }
      candidatesChannel.close()
    }

    val startedAtElapsedMs = SystemClock.elapsedRealtime()
    try {
      withTimeoutOrNull(HARD_LOCATION_TIMEOUT_MS) {
        coroutineScope {
          // Worker A: Fused getCurrentLocation (requests fresh high-accuracy GNSS)
          launch {
            try {
              val request =
                CurrentLocationRequest.Builder()
                  .setPriority(priority)
                  .setGranularity(
                    if (hasFine) Granularity.GRANULARITY_FINE else Granularity.GRANULARITY_COARSE
                  )
                  .setMaxUpdateAgeMillis(if (forceFresh) 0L else 3_000L)
                  .setDurationMillis(11_000L)
                  .build()
              client
                .getCurrentLocation(request, fusedTokenSource.token)
                .addOnSuccessListener { loc ->
                  toCandidateIfValid(loc, "fused_current", MAX_FRESH_FIX_AGE_MS, maxAccuracy)
                    ?.let { candidatesChannel.trySend(it) }
                }
            } catch (_: Exception) {}
          }

          // Worker B: Fused continuous live updates
          val callback =
            object : LocationCallback() {
              override fun onLocationResult(result: LocationResult) {
                for (loc in result.locations) {
                  toCandidateIfValid(loc, "fused_live", MAX_FRESH_FIX_AGE_MS, maxAccuracy)
                    ?.let { candidatesChannel.trySend(it) }
                }
              }
            }
          fusedCallback = callback
          try {
            val updateReq =
              LocationRequest.Builder(priority, 500L)
                .setMinUpdateIntervalMillis(250L)
                .setMaxUpdateAgeMillis(if (forceFresh) 0L else 3_000L)
                .setWaitForAccurateLocation(hasFine)
                .build()
            client.requestLocationUpdates(updateReq, callback, Looper.getMainLooper())
          } catch (_: Exception) {}

          // Worker C: Native LocationManager providers (rescues non-GMS / rural GPS locks)
          if (locationManager != null) {
            val providersToListen = buildList {
              if (hasFine && isProviderEnabledSafe(locationManager, LocationManager.GPS_PROVIDER)) {
                add(LocationManager.GPS_PROVIDER)
              }
              if (isProviderEnabledSafe(locationManager, LocationManager.NETWORK_PROVIDER)) {
                add(LocationManager.NETWORK_PROVIDER)
              }
              if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                  isProviderEnabledSafe(locationManager, LocationManager.FUSED_PROVIDER)
              ) {
                add(LocationManager.FUSED_PROVIDER)
              }
            }
            for (provider in providersToListen) {
              val listener =
                object : LocationListener {
                  override fun onLocationChanged(location: Location) {
                    toCandidateIfValid(location, provider, MAX_FRESH_FIX_AGE_MS, maxAccuracy)
                      ?.let { candidatesChannel.trySend(it) }
                  }

                  @Deprecated("Deprecated in Java")
                  override fun onStatusChanged(p: String?, status: Int, extras: Bundle?) {}

                  override fun onProviderEnabled(p: String) {}

                  override fun onProviderDisabled(p: String) {}
                }
              nativeListeners.add(listener)
              try {
                locationManager.requestLocationUpdates(
                  provider,
                  400L,
                  0f,
                  listener,
                  Looper.getMainLooper(),
                )
              } catch (_: Exception) {}
            }
          }

          // Adaptive settle loop: NEVER started by warm cached fix!
          // Waits for actual live GNSS fixes to settle & cluster so accuracy beats initial cell fix.
          var firstLiveFixElapsedMs: Long? = null
          var firstGoodFixElapsedMs: Long? = null

          while (true) {
            val nowElapsed = SystemClock.elapsedRealtime()
            val hardRemaining = HARD_LOCATION_TIMEOUT_MS - (nowElapsed - startedAtElapsedMs)
            if (hardRemaining <= 0L) break

            val settleRemaining =
              when {
                firstGoodFixElapsedMs != null ->
                  LIVE_SETTLE_AFTER_GOOD_FIX_MS - (nowElapsed - firstGoodFixElapsedMs!!)
                firstLiveFixElapsedMs != null ->
                  LIVE_REFINE_AFTER_COARSE_FIX_MS - (nowElapsed - firstLiveFixElapsedMs!!)
                else -> hardRemaining
              }
            if (settleRemaining <= 0L) break
            val waitMs = minOf(hardRemaining, settleRemaining).coerceAtLeast(1L)

            val next =
              withTimeoutOrNull(waitMs) {
                candidatesChannel.receiveCatching().getOrNull()
              } ?: break

            val arrivalElapsed = SystemClock.elapsedRealtime()
            if (firstLiveFixElapsedMs == null) {
              firstLiveFixElapsedMs = arrivalElapsed
            }
            liveSamples.add(next)

            val updatedBest =
              chooseBetterCandidate(
                currentBest = liveBest,
                candidate = next,
                maxAgeMs = MAX_FRESH_FIX_AGE_MS,
                maxAccuracyMeters = maxAccuracy,
              )
            val bestImproved = updatedBest !== liveBest
            liveBest = updatedBest

            val current = liveBest
            if (current != null &&
              current.accuracyMeters > 0f &&
              current.accuracyMeters <= GOOD_FIX_ACCURACY_METERS &&
              firstGoodFixElapsedMs == null
            ) {
              firstGoodFixElapsedMs = arrivalElapsed
            }

            if (onIntermediate != null && current != null && bestImproved) {
              val curAcc = if (current.accuracyMeters > 0f) current.accuracyMeters else Float.MAX_VALUE
              val movedMeters =
                lastEmittedPoint?.let {
                  haversineKm(it.latitude, it.longitude, current.point.latitude, current.point.longitude) * 1000.0
                } ?: Double.MAX_VALUE
              if (curAcc + 3f < lastEmittedAcc || movedMeters >= 15.0) {
                val averagedNow = weightedClusterAverage(liveSamples) ?: current
                onIntermediate(
                  LocationFetchResult.Success(
                    point = averagedNow.point,
                    accuracyMeters = averagedNow.accuracyMeters,
                    ageMillis = averagedNow.ageMillis,
                    isApproximateOnly = approxOnly,
                  )
                )
                lastEmittedAcc = curAcc
                lastEmittedPoint = averagedNow.point
              }
            }

            // Early exit once we have a genuinely crisp live lock AND at least 2 agreeing samples
            // (or ultra-crisp <= 10m fix) so jitter is averaged out without feeling slow.
            if (current != null && isCrispLock(current, crispAccuracy)) {
              val clusterCount =
                liveSamples.count { s ->
                  s.accuracyMeters > 0f &&
                    s.accuracyMeters <= GOOD_FIX_ACCURACY_METERS &&
                    haversineKm(
                      current.point.latitude,
                      current.point.longitude,
                      s.point.latitude,
                      s.point.longitude,
                    ) * 1000.0 <= DEFAULT_CLUSTER_RADIUS_M
                }
              if (clusterCount >= MIN_CLUSTER_SAMPLES_FOR_EARLY_EXIT || current.accuracyMeters <= 10f) {
                break
              }
            }
          }
        }
      }
    } finally {
      cleanupAllProviders()
    }

    val resolved =
      weightedClusterAverage(liveSamples)
        ?: liveBest
        ?: warmCandidate
        ?: return LocationFetchResult.Unavailable

    return LocationFetchResult.Success(
      point = resolved.point,
      accuracyMeters = resolved.accuracyMeters,
      ageMillis = resolved.ageMillis,
      isApproximateOnly = approxOnly,
    )
  }

  suspend fun fetchCurrentLocationResult(
    context: Context,
    forceFresh: Boolean = false,
  ): LocationFetchResult =
    collectLocationInternal(context = context, forceFresh = forceFresh, onIntermediate = null)

  /**
   * Streams progressive location updates: emits an immediate warm/initial fix if available,
   * then upgraded GNSS fixes as satellites lock on, and finally the inverse-variance averaged
   * high-accuracy result.
   */
  fun fetchCurrentLocationFlow(
    context: Context,
    forceFresh: Boolean = false,
  ): Flow<LocationFetchResult> = callbackFlow {
    val finalResult =
      collectLocationInternal(
        context = context,
        forceFresh = forceFresh,
        onIntermediate = { intermediate -> trySend(intermediate) },
      )
    trySend(finalResult)
    close()
    awaitClose {}
  }

  @SuppressLint("MissingPermission")
  private suspend fun fetchFusedLastLocation(
    client: FusedLocationProviderClient,
    maxAgeMs: Long,
    maxAccuracyMeters: Float,
  ): ScoredLocationCandidate? {
    val lastLoc =
      withTimeoutOrNull(800L) {
        suspendCancellableCoroutine<Location?> { continuation ->
          try {
            client.lastLocation
              .addOnSuccessListener { location ->
                if (continuation.isActive) continuation.resume(location)
              }
              .addOnFailureListener {
                if (continuation.isActive) continuation.resume(null)
              }
          } catch (_: Exception) {
            if (continuation.isActive) continuation.resume(null)
          }
        }
      }
    return toCandidateIfValid(
      location = lastLoc,
      providerTag = "fused_last",
      maxAgeMs = maxAgeMs,
      maxAccuracyMeters = maxAccuracyMeters,
    )
  }

  private fun isProviderEnabledSafe(manager: LocationManager, provider: String): Boolean =
    try {
      manager.isProviderEnabled(provider)
    } catch (_: Exception) {
      false
    }

  private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a =
      sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
  }

  suspend fun fetchCurrentLocation(context: Context): GeoPointData? =
    (fetchCurrentLocationResult(context) as? LocationFetchResult.Success)?.point
}
