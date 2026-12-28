package com.example

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.DataStoreNotificationPreferencesStore
import com.example.data.local.NotificationPrefs
import com.example.data.model.AppLanguage
import com.example.data.remote.FirestoreProvider
import com.example.data.remote.GeocodingService
import com.example.data.repository.AccountBlockStatus
import com.example.data.repository.AuthRepository
import com.example.data.repository.DriverKycRepository
import com.example.ui.auth.AccountBlockedScreen
import com.example.ui.auth.AuthLockStage
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.FirebaseConfigMissingScreen
import com.example.ui.auth.PhoneVerificationMethod
import com.example.ui.auth.SimBindingScreen
import com.example.ui.auth.SimBindingViewModel
import com.example.ui.auth.UnlockScreen
import com.example.ui.auth.signOutFromGoogle
import com.example.ui.components.DesiRideBottomBar
import com.example.ui.components.DesiRideSplashAnimation
import com.example.ui.components.DesiRideTopAppBar
import com.example.ui.components.SeatBookingBottomSheet
import com.example.ui.components.UpdatePromptDialog
import com.example.ui.driver.DriverDashboardScreen
import com.example.ui.driver.PostRideScreen
import com.example.ui.rider.MyBookingsScreen
import com.example.ui.screens.AdminApprovalScreen
import com.example.ui.screens.AdminPortalScreen
import com.example.ui.screens.AdminVaultGateScreen
import com.example.ui.screens.ComplaintsFullScreenDialog
import com.example.ui.screens.DriverGateScreen
import com.example.ui.screens.DriverKycScreen
import com.example.ui.screens.RiderHomeScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.theme.PrimaryGreen
import com.example.ui.viewmodel.AdminPortalViewModel
import com.example.ui.viewmodel.AutoReassignNotice
import com.example.ui.viewmodel.ComplaintViewModel
import com.example.ui.viewmodel.DriverRideToastType
import com.example.ui.viewmodel.DriverRideViewModel
import com.example.ui.viewmodel.DriverSubRoute
import com.example.ui.viewmodel.DriverSuccessType
import com.example.ui.viewmodel.DriverViewModel
import com.example.ui.viewmodel.GpsErrorType
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MainViewModel
import com.example.util.AppCheckInitializer
import com.example.util.AppUpdateChecker
import com.example.util.AppUpdateInfo
import com.example.util.BiometricHelper
import com.example.util.FcmTokenHelper
import com.example.util.LocationHelper
import com.example.util.NotificationDiffTracker
import com.example.util.RideNotificationCategory
import com.example.util.RideNotificationCenter
import com.example.util.SafeUriHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainActivity : FragmentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    GeocodingService.setApplicationContext(applicationContext)
    val isFirebaseReady = FirestoreProvider.isFirebaseInitialized(applicationContext)
    if (isFirebaseReady) {
      AppCheckInitializer.initializeSafely(applicationContext)
      FirestoreProvider.getDatabase(applicationContext)
    }
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
    )
    setContent {
      var showSplash by rememberSaveable { mutableStateOf(true) }
      if (!isFirebaseReady) {
        val prefsStore = remember { DataStoreNotificationPreferencesStore(applicationContext) }
        val prefs by prefsStore.prefsFlow.collectAsStateWithLifecycle(initialValue = NotificationPrefs())
        val fallbackScope = rememberCoroutineScope()
        LaunchedEffect(showSplash, prefs.isDarkTheme) {
          if (showSplash) {
            enableEdgeToEdge(
              statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
              navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            )
          } else {
            enableEdgeToEdge(
              statusBarStyle =
                if (prefs.isDarkTheme) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.dark(PrimaryGreen.toArgb()),
              navigationBarStyle =
                if (prefs.isDarkTheme) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(
                  android.graphics.Color.TRANSPARENT,
                  android.graphics.Color.TRANSPARENT,
                ),
            )
          }
        }
        DesiRideTheme(darkTheme = prefs.isDarkTheme) {
          if (showSplash) {
            DesiRideSplashAnimation(onAnimationFinished = { showSplash = false })
          } else {
            FirebaseConfigMissingScreen(
              language = prefs.selectedLanguage,
              onToggleLanguage = {
                val next =
                  if (prefs.selectedLanguage == AppLanguage.HINDI) AppLanguage.ENGLISH
                  else AppLanguage.HINDI
                fallbackScope.launch { prefsStore.setSelectedLanguage(next) }
              },
            )
          }
        }
      } else {
        val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.factory(applicationContext))
        val mainUiState by mainViewModel.uiState.collectAsStateWithLifecycle()
        val isDark = mainUiState.isDarkTheme
        LaunchedEffect(isDark, showSplash) {
          if (showSplash) {
            enableEdgeToEdge(
              statusBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
              navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.BLACK),
            )
          } else {
            enableEdgeToEdge(
              statusBarStyle =
                if (isDark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.dark(PrimaryGreen.toArgb()),
              navigationBarStyle =
                if (isDark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(
                  android.graphics.Color.TRANSPARENT,
                  android.graphics.Color.TRANSPARENT,
                ),
            )
          }
        }
        DesiRideTheme(darkTheme = isDark) {
          DesiRideRoot(
            showSplash = showSplash,
            onSplashFinished = { showSplash = false },
          )
        }
      }
    }
  }
}

@Composable
fun DesiRideRoot(
  showSplash: Boolean = false,
  onSplashFinished: () -> Unit = {},
) {
  val context = LocalContext.current
  val mainViewModel: MainViewModel = viewModel(factory = MainViewModel.factory(context))
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }
  val mainUiState by mainViewModel.uiState.collectAsStateWithLifecycle()
  val rootCopy = remember(mainUiState.selectedLanguage) { localizedCopy(mainUiState.selectedLanguage) }

  var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
  LaunchedEffect(Unit) {
    val manifestUrl = BuildConfig.UPDATE_MANIFEST_URL
    if (manifestUrl.isNotBlank()) {
      availableUpdate =
        AppUpdateChecker.checkForUpdate(
          manifestUrl = manifestUrl,
          currentVersionCode = BuildConfig.VERSION_CODE,
        )
    }
  }

  if (showSplash) {
    DesiRideSplashAnimation(
      onAnimationFinished = onSplashFinished,
    )
    return
  }

  availableUpdate?.let { update ->
    UpdatePromptDialog(
      update = update,
      copy = rootCopy,
      onDismiss = {
        if (!update.forceUpdate) {
          availableUpdate = null
        }
      },
    )
  }

  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  val user = currentUser
  if (user == null) {
    AuthScreen(
      language = mainUiState.selectedLanguage,
      onToggleLanguage = mainViewModel::toggleLanguage,
      onAuthSuccess = { currentUser = Firebase.auth.currentUser },
    )
  } else {
    val uid = user.uid
    var hasAdminClaim by remember(uid) { mutableStateOf(false) }
    LaunchedEffect(uid) {
      hasAdminClaim =
        runCatching {
          user.getIdToken(false).await().claims["admin"] == true
        }.getOrDefault(false)
    }
    // Prefer Admin-SDK custom claim (`admin: true`); keep verified email fallback ONLY until
    // operator confirms custom-claim bootstrap and approves removing fallback from rules.
    val isAdmin =
      hasAdminClaim ||
        (user.isEmailVerified &&
          user.email.equals(DriverKycRepository.ADMIN_EMAIL, ignoreCase = true))

    key(uid) {
      val simBindingViewModel: SimBindingViewModel =
        viewModel(key = uid, factory = SimBindingViewModel.factory(context))
      val driverViewModel: DriverViewModel =
        viewModel(key = "driver_$uid", factory = DriverViewModel.factory(context))
      val driverRideViewModel: DriverRideViewModel =
        viewModel(key = "driver_ride_$uid", factory = DriverRideViewModel.factory(context))
      val adminPortalViewModel: AdminPortalViewModel =
        viewModel(key = "admin_portal_$uid", factory = AdminPortalViewModel.factory(context))
      val complaintViewModel: ComplaintViewModel =
        viewModel(key = "complaints_$uid", factory = ComplaintViewModel.factory(context))
      val simUiState by simBindingViewModel.uiState.collectAsStateWithLifecycle()
      val driverUiState by driverViewModel.uiState.collectAsStateWithLifecycle()
      val authRepository = remember(context) { AuthRepository(context.applicationContext) }
      val accountBlockStatus by
        remember(uid, authRepository) { authRepository.observeAccountBlockStatus(uid) }
          .collectAsStateWithLifecycle(initialValue = AccountBlockStatus())
      val isAccountBlocked = !isAdmin && accountBlockStatus.blocked

      LaunchedEffect(isAccountBlocked) {
        if (isAccountBlocked) {
          driverRideViewModel.setLiveLocationForegroundContext(context, isForeground = false)
        }
      }

      LaunchedEffect(uid) {
        simBindingViewModel.checkHardwareLockAndSims(context)
      }

      LaunchedEffect(
        uid,
        isAdmin,
        isAccountBlocked,
        simUiState.stage,
        simUiState.boundRecord?.phoneNumber,
        simUiState.boundRecord?.role,
      ) {
        if (!isAccountBlocked && simUiState.stage == AuthLockStage.UNLOCKED_MAIN_APP) {
          val boundRole = simUiState.boundRecord?.role
          val isDriverOrAdmin = boundRole == "driver" || isAdmin
          if (boundRole == "driver") {
            mainViewModel.selectTab(MainTab.DRIVER)
          }
          if (isDriverOrAdmin) {
            driverViewModel.startObserving(userId = uid, isAdmin = isAdmin)
          }
          val boundPhone = simUiState.boundRecord?.phoneNumber.orEmpty()
          val boundName = simUiState.boundRecord?.fullName.orEmpty()
          if (boundRole != "driver" || isAdmin) {
            if (boundRole != "driver" || mainUiState.activeTab == MainTab.RIDER) {
              val gps = mainUiState.userGpsLocation
              mainViewModel.startObservingLiveRides(gps.latitude, gps.longitude)
              mainViewModel.startObservingOnlineDrivers()
            }
            if (boundPhone.isNotBlank()) {
              mainViewModel.syncRiderIdentity(
                riderPhone = boundPhone,
                riderName = boundName,
                riderUserId = uid,
              )
              mainViewModel.startObservingMyBookings(
                riderPhone = boundPhone,
                riderUserId = uid,
              )
              FcmTokenHelper.syncCurrentFcmToken(context, boundPhone)
            }
          } else if (boundPhone.isNotBlank()) {
            FcmTokenHelper.syncCurrentFcmToken(context, boundPhone)
          }
        }
      }

      LaunchedEffect(
        uid,
        isAdmin,
        isAccountBlocked,
        simUiState.stage,
        simUiState.boundRecord?.role,
        mainUiState.activeTab,
      ) {
        if (
          !isAccountBlocked &&
            simUiState.stage == AuthLockStage.UNLOCKED_MAIN_APP &&
            isAdmin &&
            simUiState.boundRecord?.role == "driver" &&
            mainUiState.activeTab == MainTab.RIDER
        ) {
          val ref = mainUiState.pickupLocation
          val lat = ref?.latitude ?: mainUiState.userGpsLocation.latitude
          val lng = ref?.longitude ?: mainUiState.userGpsLocation.longitude
          mainViewModel.startObservingLiveRides(lat, lng)
          mainViewModel.startObservingOnlineDrivers()
        }
      }

      LaunchedEffect(uid, mainUiState.hasRealGpsFix, mainUiState.userGpsLocation) {
        if (mainUiState.hasRealGpsFix) {
          driverRideViewModel.seedGpsLocation(
            point = mainUiState.userGpsLocation,
            accuracyMeters = mainUiState.userGpsAccuracyMeters,
          )
        }
      }

      LaunchedEffect(
        uid,
        isAccountBlocked,
        driverUiState.myApplication?.status,
        simUiState.stage,
        simUiState.boundRecord?.role,
      ) {
        val approvedApp = driverUiState.myApplication?.takeIf { it.status == "approved" }
        val isDriverOrAdmin = simUiState.boundRecord?.role == "driver" || isAdmin
        if (!isAccountBlocked && simUiState.stage == AuthLockStage.UNLOCKED_MAIN_APP && approvedApp != null && isDriverOrAdmin) {
          driverRideViewModel.syncApprovedDriverKyc(approvedApp)
          driverRideViewModel.startObserving(
            driverUserId = uid,
            vehicleType = approvedApp.resolvedVehicleType(),
          )
          driverRideViewModel.refreshGpsLocation(context, recenterMap = true)
        }
      }

      LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (!isAccountBlocked) {
          mainViewModel.setForegroundActive(true)
          driverRideViewModel.setLiveLocationForegroundContext(context, isForeground = true)
        }
      }

      LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        mainViewModel.setForegroundActive(false)
        driverRideViewModel.setLiveLocationForegroundContext(context, isForeground = false)
      }

      LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        simBindingViewModel.checkHardwareLockAndSims(context)
        driverRideViewModel.onAppResumedFromMaps()
      }

      if (isAccountBlocked) {
        AccountBlockedScreen(
          phoneNumber =
            accountBlockStatus.verifiedPhoneNumber.ifBlank {
              simUiState.boundRecord?.phoneNumber.orEmpty()
            },
          blockReason = accountBlockStatus.reason,
          language = mainUiState.selectedLanguage,
          onToggleLanguage = mainViewModel::toggleLanguage,
          onSignOut = {
            FcmTokenHelper.clearCachedVerifiedPhone(context)
            simBindingViewModel.logoutAndRebindSim()
            signOutFromGoogle(credentialManager = credentialManager, scope = scope)
          },
        )
      } else {
        when (simUiState.stage) {
          AuthLockStage.CHECKING -> {
            Box(
              modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }

        AuthLockStage.STAGE_A_PHONE_HINT,
        AuthLockStage.STAGE_A_PROFILE_SETUP -> {
          SimBindingScreen(
            uiState = simUiState,
            language = mainUiState.selectedLanguage,
            onToggleLanguage = mainViewModel::toggleLanguage,
            onPhoneNumberChanged = simBindingViewModel::onPhoneNumberChanged,
            onRequestHintStarted = { simBindingViewModel.setRequestingPhoneHint(true) },
            onPhoneHintSelected = simBindingViewModel::onPhoneHintSelected,
            onPhoneHintUnavailable = simBindingViewModel::onPhoneHintUnavailable,
            onPhoneHintCancelled = simBindingViewModel::onPhoneHintCancelled,
            onConfirmPhoneClick = { simBindingViewModel.confirmPhoneNumber(context) },
            onBackToPhoneStep = simBindingViewModel::backToPhoneStep,
            onFullNameChanged = simBindingViewModel::onFullNameChanged,
            onSelfieCaptured = simBindingViewModel::onSelfieBitmapCaptured,
            onSetupPinChanged = simBindingViewModel::onSetupPinChanged,
            onBiometricToggleChanged = simBindingViewModel::onBiometricToggleChanged,
            onRoleSelected = simBindingViewModel::onRoleSelected,
            onCompleteProfileSetup = { simBindingViewModel.completeProfileSetup(context) },
            onTermsAcceptedChanged = simBindingViewModel::onTermsAcceptedChanged,
            onSwitchGoogleAccount = {
              FcmTokenHelper.clearCachedVerifiedPhone(context)
              signOutFromGoogle(credentialManager = credentialManager, scope = scope)
            },
            onRetryExistingAccountCheck = {
              simBindingViewModel.retryExistingAccountCheck(context)
            },
            onStartMissedCallClick = {
              simBindingViewModel.startMissedCallVerification(
                context = context,
                language = mainUiState.selectedLanguage,
              )
            },
            onCheckMissedCallStatusClick = {
              simBindingViewModel.checkMissedCallStatusNow(language = mainUiState.selectedLanguage)
            },
            onDismissMissedCallClick = simBindingViewModel::dismissMissedCallDialog,
            onResetPhoneVerification = simBindingViewModel::resetPhoneVerification,
          )
        }

        AuthLockStage.STAGE_B_UNLOCK -> {
          val record = simUiState.boundRecord
          if (record != null) {
            UnlockScreen(
              record = record,
              uiState = simUiState,
              language = mainUiState.selectedLanguage,
              onToggleLanguage = mainViewModel::toggleLanguage,
              onBiometricPromptLaunched = simBindingViewModel::markBiometricPromptLaunched,
              onBiometricSuccess = simBindingViewModel::onBiometricUnlockSuccess,
              onBiometricError = simBindingViewModel::onBiometricUnlockError,
              onPinDigitClick = simBindingViewModel::appendUnlockPinDigit,
              onPinBackspace = simBindingViewModel::backspaceUnlockPin,
              onPinTextChanged = simBindingViewModel::onUnlockPinChanged,
              onVerifyPinClick = { simBindingViewModel.verifyUnlockPin() },
              onContinueWithGoogleAccount = simBindingViewModel::onVerifiedGoogleSignInUnlock,
              onSwitchGoogleAccount = {
                FcmTokenHelper.clearCachedVerifiedPhone(context)
                signOutFromGoogle(credentialManager = credentialManager, scope = scope)
              },
              onRebindSimClick = {
                FcmTokenHelper.clearCachedVerifiedPhone(context)
                simBindingViewModel.logoutAndRebindSim()
              },
            )
          } else {
            Box(
              modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
              contentAlignment = Alignment.Center,
            ) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
          }
        }

        AuthLockStage.UNLOCKED_MAIN_APP -> {
          val boundSubId = simUiState.boundRecord?.boundSubscriptionId
          val isPhoneHintVerified =
            simUiState.phoneHintSelected ||
              simUiState.verificationMethod != PhoneVerificationMethod.NONE ||
              boundSubId == SimBindingViewModel.VERIFICATION_SOURCE_GOOGLE_HINT ||
              boundSubId == SimBindingViewModel.VERIFICATION_SOURCE_MISSED_CALL
          DesiRideApp(
            mainViewModel = mainViewModel,
            driverViewModel = driverViewModel,
            driverRideViewModel = driverRideViewModel,
            adminPortalViewModel = adminPortalViewModel,
            complaintViewModel = complaintViewModel,
            userId = uid,
            adminEmail = user.email.orEmpty(),
            isAdmin = isAdmin,
            boundPhoneNumber = simUiState.boundRecord?.phoneNumber,
            boundFullName = simUiState.boundRecord?.fullName,
            boundSelfieBase64 = simUiState.boundRecord?.selfieBase64,
            boundCarrierName = simUiState.boundRecord?.carrierName,
            boundRole = simUiState.boundRecord?.role ?: "rider",
            isPhoneHintVerified = isPhoneHintVerified,
            onLogoutRebindSim = {
              FcmTokenHelper.clearCachedVerifiedPhone(context)
              simBindingViewModel.logoutAndRebindSim()
            },
            onSwitchGoogleAccount = {
              FcmTokenHelper.clearCachedVerifiedPhone(context)
              signOutFromGoogle(credentialManager = credentialManager, scope = scope)
            },
            onUpgradeToDriver = { simBindingViewModel.upgradeRoleToDriver(context) },
          )
        }
      }
      }
    }
  }
}

@Composable
fun DesiRideApp(
  mainViewModel: MainViewModel = viewModel(),
  driverViewModel: DriverViewModel = remember { DriverViewModel(repository = null) },
  driverRideViewModel: DriverRideViewModel = remember { DriverRideViewModel(repository = null) },
  adminPortalViewModel: AdminPortalViewModel = remember { AdminPortalViewModel(repository = null) },
  complaintViewModel: ComplaintViewModel = remember { ComplaintViewModel(complaintRepository = null) },
  userId: String = "",
  adminEmail: String = "",
  isAdmin: Boolean = false,
  boundPhoneNumber: String? = null,
  boundFullName: String? = null,
  boundSelfieBase64: String? = null,
  boundCarrierName: String? = null,
  boundRole: String = "rider",
  isPhoneHintVerified: Boolean = false,
  onLogoutRebindSim: (() -> Unit)? = null,
  onSwitchGoogleAccount: (() -> Unit)? = null,
  onUpgradeToDriver: (() -> Unit)? = null,
) {
  val uiState by mainViewModel.uiState.collectAsStateWithLifecycle()
  val driverUiState by driverViewModel.uiState.collectAsStateWithLifecycle()
  val driverRideUiState by driverRideViewModel.uiState.collectAsStateWithLifecycle()
  val adminPortalUiState by adminPortalViewModel.uiState.collectAsStateWithLifecycle()
  val complaintUiState by complaintViewModel.uiState.collectAsStateWithLifecycle()
  val copy = remember(uiState.selectedLanguage) { localizedCopy(uiState.selectedLanguage) }

  LaunchedEffect(userId, boundRole, isAdmin) {
    if (userId.isNotBlank()) {
      complaintViewModel.configureLazyObservation(
        userId = userId,
        isDriverOrAdmin = boundRole == "driver" || isAdmin,
      )
    }
  }

  LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
    if (adminPortalUiState.isVisible) {
      adminPortalViewModel.closeAndLock()
    }
  }
  val snackbarHostState = remember { SnackbarHostState() }
  val coroutineScope = rememberCoroutineScope()
  val context = LocalContext.current

  val diffTracker = remember(userId) { NotificationDiffTracker() }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

  LaunchedEffect(Unit) {
    RideNotificationCenter.ensureAllChannels(context)
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        !Build.FINGERPRINT.equals("robolectric", ignoreCase = true) &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
    ) {
      notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }

  val latestIsHindi by androidx.compose.runtime.rememberUpdatedState(
    uiState.selectedLanguage == com.example.data.model.AppLanguage.HINDI
  )
  val latestCopy by androidx.compose.runtime.rememberUpdatedState(copy)

  LaunchedEffect(driverRideUiState.activeRide?.rideId, driverRideUiState.bookings) {
    val events =
      diffTracker.onDriverBookingsSnapshot(
        activeRideId = driverRideUiState.activeRide?.rideId,
        bookings = driverRideUiState.bookings,
        isHindi = latestIsHindi,
      )
    events.forEach { event ->
      val suppressDuringReassign =
        event.category == RideNotificationCategory.URGENT_ALERT &&
          (uiState.isAutoReassigning || uiState.autoReassignNotice != null)
      if (!suppressDuringReassign) {
        RideNotificationCenter.dispatch(context, event, uiState.notificationPrefs)
        coroutineScope.launch { snackbarHostState.showSnackbar(event.snackbarMessage) }
      }
    }
  }

  LaunchedEffect(uiState.myBookings) {
    val events =
      diffTracker.onRiderBookingsSnapshot(
        bookings = uiState.myBookings,
        isHindi = latestIsHindi,
      )
    events.forEach { event ->
      RideNotificationCenter.dispatch(context, event, uiState.notificationPrefs)
      coroutineScope.launch { snackbarHostState.showSnackbar(event.snackbarMessage) }
    }
  }

  LaunchedEffect(driverUiState.myApplication?.verifiedPhoneNumber, driverUiState.myApplication?.status) {
    val events =
      diffTracker.onMyKycSnapshot(
        application = driverUiState.myApplication,
        isHindi = latestIsHindi,
      )
    events.forEach { event ->
      RideNotificationCenter.dispatch(context, event, uiState.notificationPrefs)
      coroutineScope.launch { snackbarHostState.showSnackbar(event.snackbarMessage) }
    }
  }

  LaunchedEffect(isAdmin, driverUiState.adminApplications) {
    if (isAdmin) {
      val events =
        diffTracker.onAdminApplicationsSnapshot(
          applications = driverUiState.adminApplications,
          isHindi = latestIsHindi,
        )
      events.forEach { event ->
        RideNotificationCenter.dispatch(context, event, uiState.notificationPrefs)
        coroutineScope.launch { snackbarHostState.showSnackbar(event.snackbarMessage) }
      }
    }
  }

  LaunchedEffect(uiState.activeTab) {
    snackbarHostState.currentSnackbarData?.dismiss()
  }

  LaunchedEffect(driverUiState.successEventId) {
    if (driverUiState.successEventId > 0) {
      val message =
        when (driverUiState.successMessageType) {
          DriverSuccessType.KYC_SUBMITTED -> copy.kycSubmitSuccess
          DriverSuccessType.ADMIN_APPROVED -> copy.adminApprovedToast
          DriverSuccessType.ADMIN_REJECTED -> copy.adminRejectedToast
          null -> null
        }
      if (!message.isNullOrBlank()) {
        snackbarHostState.showSnackbar(message)
      }
    }
  }

  LaunchedEffect(driverRideUiState.toastEventId) {
    if (driverRideUiState.toastEventId > 0) {
      val msg =
        when (driverRideUiState.toastType) {
          DriverRideToastType.RIDE_PUBLISHED -> copy.postRideSuccessToast
          DriverRideToastType.BOOKING_ACCEPTED -> copy.bookingAcceptedToast
          DriverRideToastType.BOOKING_DECLINED -> copy.bookingDeclinedToast
          DriverRideToastType.PASSENGER_ONBOARD -> copy.passengerOnboardSuccess
          DriverRideToastType.TRIP_STARTED -> copy.tripStartedToast
          DriverRideToastType.TRIP_COMPLETED -> copy.tripCompletedToast
          DriverRideToastType.RIDE_CANCELLED -> copy.rideCancelledToast
          DriverRideToastType.REQUEST_ACCEPTED -> copy.requestAcceptedToast
          DriverRideToastType.REQUEST_ALREADY_TAKEN -> copy.requestAlreadyTakenToast
          DriverRideToastType.BOOKING_TIMED_OUT -> copy.bookingTimedOutToast
          null -> null
        }
      if (!msg.isNullOrBlank()) {
        snackbarHostState.showSnackbar(msg)
      }
    }
  }

  LaunchedEffect(uiState.autoReassignEventId) {
    if (uiState.autoReassignEventId > 0) {
      val msg =
        when (val notice = uiState.autoReassignNotice) {
          is AutoReassignNotice.Reassigned ->
            latestCopy.autoReassignedBannerBody(
              oldDriverName = notice.previousDriverName,
              newDriverName = notice.newDriverName,
              boardingPin = notice.boardingPin,
            )
          is AutoReassignNotice.Exhausted ->
            latestCopy.autoReassignNoDriverBody(
              oldDriverName = notice.previousDriverName,
              reachedAttemptLimit = notice.reasonExhaustedAttempts,
            )
          null -> null
        }
      if (!msg.isNullOrBlank()) {
        snackbarHostState.showSnackbar(msg)
      }
    }
  }

  LaunchedEffect(driverUiState.isOfflineError, driverUiState.errorMessage) {
    val msg =
      when {
        driverUiState.isOfflineError -> latestCopy.offlineErrorMessage
        driverUiState.errorMessage != null -> driverUiState.errorMessage
        else -> null
      }
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      driverViewModel.clearError()
    }
  }

  LaunchedEffect(
    driverRideUiState.isOfflineError,
    driverRideUiState.errorMessage,
    driverRideUiState.validationError,
  ) {
    val msg =
      when {
        driverRideUiState.isOfflineError -> latestCopy.offlineErrorMessage
        driverRideUiState.errorMessage == "CANNOT_CANCEL_ONBOARD" -> latestCopy.cancelBlockedOnboardNote
        driverRideUiState.errorMessage != null -> driverRideUiState.errorMessage
        driverRideUiState.validationError -> latestCopy.postRideValidationError
        else -> null
      }
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      driverRideViewModel.clearError()
    }
  }

  LaunchedEffect(uiState.gpsErrorEventId) {
    val errType = uiState.gpsErrorType
    if (uiState.gpsErrorEventId > 0 && errType != null) {
      val msg =
        when (errType) {
          GpsErrorType.PERMISSION_DENIED -> copy.gpsPermissionDeniedError
          GpsErrorType.GPS_DISABLED -> copy.gpsDisabledError
          GpsErrorType.UNAVAILABLE -> copy.gpsUnavailableError
        }
      val action = if (errType == GpsErrorType.GPS_DISABLED) copy.enableGpsAction else null
      val res = snackbarHostState.showSnackbar(message = msg, actionLabel = action)
      if (res == SnackbarResult.ActionPerformed && errType == GpsErrorType.GPS_DISABLED) {
        LocationHelper.openLocationSettings(context)
      }
      mainViewModel.clearGpsError()
    }
  }

  LaunchedEffect(driverRideUiState.gpsErrorEventId) {
    val errType = driverRideUiState.gpsErrorType
    if (driverRideUiState.gpsErrorEventId > 0 && errType != null) {
      val msg =
        when (errType) {
          GpsErrorType.PERMISSION_DENIED -> copy.gpsPermissionDeniedError
          GpsErrorType.GPS_DISABLED -> copy.gpsDisabledError
          GpsErrorType.UNAVAILABLE -> copy.gpsUnavailableError
        }
      val action = if (errType == GpsErrorType.GPS_DISABLED) copy.enableGpsAction else null
      val res = snackbarHostState.showSnackbar(message = msg, actionLabel = action)
      if (res == SnackbarResult.ActionPerformed && errType == GpsErrorType.GPS_DISABLED) {
        LocationHelper.openLocationSettings(context)
      }
      driverRideViewModel.clearGpsError()
    }
  }

  LaunchedEffect(boundRole, isAdmin) {
    if (boundRole == "driver" && uiState.activeTab != MainTab.DRIVER) {
      mainViewModel.selectTab(MainTab.DRIVER)
    } else if (boundRole != "driver" && !isAdmin && uiState.activeTab == MainTab.DRIVER) {
      mainViewModel.selectTab(MainTab.RIDER)
    }
  }

  val homeTab = if (boundRole == "driver") MainTab.DRIVER else MainTab.RIDER
  BackHandler(
    enabled =
      uiState.activeTab != homeTab &&
        !(uiState.activeTab == MainTab.DRIVER && driverUiState.subRoute != DriverSubRoute.GATE)
  ) {
    mainViewModel.selectTab(homeTab)
  }

  BackHandler(
    enabled = uiState.activeTab == MainTab.DRIVER && driverUiState.subRoute != DriverSubRoute.GATE
  ) {
    if (driverUiState.subRoute == DriverSubRoute.POST_RIDE) {
      driverViewModel.openDriverDashboard()
    } else {
      driverViewModel.backToGate()
    }
  }

  val showStandardTopBar = uiState.activeTab == MainTab.DRIVER

  Scaffold(
    modifier = Modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets =
      if (showStandardTopBar) WindowInsets.safeDrawing else WindowInsets(0, 0, 0, 0),
    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    topBar = {
      if (showStandardTopBar) {
        DesiRideTopAppBar(
          language = uiState.selectedLanguage,
          copy = copy,
          onToggleLanguage = mainViewModel::toggleLanguage,
          boundPhoneNumber = boundPhoneNumber,
          boundFullName = boundFullName,
          boundCarrierName = boundCarrierName,
          boundRole = boundRole,
          isDarkTheme = uiState.isDarkTheme,
          onToggleTheme = mainViewModel::toggleTheme,
          notificationPrefs = uiState.notificationPrefs,
          onSetAlertsEnabled = mainViewModel::setAlertsEnabled,
          onSetSoundEnabled = mainViewModel::setSoundEnabled,
          onSetVibrationEnabled = mainViewModel::setVibrationEnabled,
          emergencyContacts = uiState.emergencyContacts,
          onAddEmergencyContact = mainViewModel::addEmergencyContact,
          onRemoveEmergencyContact = mainViewModel::removeEmergencyContact,
          userGpsLocation = uiState.userGpsLocation,
          onLogoutRebindSim = onLogoutRebindSim,
          onSwitchGoogleAccount = onSwitchGoogleAccount,
          onUpgradeToDriver = onUpgradeToDriver,
          onSecretAdminTrigger = { adminPortalViewModel.openSecretVaultGate(isAdmin) },
          onOpenComplaints = {
            complaintViewModel.openComplaints(
              reporterRole = if (uiState.activeTab == MainTab.DRIVER || boundRole == "driver") "driver" else "rider",
              riderBookings = uiState.myBookings,
              driverActiveRide = driverRideUiState.activeRide,
              driverActiveBookings = driverRideUiState.bookings,
              driverUserId = userId,
            )
          },
        )
      }
    },
    bottomBar = {
      if (boundRole != "driver" || isAdmin) {
        DesiRideBottomBar(
          activeTab = uiState.activeTab,
          role = if (isAdmin) "driver" else boundRole,
          copy = copy,
          onSelectTab = mainViewModel::selectTab,
        )
      }
    },
  ) { innerPadding ->
    Crossfade(
      targetState = uiState.activeTab,
      label = "main_tab_crossfade",
      modifier = Modifier.padding(innerPadding),
    ) { tab ->
      when (tab) {
        MainTab.RIDER ->
          RiderHomeScreen(
            uiState = uiState,
            language = uiState.selectedLanguage,
            copy = copy,
            boundPhoneNumber = boundPhoneNumber,
            boundFullName = boundFullName,
            boundSelfieBase64 = boundSelfieBase64,
            boundCarrierName = boundCarrierName,
            boundRole = boundRole,
            currentUserId = userId,
            onToggleLanguage = mainViewModel::toggleLanguage,
            onToggleTheme = mainViewModel::toggleTheme,
            onSetAlertsEnabled = mainViewModel::setAlertsEnabled,
            onSetSoundEnabled = mainViewModel::setSoundEnabled,
            onSetVibrationEnabled = mainViewModel::setVibrationEnabled,
            onAddEmergencyContact = mainViewModel::addEmergencyContact,
            onRemoveEmergencyContact = mainViewModel::removeEmergencyContact,
            onLogoutRebindSim = onLogoutRebindSim,
            onSwitchGoogleAccount = onSwitchGoogleAccount,
            onUpgradeToDriver = onUpgradeToDriver,
            onSecretAdminTrigger = { adminPortalViewModel.openSecretVaultGate(isAdmin) },
            onOpenComplaints = {
              complaintViewModel.openComplaints(
                reporterRole = "rider",
                riderBookings = uiState.myBookings,
                driverActiveRide = driverRideUiState.activeRide,
                driverActiveBookings = driverRideUiState.bookings,
                driverUserId = userId,
              )
            },
            onRefreshGpsLocation = { recenter ->
              mainViewModel.refreshGpsLocation(context, recenterMap = recenter)
            },
            onRecenterMap = { mainViewModel.requestMapRecenter(context) },
            onOpenSearchSheet = mainViewModel::openSearchSheet,
            onCloseSearchSheet = mainViewModel::closeSearchSheet,
            onSearchQueryChanged = mainViewModel::onSearchQueryChanged,
            onRetrySearch = mainViewModel::retrySearch,
            onUseTypedSearchPlace = mainViewModel::useTypedSearchPlace,
            onSelectSearchPlace = mainViewModel::selectSearchPlace,
            onUseCurrentGpsForSearch = { mainViewModel.useCurrentGpsForActiveSearch(context) },
            onEnterMapPickMode = mainViewModel::enterMapPickMode,
            onMapCenterChanged = mainViewModel::onMapCenterChanged,
            onConfirmMapPin = mainViewModel::confirmMapPickedLocation,
            onCancelMapPin = mainViewModel::cancelMapPickMode,
            onSwapLocations = mainViewModel::swapLocations,
            onClearFilters = mainViewModel::clearFilters,
            onAddStopClick = mainViewModel::openAddStopSearch,
            onEditStopClick = mainViewModel::openEditStopSearch,
            onRemoveStopClick = mainViewModel::removeIntermediateStop,
            onMoveStopClick = mainViewModel::moveIntermediateStop,
            onSelectVehicleFilter = mainViewModel::selectVehicleFilter,
            onSelectRideCard = mainViewModel::selectRideCard,
            onClearSelectedRidePreview = mainViewModel::clearSelectedRidePreview,
            onRefreshLiveRides = {
              val ref = uiState.pickupLocation
              val lat = ref?.latitude ?: uiState.userGpsLocation.latitude
              val lng = ref?.longitude ?: uiState.userGpsLocation.longitude
              mainViewModel.startObservingLiveRides(lat, lng, forceRestart = true)
            },
            onOpenDriverMode = if (isAdmin || boundRole == "driver") {
              { mainViewModel.selectTab(MainTab.DRIVER) }
            } else {
              null
            },
            onBookClick = { ride ->
              when {
                userId.isNotBlank() && ride.driverUserId == userId -> {
                  coroutineScope.launch {
                    snackbarHostState.showSnackbar(copy.ownRideBookingBlockedError)
                  }
                }
                ride.availableSeats <= 0 -> {
                  coroutineScope.launch {
                    snackbarHostState.showSnackbar(copy.bookingSoldOutAlert)
                  }
                }
                else -> mainViewModel.openBookingDialog(ride, userId)
              }
            },
            onToggleSavePlace = mainViewModel::toggleFavoritePlace,
            onRemoveSavedPlace = mainViewModel::removeFavoritePlace,
            onApplyRecentRoute = mainViewModel::applyRecentRoute,
            onApplyQuickDestination = mainViewModel::applyQuickDestination,
            onCallClick = { ride ->
              val phone = SafeUriHelper.sanitizePhoneForDial(ride.driverPhone)
              if (phone.isBlank()) {
                coroutineScope.launch { snackbarHostState.showSnackbar(copy.dialerErrorText) }
              } else {
                val dialIntent = Intent(Intent.ACTION_DIAL, "tel:$phone".toUri())
                try {
                  context.startActivity(dialIntent)
                } catch (_: ActivityNotFoundException) {
                  coroutineScope.launch { snackbarHostState.showSnackbar(copy.dialerErrorText) }
                }
              }
            },
          )

        MainTab.DRIVER ->
          Crossfade(
            targetState = driverUiState.subRoute,
            label = "driver_subroute_crossfade",
          ) { subRoute ->
            when (subRoute) {
              DriverSubRoute.GATE ->
                DriverGateScreen(
                  uiState = driverUiState,
                  language = uiState.selectedLanguage,
                  copy = copy,
                  onStartOrEditKyc = driverViewModel::openKycForm,
                  onRefreshStatus = {
                    driverViewModel.refreshStatus(userId = userId, isAdmin = isAdmin)
                  },
                  onOpenAdminApproval = driverViewModel::openAdminApproval,
                  onOpenDriverDashboard = driverViewModel::openDriverDashboard,
                  onOpenPostRide = driverViewModel::openPostRide,
                )

              DriverSubRoute.KYC_FORM ->
                DriverKycScreen(
                  uiState = driverUiState,
                  language = uiState.selectedLanguage,
                  copy = copy,
                  onBackClick = driverViewModel::backToGate,
                  onDriverNameChanged = driverViewModel::onDriverNameChanged,
                  onVillageNameChanged = driverViewModel::onVillageNameChanged,
                  onVehicleTypeSelected = driverViewModel::onVehicleTypeSelected,
                  onVehicleNumberChanged = driverViewModel::onVehicleNumberChanged,
                  onLicenseNumberChanged = driverViewModel::onLicenseNumberChanged,
                  onAttachPhotoUri = { slot, uri ->
                    driverViewModel.attachPhotoFromUri(context, slot, uri)
                  },
                  onAttachPhotoBitmap = driverViewModel::attachPhotoFromBitmap,
                  onSubmitKyc = {
                    val phone = boundPhoneNumber?.trim().orEmpty()
                    if (phone.isBlank()) {
                      coroutineScope.launch {
                        snackbarHostState.showSnackbar(copy.simNotVerifiedError)
                      }
                    } else {
                      driverViewModel.submitKyc(
                        context = context,
                        verifiedPhoneNumber = phone,
                      )
                    }
                  },
                  onTermsAcceptedChanged = driverViewModel::onTermsAcceptedChanged,
                )

              DriverSubRoute.ADMIN_APPROVAL ->
                if (isAdmin) {
                  AdminApprovalScreen(
                    uiState = driverUiState,
                    language = uiState.selectedLanguage,
                    copy = copy,
                    onBackClick = driverViewModel::backToGate,
                    onSelectFilter = driverViewModel::setAdminFilter,
                    onApprove = { phone ->
                      driverViewModel.reviewApplication(
                        context = context,
                        verifiedPhoneNumber = phone,
                        approve = true,
                      )
                    },
                    onReject = { phone, reason ->
                      driverViewModel.reviewApplication(
                        context = context,
                        verifiedPhoneNumber = phone,
                        approve = false,
                        rejectionReason = reason,
                      )
                    },
                  )
                } else {
                  DriverGateScreen(
                    uiState = driverUiState,
                    language = uiState.selectedLanguage,
                    copy = copy,
                    onStartOrEditKyc = driverViewModel::openKycForm,
                    onRefreshStatus = {
                      driverViewModel.refreshStatus(userId = userId, isAdmin = false)
                    },
                    onOpenAdminApproval = {},
                  )
                }

              DriverSubRoute.DRIVER_DASHBOARD -> {
                val approvedApp = driverUiState.myApplication
                if (approvedApp != null && approvedApp.status == "approved") {
                  DriverDashboardScreen(
                    uiState = driverRideUiState,
                    driverName = approvedApp.driverName,
                    vehicleType = approvedApp.resolvedVehicleType(),
                    vehicleNumber = approvedApp.vehicleNumber,
                    language = uiState.selectedLanguage,
                    copy = copy,
                    onBackClick = { mainViewModel.selectTab(MainTab.RIDER) },
                    onOpenPostRide = driverViewModel::openPostRide,
                    onMapsNavigationLaunched = { rId, bId, phase, label ->
                      driverRideViewModel.recordMapsNavigationLaunch(
                        rideId = rId,
                        bookingId = bId,
                        phase = phase,
                        label = label,
                      )
                    },
                    onDismissMapsReturnBanner = driverRideViewModel::dismissMapsReturnBanner,
                    onCallPassenger = { phone ->
                      val cleanPhone = SafeUriHelper.sanitizePhoneForDial(phone)
                      if (cleanPhone.isBlank()) {
                        coroutineScope.launch { snackbarHostState.showSnackbar(copy.dialerErrorText) }
                      } else {
                        val dialIntent = Intent(Intent.ACTION_DIAL, "tel:$cleanPhone".toUri())
                        try {
                          context.startActivity(dialIntent)
                        } catch (_: ActivityNotFoundException) {
                          coroutineScope.launch { snackbarHostState.showSnackbar(copy.dialerErrorText) }
                        }
                      }
                    },
                    onAcceptBooking = { booking ->
                      driverRideViewModel.acceptBooking(context, booking)
                    },
                    onDeclineBooking = { booking, onSuccess ->
                      driverRideViewModel.declineBooking(context, booking, onSuccess)
                    },
                    onVerifyBoardingPin = { booking, pin, onSuccess ->
                      driverRideViewModel.verifyBoardingPin(context, booking, pin, onSuccess)
                    },
                    onClearPinError = driverRideViewModel::clearPinError,
                    onStartTrip = { driverRideViewModel.startTrip(context) },
                    onCompleteTrip = { driverRideViewModel.completeTrip(context) },
                    onCancelRide = { driverRideViewModel.cancelRide(context) },
                    driverUpiId = uiState.driverUpiId,
                    onSaveDriverUpiId = mainViewModel::setDriverUpiId,
                    onToggleLiveLocationSharing = {
                      driverRideViewModel.toggleLiveLocationSharing(context)
                    },
                    onNavigationUnavailable = {
                      coroutineScope.launch {
                        snackbarHostState.showSnackbar(copy.mapsAppUnavailableError)
                      }
                    },
                    driverUserId = userId,
                    isAdmin = isAdmin,
                    onOpenAdminApproval = driverViewModel::openAdminApproval,
                    onSetDutyOnline = { online ->
                      driverRideViewModel.setDutyOnline(
                        context = context,
                        online = online,
                        driverKyc = approvedApp,
                      )
                    },
                    onAcceptIncomingRequest = { req ->
                      driverRideViewModel.acceptIncomingRequest(
                        context = context,
                        request = req,
                        driverKyc = approvedApp,
                      )
                    },
                    onSkipIncomingRequest = driverRideViewModel::skipIncomingRequest,
                    onOpenComplaints = {
                      complaintViewModel.openComplaints(
                        reporterRole = "driver",
                        riderBookings = uiState.myBookings,
                        driverActiveRide = driverRideUiState.activeRide,
                        driverActiveBookings = driverRideUiState.bookings,
                        driverUserId = userId,
                      )
                    },
                    onReportPassenger = { rideId, passengerUserId ->
                      complaintViewModel.openComplaints(
                        reporterRole = "driver",
                        riderBookings = uiState.myBookings,
                        driverActiveRide = driverRideUiState.activeRide,
                        driverActiveBookings = driverRideUiState.bookings,
                        driverUserId = userId,
                        preselectRideId = rideId,
                        preselectAgainstUserId = passengerUserId,
                      )
                    },
                  )
                } else {
                  DriverGateScreen(
                    uiState = driverUiState,
                    language = uiState.selectedLanguage,
                    copy = copy,
                    onStartOrEditKyc = driverViewModel::openKycForm,
                    onRefreshStatus = {
                      driverViewModel.refreshStatus(userId = userId, isAdmin = isAdmin)
                    },
                    onOpenAdminApproval = driverViewModel::openAdminApproval,
                  )
                }
              }

              DriverSubRoute.POST_RIDE -> {
                val approvedApp = driverUiState.myApplication
                if (approvedApp != null && approvedApp.status == "approved") {
                  val vehicleType = approvedApp.resolvedVehicleType()
                  PostRideScreen(
                    uiState = driverRideUiState,
                    driverName = approvedApp.driverName,
                    vehicleType = vehicleType,
                    vehicleNumber = approvedApp.vehicleNumber,
                    language = uiState.selectedLanguage,
                    copy = copy,
                    onBackClick = driverViewModel::openDriverDashboard,
                    onOpenSearch = driverRideViewModel::openSearch,
                    onCloseSearch = driverRideViewModel::closeSearch,
                    onSearchQueryChanged = driverRideViewModel::onSearchQueryChanged,
                    onSelectSearchPlace = { place ->
                      driverRideViewModel.selectPlace(place, vehicleType)
                    },
                    onUseCurrentGpsForSearch = {
                      driverRideViewModel.useCurrentGpsForActiveSearch(context, vehicleType)
                    },
                    onEnterMapPickMode = driverRideViewModel::enterMapPickMode,
                    onMapCenterChanged = driverRideViewModel::onMapCenterChanged,
                    onConfirmMapPick = { driverRideViewModel.confirmMapPick(vehicleType) },
                    onCancelMapPick = driverRideViewModel::cancelMapPick,
                    onLandmarkChanged = driverRideViewModel::onLandmarkChanged,
                    onFareInputChanged = driverRideViewModel::onFareInputChanged,
                    onApplyQuickFare = driverRideViewModel::applyQuickFare,
                    onApplySuggestedFare = { driverRideViewModel.applySuggestedFare(vehicleType) },
                    onSelectDeparturePreset = driverRideViewModel::selectDeparturePreset,
                    onSetCustomDepartureTimestamp = driverRideViewModel::setCustomDepartureTimestamp,
                    onStepSeats = { delta -> driverRideViewModel.stepSeats(delta, vehicleType) },
                    onPublishRide = {
                      driverRideViewModel.publishRide(
                        context = context,
                        driverKyc = approvedApp,
                        onPublished = { driverViewModel.openDriverDashboard() },
                      )
                    },
                    onMyLocationClick = {
                      driverRideViewModel.refreshGpsLocation(
                        context = context,
                        recenterMap = true,
                        showErrorOnFailure = true,
                      )
                    },
                    onAddStopClick = driverRideViewModel::openAddStopSearch,
                    onEditStopClick = driverRideViewModel::openEditStopSearch,
                    onEditStopMapPick = driverRideViewModel::openEditStopMapPick,
                    onRemoveStopClick = { index ->
                      driverRideViewModel.removeIntermediateStop(index, vehicleType)
                    },
                    onMoveStopClick = { from, to ->
                      driverRideViewModel.moveIntermediateStop(from, to, vehicleType)
                    },
                    onRetrySearch = driverRideViewModel::retrySearch,
                    onUseTypedSearchPlace = { query ->
                      driverRideViewModel.useTypedSearchPlace(query, vehicleType)
                    },
                  )
                } else {
                  DriverGateScreen(
                    uiState = driverUiState,
                    language = uiState.selectedLanguage,
                    copy = copy,
                    onStartOrEditKyc = driverViewModel::openKycForm,
                    onRefreshStatus = {
                      driverViewModel.refreshStatus(userId = userId, isAdmin = isAdmin)
                    },
                    onOpenAdminApproval = driverViewModel::openAdminApproval,
                  )
                }
              }
            }
          }

        MainTab.BOOKINGS ->
          MyBookingsScreen(
            bookings = uiState.myBookings,
            isLoading = uiState.isLoadingBookings,
            cancellingBookingId = uiState.cancellingBookingId,
            language = uiState.selectedLanguage,
            copy = copy,
            onToggleLanguage = mainViewModel::toggleLanguage,
            onCallDriver = { phone ->
              val cleanPhone = SafeUriHelper.sanitizePhoneForDial(phone)
              if (cleanPhone.isBlank()) {
                coroutineScope.launch { snackbarHostState.showSnackbar(copy.dialerErrorText) }
              } else {
                val dialIntent = Intent(Intent.ACTION_DIAL, "tel:$cleanPhone".toUri())
                try {
                  context.startActivity(dialIntent)
                } catch (_: ActivityNotFoundException) {
                  coroutineScope.launch { snackbarHostState.showSnackbar(copy.dialerErrorText) }
                }
              }
            },
            onCancelBooking = { booking ->
              mainViewModel.cancelBookingAsync(
                booking = booking,
                riderPhone = boundPhoneNumber.orEmpty(),
                isOnline = mainViewModel.isNetworkAvailable(context),
                onSuccess = {
                  coroutineScope.launch {
                    snackbarHostState.showSnackbar(copy.seatCancelledToast)
                  }
                },
                onError = { err ->
                  coroutineScope.launch { snackbarHostState.showSnackbar(err) }
                },
              )
            },
            onFindRideClick = { mainViewModel.selectTab(MainTab.RIDER) },
            trackedRidesById = uiState.trackedRidesById,
            userGpsLocation = uiState.userGpsLocation,
            hasRealGpsFix = uiState.hasRealGpsFix,
            isDarkTheme = uiState.isDarkTheme,
            bookingsError = uiState.bookingsError,
            onRetryBookings = {
              val phone = boundPhoneNumber.orEmpty()
              if (phone.isNotBlank() && userId.isNotBlank()) {
                mainViewModel.startObservingMyBookings(
                  riderPhone = phone,
                  riderUserId = userId,
                  forceRestart = true,
                )
              }
            },
            onQuickRebook = mainViewModel::quickRebookFromBooking,
            onDriverArrivingAlert = { msg ->
              coroutineScope.launch { snackbarHostState.showSnackbar(msg) }
            },
            isAutoReassigning = uiState.isAutoReassigning,
            autoReassignNotice = uiState.autoReassignNotice,
            onDismissAutoReassignNotice = mainViewModel::clearAutoReassignNotice,
            onOpenComplaints = {
              complaintViewModel.openComplaints(
                reporterRole = "rider",
                riderBookings = uiState.myBookings,
                driverActiveRide = driverRideUiState.activeRide,
                driverActiveBookings = driverRideUiState.bookings,
                driverUserId = userId,
              )
            },
            onReportBooking = { booking ->
              complaintViewModel.openComplaints(
                reporterRole = "rider",
                riderBookings = uiState.myBookings,
                driverActiveRide = driverRideUiState.activeRide,
                driverActiveBookings = driverRideUiState.bookings,
                driverUserId = userId,
                preselectRideId = booking.rideId,
                preselectBookingId = booking.bookingId,
              )
            },
          )
      }
    }
  }

  val activeDialogRide = uiState.activeBookingDialogRide
  if (activeDialogRide != null) {
    val fallbackMatch = uiState.nearestFallbackRides.firstOrNull { it.ride.id == activeDialogRide.id }
    val hasPickupPin = uiState.pickupLocation != null || uiState.hasRealGpsFix
    SeatBookingBottomSheet(
      ride = activeDialogRide,
      language = uiState.selectedLanguage,
      copy = copy,
      alreadyBookedSeats = uiState.bookedSeatsByRideId[activeDialogRide.id] ?: 0,
      isOffPathBooking = fallbackMatch != null,
      offPathDetourKm = fallbackMatch?.offPathDetourKm ?: 0.0,
      hasPickupLocation = hasPickupPin,
      isRideUnavailable = uiState.isBookingDialogRideUnavailable,
      onRefreshRides = {
        val ref = uiState.pickupLocation
        val lat = ref?.latitude ?: uiState.userGpsLocation.latitude
        val lng = ref?.longitude ?: uiState.userGpsLocation.longitude
        mainViewModel.clearBookingSoldOutError()
        mainViewModel.startObservingLiveRides(lat, lng, forceRestart = true)
      },
      isBookingInProgress = uiState.isBookingInProgress,
      soldOutError = uiState.bookingSoldOutError,
      onDismiss = mainViewModel::dismissBookingDialog,
      onConfirm = { seats, pickupNote ->
        val effectivePickup =
          uiState.pickupLocation
            ?: if (uiState.hasRealGpsFix) {
              com.example.data.model.PlaceLocation(
                id = "gps_${uiState.userGpsLocation.latitude}_${uiState.userGpsLocation.longitude}",
                name = copy.pickupAutoGpsTag,
                nameHindi = copy.pickupAutoGpsTag,
                locality = uiState.detectedCityDistrict,
                latitude = uiState.userGpsLocation.latitude,
                longitude = uiState.userGpsLocation.longitude,
                isCurrentGps = true,
              )
            } else {
              null
            }
        mainViewModel.confirmSeatBookingAsync(
          ride = activeDialogRide,
          riderPhone = boundPhoneNumber.orEmpty(),
          riderName = boundFullName.orEmpty().trim().ifBlank { "Desiride Passenger" },
          seatCount = seats,
          pickupNote = pickupNote,
          pickupLocation = effectivePickup,
          phoneVerifiedViaHint = isPhoneHintVerified,
          currentUserId = userId,
          isOnline = mainViewModel.isNetworkAvailable(context),
          onSuccess = { confirmed ->
            mainViewModel.selectTab(MainTab.BOOKINGS)
            coroutineScope.launch {
              snackbarHostState.showSnackbar(
                copy.bookingSuccessMessage(
                  seats = confirmed.seatsBooked,
                  driverName = confirmed.driverName,
                )
              )
            }
          },
          onError = { err ->
            coroutineScope.launch { snackbarHostState.showSnackbar(err) }
          },
        )
      },
    )
  }

  if (adminPortalUiState.isVisible && isAdmin) {
    if (!adminPortalUiState.isVaultUnlocked) {
      AdminVaultGateScreen(
        adminEmail = adminEmail.ifBlank { DriverKycRepository.ADMIN_EMAIL },
        language = uiState.selectedLanguage,
        errorMessage = adminPortalUiState.vaultError,
        onUnlockSuccess = { adminPortalViewModel.unlockVault(isAdmin = isAdmin) },
        onAuthError = adminPortalViewModel::setVaultError,
        onCancel = adminPortalViewModel::closeAndLock,
      )
    } else {
      AdminPortalScreen(
        portalState = adminPortalUiState,
        driverUiState = driverUiState,
        adminEmail = adminEmail.ifBlank { DriverKycRepository.ADMIN_EMAIL },
        language = uiState.selectedLanguage,
        copy = copy,
        onSelectTab = adminPortalViewModel::selectTab,
        onRefresh = adminPortalViewModel::refreshData,
        onLockAndExit = adminPortalViewModel::closeAndLock,
        onSelectKycFilter = driverViewModel::setAdminFilter,
        onApproveKyc = { phone ->
          driverViewModel.reviewApplication(
            context = context,
            verifiedPhoneNumber = phone,
            approve = true,
          )
        },
        onRejectKyc = { phone, reason ->
          driverViewModel.reviewApplication(
            context = context,
            verifiedPhoneNumber = phone,
            approve = false,
            rejectionReason = reason,
          )
        },
        onRideFilterChange = adminPortalViewModel::setRideFilter,
        onRideSearchChange = adminPortalViewModel::onRideSearchChanged,
        onModerateRide = { ride, newStatus ->
          adminPortalViewModel.updateRideStatus(
            context = context,
            rideId = ride.rideId,
            newStatus = newStatus,
            successNotice =
              if (uiState.selectedLanguage == com.example.data.model.AppLanguage.HINDI) {
                "सवारी की स्थिति अपडेट हो गई।"
              } else {
                "Ride status updated."
              },
          )
        },
        onUserFilterChange = adminPortalViewModel::setUserFilter,
        onUserSearchChange = adminPortalViewModel::onUserSearchChanged,
        onUpdateUserRole = { targetUser, role, driverStatus ->
          adminPortalViewModel.updateUserRole(
            context = context,
            phoneNumber = targetUser.verifiedPhoneNumber,
            newRole = role,
            newDriverStatus = driverStatus,
            successNotice =
              if (uiState.selectedLanguage == com.example.data.model.AppLanguage.HINDI) {
                "यूज़र एक्सेस अपडेट हो गया।"
              } else {
                "User access updated."
              },
          )
        },
        currentAdminUid = userId,
        onBlockOrUnblockUser = { targetUser, blocked, reason ->
          adminPortalViewModel.setUserBlocked(
            context = context,
            user = targetUser,
            blocked = blocked,
            reason = reason,
            successNotice =
              if (blocked) copy.adminBlockSuccessNotice else copy.adminUnblockSuccessNotice,
            selfBlockNotice = copy.adminCannotBlockSelfError,
          )
        },
        onComplaintFilterChange = adminPortalViewModel::setComplaintFilter,
        onComplaintSearchChange = adminPortalViewModel::onComplaintSearchChanged,
        onUpdateComplaintStatus = { complaint, status, note ->
          adminPortalViewModel.updateComplaintStatus(
            context = context,
            complaintId = complaint.complaintId,
            newStatus = status,
            adminNote = note,
            successNotice =
              if (uiState.selectedLanguage == com.example.data.model.AppLanguage.HINDI) {
                "शिकायत की स्थिति अपडेट हो गई।"
              } else {
                "Complaint status updated."
              },
          )
        },
        onSaveVerificationConfig = { enabled, rawDid ->
          adminPortalViewModel.saveVerificationConfig(
            context = context,
            enabled = enabled,
            rawDidNumber = rawDid,
            successNotice =
              if (uiState.selectedLanguage == com.example.data.model.AppLanguage.HINDI) {
                "सत्यापन सेटिंग सेव हो गई।"
              } else {
                "Verification settings saved."
              },
          )
        },
        onRotateWebhookSecret = {
          adminPortalViewModel.rotateWebhookSecret(
            context = context,
            successNotice =
              if (uiState.selectedLanguage == com.example.data.model.AppLanguage.HINDI) {
                "नया वेबहुक सीक्रेट तैयार हो गया।"
              } else {
                "New webhook secret generated."
              },
          )
        },
        onDismissGeneratedSecret = adminPortalViewModel::dismissGeneratedWebhookSecret,
      )
    }
  }

  if (complaintUiState.isVisible) {
    val activeGps =
      if (complaintUiState.reporterRole == "driver" && driverRideUiState.hasRealGpsFix) {
        driverRideUiState.userGpsLocation
      } else {
        uiState.userGpsLocation
      }
    val hasGps =
      if (complaintUiState.reporterRole == "driver") {
        driverRideUiState.hasRealGpsFix || uiState.hasRealGpsFix
      } else {
        uiState.hasRealGpsFix
      }
    ComplaintsFullScreenDialog(
      uiState = complaintUiState,
      language = uiState.selectedLanguage,
      userGpsLocation = activeGps,
      hasRealGpsFix = hasGps,
      onSelectTab = complaintViewModel::selectTab,
      onSelectRideOption = { key ->
        complaintViewModel.selectRideOption(
          key = key,
          driverUserId = userId,
          driverActiveRide = driverRideUiState.activeRide,
          driverActiveBookings = driverRideUiState.bookings,
        )
      },
      onSelectParticipant = complaintViewModel::selectParticipant,
      onSelectCategory = complaintViewModel::selectCategory,
      onSelectSeverity = complaintViewModel::selectSeverity,
      onDescriptionChanged = complaintViewModel::onDescriptionChanged,
      onToggleAttachLocation = complaintViewModel::setAttachLiveLocation,
      onSubmit = {
        complaintViewModel.submitComplaint(
          context = context,
          reporterName = boundFullName.orEmpty().trim().ifBlank {
            if (complaintUiState.reporterRole == "driver") {
              driverUiState.myApplication?.driverName.orEmpty()
            } else {
              "Desiride User"
            }
          },
          reporterPhone = boundPhoneNumber.orEmpty(),
          userGpsLocation = activeGps,
          hasRealGpsFix = hasGps,
          onSuccess = { saved ->
            coroutineScope.launch {
              snackbarHostState.showSnackbar(
                if (uiState.selectedLanguage == com.example.data.model.AppLanguage.HINDI) {
                  "शिकायत दर्ज हो गई (ID: ${saved.complaintId.take(16)})"
                } else {
                  "Complaint submitted (ID: ${saved.complaintId.take(16)})"
                }
              )
            }
          },
        )
      },
      onDismiss = complaintViewModel::closeComplaints,
    )
  }
}
