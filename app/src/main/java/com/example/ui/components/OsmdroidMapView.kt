package com.example.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import androidx.core.graphics.drawable.toDrawable
import androidx.core.graphics.toColorInt
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.AppLanguage
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RidePost
import com.example.data.model.RouteEstimate
import com.example.data.model.VehicleType
import com.example.domain.MatchedRide
import com.example.util.LocationHelper
import java.io.File
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline

@Composable
fun OsmdroidMapView(
  userGpsLocation: GeoPointData,
  pickupLocation: PlaceLocation?,
  dropLocation: PlaceLocation?,
  routeEstimate: RouteEstimate?,
  matchedRides: List<MatchedRide>,
  language: AppLanguage,
  recenterEventId: Int,
  mapPickModeActive: Boolean,
  onMapCenterChanged: (Double, Double) -> Unit,
  modifier: Modifier = Modifier,
  selectedRideId: String? = null,
  selectedRidePolyline: List<GeoPointData> = emptyList(),
  onRideMarkerClick: (RidePost) -> Unit = {},
  hasRealGpsFix: Boolean = false,
  userGpsAccuracyMeters: Float? = null,
  initialCenter: GeoPointData = userGpsLocation,
  trackedDriverLocation: GeoPointData? = null,
  trackedDriverVehicleType: VehicleType? = null,
  trackedDriverTitle: String? = null,
  trackedDriverSnippet: String? = null,
  intermediateStops: List<PlaceLocation> = emptyList(),
  onlineDrivers: List<com.example.data.repository.DriverPresenceDoc> = emptyList(),
  isDarkTheme: Boolean = false,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val isRobolectric = remember { Build.FINGERPRINT.equals("robolectric", ignoreCase = true) }

  if (isRobolectric) {
    Box(
      modifier =
        modifier
          .fillMaxSize()
          .background(MaterialTheme.colorScheme.surfaceVariant)
          .testTag("osmdroid_map_view")
    )
    return
  }

  val currentPickActive by rememberUpdatedState(mapPickModeActive)
  val currentCenterCallback by rememberUpdatedState(onMapCenterChanged)
  val currentUserGps by rememberUpdatedState(userGpsLocation)
  val currentInitialCenter by rememberUpdatedState(initialCenter)

  var suppressCenterUntilMs by remember { mutableLongStateOf(0L) }
  var lastEmittedCenter by remember { mutableStateOf<GeoPoint?>(null) }

  val pulseTransition = rememberInfiniteTransition(label = "gps_pulse")
  val pulseFactor by
    pulseTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 1600, easing = LinearEasing),
          repeatMode = RepeatMode.Restart,
        ),
      label = "pulse_factor",
    )

  val mapView = remember(context) {
    configureOsmdroid(context)
    MapView(context).apply {
      setTileSource(TileSourceFactory.MAPNIK)
      setMultiTouchControls(true)
      zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
      isTilesScaledToDpi = true
      minZoomLevel = 4.5
      maxZoomLevel = 19.0
      controller.setZoom(LocationHelper.DEFAULT_ZOOM)
      controller.setCenter(GeoPoint(currentInitialCenter.latitude, currentInitialCenter.longitude))
    }
  }

  DisposableEffect(mapView, lifecycleOwner) {
    fun maybeEmitCenterChange() {
      if (!currentPickActive) return
      if (SystemClock.elapsedRealtime() < suppressCenterUntilMs) return
      val center = mapView.mapCenter
      val centerGeo = GeoPoint(center.latitude, center.longitude)
      val prev = lastEmittedCenter
      if (prev != null && prev.distanceToAsDouble(centerGeo) < 12.0) return
      lastEmittedCenter = centerGeo
      currentCenterCallback(center.latitude, center.longitude)
    }

    val mapListener =
      object : MapListener {
        override fun onScroll(event: ScrollEvent?): Boolean {
          maybeEmitCenterChange()
          return false
        }

        override fun onZoom(event: ZoomEvent?): Boolean {
          maybeEmitCenterChange()
          return false
        }
      }
    mapView.addMapListener(mapListener)

    val lifecycleObserver = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> mapView.onResume()
        Lifecycle.Event.ON_PAUSE -> mapView.onPause()
        Lifecycle.Event.ON_DESTROY -> mapView.onDetach()
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

    onDispose {
      mapView.removeMapListener(mapListener)
      lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
      mapView.onPause()
      mapView.onDetach()
    }
  }

  LaunchedEffect(recenterEventId) {
    if (recenterEventId > 0) {
      suppressCenterUntilMs = SystemClock.elapsedRealtime() + 550L
      val target = GeoPoint(currentUserGps.latitude, currentUserGps.longitude)
      lastEmittedCenter = target
      mapView.controller.animateTo(target, 15.2, 450L)
    }
  }

  LaunchedEffect(mapPickModeActive) {
    if (mapPickModeActive) {
      suppressCenterUntilMs = SystemClock.elapsedRealtime() + 500L
      val target = GeoPoint(currentInitialCenter.latitude, currentInitialCenter.longitude)
      lastEmittedCenter = target
      mapView.controller.animateTo(target, 15.5, 350L)
    }
  }

  LaunchedEffect(
    routeEstimate,
    pickupLocation,
    dropLocation,
    intermediateStops,
    selectedRideId,
    selectedRidePolyline,
    trackedDriverLocation != null,
  ) {
    val points = mutableListOf<GeoPoint>()
    if (selectedRidePolyline.size >= 2) {
      selectedRidePolyline.forEach { points.add(GeoPoint(it.latitude, it.longitude)) }
    } else {
      routeEstimate?.polylinePoints?.forEach { points.add(GeoPoint(it.latitude, it.longitude)) }
      if (points.size < 2) {
        pickupLocation?.let { points.add(GeoPoint(it.latitude, it.longitude)) }
        intermediateStops.forEach { points.add(GeoPoint(it.latitude, it.longitude)) }
        dropLocation?.let { points.add(GeoPoint(it.latitude, it.longitude)) }
      }
    }
    trackedDriverLocation?.let { points.add(GeoPoint(it.latitude, it.longitude)) }
    if (points.size >= 2) {
      try {
        suppressCenterUntilMs = SystemClock.elapsedRealtime() + 550L
        val box = BoundingBox.fromGeoPointsSafe(points)
        mapView.post {
          if (mapView.isAttachedToWindow && mapView.width > 0 && mapView.height > 0) {
            try {
              mapView.zoomToBoundingBox(box, true, 120, 16.5, 450L)
            } catch (_: Exception) {
              // Ignore degenerate bounds after view layout
            }
          }
        }
      } catch (_: Exception) {
        // Ignore degenerate identical bounds
      }
    } else if (points.size == 1) {
      suppressCenterUntilMs = SystemClock.elapsedRealtime() + 500L
      mapView.controller.animateTo(points.first(), 14.5, 400L)
    }
  }

  AndroidView(
    factory = { mapView },
    update = { map ->
      map.overlayManager.tilesOverlay.setColorFilter(
        if (isDarkTheme) createDarkMapColorFilter() else null
      )
      map.overlays.clear()

      // 1. Road Polyline (dual-layer crisp casing + vibrant route stroke)
      if (routeEstimate != null && routeEstimate.polylinePoints.size >= 2) {
        val routeGeoPoints =
          routeEstimate.polylinePoints.map { GeoPoint(it.latitude, it.longitude) }
        val casingLine =
          Polyline(map).apply {
            setPoints(routeGeoPoints)
            outlinePaint.color =
              if (isDarkTheme) "#0D1B12".toColorInt() else "#FFFFFF".toColorInt()
            outlinePaint.strokeWidth = 18f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
          }
        val innerLine =
          Polyline(map).apply {
            setPoints(routeGeoPoints)
            outlinePaint.color =
              if (isDarkTheme) "#4CAF50".toColorInt() else "#1B5E20".toColorInt()
            outlinePaint.strokeWidth = 11f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
          }
        map.overlays.add(casingLine)
        map.overlays.add(innerLine)
      }

      // 1b. Selected live ride's saved route polyline (dual-layer amber/orange highlight)
      if (selectedRidePolyline.size >= 2) {
        val selectedPoints = selectedRidePolyline.map { GeoPoint(it.latitude, it.longitude) }
        val selectedCasing =
          Polyline(map).apply {
            setPoints(selectedPoints)
            outlinePaint.color =
              if (isDarkTheme) "#261200".toColorInt() else "#FFFFFF".toColorInt()
            outlinePaint.strokeWidth = 20f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
          }
        val selectedLine =
          Polyline(map).apply {
            setPoints(selectedPoints)
            outlinePaint.color = "#FF8F00".toColorInt()
            outlinePaint.strokeWidth = 12f
            outlinePaint.strokeCap = Paint.Cap.ROUND
            outlinePaint.strokeJoin = Paint.Join.ROUND
          }
        map.overlays.add(selectedCasing)
        map.overlays.add(selectedLine)
      }

      // 2. Nearby matched live ride markers (color-coded by vehicle type)
      matchedRides.take(12).forEach { matched ->
        val isSelected = matched.ride.id == selectedRideId
        val ridePinDrawable =
          createVehicleBadgeDrawable(
            context = context,
            vehicleType = matched.ride.vehicleType,
            isSelected = isSelected,
          )
        val rideMarker =
          Marker(map).apply {
            position =
              GeoPoint(
                matched.ride.pickupLocation.latitude,
                matched.ride.pickupLocation.longitude,
              )
            title = "${matched.ride.vehicleType.shortChipLabel(language)} • ₹${matched.ride.pricePerSeat}"
            snippet = "${matched.ride.displayDriverName(language)} • ${matched.ride.pickupLocation.name}"
            icon = ridePinDrawable
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
            setOnMarkerClickListener { marker, _ ->
              marker.showInfoWindow()
              onRideMarkerClick(matched.ride)
              true
            }
          }
        map.overlays.add(rideMarker)
      }

      // 2b. Live online idle drivers (within 30 km, phone-free presence markers)
      val activeRideDriverIds = matchedRides.map { it.ride.driverUserId }.toSet()
      onlineDrivers
        .filter { it.userId !in activeRideDriverIds }
        .take(20)
        .forEach { driver ->
          val pt = driver.point() ?: return@forEach
          val distKm =
            com.example.domain.RideMatcherAlgorithm.haversineKm(
              userGpsLocation.latitude,
              userGpsLocation.longitude,
              pt.latitude,
              pt.longitude,
            )
          val distText =
            if (distKm < 1.0) "${(distKm * 1000).toInt()} m"
            else "${"%.1f".format(distKm)} km"
          val marker =
            Marker(map).apply {
              position = GeoPoint(pt.latitude, pt.longitude)
              title = "${driver.resolvedVehicleType().shortChipLabel(language)} • $distText"
              snippet = "${driver.driverName} • ${driver.vehicleNumber}"
              icon =
                createVehicleBadgeDrawable(
                  context = context,
                  vehicleType = driver.resolvedVehicleType(),
                  isSelected = false,
                )
              setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
              setOnMarkerClickListener { m, _ ->
                m.showInfoWindow()
                true
              }
            }
          map.overlays.add(marker)
        }

      // 3. Rider/Driver live GPS accuracy halo + animated pulsing beacon
      if (hasRealGpsFix) {
        val gpsGeo = GeoPoint(userGpsLocation.latitude, userGpsLocation.longitude)
        val radiusMeters = (userGpsAccuracyMeters ?: 0f)
        if (radiusMeters > 0f) {
          val clampedMeters = radiusMeters.toDouble().coerceIn(15.0, 1_200.0)
          val accuracyCircle =
            Polygon(map).apply {
              points = Polygon.pointsAsCircle(gpsGeo, clampedMeters)
              fillPaint.color =
                if (isDarkTheme) "#3342A5F5".toColorInt() else "#241565C0".toColorInt()
              outlinePaint.color =
                if (isDarkTheme) "#8842A5F5".toColorInt() else "#661565C0".toColorInt()
              outlinePaint.strokeWidth = 2f
            }
          map.overlays.add(accuracyCircle)
        }

        val pulseAlpha = ((1f - pulseFactor) * 140).toInt().coerceIn(12, 160)
        val pulseRadiusMeters = 28.0 + (pulseFactor * 160.0)
        val pulseRing =
          Polygon(map).apply {
            points = Polygon.pointsAsCircle(gpsGeo, pulseRadiusMeters)
            val rgb = if (isDarkTheme) 0x42A5F5 else 0x1565C0
            fillPaint.color = (pulseAlpha / 2 shl 24) or rgb
            outlinePaint.color = (pulseAlpha shl 24) or rgb
            outlinePaint.strokeWidth = 2.5f
          }
        map.overlays.add(pulseRing)

        val gpsDrawable =
          createPinDrawable(
            context = context,
            fillColor = if (isDarkTheme) "#42A5F5".toColorInt() else "#1565C0".toColorInt(),
            strokeColor = android.graphics.Color.WHITE,
            radiusDp = 9f,
          )
        map.overlays.add(
          Marker(map).apply {
            position = gpsGeo
            title = if (language == AppLanguage.HINDI) "मेरी लोकेशन" else "My Location"
            icon = gpsDrawable
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
          }
        )
      }

      // 4. Green Pickup Marker
      if (pickupLocation != null) {
        val pickupDrawable =
          createPinDrawable(
            context = context,
            fillColor = "#1B5E20".toColorInt(),
            strokeColor = android.graphics.Color.WHITE,
            radiusDp = 12f,
          )
        map.overlays.add(
          Marker(map).apply {
            position = GeoPoint(pickupLocation.latitude, pickupLocation.longitude)
            title = pickupLocation.displayName(language)
            icon = pickupDrawable
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
          }
        )
      }

      // 4b. Numbered Amber Intermediate Stopover Markers
      intermediateStops.forEachIndexed { idx, stop ->
        val stopDrawable =
          createNumberedStopDrawable(
            context = context,
            number = idx + 1,
          )
        map.overlays.add(
          Marker(map).apply {
            position = GeoPoint(stop.latitude, stop.longitude)
            title = "${idx + 1}. ${stop.displayName(language)}"
            icon = stopDrawable
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
          }
        )
      }

      // 5. Red Drop Marker
      if (dropLocation != null) {
        val dropDrawable =
          createPinDrawable(
            context = context,
            fillColor = "#C62828".toColorInt(),
            strokeColor = android.graphics.Color.WHITE,
            radiusDp = 12f,
          )
        map.overlays.add(
          Marker(map).apply {
            position = GeoPoint(dropLocation.latitude, dropLocation.longitude)
            title = dropLocation.displayName(language)
            icon = dropDrawable
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
          }
        )
      }

      // 6. Live tracked driver marker (animated pulsing halo + highlighted vehicle badge)
      if (trackedDriverLocation != null) {
        val driverGeo = GeoPoint(trackedDriverLocation.latitude, trackedDriverLocation.longitude)
        val driverPulseAlpha = ((1f - pulseFactor) * 180).toInt().coerceIn(20, 180)
        val driverPulseMeters = 60.0 + (pulseFactor * 220.0)
        val liveHalo =
          Polygon(map).apply {
            points = Polygon.pointsAsCircle(driverGeo, driverPulseMeters)
            val rgb = 0xFF8F00
            fillPaint.color = (driverPulseAlpha / 3 shl 24) or rgb
            outlinePaint.color = (driverPulseAlpha shl 24) or rgb
            outlinePaint.strokeWidth = 3f
          }
        map.overlays.add(liveHalo)

        val liveVehicleDrawable =
          createVehicleBadgeDrawable(
            context = context,
            vehicleType = trackedDriverVehicleType ?: VehicleType.AUTO,
            isSelected = true,
          )
        map.overlays.add(
          Marker(map).apply {
            position = driverGeo
            title =
              trackedDriverTitle
                ?: if (language == AppLanguage.HINDI) "लाइव ड्राइवर" else "Live Driver"
            snippet = trackedDriverSnippet
            icon = liveVehicleDrawable
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
          }
        )
      }

      map.invalidate()
    },
    modifier = modifier.fillMaxSize().testTag("osmdroid_map_view"),
  )
}

/**
 * High-contrast desaturated slate night filter for OSM tiles — zero API keys or extra tile servers.
 */
private fun createDarkMapColorFilter(): ColorMatrixColorFilter {
  val inverse =
    ColorMatrix(
      floatArrayOf(
        -0.92f, 0f, 0f, 0f, 235f,
        0f, -0.92f, 0f, 0f, 238f,
        0f, 0f, -0.88f, 0f, 245f,
        0f, 0f, 0f, 1f, 0f,
      )
    )
  val desaturate = ColorMatrix().apply { setSaturation(0.35f) }
  inverse.postConcat(desaturate)
  return ColorMatrixColorFilter(inverse)
}

private fun configureOsmdroid(context: Context) {
  val appCtx = context.applicationContext
  val config = Configuration.getInstance()
  val basePath = File(appCtx.cacheDir, "osmdroid").apply { mkdirs() }
  val tileCache = File(basePath, "tiles").apply { mkdirs() }
  config.userAgentValue = appCtx.packageName
  config.osmdroidBasePath = basePath
  config.osmdroidTileCache = tileCache
}

private fun createPinDrawable(
  context: Context,
  fillColor: Int,
  strokeColor: Int,
  radiusDp: Float,
): Drawable {
  val density = context.resources.displayMetrics.density
  val radiusPx = radiusDp * density
  val strokePx = 2.5f * density
  val size = ((radiusPx + strokePx) * 2f).toInt().coerceAtLeast(16)
  val bitmap = createBitmap(size, size)
  val canvas = Canvas(bitmap)
  val cx = size / 2f
  val cy = size / 2f

  val strokePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = strokeColor
      style = Paint.Style.FILL
    }
  val fillPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = fillColor
      style = Paint.Style.FILL
    }

  canvas.drawCircle(cx, cy, radiusPx + strokePx, strokePaint)
  canvas.drawCircle(cx, cy, radiusPx, fillPaint)
  return bitmap.toDrawable(context.resources)
}

private fun createVehicleBadgeDrawable(
  context: Context,
  vehicleType: VehicleType,
  isSelected: Boolean,
): Drawable {
  val density = context.resources.displayMetrics.density
  val radiusPx = (if (isSelected) 16f else 13f) * density
  val strokePx = (if (isSelected) 3.5f else 2.5f) * density
  val size = ((radiusPx + strokePx) * 2f).toInt().coerceAtLeast(32)
  val bitmap = createBitmap(size, size)
  val canvas = Canvas(bitmap)
  val cx = size / 2f
  val cy = size / 2f

  val bgColor =
    if (isSelected) {
      "#E65100".toColorInt()
    } else {
      when (vehicleType) {
        VehicleType.AUTO -> "#F9A825".toColorInt()
        VehicleType.BIKE -> "#0277BD".toColorInt()
      }
    }
  val code =
    when (vehicleType) {
      VehicleType.AUTO -> "A"
      VehicleType.BIKE -> "B"
    }

  val strokePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      style = Paint.Style.FILL
    }
  val fillPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = bgColor
      style = Paint.Style.FILL
    }
  val textPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = if (vehicleType == VehicleType.AUTO && !isSelected) android.graphics.Color.BLACK else android.graphics.Color.WHITE
      textAlign = Paint.Align.CENTER
      textSize = (if (isSelected) 13f else 11f) * density
      isFakeBoldText = true
    }

  canvas.drawCircle(cx, cy, radiusPx + strokePx, strokePaint)
  canvas.drawCircle(cx, cy, radiusPx, fillPaint)
  val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
  canvas.drawText(code, cx, textY, textPaint)
  return bitmap.toDrawable(context.resources)
}

private fun createNumberedStopDrawable(
  context: Context,
  number: Int,
): Drawable {
  val density = context.resources.displayMetrics.density
  val radiusPx = 12f * density
  val strokePx = 2.5f * density
  val size = ((radiusPx + strokePx) * 2f).toInt().coerceAtLeast(28)
  val bitmap = createBitmap(size, size)
  val canvas = Canvas(bitmap)
  val cx = size / 2f
  val cy = size / 2f

  val strokePaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      style = Paint.Style.FILL
    }
  val fillPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = "#EF6C00".toColorInt()
      style = Paint.Style.FILL
    }
  val textPaint =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      textAlign = Paint.Align.CENTER
      textSize = (if (number >= 100) 8.5f else 11f) * density
      isFakeBoldText = true
    }

  canvas.drawCircle(cx, cy, radiusPx + strokePx, strokePaint)
  canvas.drawCircle(cx, cy, radiusPx, fillPaint)
  val textY = cy - (textPaint.descent() + textPaint.ascent()) / 2f
  canvas.drawText(number.toString(), cx, textY, textPaint)
  return bitmap.toDrawable(context.resources)
}
