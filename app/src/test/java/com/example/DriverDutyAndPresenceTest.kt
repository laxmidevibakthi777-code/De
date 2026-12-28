package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.DriverDutyPreferencesStore
import com.example.data.model.AppLanguage
import com.example.data.model.GeoPointData
import com.example.data.model.RideRequestDoc
import com.example.data.model.RideRequestStatus
import com.example.data.model.VehicleType
import com.example.data.repository.DriverKycApplicationDoc
import com.example.data.repository.DriverKycGateway
import com.example.data.repository.DriverKycSubmission
import com.example.data.repository.DriverPresenceDoc
import com.example.data.repository.DriverPresenceGateway
import com.example.domain.RideMatcherAlgorithm
import com.example.ui.driver.DriverDashboardScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DesiRideUiState
import com.example.ui.viewmodel.DriverRideUiState
import com.example.ui.viewmodel.DriverRideViewModel
import com.example.ui.viewmodel.DriverSubRoute
import com.example.ui.viewmodel.DriverViewModel
import com.example.util.LocationFetchResult
import com.google.firebase.Timestamp
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DriverDutyAndPresenceTest {

  @get:Rule val composeRule = createComposeRule()

  private val testDispatcher = StandardTestDispatcher()

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun approvedKyc(status: String = "approved") =
    DriverKycApplicationDoc(
      userId = "driver_u1",
      verifiedPhoneNumber = "+919800012345",
      driverName = "Mayank Kumar",
      villageName = "Madhubani",
      vehicleType = VehicleType.AUTO.name,
      vehicleNumber = "BR32AA1234",
      licenseNumber = "BR32001234",
      status = status,
    )

  private class FakeKycGateway(private val app: DriverKycApplicationDoc?) : DriverKycGateway {
    override fun observeMyKycApplication(userId: String): Flow<DriverKycApplicationDoc?> = flowOf(app)

    override fun observeAllKycApplications(): Flow<List<DriverKycApplicationDoc>> = flowOf(emptyList())

    override suspend fun submitKycApplication(submission: DriverKycSubmission): Result<Unit> = Result.success(Unit)

    override suspend fun reviewKycApplication(
      verifiedPhoneNumber: String,
      approve: Boolean,
      rejectionReason: String,
    ): Result<Unit> = Result.success(Unit)
  }

  private class FakeDutyPrefs(initial: Boolean = false) : DriverDutyPreferencesStore {
    val flow = MutableStateFlow(initial)
    var lastSaved: Boolean? = null

    override fun observeDutyOnline(userId: String): Flow<Boolean> = flow

    override suspend fun setDutyOnline(userId: String, online: Boolean) {
      lastSaved = online
      flow.value = online
    }
  }

  private class FakePresenceGateway : DriverPresenceGateway {
    var upsertCalls = 0
    var offlineCalls = 0

    override fun observeOnlineDrivers(): Flow<List<DriverPresenceDoc>> = flowOf(emptyList())

    override suspend fun ensureApprovedMarker(userId: String, verifiedPhoneNumber: String): Result<Unit> =
      Result.success(Unit)

    override suspend fun upsertPresence(
      driverKyc: DriverKycApplicationDoc,
      isOnline: Boolean,
      latitude: Double,
      longitude: Double,
      speedKmh: Double?,
    ): Result<Unit> {
      upsertCalls++
      return Result.success(Unit)
    }

    override suspend fun setOffline(
      userId: String,
      driverName: String,
      vehicleType: VehicleType,
      vehicleNumber: String,
      latitude: Double,
      longitude: Double,
    ): Result<Unit> {
      offlineCalls++
      return Result.success(Unit)
    }
  }

  @Test
  fun approvedDriverAutoRoutesDirectlyToDashboardWhilePendingStaysOnGate() = runTest {
    val approvedVm = DriverViewModel(repository = FakeKycGateway(approvedKyc("approved")))
    approvedVm.startObserving(userId = "driver_u1", isAdmin = false)
    advanceUntilIdle()
    assertEquals(DriverSubRoute.DRIVER_DASHBOARD, approvedVm.uiState.value.subRoute)

    val pendingVm = DriverViewModel(repository = FakeKycGateway(approvedKyc("pending")))
    pendingVm.startObserving(userId = "driver_u1", isAdmin = false)
    advanceUntilIdle()
    assertEquals(DriverSubRoute.GATE, pendingVm.uiState.value.subRoute)
  }

  @Test
  fun defaultIdleDispatchRadiusIs30Km() {
    assertEquals(30.0, RideMatcherAlgorithm.DEFAULT_IDLE_DISPATCH_RADIUS_KM, 0.001)
    val driverLoc = GeoPointData(26.3500, 86.0000)
    // 1 deg lon ≈ 99.6 km at lat 26.35 -> 0.271 deg ≈ 27 km, 0.335 deg ≈ 33.4 km
    val req27Km =
      RideRequestDoc(
        requestId = "req_27km",
        bookingId = "bk_27",
        passengerUserId = "rider_1",
        passengerName = "Raju",
        passengerPhone = "+919800000001",
        fromName = "East Town",
        fromLat = 26.3500,
        fromLng = 86.2710,
        toName = "Station",
        toLat = 26.3600,
        toLng = 86.3000,
        vehiclePreference = "ANY",
        seatsRequested = 1,
        estimatedFare = 120,
        status = RideRequestStatus.SEARCHING.value,
        expiresAtMs = 99_999L,
      )
    val req33Km =
      req27Km.copy(
        requestId = "req_33km",
        bookingId = "bk_33",
        fromLng = 86.3350,
      )

    val matches =
      RideMatcherAlgorithm.matchRequestsForDriver(
        requests = listOf(req27Km, req33Km),
        driverUserId = "driver_u1",
        driverLocation = driverLoc,
        activeRide = null,
        vehicleType = VehicleType.AUTO,
        nowMs = 1_000L,
      )

    assertEquals(listOf("req_27km"), matches.map { it.request.requestId })
  }

  @Test
  fun dutyTogglePersistsStateAndSyncsPresenceAndOfflineStopsBroadcast() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val prefs = FakeDutyPrefs(initial = false)
    val presence = FakePresenceGateway()
    val vm =
      DriverRideViewModel(
        repository = null,
        presenceGateway = presence,
        dutyPrefsStore = prefs,
        onlineChecker = { true },
        locationFetcher = {
          LocationFetchResult.Success(point = GeoPointData(26.35, 86.07), accuracyMeters = 12f)
        },
        clockMs = { 5_000L },
      )
    val kyc = approvedKyc()
    vm.syncApprovedDriverKyc(kyc)
    vm.setDutyOnline(context, online = true, driverKyc = kyc)
    testDispatcher.scheduler.runCurrent()

    assertTrue(vm.uiState.value.isDutyOnline)
    assertEquals(true, prefs.lastSaved)
    assertEquals(1, presence.upsertCalls)

    vm.setDutyOnline(context, online = false, driverKyc = kyc)
    testDispatcher.scheduler.runCurrent()

    assertFalse(vm.uiState.value.isDutyOnline)
    assertEquals(false, prefs.lastSaved)
    assertEquals(1, presence.offlineCalls)
  }

  @Test
  fun nearbyOnlineDriversFiltersStaleOfflineAndOutOfRangeDrivers() {
    val nowMs = 600_000L
    val freshTs = Timestamp(Date(nowMs - 60_000L))
    val staleTs = Timestamp(Date(nowMs - 10 * 60_000L))
    val state =
      DesiRideUiState(
        userGpsLocation = GeoPointData(26.3500, 86.0000),
        onlineDrivers =
          listOf(
            DriverPresenceDoc(
              userId = "d_fresh",
              driverName = "Fresh Auto",
              vehicleType = VehicleType.AUTO.name,
              vehicleNumber = "BR32AA1111",
              isOnline = true,
              latitude = 26.3500,
              longitude = 86.1000, // ~10 km
              updatedAt = freshTs,
            ),
            DriverPresenceDoc(
              userId = "d_stale",
              driverName = "Stale Auto",
              vehicleType = VehicleType.AUTO.name,
              vehicleNumber = "BR32AA2222",
              isOnline = true,
              latitude = 26.3500,
              longitude = 86.0200,
              updatedAt = staleTs,
            ),
            DriverPresenceDoc(
              userId = "d_offline",
              driverName = "Offline Auto",
              vehicleType = VehicleType.AUTO.name,
              vehicleNumber = "BR32AA3333",
              isOnline = false,
              latitude = 26.3500,
              longitude = 86.0200,
              updatedAt = freshTs,
            ),
            DriverPresenceDoc(
              userId = "d_far",
              driverName = "Far Auto",
              vehicleType = VehicleType.AUTO.name,
              vehicleNumber = "BR32AA4444",
              isOnline = true,
              latitude = 26.3500,
              longitude = 86.4000, // ~40 km
              updatedAt = freshTs,
            ),
          ),
      )

    val visible = state.nearbyOnlineDrivers(nowMs = nowMs)
    assertEquals(listOf("d_fresh"), visible.map { it.userId })
  }

  @Test
  fun dashboardRendersOfflineScreenWithGoOnlineButton() {
    var toggledTo: Boolean? = null
    val copy = localizedCopy(AppLanguage.ENGLISH)

    composeRule.setContent {
      DesiRideTheme {
        DriverDashboardScreen(
          uiState = DriverRideUiState(isDutyOnline = false, isLoadingActiveRide = false),
          driverName = "Mayank",
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR32AA1234",
          language = AppLanguage.ENGLISH,
          copy = copy,
          onBackClick = {},
          onOpenPostRide = {},
          onCallPassenger = {},
          onVerifyBoardingPin = { _, _, _ -> },
          onClearPinError = {},
          onStartTrip = {},
          onCompleteTrip = {},
          onCancelRide = {},
          onSetDutyOnline = { toggledTo = it },
        )
      }
    }

    composeRule.onNodeWithTag("driver_duty_toggle_pill").assertIsDisplayed()
    composeRule.onNodeWithTag("driver_offline_card").assertIsDisplayed()
    composeRule.onNodeWithText(copy.dutyOfflineTitle).assertIsDisplayed()
    composeRule.onNodeWithTag("driver_go_online_button").performClick()
    assertEquals(true, toggledTo)
  }

  @Test
  fun dashboardRendersOnline30KmRadarAndIncomingRequestCard() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    val req =
      RideRequestDoc(
        requestId = "req_101",
        bookingId = "bk_101",
        passengerUserId = "rider_9",
        passengerName = "Sohan",
        passengerPhone = "+919876543210",
        fromName = "Rajnagar",
        fromLat = 26.36,
        fromLng = 86.08,
        toName = "Station",
        toLat = 26.34,
        toLng = 86.07,
        vehiclePreference = "ANY",
        seatsRequested = 2,
        estimatedFare = 60,
        status = RideRequestStatus.SEARCHING.value,
        expiresAtMs = System.currentTimeMillis() + 60_000L,
      )

    composeRule.setContent {
      DesiRideTheme {
        DriverDashboardScreen(
          uiState =
            DriverRideUiState(
              isDutyOnline = true,
              isLoadingActiveRide = false,
              hasRealGpsFix = true,
              userGpsLocation = GeoPointData(26.35, 86.07),
              incomingRequests = listOf(req),
            ),
          driverName = "Mayank",
          vehicleType = VehicleType.AUTO,
          vehicleNumber = "BR32AA1234",
          language = AppLanguage.ENGLISH,
          copy = copy,
          onBackClick = {},
          onOpenPostRide = {},
          onCallPassenger = {},
          onVerifyBoardingPin = { _, _, _ -> },
          onClearPinError = {},
          onStartTrip = {},
          onCompleteTrip = {},
          onCancelRide = {},
          onSetDutyOnline = {},
          onAcceptIncomingRequest = {},
          onSkipIncomingRequest = {},
        )
      }
    }

    composeRule.onNodeWithTag("driver_duty_toggle_pill").assertIsDisplayed()
    composeRule.onNodeWithTag("driver_online_radar_strip").assertIsDisplayed()
    composeRule.onNodeWithTag("incoming_request_card_req_101").assertIsDisplayed()
    composeRule.onNodeWithText("Sohan").assertIsDisplayed()
    composeRule.onNodeWithTag("accept_request_req_101").assertIsDisplayed()
    composeRule.onNodeWithTag("skip_request_req_101").assertIsDisplayed()
  }
}
