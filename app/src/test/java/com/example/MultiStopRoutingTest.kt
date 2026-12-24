package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.data.model.AppLanguage
import com.example.data.model.DriverRideUtils
import com.example.data.model.GeoPointData
import com.example.data.model.PlaceLocation
import com.example.data.model.RouteEstimate
import com.example.data.model.SearchFieldTarget
import com.example.data.model.VehicleType
import com.example.data.remote.GeocodingGateway
import com.example.data.remote.OsrmRoutingService
import com.example.data.remote.RoutingGateway
import com.example.ui.components.SearchBarsCard
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DriverRideViewModel
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class MultiStopRoutingTest {

  @get:Rule val composeTestRule = createComposeRule()

  private val testDispatcher = StandardTestDispatcher()

  private val pickup = PlaceLocation("p1", "Madhubani", "मधुबनी", latitude = 26.3537, longitude = 86.0717)
  private val stopA = PlaceLocation("s1", "Jhanjharpur", "झंझारपुर", latitude = 26.2650, longitude = 86.2780)
  private val stopB = PlaceLocation("s2", "Sakri", "सकरी", latitude = 26.2080, longitude = 86.0750)
  private val stopC = PlaceLocation("s3", "Pandaul", "पंडौल", latitude = 26.2750, longitude = 86.0720)
  private val stopD = PlaceLocation("s4", "Benipatti", "बेनीपट्टी", latitude = 26.4400, longitude = 85.9020)
  private val drop = PlaceLocation("d1", "Darbhanga", "दरभंगा", latitude = 26.1542, longitude = 85.8918)

  private val fakeGeocoding =
    object : GeocodingGateway {
      override suspend fun searchIndiaPlaces(
        query: String,
        biasLat: Double,
        biasLon: Double,
      ): List<PlaceLocation> = listOf(pickup, stopA, stopB, stopC, stopD, drop)

      override suspend fun reverseGeocode(latitude: Double, longitude: Double): PlaceLocation = stopA
    }

  private class RecordingRoutingGateway : RoutingGateway {
    val recordedStops = mutableListOf<List<PlaceLocation>>()

    override suspend fun fetchDrivingRoute(
      pickup: PlaceLocation,
      drop: PlaceLocation,
    ): RouteEstimate = OsrmRoutingService.buildOfflineFallbackEstimate(pickup, drop)

    override suspend fun fetchDrivingRoute(
      pickup: PlaceLocation,
      drop: PlaceLocation,
      intermediateStops: List<PlaceLocation>,
    ): RouteEstimate {
      recordedStops.add(intermediateStops)
      return OsrmRoutingService.buildOfflineFallbackEstimate(pickup, drop, intermediateStops)
    }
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
  fun offlineFallback_multiStop_increasesDistanceDurationAndStopCount() {
    val direct = OsrmRoutingService.buildOfflineFallbackEstimate(pickup, drop, emptyList())
    val twoStops = OsrmRoutingService.buildOfflineFallbackEstimate(pickup, drop, listOf(stopA, stopB))
    val fourStops =
      OsrmRoutingService.buildOfflineFallbackEstimate(
        pickup,
        drop,
        listOf(stopA, stopB, stopC, stopD),
      )

    assertEquals(2, direct.polylinePoints.size)
    assertEquals(0, direct.stopCount)

    assertEquals(4, twoStops.polylinePoints.size)
    assertEquals(2, twoStops.stopCount)
    assertTrue(twoStops.distanceKm > direct.distanceKm)
    assertTrue(twoStops.durationMinutes > direct.durationMinutes)

    assertEquals(6, fourStops.polylinePoints.size)
    assertEquals(4, fourStops.stopCount)
    assertTrue(fourStops.distanceKm > twoStops.distanceKm)
    assertTrue(fourStops.durationMinutes > twoStops.durationMinutes)
  }

  @Test
  fun fareCalculation_addsIncrementalStopoverFeePerStop() {
    val distanceKm = 20.0
    val baseRiderFare = VehicleType.E_RICKSHAW.estimateFareRupees(distanceKm, stopCount = 0)
    val threeStopRiderFare = VehicleType.E_RICKSHAW.estimateFareRupees(distanceKm, stopCount = 3)
    assertEquals(baseRiderFare + 3 * VehicleType.STOPOVER_FEE_RUPEES, threeStopRiderFare)

    val baseDriverFare = DriverRideUtils.suggestedPerSeatFare(VehicleType.AUTO, distanceKm, stopCount = 0)
    val twoStopDriverFare = DriverRideUtils.suggestedPerSeatFare(VehicleType.AUTO, distanceKm, stopCount = 2)
    assertEquals(baseDriverFare + 2 * VehicleType.STOPOVER_FEE_RUPEES, twoStopDriverFare)

    val estimate =
      RouteEstimate(
        polylinePoints = listOf(GeoPointData(26.35, 86.07), GeoPointData(26.15, 85.89)),
        distanceKm = distanceKm,
        durationMinutes = 40,
        stopCount = 3,
      )
    assertEquals(15, estimate.stopoverFeeRupees())
    assertEquals(threeStopRiderFare, estimate.fareFor(VehicleType.E_RICKSHAW))
  }

  @Test
  fun mainViewModel_supportsUnlimitedStopsEditReorderRemoveSwapAndClear() =
    runTest(testDispatcher) {
      val routing = RecordingRoutingGateway()
      val vm =
        MainViewModel(
          rideGateway = TestRideGateway(),
          geocodingGateway = fakeGeocoding,
          routingGateway = routing,
          searchDebounceMs = 0L,
        )

      vm.setPickupLocation(pickup)
      vm.setDropLocation(drop)
      advanceUntilIdle()
      assertEquals(0, vm.uiState.value.routeEstimate?.stopCount)

      // Add 4 intermediate stops (unlimited)
      listOf(stopA, stopB, stopC, stopD).forEach { stop ->
        vm.openAddStopSearch()
        assertEquals(SearchFieldTarget.VIA_STOP, vm.uiState.value.searchSheetTarget)
        vm.selectSearchPlace(stop)
      }
      advanceUntilIdle()
      assertEquals(listOf(stopA, stopB, stopC, stopD), vm.uiState.value.intermediateStops)
      assertEquals(4, vm.uiState.value.routeEstimate?.stopCount)

      // Reorder: move stopB (index 1) to index 0
      vm.moveIntermediateStop(1, 0)
      advanceUntilIdle()
      assertEquals(listOf(stopB, stopA, stopC, stopD), vm.uiState.value.intermediateStops)

      // Swap pickup/drop reverses intermediate stop order
      vm.swapLocations()
      advanceUntilIdle()
      assertEquals(drop, vm.uiState.value.pickupLocation)
      assertEquals(pickup, vm.uiState.value.dropLocation)
      assertEquals(listOf(stopD, stopC, stopA, stopB), vm.uiState.value.intermediateStops)

      // Edit index 1
      vm.openEditStopSearch(1)
      vm.selectSearchPlace(stopB)
      advanceUntilIdle()
      assertEquals(stopB, vm.uiState.value.intermediateStops[1])

      // Remove index 0
      vm.removeIntermediateStop(0)
      advanceUntilIdle()
      assertEquals(3, vm.uiState.value.intermediateStops.size)
      assertEquals(3, vm.uiState.value.routeEstimate?.stopCount)

      // Clear clears stops too
      vm.clearFilters()
      advanceUntilIdle()
      assertTrue(vm.uiState.value.intermediateStops.isEmpty())
      assertEquals(null, vm.uiState.value.routeEstimate)
    }

  @Test
  fun driverRideViewModel_recalculatesFareWithStopovers_andRespectsManualOverride() =
    runTest(testDispatcher) {
      val routing = RecordingRoutingGateway()
      val vm =
        DriverRideViewModel(
          repository = null,
          geocodingService = fakeGeocoding,
          routingService = routing,
        )

      vm.openSearch(SearchFieldTarget.PICKUP)
      vm.selectPlace(pickup, VehicleType.E_RICKSHAW)
      vm.openSearch(SearchFieldTarget.DROP)
      vm.selectPlace(drop, VehicleType.E_RICKSHAW)
      advanceUntilIdle()

      val directFare = vm.uiState.value.parsedPricePerSeat
      assertTrue(directFare >= 10)

      vm.openAddStopSearch()
      vm.selectPlace(stopA, VehicleType.E_RICKSHAW)
      advanceUntilIdle()

      val oneStopFare = vm.uiState.value.parsedPricePerSeat
      assertTrue("Expected fare to increase with stopover", oneStopFare > directFare)
      assertEquals(1, vm.uiState.value.routeEstimate?.stopCount)

      // Manual fare override should stay intact when adding another stop
      vm.onFareInputChanged("199")
      vm.openAddStopSearch()
      vm.selectPlace(stopB, VehicleType.E_RICKSHAW)
      advanceUntilIdle()
      assertEquals(199, vm.uiState.value.parsedPricePerSeat)
      assertEquals(2, vm.uiState.value.routeEstimate?.stopCount)

      // Applying suggested fare re-syncs to updated stopover calculation
      vm.applySuggestedFare(VehicleType.E_RICKSHAW)
      val expectedSuggested =
        DriverRideUtils.suggestedPerSeatFare(
          VehicleType.E_RICKSHAW,
          vm.uiState.value.routeEstimate!!.distanceKm,
          stopCount = 2,
        )
      assertEquals(expectedSuggested, vm.uiState.value.parsedPricePerSeat)
    }

  @Test
  fun searchBarsCard_rendersUnlimitedStopsAndTriggersActions() {
    var addClicked = false
    var removedIndex = -1
    var movedPair: Pair<Int, Int>? = null
    val stops = listOf(stopA, stopB, stopC)

    composeTestRule.setContent {
      DesiRideTheme {
        SearchBarsCard(
          pickupLocation = pickup,
          dropLocation = drop,
          intermediateStops = stops,
          language = AppLanguage.ENGLISH,
          copy = localizedCopy(AppLanguage.ENGLISH),
          onOpenPickupSearch = {},
          onOpenDropSearch = {},
          onSwapLocations = {},
          onClearFilters = {},
          onAddStopClick = { addClicked = true },
          onRemoveStopClick = { removedIndex = it },
          onMoveStopClick = { from, to -> movedPair = from to to },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("add_stop_button").assertIsDisplayed().performClick()
    assertTrue(addClicked)

    composeTestRule.onNodeWithText("Jhanjharpur").assertIsDisplayed()
    composeTestRule.onNodeWithText("Sakri").assertIsDisplayed()
    composeTestRule.onNodeWithText("Pandaul").assertIsDisplayed()

    composeTestRule.onNodeWithTag("move_stop_up_1").performClick()
    assertEquals(1 to 0, movedPair)

    composeTestRule.onNodeWithTag("remove_stop_button_2").performClick()
    assertEquals(2, removedIndex)
  }
}
