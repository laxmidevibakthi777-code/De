package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppLanguage
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.repository.AdminPortalGateway
import com.example.data.repository.AdminUserDoc
import com.example.data.repository.DriverKycRepository
import com.example.ui.components.SessionProfileDialog
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.AdminVaultGateScreen
import com.example.ui.screens.DriverGateScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.AdminPortalTab
import com.example.ui.viewmodel.AdminPortalUiState
import com.example.ui.viewmodel.AdminPortalViewModel
import com.example.ui.viewmodel.DriverUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class AdminPortalTest {

  @get:Rule val composeTestRule = createComposeRule()
  private val testDispatcher = StandardTestDispatcher()

  private class FakeAdminPortalGateway(
    initialUsers: List<AdminUserDoc> = emptyList(),
    initialRides: List<RideDoc> = emptyList(),
  ) : AdminPortalGateway {
    val usersFlow = MutableStateFlow(initialUsers)
    val ridesFlow = MutableStateFlow(initialRides)
    var lastUpdatedUser: Triple<String, String, String>? = null
    var lastUpdatedRide: Pair<String, RideLifecycleStatus>? = null

    override fun observeAllUsers(): Flow<List<AdminUserDoc>> = usersFlow

    override fun observeAllRides(): Flow<List<RideDoc>> = ridesFlow

    override suspend fun updateUserRoleAndStatus(
      verifiedPhoneNumber: String,
      role: String,
      driverStatus: String,
    ): Result<Unit> {
      lastUpdatedUser = Triple(verifiedPhoneNumber, role, driverStatus)
      return Result.success(Unit)
    }

    override suspend fun updateRideStatus(
      rideId: String,
      newStatus: RideLifecycleStatus,
    ): Result<Unit> {
      lastUpdatedRide = rideId to newStatus
      return Result.success(Unit)
    }
  }

  private val sampleUsers =
    listOf(
      AdminUserDoc(
        userId = "u1",
        verifiedPhoneNumber = "+919800011111",
        fullName = "Ramesh Yadav",
        boundSubscriptionId = 1,
        role = "driver",
        driverStatus = "verified",
      ),
      AdminUserDoc(
        userId = "u2",
        verifiedPhoneNumber = "+919800022222",
        fullName = "Priya Kumari",
        boundSubscriptionId = 0,
        role = "rider",
        driverStatus = "none",
      ),
    )

  private val sampleRides =
    listOf(
      RideDoc(
        rideId = "r1",
        driverName = "Ramesh Yadav",
        vehicleNumber = "BR32AB1234",
        fromName = "Rahika",
        toName = "Madhubani Station",
        totalSeats = 4,
        availableSeats = 2,
        pricePerSeat = 30,
        status = RideLifecycleStatus.ACTIVE.value,
      ),
      RideDoc(
        rideId = "r2",
        driverName = "Suresh Paswan",
        vehicleNumber = "BR32CD5678",
        fromName = "Town Hall",
        toName = "Hospital",
        totalSeats = 3,
        availableSeats = 0,
        pricePerSeat = 20,
        status = RideLifecycleStatus.IN_PROGRESS.value,
      ),
      RideDoc(
        rideId = "r3",
        driverName = "Amit Jha",
        vehicleNumber = "BR32EF9012",
        fromName = "Bypass",
        toName = "Bus Stand",
        totalSeats = 4,
        availableSeats = 4,
        pricePerSeat = 50,
        status = RideLifecycleStatus.CANCELLED.value,
      ),
    )

  @Before
  fun setUp() {
    Dispatchers.setMain(testDispatcher)
  }

  @After
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun viewModel_nonAdminTriggerIsSilentlyIgnored() = runTest(testDispatcher) {
    val vm = AdminPortalViewModel(FakeAdminPortalGateway(sampleUsers, sampleRides))
    vm.openSecretVaultGate(isAdmin = false)
    assertFalse(vm.uiState.value.isVisible)
    assertFalse(vm.uiState.value.isVaultUnlocked)

    vm.unlockVault(isAdmin = false)
    assertFalse(vm.uiState.value.isVisible)
    assertFalse(vm.uiState.value.isVaultUnlocked)
    assertTrue(vm.uiState.value.users.isEmpty())
    assertTrue(vm.uiState.value.rides.isEmpty())
  }

  @Test
  fun viewModel_adminUnlockComputesKpisModeratesAndClearsOnLock() = runTest(testDispatcher) {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val gateway = FakeAdminPortalGateway(sampleUsers, sampleRides)
    val vm = AdminPortalViewModel(repository = gateway, onlineChecker = { true })

    vm.openSecretVaultGate(isAdmin = true)
    assertTrue(vm.uiState.value.isVisible)
    assertFalse(vm.uiState.value.isVaultUnlocked)

    vm.unlockVault(isAdmin = true)
    advanceUntilIdle()

    val state = vm.uiState.value
    assertTrue(state.isVaultUnlocked)
    assertEquals(1, state.totalDrivers)
    assertEquals(1, state.totalRiders)
    assertEquals(1, state.activeRidesCount)
    assertEquals(1, state.inProgressRidesCount)
    assertEquals(120, state.estimatedGrossFareVolume) // (2*30) + (3*20); cancelled ride excluded

    vm.updateRideStatus(context, "r1", RideLifecycleStatus.CANCELLED, "Ride cancelled")
    vm.updateUserRole(context, "+919800022222", "driver", "verified", "User updated")
    advanceUntilIdle()

    assertEquals("r1" to RideLifecycleStatus.CANCELLED, gateway.lastUpdatedRide)
    assertEquals(Triple("+919800022222", "driver", "verified"), gateway.lastUpdatedUser)

    vm.closeAndLock()
    assertFalse(vm.uiState.value.isVisible)
    assertFalse(vm.uiState.value.isVaultUnlocked)
    assertTrue(vm.uiState.value.users.isEmpty())
    assertTrue(vm.uiState.value.rides.isEmpty())
  }

  @Test
  fun sessionProfileDialog_secretTriggerRequiresSevenTaps() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    var triggerCount = 0

    composeTestRule.setContent {
      DesiRideTheme {
        SessionProfileDialog(
          phoneNumber = "+919800011111",
          fullName = "Admin",
          carrierName = "Jio",
          copy = copy,
          onDismiss = {},
          onLogoutRebindSim = {},
          onSecretAdminTrigger = { triggerCount += 1 },
        )
      }
    }

    val footer = composeTestRule.onNodeWithTag("secret_admin_version_footer")
    repeat(6) { footer.performClick() }
    composeTestRule.waitForIdle()
    assertEquals(0, triggerCount)

    footer.performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, triggerCount)
  }

  @Test
  fun driverGateScreen_hidesAdminAccessCardCompletely() {
    val copy = localizedCopy(AppLanguage.ENGLISH)

    composeTestRule.setContent {
      DesiRideTheme {
        DriverGateScreen(
          uiState = DriverUiState(isAdmin = true),
          language = AppLanguage.ENGLISH,
          copy = copy,
          onStartOrEditKyc = {},
          onRefreshStatus = {},
          onOpenAdminApproval = {},
        )
      }
    }

    composeTestRule.onNodeWithTag("driver_gate_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_access_card").assertDoesNotExist()
    composeTestRule.onNodeWithTag("open_admin_approval_button").assertDoesNotExist()
  }

  @Test
  fun adminVaultGateScreen_showsVerifiedEmailAndInvokesCallbacks() {
    var unlocked = false
    var cancelled = false

    composeTestRule.setContent {
      DesiRideTheme {
        AdminVaultGateScreen(
          adminEmail = DriverKycRepository.ADMIN_EMAIL,
          language = AppLanguage.ENGLISH,
          errorMessage = null,
          onUnlockSuccess = { unlocked = true },
          onAuthError = {},
          onCancel = { cancelled = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("admin_vault_gate_screen").assertIsDisplayed()
    composeTestRule.onNodeWithText(DriverKycRepository.ADMIN_EMAIL).assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_vault_cancel_button").performClick()
    assertTrue(cancelled)
    assertFalse(unlocked)
  }

  @Test
  fun adminPortalScreen_rendersAllFourTabsAndRespectsRideTransitions() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    var activeTab = AdminPortalTab.OVERVIEW
    val baseState =
      AdminPortalUiState(
        isVisible = true,
        isVaultUnlocked = true,
        users = sampleUsers,
        rides = sampleRides,
      )

    composeTestRule.setContent {
      DesiRideTheme {
        AdminPortalScreen(
          portalState = baseState.copy(activeTab = AdminPortalTab.RIDES),
          driverUiState = DriverUiState(isAdmin = true),
          adminEmail = DriverKycRepository.ADMIN_EMAIL,
          language = AppLanguage.ENGLISH,
          copy = copy,
          onSelectTab = { activeTab = it },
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
        )
      }
    }

    composeTestRule.onNodeWithTag("admin_portal_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_tab_overview").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_tab_kyc").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_tab_rides").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_tab_users").assertIsDisplayed()

    // Active ride exposes Force Cancel; in-progress ride exposes Mark Completed (not Cancel)
    composeTestRule.onNodeWithTag("admin_cancel_ride_r1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_complete_ride_r2").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_cancel_ride_r2").assertDoesNotExist()

    composeTestRule.onNodeWithTag("admin_tab_users").performClick()
    assertEquals(AdminPortalTab.USERS, activeTab)
  }

  @Test
  fun adminPortalUsersTab_distinguishesGoogleHintFromManualEntry() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    val usersState =
      AdminPortalUiState(
        isVisible = true,
        isVaultUnlocked = true,
        activeTab = AdminPortalTab.USERS,
        users = sampleUsers,
      )

    composeTestRule.setContent {
      DesiRideTheme {
        AdminPortalScreen(
          portalState = usersState,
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
        )
      }
    }

    composeTestRule.onNodeWithText("✓ Google Phone Hint").assertIsDisplayed()
    composeTestRule.onNodeWithText("Manual entry").assertIsDisplayed()
  }
}
