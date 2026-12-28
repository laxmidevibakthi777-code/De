package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.AppLanguage
import com.example.data.model.RideDoc
import com.example.data.model.RideLifecycleStatus
import com.example.data.repository.AdminPortalGateway
import com.example.data.repository.AdminUserDoc
import com.example.data.repository.DriverKycRepository
import com.example.data.repository.RotatedWebhookSecretResult
import com.example.data.repository.VerificationPublicConfig
import com.example.ui.auth.AccountBlockedScreen
import com.example.ui.components.SessionProfileDialog
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.AdminVaultGateScreen
import com.example.ui.screens.DriverGateScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.AdminPortalTab
import com.example.ui.viewmodel.AdminPortalUiState
import com.example.ui.viewmodel.AdminPortalViewModel
import com.example.ui.viewmodel.AdminUserFilter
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
    val verificationFlow = MutableStateFlow(VerificationPublicConfig())
    var lastUpdatedUser: Triple<String, String, String>? = null
    var lastUpdatedRide: Pair<String, RideLifecycleStatus>? = null
    var lastBlockAction: Triple<String, Boolean, String>? = null
    var savedVerificationConfig: VerificationPublicConfig? = null
    var rotateCount = 0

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

    override suspend fun setUserBlocked(
      verifiedPhoneNumber: String,
      targetUserId: String,
      blocked: Boolean,
      reason: String,
    ): Result<Unit> {
      lastBlockAction = Triple(verifiedPhoneNumber, blocked, reason)
      usersFlow.value =
        usersFlow.value.map { user ->
          if (user.verifiedPhoneNumber == verifiedPhoneNumber) {
            user.copy(
              accountStatus = if (blocked) "blocked" else "active",
              blockReason = if (blocked) reason else "",
            )
          } else {
            user
          }
        }
      return Result.success(Unit)
    }

    override suspend fun updateRideStatus(
      rideId: String,
      newStatus: RideLifecycleStatus,
    ): Result<Unit> {
      lastUpdatedRide = rideId to newStatus
      return Result.success(Unit)
    }

    override fun observeVerificationConfig(): Flow<VerificationPublicConfig> = verificationFlow

    override suspend fun saveVerificationConfig(
      missedCallEnabled: Boolean,
      rawDidNumber: String,
    ): Result<VerificationPublicConfig> {
      val clean = VerificationPublicConfig(missedCallEnabled && rawDidNumber.isNotBlank(), rawDidNumber)
      savedVerificationConfig = clean
      verificationFlow.value = clean
      return Result.success(clean)
    }

    override suspend fun rotateMissedCallWebhookSecret(): Result<RotatedWebhookSecretResult> {
      rotateCount += 1
      return Result.success(
        RotatedWebhookSecretResult(
          secret = "secret_hex_$rotateCount",
          webhookUrl = "https://asia-south1-desiride.cloudfunctions.net/missedCallWebhook",
        )
      )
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

  @Test
  fun viewModel_nonAdminTriggerIsSilentlyIgnored() = runTest(testDispatcher) {
    Dispatchers.setMain(testDispatcher)
    try {
      val vm = AdminPortalViewModel(FakeAdminPortalGateway(sampleUsers, sampleRides))
      vm.openSecretVaultGate(isAdmin = false)
      assertFalse(vm.uiState.value.isVisible)
      assertFalse(vm.uiState.value.isVaultUnlocked)

      vm.unlockVault(isAdmin = false)
      assertFalse(vm.uiState.value.isVisible)
      assertFalse(vm.uiState.value.isVaultUnlocked)
      assertTrue(vm.uiState.value.users.isEmpty())
      assertTrue(vm.uiState.value.rides.isEmpty())
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun viewModel_adminUnlockComputesKpisModeratesAndClearsOnLock() = runTest(testDispatcher) {
    Dispatchers.setMain(testDispatcher)
    try {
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
    } finally {
      Dispatchers.resetMain()
    }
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

  @Test
  fun viewModel_blocksUnblocksAndPreventsSelfBlock() = runTest(testDispatcher) {
    Dispatchers.setMain(testDispatcher)
    try {
      val context = ApplicationProvider.getApplicationContext<android.content.Context>()
      val gateway = FakeAdminPortalGateway(sampleUsers, sampleRides)
      val vm =
        AdminPortalViewModel(
          repository = gateway,
          onlineChecker = { true },
          currentAdminUidProvider = { "u1" },
        )

      vm.unlockVault(isAdmin = true)
      advanceUntilIdle()

      // Admin cannot block self (u1)
      vm.setUserBlocked(
        context = context,
        user = sampleUsers[0],
        blocked = true,
        reason = "Accidental",
        successNotice = "Blocked",
        selfBlockNotice = "Self block prevented",
      )
      advanceUntilIdle()
      assertEquals("Self block prevented", vm.uiState.value.errorMessage)
      assertEquals(0, vm.uiState.value.blockedUsersCount)

      // Admin blocks rider u2 with reason
      vm.setUserBlocked(
        context = context,
        user = sampleUsers[1],
        blocked = true,
        reason = "Repeated no-shows",
        successNotice = "Account blocked",
      )
      advanceUntilIdle()
      assertEquals(Triple("+919800022222", true, "Repeated no-shows"), gateway.lastBlockAction)
      assertEquals("Account blocked", vm.uiState.value.statusMessage)
      assertEquals(1, vm.uiState.value.blockedUsersCount)

      vm.setUserFilter(AdminUserFilter.BLOCKED)
      assertEquals(1, vm.uiState.value.filteredUsers.size)
      assertEquals("+919800022222", vm.uiState.value.filteredUsers.first().verifiedPhoneNumber)

      // Admin unblocks rider u2
      vm.setUserBlocked(
        context = context,
        user = vm.uiState.value.users.last(),
        blocked = false,
        reason = "",
        successNotice = "Account unblocked",
      )
      advanceUntilIdle()
      assertEquals(Triple("+919800022222", false, ""), gateway.lastBlockAction)
      assertEquals(0, vm.uiState.value.blockedUsersCount)
      assertTrue(vm.uiState.value.filteredUsers.isEmpty())
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun adminPortalUsersTab_blockAndUnblockButtonsTriggerConfirmDialogs() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    val driverBlocked =
      sampleUsers[0].copy(accountStatus = "blocked", blockReason = "Misconduct report")
    val riderActive = sampleUsers[1]
    var capturedAction: Triple<String, Boolean, String>? = null

    composeTestRule.setContent {
      DesiRideTheme {
        AdminPortalScreen(
          portalState =
            AdminPortalUiState(
              isVisible = true,
              isVaultUnlocked = true,
              activeTab = AdminPortalTab.USERS,
              users = listOf(driverBlocked, riderActive),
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
          currentAdminUid = "admin_other_uid",
          onBlockOrUnblockUser = { user, blocked, reason ->
            capturedAction = Triple(user.verifiedPhoneNumber, blocked, reason)
          },
        )
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_user_blocked_badge_+919800011111").assertIsDisplayed()

    composeTestRule.onNodeWithTag("admin_block_user_+919800022222").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_block_reason_input").performTextInput("Fake booking spam")
    composeTestRule.onNodeWithTag("admin_confirm_block_user").performClick()
    composeTestRule.waitForIdle()
    assertEquals(Triple("+919800022222", true, "Fake booking spam"), capturedAction)

    composeTestRule.onNodeWithTag("admin_unblock_user_+919800011111").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("admin_confirm_unblock_user").performClick()
    composeTestRule.waitForIdle()
    assertEquals(Triple("+919800011111", false, ""), capturedAction)
  }

  @Test
  fun accountBlockedScreen_displaysReasonAndAllowsSignOut() {
    var signedOut = false

    composeTestRule.setContent {
      DesiRideTheme {
        AccountBlockedScreen(
          phoneNumber = "+919800022222",
          blockReason = "Repeated no-shows",
          language = AppLanguage.ENGLISH,
          onToggleLanguage = {},
          onSignOut = { signedOut = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("account_blocked_screen").assertIsDisplayed()
    composeTestRule.onNodeWithText("Account Blocked").assertIsDisplayed()
    composeTestRule.onNodeWithTag("account_blocked_reason").assertIsDisplayed()
    composeTestRule.onNodeWithTag("account_blocked_sign_out_button").performClick()
    assertTrue(signedOut)
  }

  @Test
  fun viewModel_savesVerificationConfigAndRotatesWebhookSecret() = runTest(testDispatcher) {
    Dispatchers.setMain(testDispatcher)
    try {
      val context = ApplicationProvider.getApplicationContext<android.content.Context>()
      val gateway = FakeAdminPortalGateway(sampleUsers, sampleRides)
      val vm = AdminPortalViewModel(repository = gateway, onlineChecker = { true })

      vm.unlockVault(isAdmin = true)
      advanceUntilIdle()
      assertFalse(vm.uiState.value.verificationConfig.isMissedCallReady)

      vm.saveVerificationConfig(
        context = context,
        enabled = true,
        rawDidNumber = "+91 80456 78901",
        successNotice = "Saved verification config",
      )
      advanceUntilIdle()
      assertTrue(vm.uiState.value.verificationConfig.isMissedCallReady)
      assertEquals("+91 80456 78901", gateway.savedVerificationConfig?.missedCallDidDisplay)
      assertEquals("Saved verification config", vm.uiState.value.statusMessage)

      vm.rotateWebhookSecret(context = context, successNotice = "Secret rotated")
      advanceUntilIdle()
      assertEquals("secret_hex_1", vm.uiState.value.generatedWebhookSecret?.secret)
      assertEquals("Secret rotated", vm.uiState.value.statusMessage)

      vm.dismissGeneratedWebhookSecret()
      assertEquals(null, vm.uiState.value.generatedWebhookSecret)

      vm.closeAndLock()
      assertEquals(null, vm.uiState.value.generatedWebhookSecret)
    } finally {
      Dispatchers.resetMain()
    }
  }

  @Test
  fun adminPortalOverview_rendersVerificationCardAndGeneratedWebhookCredentials() {
    val copy = localizedCopy(AppLanguage.ENGLISH)
    var savedPair: Pair<Boolean, String>? = null
    var rotated = false

    composeTestRule.setContent {
      DesiRideTheme {
        AdminPortalScreen(
          portalState =
            AdminPortalUiState(
              isVisible = true,
              isVaultUnlocked = true,
              activeTab = AdminPortalTab.OVERVIEW,
              verificationConfig =
                VerificationPublicConfig(
                  missedCallEnabled = true,
                  missedCallDidDisplay = "+91 80456 78901",
                ),
              generatedWebhookSecret =
                RotatedWebhookSecretResult(
                  secret = "abc123def456",
                  webhookUrl = "https://asia-south1-desiride.cloudfunctions.net/missedCallWebhook",
                ),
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
          onSaveVerificationConfig = { enabled, did -> savedPair = enabled to did },
          onRotateWebhookSecret = { rotated = true },
        )
      }
    }

    composeTestRule.onNodeWithTag("admin_verification_settings_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_save_missed_call_button").performScrollTo().performClick()
    assertEquals(true to "+91 80456 78901", savedPair)

    composeTestRule.onNodeWithTag("admin_rotate_webhook_secret_button").performScrollTo().performClick()
    assertTrue(rotated)

    composeTestRule.onNodeWithTag("admin_generated_secret_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_generated_webhook_secret").assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_copy_webhook_url_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("admin_copy_webhook_secret_button").performScrollTo().assertIsDisplayed()
  }
}
