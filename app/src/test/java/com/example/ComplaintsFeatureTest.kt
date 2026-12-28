package com.example

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppLanguage
import com.example.data.model.BookingStatus
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintDoc
import com.example.data.model.ComplaintDraft
import com.example.data.model.ComplaintSeverity
import com.example.data.model.ComplaintStatus
import com.example.data.model.ComplaintTargetType
import com.example.data.model.ComplaintValidation
import com.example.data.model.GeoPointData
import com.example.data.model.PostRideDraft
import com.example.data.model.RideBookingDoc
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.model.UserBookingDoc
import com.example.data.model.VehicleType
import com.example.data.repository.AdminPortalGateway
import com.example.data.repository.AdminUserDoc
import com.example.data.repository.ComplaintGateway
import com.example.data.repository.DriverKycRepository
import com.example.data.repository.DriverRideGateway
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.ComplaintsScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.AdminComplaintFilter
import com.example.ui.viewmodel.AdminPortalTab
import com.example.ui.viewmodel.AdminPortalUiState
import com.example.ui.viewmodel.AdminPortalViewModel
import com.example.ui.viewmodel.ComplaintSheetTab
import com.example.ui.viewmodel.ComplaintViewModel
import com.example.ui.viewmodel.DriverUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class ComplaintsFeatureTest {

  @get:Rule val composeTestRule = createComposeRule()
  private val testDispatcher = StandardTestDispatcher()

  private class FakeComplaintGateway(
    initialComplaints: List<ComplaintDoc> = emptyList(),
  ) : ComplaintGateway {
    val complaintsFlow = MutableStateFlow(initialComplaints)
    var lastSubmittedDraft: ComplaintDraft? = null
    var lastStatusUpdate: Triple<String, ComplaintStatus, String>? = null

    override fun observeMyComplaints(userId: String): Flow<List<ComplaintDoc>> =
      complaintsFlow.map { list -> list.filter { it.reporterUserId == userId } }

    override fun observeAllComplaints(): Flow<List<ComplaintDoc>> = complaintsFlow

    override suspend fun submitComplaint(draft: ComplaintDraft): Result<ComplaintDoc> {
      lastSubmittedDraft = draft
      val saved =
        ComplaintDoc(
          complaintId = "cmp_test_${complaintsFlow.value.size + 1}",
          reporterUserId = if (draft.reporterRole == "driver") "driver_uid" else "rider_uid",
          reporterRole = draft.reporterRole,
          reporterName = draft.reporterName,
          reporterPhone = draft.reporterPhone,
          targetType = draft.targetType.value,
          rideId = draft.rideId,
          bookingId = draft.bookingId,
          rideSummary = draft.rideSummary,
          rideStatusSnapshot = draft.rideStatusSnapshot,
          vehicleNumber = draft.vehicleNumber,
          againstUserId = draft.againstUserId,
          againstName = draft.againstName,
          againstPhone = draft.againstPhone,
          againstRole = draft.againstRole,
          category = draft.category.value,
          severity = draft.severity.value,
          description = draft.description,
          incidentLat = draft.incidentLat,
          incidentLng = draft.incidentLng,
          incidentTimeMs = draft.incidentTimeMs,
          status = ComplaintStatus.OPEN.value,
        )
      complaintsFlow.value = listOf(saved) + complaintsFlow.value
      return Result.success(saved)
    }

    override suspend fun updateComplaintStatus(
      complaintId: String,
      newStatus: ComplaintStatus,
      adminNote: String,
    ): Result<Unit> {
      lastStatusUpdate = Triple(complaintId, newStatus, adminNote)
      complaintsFlow.value =
        complaintsFlow.value.map { c ->
          if (c.complaintId == complaintId) {
            c.copy(status = newStatus.value, adminNote = adminNote, reviewedBy = DriverKycRepository.ADMIN_EMAIL)
          } else {
            c
          }
        }
      return Result.success(Unit)
    }
  }

  private class FakeDriverRideHistoryGateway(
    private val historyRides: List<RideDoc> = emptyList(),
    private val bookingsByRide: Map<String, List<RideBookingDoc>> = emptyMap(),
  ) : DriverRideGateway {
    override fun observeActiveDriverRide(driverUserId: String): Flow<RideDoc?> = emptyFlow()

    override fun observeDriverRideHistory(driverUserId: String): Flow<List<RideDoc>> =
      MutableStateFlow(historyRides)

    override fun observeRideBookings(rideId: String, driverUserId: String): Flow<List<RideBookingDoc>> =
      emptyFlow()

    override suspend fun fetchRideBookingsOnce(
      rideId: String,
      driverUserId: String,
    ): List<RideBookingDoc> = bookingsByRide[rideId].orEmpty()

    override suspend fun publishRide(draft: PostRideDraft): Result<RideDoc> = Result.failure(UnsupportedOperationException())
    override suspend fun updateRideStatus(rideId: String, newStatus: RideLifecycleStatus): Result<Unit> = Result.success(Unit)
    override suspend fun acceptBooking(rideId: String, booking: RideBookingDoc): Result<Unit> = Result.success(Unit)
    override suspend fun declineBooking(rideId: String, booking: RideBookingDoc): Result<Unit> = Result.success(Unit)
    override suspend fun verifyAndMarkPassengerOnboard(rideId: String, bookingId: String): Result<Unit> = Result.success(Unit)
    override suspend fun completeAllOnboardBookings(rideId: String, bookings: List<RideBookingDoc>): Result<Unit> = Result.success(Unit)
  }

  private class FakeAdminGateway : AdminPortalGateway {
    override fun observeAllUsers(): Flow<List<AdminUserDoc>> = MutableStateFlow(emptyList())
    override fun observeAllRides(): Flow<List<RideDoc>> = MutableStateFlow(emptyList())
    override suspend fun updateUserRoleAndStatus(verifiedPhoneNumber: String, role: String, driverStatus: String) = Result.success(Unit)
    override suspend fun setUserBlocked(verifiedPhoneNumber: String, targetUserId: String, blocked: Boolean, reason: String) = Result.success(Unit)
    override suspend fun updateRideStatus(rideId: String, newStatus: RideLifecycleStatus) = Result.success(Unit)
  }

  @Test
  fun validationRules_enforceDescriptionPhoneAndRideId() {
    assertEquals("TOO_SHORT", ComplaintValidation.validateDescription("Too short"))
    assertNull(ComplaintValidation.validateDescription("Driver fought with me near chowk."))
    assertEquals("TOO_LONG", ComplaintValidation.validateDescription("x".repeat(1001)))

    assertTrue(ComplaintValidation.isValidPhone("+919835012345"))
    assertFalse(ComplaintValidation.isValidPhone("9835012345"))

    assertTrue(ComplaintValidation.isValidRideId("ride_mdbn_001"))
    assertFalse(ComplaintValidation.isValidRideId("a"))
  }

  @Test
  fun viewModel_riderBuildsLiveAndPreviousRidesBlocksShortInputAndSubmits() = runTest(testDispatcher) {
    Dispatchers.setMain(testDispatcher)
    try {
      val context = ApplicationProvider.getApplicationContext<android.content.Context>()
      val complaintGateway = FakeComplaintGateway()
      val vm = ComplaintViewModel(complaintRepository = complaintGateway, onlineChecker = { true })

      val liveBooking =
        UserBookingDoc(
          bookingId = "bkg_live_1",
          rideId = "ride_live_1",
          driverUserId = "drv_1",
          driverPhone = "+919800011111",
          driverName = "Ramesh Auto",
          vehicleNumber = "BR-32 AU 1234",
          vehicleType = VehicleType.AUTO.name,
          fromName = "Madhubani Station",
          toName = "Rahika Chowk",
          status = BookingStatus.ONBOARD.value,
        )
      val pastBooking =
        UserBookingDoc(
          bookingId = "bkg_past_1",
          rideId = "ride_past_1",
          driverUserId = "drv_2",
          driverPhone = "+919800022222",
          driverName = "Suresh Bike",
          vehicleNumber = "BR-32 BK 4321",
          vehicleType = VehicleType.BIKE.name,
          fromName = "Benipatti",
          toName = "Town Hall",
          status = BookingStatus.COMPLETED.value,
        )

      vm.startObservingMyComplaints("rider_uid")
      vm.openComplaints(
        reporterRole = "rider",
        riderBookings = listOf(pastBooking, liveBooking),
        driverActiveRide = null,
        driverActiveBookings = emptyList(),
        driverUserId = "",
      )

      val opened = vm.uiState.value
      assertTrue(opened.isVisible)
      assertEquals(2, opened.rideOptions.size)
      // Current ride is prioritized and auto-selected first
      assertEquals("bkg_bkg_live_1", opened.selectedOptionKey)
      assertEquals(ComplaintTargetType.CURRENT_RIDE, opened.selectedRideOption?.targetType)
      assertEquals(ComplaintSeverity.URGENT, opened.selectedSeverity)

      // Short description triggers validation error and does not submit
      vm.onDescriptionChanged("fight")
      vm.submitComplaint(
        context = context,
        reporterName = "Sita Devi",
        reporterPhone = "+919811122233",
        userGpsLocation = GeoPointData(26.3537, 86.0717),
        hasRealGpsFix = true,
      )
      advanceUntilIdle()
      assertTrue(vm.uiState.value.hasAttemptedSubmit)
      assertNull(complaintGateway.lastSubmittedDraft)

      // Switch to previous ride + valid description + submit
      vm.selectRideOption("bkg_bkg_past_1", "", null, emptyList())
      vm.selectCategory(ComplaintCategory.OVERCHARGING_FARE)
      assertEquals(ComplaintSeverity.NORMAL, vm.uiState.value.selectedSeverity)

      vm.selectCategory(ComplaintCategory.FIGHT_ASSAULT)
      assertEquals(ComplaintSeverity.URGENT, vm.uiState.value.selectedSeverity)

      vm.onDescriptionChanged("Driver argued aggressively over extra fare and threatened me.")
      vm.submitComplaint(
        context = context,
        reporterName = "Sita Devi",
        reporterPhone = "+919811122233",
        userGpsLocation = GeoPointData(26.3537, 86.0717),
        hasRealGpsFix = true,
      )
      advanceUntilIdle()

      val draft = complaintGateway.lastSubmittedDraft!!
      assertEquals(ComplaintTargetType.PREVIOUS_RIDE, draft.targetType)
      assertEquals("ride_past_1", draft.rideId)
      assertEquals("drv_2", draft.againstUserId)
      assertEquals(26.3537, draft.incidentLat ?: 0.0, 0.0001)

      val after = vm.uiState.value
      assertEquals(ComplaintSheetTab.HISTORY, after.activeTab)
      assertEquals("cmp_test_1", after.lastSubmittedTicketId)
      assertEquals(1, after.myComplaints.size)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun viewModel_driverPreselectsPassengerOnCurrentAndLoadsParticipantsOnPreviousRide() = runTest(testDispatcher) {
    Dispatchers.setMain(testDispatcher)
    try {
      val complaintGateway = FakeComplaintGateway()
      val pastRide =
        RideDoc(
          rideId = "ride_past_drv",
          userId = "driver_uid",
          fromName = "Jhanjharpur",
          toName = "Madhubani",
          vehicleNumber = "BR-32 ER 9911",
          status = RideLifecycleStatus.COMPLETED.value,
        )
      val activeRide =
        RideDoc(
          rideId = "ride_live_drv",
          userId = "driver_uid",
          fromName = "Madhubani Station",
          toName = "Rahika",
          vehicleNumber = "BR-32 ER 9911",
          status = RideLifecycleStatus.IN_PROGRESS.value,
        )
      val liveBooking =
        RideBookingDoc(
          bookingId = "bkg_onboard",
          rideId = "ride_live_drv",
          driverUserId = "driver_uid",
          passengerUserId = "pax_1",
          passengerName = "Mohan Kumar",
          passengerPhone = "+919822233344",
          status = BookingStatus.ONBOARD.value,
        )
      val pastBooking =
        RideBookingDoc(
          bookingId = "bkg_old_pax",
          rideId = "ride_past_drv",
          driverUserId = "driver_uid",
          passengerUserId = "pax_2",
          passengerName = "Raju Yadav",
          passengerPhone = "+919833344455",
          status = BookingStatus.COMPLETED.value,
        )
      val rideGateway =
        FakeDriverRideHistoryGateway(
          historyRides = listOf(pastRide, activeRide),
          bookingsByRide = mapOf("ride_past_drv" to listOf(pastBooking)),
        )

      val vm = ComplaintViewModel(complaintGateway, rideGateway, onlineChecker = { true })
      vm.startObservingDriverHistory("driver_uid")
      advanceUntilIdle()

      vm.openComplaints(
        reporterRole = "driver",
        riderBookings = emptyList(),
        driverActiveRide = activeRide,
        driverActiveBookings = listOf(liveBooking),
        driverUserId = "driver_uid",
        preselectRideId = "ride_live_drv",
        preselectAgainstUserId = "pax_1",
      )
      advanceUntilIdle()

      assertEquals(2, vm.uiState.value.rideOptions.size)
      assertEquals("pax_1", vm.uiState.value.selectedParticipantUserId)

      // Switch to previous driver ride -> fetches past passengers lazily
      vm.selectRideOption("ride_ride_past_drv", "driver_uid", activeRide, listOf(liveBooking))
      advanceUntilIdle()
      assertEquals(1, vm.uiState.value.participantOptions.size)
      assertEquals("pax_2", vm.uiState.value.selectedParticipantUserId)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun adminViewModel_filtersUrgentComplaintsAndSavesReviewNote() = runTest(testDispatcher) {
    Dispatchers.setMain(testDispatcher)
    try {
      val context = ApplicationProvider.getApplicationContext<android.content.Context>()
      val urgentOpen =
        ComplaintDoc(
          complaintId = "cmp_urgent_1",
          reporterUserId = "u1",
          reporterRole = "rider",
          reporterName = "Priya",
          reporterPhone = "+919811111111",
          rideSummary = "Station -> Rahika",
          category = ComplaintCategory.FIGHT_ASSAULT.value,
          severity = ComplaintSeverity.URGENT.value,
          description = "Driver stopped auto and fought with passengers.",
          status = ComplaintStatus.OPEN.value,
        )
      val normalResolved =
        ComplaintDoc(
          complaintId = "cmp_old_2",
          reporterUserId = "u2",
          reporterRole = "driver",
          reporterName = "Ramesh",
          reporterPhone = "+919822222222",
          rideSummary = "Town Hall -> Bypass",
          category = ComplaintCategory.LOST_ITEM.value,
          severity = ComplaintSeverity.NORMAL.value,
          description = "Passenger left a blue bag behind.",
          status = ComplaintStatus.RESOLVED.value,
        )
      val complaintGateway = FakeComplaintGateway(listOf(urgentOpen, normalResolved))
      val adminVm =
        AdminPortalViewModel(
          repository = FakeAdminGateway(),
          complaintRepository = complaintGateway,
          onlineChecker = { true },
        )

      adminVm.unlockVault(isAdmin = true)
      advanceUntilIdle()

      assertEquals(1, adminVm.uiState.value.openComplaintsCount)
      assertEquals(1, adminVm.uiState.value.urgentComplaintsCount)

      adminVm.setComplaintFilter(AdminComplaintFilter.URGENT)
      assertEquals(listOf("cmp_urgent_1"), adminVm.uiState.value.filteredComplaints.map { it.complaintId })

      adminVm.updateComplaintStatus(
        context = context,
        complaintId = "cmp_urgent_1",
        newStatus = ComplaintStatus.RESOLVED,
        adminNote = "Driver suspended pending inquiry.",
        successNotice = "Updated",
      )
      advanceUntilIdle()

      assertEquals(
        Triple("cmp_urgent_1", ComplaintStatus.RESOLVED, "Driver suspended pending inquiry."),
        complaintGateway.lastStatusUpdate,
      )
      assertEquals(0, adminVm.uiState.value.openComplaintsCount)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun complaintsScreen_showsEmergencyBannerSubmitsAndDisplaysMyReports() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val gateway = FakeComplaintGateway()
    val vm = ComplaintViewModel(complaintRepository = gateway, onlineChecker = { true })

    val liveBooking =
      UserBookingDoc(
        bookingId = "bkg_now_1",
        rideId = "ride_now_1",
        driverUserId = "drv_1",
        driverPhone = "+919800011111",
        driverName = "Ramesh Auto",
        vehicleNumber = "BR-32 AU 1122",
        fromName = "Madhubani Station",
        toName = "Rahika",
        status = BookingStatus.ONBOARD.value,
      )
    val pastBooking =
      UserBookingDoc(
        bookingId = "bkg_prev_1",
        rideId = "ride_prev_1",
        driverUserId = "drv_2",
        driverPhone = "+919800022222",
        driverName = "Amit Bike",
        vehicleNumber = "BR-32 BK 3344",
        fromName = "Bypass",
        toName = "Hospital",
        status = BookingStatus.COMPLETED.value,
      )

    composeTestRule.setContent {
      val state by vm.uiState.collectAsStateWithLifecycle()
      LaunchedEffect(Unit) {
        vm.startObservingMyComplaints("rider_uid")
        vm.openComplaints(
          reporterRole = "rider",
          riderBookings = listOf(liveBooking, pastBooking),
          driverActiveRide = null,
          driverActiveBookings = emptyList(),
          driverUserId = "",
        )
      }
      DesiRideTheme {
        ComplaintsScreen(
          uiState = state,
          language = AppLanguage.ENGLISH,
          userGpsLocation = GeoPointData(26.3537, 86.0717),
          hasRealGpsFix = true,
          onSelectTab = vm::selectTab,
          onSelectRideOption = { key -> vm.selectRideOption(key, "", null, emptyList()) },
          onSelectParticipant = vm::selectParticipant,
          onSelectCategory = vm::selectCategory,
          onSelectSeverity = vm::selectSeverity,
          onDescriptionChanged = vm::onDescriptionChanged,
          onToggleAttachLocation = vm::setAttachLiveLocation,
          onSubmit = {
            vm.submitComplaint(
              context = context,
              reporterName = "Sita Devi",
              reporterPhone = "+919811122233",
              userGpsLocation = GeoPointData(26.3537, 86.0717),
              hasRealGpsFix = true,
            )
          },
          onBackClick = {},
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("complaints_screen").assertIsDisplayed()
    // Default FIGHT_ASSAULT shows Call 112 & Share GPS emergency banner
    composeTestRule.onNodeWithTag("complaint_emergency_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("complaint_call_112_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("complaint_share_location_button").assertIsDisplayed()

    // Shows both current and previous rides
    composeTestRule.onNodeWithText("Traveling Now").assertIsDisplayed()
    composeTestRule.onNodeWithText("Previous Rides").assertIsDisplayed()

    // Scroll to description input, enter complaint text, and submit
    composeTestRule
      .onNodeWithTag("complaint_form_list")
      .performScrollToNode(hasTestTag("submit_complaint_button"))
    composeTestRule
      .onNodeWithTag("complaint_description_input")
      .performTextInput("Driver stopped the vehicle and started fighting over route.")
    composeTestRule.onNodeWithTag("submit_complaint_button").performClick()

    composeTestRule.waitUntil(timeoutMillis = 3_000) {
      vm.uiState.value.activeTab == ComplaintSheetTab.HISTORY
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("complaint_submitted_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("my_complaint_card_cmp_test_1").assertIsDisplayed()
  }

  @Test
  fun adminPortalComplaintsTab_rendersReportsAndUpdatesStatus() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    val report =
      ComplaintDoc(
        complaintId = "cmp_admin_ui_1",
        reporterUserId = "u1",
        reporterRole = "driver",
        reporterName = "Ramesh Driver",
        reporterPhone = "+919800011111",
        targetType = ComplaintTargetType.CURRENT_RIDE.value,
        rideSummary = "Station -> Rahika",
        vehicleNumber = "BR-32 AU 1234",
        againstUserId = "u2",
        againstName = "Sohan Rider",
        againstPhone = "+919800022222",
        againstRole = "rider",
        category = ComplaintCategory.FIGHT_ASSAULT.value,
        severity = ComplaintSeverity.URGENT.value,
        description = "Passenger started fighting inside auto.",
        status = ComplaintStatus.OPEN.value,
      )
    var updatedArgs: Triple<String, ComplaintStatus, String>? = null

    composeTestRule.setContent {
      DesiRideTheme {
        AdminPortalScreen(
          portalState =
            AdminPortalUiState(
              isVisible = true,
              isVaultUnlocked = true,
              activeTab = AdminPortalTab.COMPLAINTS,
              complaints = listOf(report),
            ),
          driverUiState = DriverUiState(isAdmin = true),
          adminEmail = DriverKycRepository.ADMIN_EMAIL,
          language = AppLanguage.ENGLISH,
          copy = copy,
          onSelectTab = {},
          onRefresh = {},
          onLockAndExit = {},
          onSelectKycFilter = {},
          onApproveKyc = {},
          onRejectKyc = { _, _ -> },
          onRideFilterChange = {},
          onRideSearchChange = {},
          onModerateRide = { _, _ -> },
          onUserFilterChange = {},
          onUserSearchChange = {},
          onUpdateUserRole = { _, _, _ -> },
          onUpdateComplaintStatus = { doc, status, note ->
            updatedArgs = Triple(doc.complaintId, status, note)
          },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_tab_complaints").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_complaint_card_cmp_admin_ui_1").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("admin_complaints_list")
      .performScrollToNode(hasTestTag("admin_complaint_review_cmp_admin_ui_1"))
    composeTestRule.onNodeWithTag("admin_complaint_review_cmp_admin_ui_1").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_set_complaint_status_resolved").performClick()
    composeTestRule.onNodeWithTag("admin_complaint_note_input").performTextInput("Spoke to both and resolved.")
    composeTestRule.onNodeWithTag("admin_confirm_complaint_update").performClick()
    composeTestRule.waitForIdle()

    assertEquals(
      Triple("cmp_admin_ui_1", ComplaintStatus.RESOLVED, "Spoke to both and resolved."),
      updatedArgs,
    )
  }
}
