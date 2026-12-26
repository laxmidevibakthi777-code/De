package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.RidePolylinePoint
import com.example.data.model.RidePost
import com.example.data.model.VehicleType
import com.example.domain.OffPathReason
import com.example.domain.RideMatcherAlgorithm
import com.example.domain.SmartMatchEngine
import com.example.domain.SmartMatchReason
import com.example.ui.components.SeatBookingBottomSheet
import com.example.ui.driver.DriverDashboardScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DriverRideUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NearestFallbackOffPathTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val madhubani = PlaceLocation("p_mdb", "Madhubani", "मधुबनी", latitude = 26.3537, longitude = 86.0717)
  private val benipatti = PlaceLocation("p_bnp", "Benipatti", "बेनीपट्टी", latitude = 26.4470, longitude = 85.9010)
  private val offPathNorth = PlaceLocation("p_n", "Jainagar Side", "जयनगर रोड", latitude = 26.4800, longitude = 86.1400)
  private val offPathPickup = PlaceLocation("p_op", "Kaluahi Outskirts", "कलुआही", latitude = 26.4250, longitude = 86.0900)
  private val offPathDrop = PlaceLocation("p_od", "Harlakhi Border", "हरलाखी", latitude = 26.5500, longitude = 86.0100)
  private val farAwayDelhi = PlaceLocation("p_del", "New Delhi", "नई दिल्ली", latitude = 28.6315, longitude = 77.2167)

  private fun makeRide(
    id: String,
    from: PlaceLocation,
    to: PlaceLocation,
    seats: Int = 3,
    fare: Int = 35,
  ) = RidePost(
    id = id,
    driverName = "Driver $id",
    driverVillage = "Madhubani",
    isVerified = true,
    vehicleType = VehicleType.AUTO,
    vehicleNumber = "BR32AA1234",
    pickupLocation = from,
    dropLocation = to,
    routePolylinePoints =
      listOf(
        GeoPointData(from.latitude, from.longitude),
        GeoPointData(to.latitude, to.longitude),
      ),
    departureTime = "Now",
    pricePerSeat = fare,
    totalSeats = 4,
    availableSeats = seats,
    driverPhone = "+919900000001",
  )

  @Test
  fun fallbackPicksNearestOpenDriverWithinRadiusWhenNoExactMatchExists() {
    val nearRide = makeRide("near", madhubani, benipatti, seats = 2)
    val soldOutNear = makeRide("full", madhubani, benipatti, seats = 0)
    val farRide = makeRide("far", farAwayDelhi, farAwayDelhi.copy(id = "d2", latitude = 28.70), seats = 3)
    val slightlyFarther = makeRide("mid", offPathNorth, madhubani, seats = 2)

    val result =
      RideMatcherAlgorithm.matchAndRankRidesWithFallback(
        rides = listOf(farRide, soldOutNear, slightlyFarther, nearRide),
        pickupFilter = offPathPickup,
        dropFilter = offPathDrop,
        userReferencePoint = GeoPointData(offPathPickup.latitude, offPathPickup.longitude),
      )

    assertTrue("Expected nearest fallback mode", result.isNearestFallback)
    assertFalse(result.matches.any { it.ride.id == "full" })
    assertFalse(result.matches.any { it.ride.id == "far" })
    assertEquals("mid", result.matches.first().ride.id)
    assertTrue(result.matches.first().isNearestFallback)
    assertTrue(result.matches.first().offPathDetourKm > 0.0)

    val ranked =
      SmartMatchEngine.rankRides(
        matchedRides = result.matches,
        riderPickup = offPathPickup,
        riderDrop = offPathDrop,
        riderReferencePoint = GeoPointData(offPathPickup.latitude, offPathPickup.longitude),
      )
    assertEquals(SmartMatchReason.NEAREST_FALLBACK, ranked.first().reason)
    assertNull(ranked.first().matchedSegmentLabel)
    assertTrue(ranked.first().isNearestFallback)
  }

  @Test
  fun assessBookingPathAlignmentDetectsOnPathAndAllOffPathReasons() {
    val rideDoc =
      RideDoc(
        rideId = "r1",
        userId = "drv_1",
        fromName = "Madhubani",
        fromLat = madhubani.latitude,
        fromLng = madhubani.longitude,
        toName = "Benipatti",
        toLat = benipatti.latitude,
        toLng = benipatti.longitude,
        routePolylinePoints =
          listOf(
            RidePolylinePoint(madhubani.latitude, madhubani.longitude),
            RidePolylinePoint(benipatti.latitude, benipatti.longitude),
          ),
        status = RideLifecycleStatus.ACTIVE.value,
      )

    val onPath =
      RideBookingDoc(
        bookingId = "b_on",
        rideId = "r1",
        pickupLat = madhubani.latitude,
        pickupLng = madhubani.longitude,
        dropLat = benipatti.latitude,
        dropLng = benipatti.longitude,
      )
    assertFalse(RideMatcherAlgorithm.assessBookingPathAlignment(rideDoc, onPath).isOffPath)

    val pickupOff =
      onPath.copy(
        bookingId = "b_po",
        pickupLat = offPathNorth.latitude,
        pickupLng = offPathNorth.longitude,
      )
    val pickupRes = RideMatcherAlgorithm.assessBookingPathAlignment(rideDoc, pickupOff)
    assertTrue(pickupRes.isOffPath)
    assertEquals(OffPathReason.PICKUP_OFF_PATH, pickupRes.reason)

    val dropOff =
      onPath.copy(
        bookingId = "b_do",
        dropLat = offPathDrop.latitude,
        dropLng = offPathDrop.longitude,
      )
    val dropRes = RideMatcherAlgorithm.assessBookingPathAlignment(rideDoc, dropOff)
    assertTrue(dropRes.isOffPath)
    assertEquals(OffPathReason.DROP_OFF_PATH, dropRes.reason)

    val bothOff =
      onPath.copy(
        bookingId = "b_bo",
        pickupLat = offPathPickup.latitude,
        pickupLng = offPathPickup.longitude,
        dropLat = offPathDrop.latitude,
        dropLng = offPathDrop.longitude,
      )
    val bothRes = RideMatcherAlgorithm.assessBookingPathAlignment(rideDoc, bothOff)
    assertTrue(bothRes.isOffPath)
    assertEquals(OffPathReason.BOTH_OFF_PATH, bothRes.reason)
    assertTrue(bothRes.detourKm > 5.0)

    val reverseDir =
      onPath.copy(
        bookingId = "b_rev",
        pickupLat = benipatti.latitude,
        pickupLng = benipatti.longitude,
        dropLat = madhubani.latitude,
        dropLng = madhubani.longitude,
      )
    val revRes = RideMatcherAlgorithm.assessBookingPathAlignment(rideDoc, reverseDir)
    assertTrue(revRes.isOffPath)
    assertEquals(OffPathReason.WRONG_DIRECTION, revRes.reason)
  }

  @Test
  fun bookingSheetShowsOffPathWarningWhenBookingFallbackRide() {
    val ride = makeRide("near_fb", madhubani, benipatti)
    composeTestRule.setContent {
      DesiRideTheme {
        SeatBookingBottomSheet(
          ride = ride,
          language = AppLanguage.ENGLISH,
          copy = localizedCopy(AppLanguage.ENGLISH),
          isBookingInProgress = false,
          soldOutError = null,
          isOffPathBooking = true,
          offPathDetourKm = 6.4,
          onDismiss = {},
          onConfirm = { _, _ -> },
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("booking_off_path_warning").performScrollTo().assertIsDisplayed()
  }

  @Test
  fun driverDashboardHighlightsOffPathBookingAndShowsRequestedDrop() {
    val rideDoc =
      RideDoc(
        rideId = "ride_offpath_1",
        userId = "drv_1",
        driverName = "Ramesh",
        vehicleType = VehicleType.AUTO.name,
        vehicleNumber = "BR32AA1234",
        fromName = "Madhubani",
        fromLat = madhubani.latitude,
        fromLng = madhubani.longitude,
        toName = "Benipatti",
        toLat = benipatti.latitude,
        toLng = benipatti.longitude,
        routePolylinePoints =
          listOf(
            RidePolylinePoint(madhubani.latitude, madhubani.longitude),
            RidePolylinePoint(benipatti.latitude, benipatti.longitude),
          ),
        pricePerSeat = 35,
        totalSeats = 4,
        availableSeats = 3,
        status = RideLifecycleStatus.ACTIVE.value,
      )
    val offPathBooking =
      RideBookingDoc(
        bookingId = "bkg_off_1",
        rideId = "ride_offpath_1",
        passengerName = "Suman Devi",
        passengerPhone = "+919801122334",
        pickupLat = offPathPickup.latitude,
        pickupLng = offPathPickup.longitude,
        pickupLabel = "Kaluahi Outskirts",
        dropLat = offPathDrop.latitude,
        dropLng = offPathDrop.longitude,
        dropLabel = "Harlakhi Border",
        seatsBooked = 1,
        totalFare = 35,
        status = BookingStatus.CONFIRMED.value,
      )

    composeTestRule.setContent {
      DesiRideTheme {
        DriverDashboardScreen(
          uiState =
            DriverRideUiState(
              activeRide = rideDoc,
              bookings = listOf(offPathBooking),
            ),
          driverName = "Ramesh",
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR32AA1234",
          language = AppLanguage.ENGLISH,
          copy = localizedCopy(AppLanguage.ENGLISH),
          onBackClick = {},
          onOpenPostRide = {},
          onCallPassenger = {},
          onAcceptBooking = {},
          onDeclineBooking = { _, _ -> },
          onVerifyBoardingPin = { _, _, _ -> },
          onClearPinError = {},
          onStartTrip = {},
          onCompleteTrip = {},
          onCancelRide = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("driver_dashboard_list")
      .performScrollToNode(hasTestTag("driver_off_path_badge_bkg_off_1"))
    composeTestRule.onNodeWithTag("driver_off_path_badge_bkg_off_1").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("driver_dashboard_list")
      .performScrollToNode(hasTestTag("driver_passenger_drop_label_bkg_off_1"))
    composeTestRule.onNodeWithTag("driver_passenger_drop_label_bkg_off_1").assertIsDisplayed()
  }
}
