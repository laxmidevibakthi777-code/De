package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.DriverRideUtils
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.RidePost
import com.example.data.model.UserBookingDoc
import com.example.data.model.VehicleType
import com.example.data.repository.DriverRideGateway
import com.example.data.repository.RideGateway
import com.example.domain.SmartMatchEngine
import com.example.ui.driver.DriverDashboardScreen
import com.example.ui.viewmodel.DriverRideUiState
import com.example.ui.rider.MyBookingsScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.AutoReassignNotice
import com.example.ui.viewmodel.DriverRideToastType
import com.example.ui.viewmodel.DriverRideViewModel
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AutoReassignAndTimerTest {

  @get:Rule val composeTestRule = createComposeRule()
  private val testDispatcher = StandardTestDispatcher()

  private val madhubani =
    PlaceLocation(
      id = "madhubani",
      name = "Madhubani Station",
      latitude = 26.3537,
      longitude = 86.0717,
    )
  private val rahika =
    PlaceLocation(
      id = "rahika",
      name = "Rahika Chowk",
      latitude = 26.3820,
      longitude = 86.0150,
    )
  private val benipatti =
    PlaceLocation(
      id = "benipatti",
      name = "Benipatti Chowk",
      latitude = 26.4408,
      longitude = 85.9182,
    )
  private val jhanjharpur =
    PlaceLocation(
      id = "jhanjharpur",
      name = "Jhanjharpur",
      latitude = 26.2630,
      longitude = 86.2790,
    )

  private fun routeRide(
    id: String,
    driverName: String,
    driverUserId: String,
    driverPhone: String,
    availableSeats: Int = 3,
    pricePerSeat: Int = 35,
    pickup: PlaceLocation = madhubani,
    drop: PlaceLocation = benipatti,
    stops: List<PlaceLocation> = listOf(rahika),
  ): RidePost =
    RidePost(
      id = id,
      driverName = driverName,
      driverVillage = "Madhubani",
      isVerified = true,
      vehicleType = VehicleType.AUTO,
      vehicleNumber = "BR-32 AU ${id.takeLast(4)}",
      pickupLocation = pickup,
      dropLocation = drop,
      intermediateStops = stops,
      departureTime = "Now",
      departureTimestamp = 1_000_000L,
      pricePerSeat = pricePerSeat,
      totalSeats = 4,
      availableSeats = availableSeats,
      driverPhone = driverPhone,
      driverUserId = driverUserId,
      routePolylinePoints =
        listOf(
          GeoPointData(pickup.latitude, pickup.longitude),
          GeoPointData(drop.latitude, drop.longitude),
        ),
    )

  private class FakeTimedRideGateway(initialRides: List<RidePost>) : RideGateway {
    val ridesFlow = MutableStateFlow(initialRides)
    val bookingsFlow = MutableStateFlow<List<UserBookingDoc>>(emptyList())
    var bookingCounter = 0
    var cancelCalls = 0

    override fun observeNearbyActiveRides(
      centerLat: Double,
      centerLng: Double,
      radiusMeters: Double,
    ): Flow<List<RidePost>> = ridesFlow

    override fun observeMyBookings(
      riderPhone: String,
      riderUserId: String,
    ): Flow<List<UserBookingDoc>> = bookingsFlow

    override suspend fun bookSeatTransaction(
      ride: RidePost,
      riderPhone: String,
      riderName: String,
      seatsRequested: Int,
      pickupNote: String,
      pickupLocation: PlaceLocation?,
      phoneVerifiedViaHint: Boolean?,
      dropLocation: PlaceLocation?,
      acceptDeadlineMs: Long?,
      reassignAttempt: Int,
      reassignedFromDriverName: String,
    ): Result<UserBookingDoc> {
      bookingCounter += 1
      val pin = (1000 + bookingCounter * 137 % 8999).toString()
      val booking =
        UserBookingDoc(
          bookingId = "bkg_sim_$bookingCounter",
          rideId = ride.id,
          driverUserId = ride.driverUserId,
          passengerUserId = "uid_rider_1",
          driverPhone = ride.driverPhone,
          driverName = ride.driverName,
          vehicleNumber = ride.vehicleNumber,
          vehicleType = ride.vehicleType.name,
          fromName = ride.pickupLocation.name,
          toName = ride.dropLocation.name,
          pickupLabel = pickupLocation?.name ?: ride.pickupLocation.name,
          dropLabel = dropLocation?.name ?: ride.dropLocation.name,
          pickupNote = pickupNote,
          seatsBooked = seatsRequested,
          totalFare = ride.pricePerSeat * seatsRequested,
          boardingPin = pin,
          status = BookingStatus.CONFIRMED.value,
          acceptDeadlineMs = acceptDeadlineMs ?: 0L,
          reassignAttempt = reassignAttempt,
          reassignedFromDriverName = reassignedFromDriverName,
        )
      ridesFlow.value =
        ridesFlow.value.map {
          if (it.id == ride.id) it.copy(availableSeats = (it.availableSeats - seatsRequested).coerceAtLeast(0))
          else it
        }
      bookingsFlow.value = listOf(booking) + bookingsFlow.value
      return Result.success(booking)
    }

    override suspend fun cancelSeatTransaction(
      booking: UserBookingDoc,
      riderPhone: String,
    ): Result<Unit> {
      cancelCalls += 1
      val latest = bookingsFlow.value.firstOrNull { it.bookingId == booking.bookingId }
      if (latest?.resolvedStatus() == BookingStatus.ACCEPTED) {
        return Result.failure(IllegalStateException("Already accepted"))
      }
      bookingsFlow.value =
        bookingsFlow.value.map {
          if (it.bookingId == booking.bookingId) it.copy(status = BookingStatus.CANCELLED.value) else it
        }
      ridesFlow.value =
        ridesFlow.value.map {
          if (it.id == booking.rideId) it.copy(availableSeats = (it.availableSeats + booking.seatsBooked).coerceAtMost(it.totalSeats))
          else it
        }
      return Result.success(Unit)
    }
  }

  private class FakeTimedDriverGateway(
    initialRide: RideDoc,
    initialBookings: List<RideBookingDoc>,
  ) : DriverRideGateway {
    val activeRideFlow = MutableStateFlow<RideDoc?>(initialRide)
    val bookingsFlow = MutableStateFlow(initialBookings)
    var expireCalls = 0

    override fun observeActiveDriverRide(driverUserId: String): Flow<RideDoc?> = activeRideFlow

    override fun observeRideBookings(rideId: String, driverUserId: String): Flow<List<RideBookingDoc>> =
      bookingsFlow.map { list -> list.filter { it.rideId == rideId } }

    override suspend fun publishRide(draft: com.example.data.model.PostRideDraft) =
      Result.success(activeRideFlow.value!!)

    override suspend fun updateRideStatus(rideId: String, newStatus: RideLifecycleStatus) =
      Result.success(Unit)

    override suspend fun acceptBooking(rideId: String, booking: RideBookingDoc): Result<Unit> {
      bookingsFlow.value =
        bookingsFlow.value.map {
          if (it.bookingId == booking.bookingId) it.copy(status = BookingStatus.ACCEPTED.value) else it
        }
      return Result.success(Unit)
    }

    override suspend fun declineBooking(rideId: String, booking: RideBookingDoc): Result<Unit> {
      bookingsFlow.value =
        bookingsFlow.value.map {
          if (it.bookingId == booking.bookingId) it.copy(status = BookingStatus.CANCELLED.value) else it
        }
      return Result.success(Unit)
    }

    override suspend fun expirePendingBooking(rideId: String, booking: RideBookingDoc): Result<Unit> {
      val current = bookingsFlow.value.firstOrNull { it.bookingId == booking.bookingId }
      if (current?.resolvedStatus() != BookingStatus.CONFIRMED) {
        return Result.success(Unit)
      }
      expireCalls += 1
      bookingsFlow.value =
        bookingsFlow.value.map {
          if (it.bookingId == booking.bookingId) it.copy(status = BookingStatus.CANCELLED.value) else it
        }
      activeRideFlow.value =
        activeRideFlow.value?.let { ride ->
          ride.copy(availableSeats = (ride.availableSeats + booking.seatsBooked).coerceAtMost(ride.totalSeats))
        }
      return Result.success(Unit)
    }

    override suspend fun verifyAndMarkPassengerOnboard(rideId: String, bookingId: String) =
      Result.success(Unit)

    override suspend fun completeAllOnboardBookings(rideId: String, bookings: List<RideBookingDoc>) =
      Result.success(Unit)
  }

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `selectNextBestReassignCandidate skips excluded rides and falls back to nearest driver when route matches exhausted`() {
    val exact1 = routeRide(id = "r_exact_1", driverName = "Driver A", driverUserId = "drv_1", driverPhone = "+919000000001")
    val exact2 = routeRide(id = "r_exact_2", driverName = "Driver B", driverUserId = "drv_2", driverPhone = "+919000000002", pricePerSeat = 45)
    val ownRide = routeRide(id = "r_own", driverName = "Self", driverUserId = "uid_rider_1", driverPhone = "+919000000099")
    val nearbyOffPath =
      routeRide(
        id = "r_fallback",
        driverName = "Nearest OffPath Driver",
        driverUserId = "drv_3",
        driverPhone = "+919000000003",
        pickup = madhubani,
        drop = jhanjharpur,
        stops = emptyList(),
      )

    // With exact1 excluded, exact2 should win (not ownRide, not exact1)
    val secondSelection =
      SmartMatchEngine.selectNextBestReassignCandidate(
        allActiveRides = listOf(exact1, exact2, ownRide, nearbyOffPath),
        excludedRideIds = setOf("r_exact_1"),
        riderPickup = madhubani,
        riderDrop = benipatti,
        riderReferencePoint = GeoPointData(madhubani.latitude, madhubani.longitude),
        seatsRequested = 1,
        currentUserId = "uid_rider_1",
      )
    assertNotNull(secondSelection.nextCandidate)
    assertEquals("r_exact_2", secondSelection.nextCandidate?.ride?.id)
    assertFalse(secondSelection.isFallbackMatch)

    // With exact1 & exact2 both excluded, nearest off-path driver is chosen gracefully
    val fallbackSelection =
      SmartMatchEngine.selectNextBestReassignCandidate(
        allActiveRides = listOf(exact1, exact2, ownRide, nearbyOffPath),
        excludedRideIds = setOf("r_exact_1", "r_exact_2"),
        riderPickup = madhubani,
        riderDrop = benipatti,
        riderReferencePoint = GeoPointData(madhubani.latitude, madhubani.longitude),
        seatsRequested = 1,
        currentUserId = "uid_rider_1",
      )
    assertNotNull(fallbackSelection.nextCandidate)
    assertEquals("r_fallback", fallbackSelection.nextCandidate?.ride?.id)
    assertTrue(fallbackSelection.isFallbackMatch)
  }

  @Test
  fun `DriverRideViewModel auto-expires unaccepted booking at 45s and preserves accepted bookings`() =
    runTest(testDispatcher) {
      var nowMs = 1_000_000L
      val ride =
        RideDoc(
          rideId = "ride_drv_1",
          userId = "uid_drv_1",
          driverPhone = "+919835011111",
          driverName = "Ramesh",
          vehicleType = VehicleType.AUTO.name,
          vehicleNumber = "BR-32 AU 1111",
          fromName = madhubani.name,
          toName = benipatti.name,
          totalSeats = 4,
          availableSeats = 2,
          status = RideLifecycleStatus.ACTIVE.value,
        )
      val pending =
        RideBookingDoc(
          bookingId = "bkg_pending_1",
          rideId = "ride_drv_1",
          driverUserId = "uid_drv_1",
          passengerUserId = "uid_rider_1",
          passengerName = "Sita",
          passengerPhone = "+919801122334",
          seatsBooked = 2,
          totalFare = 70,
          status = BookingStatus.CONFIRMED.value,
          acceptDeadlineMs = nowMs + DriverRideUtils.DRIVER_ACCEPT_TIMEOUT_MS,
        )
      val gateway = FakeTimedDriverGateway(ride, listOf(pending))
      val vm =
        DriverRideViewModel(
          repository = gateway,
          onlineChecker = { true },
          clockMs = { nowMs },
          autoExpireEnabled = true,
        )

      vm.startObserving("uid_drv_1", VehicleType.AUTO)
      runCurrent()

      // Advance before deadline -> still confirmed
      nowMs += 30_000L
      advanceTimeBy(30_000L)
      runCurrent()
      assertEquals(BookingStatus.CONFIRMED.value, gateway.bookingsFlow.value.first().status)
      assertEquals(0, gateway.expireCalls)

      // Reach 45s deadline -> expires automatically & restores seats
      nowMs += 15_100L
      advanceTimeBy(15_100L)
      runCurrent()
      assertEquals(1, gateway.expireCalls)
      assertEquals(BookingStatus.CANCELLED.value, gateway.bookingsFlow.value.first().status)
      assertEquals(4, gateway.activeRideFlow.value?.availableSeats)
      assertEquals(DriverRideToastType.BOOKING_TIMED_OUT, vm.uiState.value.toastType)

      // Accepted bookings are never expired
      val accepted = pending.copy(bookingId = "bkg_acc_2", status = BookingStatus.ACCEPTED.value)
      gateway.bookingsFlow.value = listOf(accepted)
      nowMs += 60_000L
      advanceTimeBy(60_000L)
      runCurrent()
      assertEquals(1, gateway.expireCalls)
      assertEquals(BookingStatus.ACCEPTED.value, gateway.bookingsFlow.value.first().status)
    }

  @Test
  fun `MainViewModel auto-reassigns to next driver on 45s timeout and handles remote decline without touching manual cancel`() =
    runTest(testDispatcher) {
      var nowMs = 5_000_000L
      val ride1 = routeRide(id = "ride_1", driverName = "First Driver", driverUserId = "drv_1", driverPhone = "+919800000001")
      val ride2 = routeRide(id = "ride_2", driverName = "Second Driver", driverUserId = "drv_2", driverPhone = "+919800000002")
      val gateway = FakeTimedRideGateway(listOf(ride1, ride2))

      val vm =
        MainViewModel(
          rideGateway = gateway,
          clockMs = { nowMs },
          autoReassignEnabled = true,
        )
      vm.selectLanguage(AppLanguage.ENGLISH)
      vm.setPlaceForTarget(com.example.data.model.SearchFieldTarget.PICKUP, madhubani)
      vm.setPlaceForTarget(com.example.data.model.SearchFieldTarget.DROP, benipatti)
      vm.startObservingLiveRides(madhubani.latitude, madhubani.longitude)
      vm.startObservingMyBookings("+919801122334", "uid_rider_1")
      runCurrent()

      var firstBooked: UserBookingDoc? = null
      vm.confirmSeatBookingAsync(
        ride = ride1,
        riderPhone = "+919801122334",
        riderName = "Sita Devi",
        seatCount = 1,
        pickupNote = "Near Gate",
        currentUserId = "uid_rider_1",
        onSuccess = { firstBooked = it },
        onError = {},
      )
      runCurrent()
      assertNotNull(firstBooked)
      assertEquals("ride_1", firstBooked?.rideId)
      assertEquals(nowMs + DriverRideUtils.DRIVER_ACCEPT_TIMEOUT_MS, firstBooked?.effectiveAcceptDeadlineMs())

      // Advance virtual time + clock past 45s -> auto-cancels ride_1 and books ride_2!
      nowMs += DriverRideUtils.DRIVER_ACCEPT_TIMEOUT_MS + 100L
      advanceTimeBy(DriverRideUtils.DRIVER_ACCEPT_TIMEOUT_MS + 100L)
      runCurrent()

      assertEquals(1, gateway.cancelCalls)
      assertEquals(2, gateway.bookingCounter)
      val notice = vm.uiState.value.autoReassignNotice as? AutoReassignNotice.Reassigned
      assertNotNull(notice)
      assertEquals("First Driver", notice?.previousDriverName)
      assertEquals("Second Driver", notice?.newDriverName)
      assertEquals(1, notice?.attemptNumber)

      val secondBooking = gateway.bookingsFlow.value.first { it.rideId == "ride_2" }
      assertEquals(BookingStatus.CONFIRMED.value, secondBooking.status)
      assertEquals("First Driver", secondBooking.reassignedFromDriverName)
      assertEquals(1, secondBooking.reassignAttempt)

      // Now simulate remote decline by Second Driver -> no 3rd driver left -> emits Exhausted
      gateway.bookingsFlow.value =
        gateway.bookingsFlow.value.map {
          if (it.bookingId == secondBooking.bookingId) it.copy(status = BookingStatus.CANCELLED.value)
          else it
        }
      runCurrent()
      val exhausted = vm.uiState.value.autoReassignNotice as? AutoReassignNotice.Exhausted
      assertNotNull(exhausted)
      assertEquals("Second Driver", exhausted?.previousDriverName)
      assertFalse(exhausted?.reasonExhaustedAttempts ?: true)

      // Manual rider cancel must NOT trigger auto-reassign even when a 3rd ride exists
      val ride3 = routeRide(id = "ride_3", driverName = "Third Driver", driverUserId = "drv_3", driverPhone = "+919800000003")
      val ride4 = routeRide(id = "ride_4", driverName = "Fourth Driver", driverUserId = "drv_4", driverPhone = "+919800000004")
      gateway.ridesFlow.value = listOf(ride3, ride4)
      runCurrent()
      var thirdBooked: UserBookingDoc? = null
      vm.confirmSeatBookingAsync(
        ride = ride3,
        riderPhone = "+919801122334",
        riderName = "Sita Devi",
        seatCount = 1,
        pickupNote = "",
        currentUserId = "uid_rider_1",
        onSuccess = { thirdBooked = it },
        onError = {},
      )
      runCurrent()
      val countBeforeManualCancel = gateway.bookingCounter
      vm.cancelBookingAsync(
        booking = thirdBooked!!,
        riderPhone = "+919801122334",
        onSuccess = {},
        onError = {},
      )
      runCurrent()
      assertEquals(countBeforeManualCancel, gateway.bookingCounter)
      assertNull(vm.uiState.value.autoReassignNotice)
    }

  @Test
  fun `countdown timer renders on DriverDashboardScreen`() {
    val deadline = System.currentTimeMillis() + 30_000L
    val driverBooking =
      RideBookingDoc(
        bookingId = "bkg_drv_ui",
        rideId = "ride_ui_1",
        driverUserId = "uid_drv",
        passengerUserId = "uid_rider",
        passengerName = "Mohan Kumar",
        passengerPhone = "+919801122334",
        seatsBooked = 1,
        totalFare = 40,
        boardingPin = "4242",
        status = BookingStatus.CONFIRMED.value,
        acceptDeadlineMs = deadline,
      )
    val activeRide =
      RideDoc(
        rideId = "ride_ui_1",
        userId = "uid_drv",
        driverPhone = "+919835012345",
        driverName = "Ramesh",
        vehicleType = VehicleType.AUTO.name,
        vehicleNumber = "BR-32 PA 4108",
        fromName = madhubani.name,
        toName = benipatti.name,
        totalSeats = 4,
        availableSeats = 3,
        status = RideLifecycleStatus.ACTIVE.value,
      )

    composeTestRule.setContent {
      DesiRideTheme {
        DriverDashboardScreen(
          uiState =
            DriverRideUiState(
              activeRide = activeRide,
              bookings = listOf(driverBooking),
            ),
          driverName = "Ramesh",
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR-32 PA 4108",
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
      .performScrollToNode(hasTestTag("driver_accept_countdown_bkg_drv_ui"))
    composeTestRule.onNodeWithTag("driver_accept_countdown_bkg_drv_ui").assertIsDisplayed()
  }

  @Test
  fun `countdown timer and auto-reassign banner render on MyBookingsScreen`() {
    val deadline = System.currentTimeMillis() + 30_000L
    val riderBooking =
      UserBookingDoc(
        bookingId = "bkg_rider_ui",
        rideId = "ride_ui_2",
        driverUserId = "uid_drv_2",
        passengerUserId = "uid_rider",
        driverPhone = "+919835099999",
        driverName = "Suresh",
        vehicleNumber = "BR-32 PA 9999",
        vehicleType = VehicleType.AUTO.name,
        fromName = madhubani.name,
        toName = benipatti.name,
        seatsBooked = 1,
        totalFare = 40,
        boardingPin = "8891",
        status = BookingStatus.CONFIRMED.value,
        acceptDeadlineMs = deadline,
        reassignAttempt = 1,
        reassignedFromDriverName = "Ramesh",
      )

    composeTestRule.setContent {
      DesiRideTheme {
        MyBookingsScreen(
          bookings = listOf(riderBooking),
          isLoading = false,
          cancellingBookingId = null,
          language = AppLanguage.ENGLISH,
          copy = localizedCopy(AppLanguage.ENGLISH),
          onToggleLanguage = {},
          onCallDriver = {},
          onCancelBooking = {},
          onFindRideClick = {},
          isAutoReassigning = false,
          autoReassignNotice =
            AutoReassignNotice.Reassigned(
              previousDriverName = "Ramesh",
              newDriverName = "Suresh",
              boardingPin = "8891",
              isFallbackMatch = false,
              attemptNumber = 1,
            ),
          onDismissAutoReassignNotice = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("auto_reassign_status_banner").assertIsDisplayed()
    composeTestRule
      .onNodeWithText(localizedCopy(AppLanguage.ENGLISH).autoReassignedBannerTitle)
      .assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("my_bookings_list")
      .performScrollToNode(hasTestTag("booking_reassigned_from_bkg_rider_ui"))
    composeTestRule.onNodeWithTag("booking_reassigned_from_bkg_rider_ui").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("my_bookings_list")
      .performScrollToNode(hasTestTag("rider_accept_countdown_bkg_rider_ui"))
    composeTestRule.onNodeWithTag("rider_accept_countdown_bkg_rider_ui").assertIsDisplayed()
  }
}
