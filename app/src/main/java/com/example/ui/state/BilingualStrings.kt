package com.example.ui.state

import com.example.data.model.AppLanguage

interface LocalizedCopy {
  val language: AppLanguage
  val appTitle: String
  val riderTab: String
  val driverTab: String
  val bookingsTab: String
  val riderSubtitle: String
  val riderGreetingPrefix: String
  val zeroCommissionBannerTitle: String
  val zeroCommissionBannerSubtitle: String
  val fromLabel: String
  val toLabel: String
  val pickupBarPlaceholder: String
  val dropBarPlaceholder: String
  val allStopsLabel: String
  val clearFiltersLabel: String
  val availableRidesHeader: String
  val verifiedDriverBadge: String
  val localDriverLabel: String
  val villagePrefix: String
  val perSeatSuffix: String
  val bookSeatButton: String
  val callDriverButton: String
  val fullSeatsLabel: String
  val bookedSessionBadge: String
  val emptyFilterTitle: String
  val emptyFilterSubtitle: String
  val showAllRidesButton: String
  val dialogTitle: String
  val dialogSelectSeats: String
  val dialogTotalFare: String
  val dialogCancel: String
  val dialogConfirm: String
  val driverPlaceholderTitle: String
  val driverPlaceholderSubtitle: String
  val driverPlaceholderChip: String
  val driverPlaceholderAction: String
  val bookingsPlaceholderTitle: String
  val bookingsPlaceholderSubtitle: String
  val bookingsPlaceholderChip: String
  val bookingsFindRideButton: String
  val dialerErrorText: String
  val departureLabel: String
  val offlineErrorMessage: String
  // Map & Pan-India Search
  val myLocationButton: String
  val pickOnMapButton: String
  val pickPickupPinButton: String
  val pickDropPinButton: String
  val dragMapToPinHint: String
  val reverseGeocodingLoading: String
  val searchPickupTitle: String
  val searchDropTitle: String
  val searchInputPlaceholder: String
  val useCurrentGpsLabel: String
  val popularNearbyHeader: String
  val searchingPlacesLabel: String
  val noPlacesFoundLabel: String
  val suggestedFareTitle: String
  val calculatingRouteLabel: String
  val offlineRouteBadge: String
  val allVehiclesFilterLabel: String
  val pickupCorridorTitle: String
  val authWelcomeTitle: String
  val authWelcomeSubtitle: String
  val authGoogleButton: String
  val authSigningInLabel: String
  val simVerifiedBadgeText: String
  val profileRebindLabel: String
  val sessionDialogTitle: String
  val sessionDialogHint: String
  val switchGoogleAccountButton: String
  val logoutRebindSimButton: String
  val closeButton: String
  val simBindingHeroTitle: String
  val simBindingHeroSubtitle: String
  val simNotVerifiedError: String
  val simNumberMismatchError: String
  val simSwapLockedNotice: String
  val simPermissionTitle: String
  val simPermissionBody: String
  val simPermissionButton: String
  val selectSimSlotLabel: String
  val simSlotActiveCarrier: String
  val simSlotNoSimLabel: String
  val demoSimButtonLabel: String
  val demoSimActiveLabel: String
  val missedCallVerifyButton: String
  val missedCallDialogTitle: String
  val missedCallDialogBody: String
  val missedCallDialButton: String
  val phoneInputTitle: String
  val verifySimActionButton: String
  val zeroOtpTrustNote: String
  val setupScreenTitle: String
  val setupScreenSubtitle: String
  val setupRiderTitle: String
  val setupRiderSubtitle: String
  val setupDriverTitle: String
  val setupDriverSubtitle: String
  val setupDriverLockTitle: String
  val setupFullNameLabel: String
  val setupSelfieTitle: String
  val setupCaptureSelfieButton: String
  val setupRetakeSelfieButton: String
  val setupPinLabel: String
  val setupPinHelper: String
  val setupBiometricTitle: String
  val setupBiometricSubtitle: String
  val setupCompleteButton: String
  val setupRiderCompleteButton: String
  val setupDriverCompleteButton: String
  val setupSavingLabel: String
  val setupValidationError: String
  val setupCameraUnavailableError: String
  val checkingExistingAccountLabel: String
  val existingAccountAutoNote: String
  val unlockScreenTitle: String
  val unlockSimLockedBadge: String
  val unlockBiometricButton: String
  val unlockEnterPinPrompt: String
  val unlockWrongPinError: String
  val unlockConfirmButton: String
  val unlockRebindButton: String
  val driverGateTitle: String
  val driverGateSubtitle: String
  val driverStartKycButton: String
  val driverOpenAdminButton: String
  val driverPendingTitle: String
  val driverPendingSubtitle: String
  val driverRefreshStatusButton: String
  val driverUpdateKycButton: String
  val driverRejectedTitle: String
  val driverResubmitKycButton: String
  val driverVerifiedTitle: String
  val driverVerifiedSubtitle: String
  val driverPhase5ReadyNote: String
  val kycScreenTitle: String
  val kycScreenSubtitle: String
  val kycDriverNameLabel: String
  val kycVillageLabel: String
  val kycVehicleTypeLabel: String
  val kycVehicleNumberLabel: String
  val kycVehicleNumberHint: String
  val kycLicenseNumberLabel: String
  val kycPhotoSectionTitle: String
  val kycSelfieLabel: String
  val kycPlatePhotoLabel: String
  val kycIdPhotoLabel: String
  val kycSelectPhotoButton: String
  val kycCameraPhotoButton: String
  val kycRetakeButton: String
  val kycSubmitButton: String
  val kycSubmittingLabel: String
  val kycValidationError: String
  val kycSubmitSuccess: String
  val adminTitle: String
  val adminSubtitle: String
  val adminFilterPending: String
  val adminFilterApproved: String
  val adminFilterRejected: String
  val adminEmptyPending: String
  val adminEmptyFiltered: String
  val adminApproveButton: String
  val adminRejectButton: String
  val adminTapToExpandHint: String
  val adminRejectDialogTitle: String
  val adminRejectReasonLabel: String
  val adminConfirmRejectButton: String
  val adminApprovedToast: String
  val adminRejectedToast: String
  // Phase 5 — Approved Driver Dashboard & Post-Ride
  val driverOpenDashboardButton: String
  val driverPostRideButton: String
  val driverDashboardTitle: String
  val driverDashboardSubtitle: String
  val liveOnMapBadge: String
  val tripInProgressBadge: String
  val noActiveRideTitle: String
  val noActiveRideSubtitle: String
  val activeRideAlreadyExistsWarning: String
  val geohashIndexedLabel: String
  val expectedCollectionLabel: String
  val passengerManifestTitle: String
  val passengerManifestEmptyTitle: String
  val passengerManifestEmptySubtitle: String
  val callPassengerButton: String
  val verifyBoardingPinButton: String
  val boardingPinLabel: String
  val savedPlacesTitle: String
  val saveFavoritePrompt: String
  val homePlaceTitle: String
  val workPlaceTitle: String
  val stationPlaceTitle: String
  val marketPlaceTitle: String
  val saveAsFavoriteButton: String
  val savedPlaceAddedToast: String
  val sosButtonLabel: String
  val sosDialogTitle: String
  val sosDialogBody: String
  val call112Button: String
  val sendWhatsAppSosButton: String
  val sendSmsSosButton: String
  val emergencyContactsHeader: String
  val addContactButton: String
  val darkModeLabel: String
  val lightModeLabel: String
  val boardingStatusConfirmed: String
  val boardingStatusWaiting: String
  val boardingStatusAccepted: String
  val boardingStatusOnboard: String
  val boardingStatusCompleted: String
  val boardingStatusCancelled: String
  val acceptBookingButton: String
  val declineBookingButton: String
  val declineDialogTitle: String
  val declineDialogBody: String
  val declineDialogConfirm: String
  val bookingAcceptedToast: String
  val bookingDeclinedToast: String
  val statusWaitingForDriverLabel: String
  val statusAcceptedByDriverLabel: String
  val pinWaitForAcceptInstruction: String
  val pinAcceptedShareInstruction: String
  val notifSettingsTitle: String
  val notifAlertsToggle: String
  val notifSoundToggle: String
  val notifVibrationToggle: String
  val notifTestButton: String
  val notifPermissionHint: String
  val notifOpenSettingsButton: String
  val notifTestTitle: String
  val notifTestBody: String
  val payViaUpiButton: String
  val upiFallbackDialogTitle: String
  val upiFallbackDialogBody: String
  val upiCopiedToast: String
  val showQrCodeButton: String
  val driverQrDialogTitle: String
  val driverVpaLabel: String
  val copyUpiIdButton: String
  val zeroCommissionNote: String
  val dialogClose: String
  val offlineMapBadge: String
  val pinDialogTitle: String
  val pinDialogSubtitle: String
  val pinDialogInputLabel: String
  val pinDialogConfirmButton: String
  val pinDialogWrongError: String
  val passengerOnboardSuccess: String
  val startTripButton: String
  val completeTripButton: String
  val cancelRideButton: String
  val cancelBlockedOnboardNote: String
  val confirmCompleteTitle: String
  val confirmCompleteBody: String
  val confirmCancelTitle: String
  val confirmCancelBody: String
  val tripStartedToast: String
  val tripCompletedToast: String
  val rideCancelledToast: String
  val postRideTitle: String
  val postRideSubtitle: String
  val postRideLandmarkLabel: String
  val postRideLandmarkHint: String
  val postRideRoutePreviewTitle: String
  val postRideSmartFareTitle: String
  val postRideSmartFareSubtitle: String
  val postRideCustomFareLabel: String
  val postRideApplySuggested: String
  val postRideDepartureTitle: String
  val postRideDepartNow: String
  val postRideDepart15m: String
  val postRideDepart30m: String
  val postRideDepart1h: String
  val postRideScheduleCustom: String
  val postRideSeatsTitle: String
  val postRidePublishButton: String
  val postRidePublishingLabel: String
  val postRideSuccessToast: String
  val postRideValidationError: String
  val postRidePickupNotePrefix: String
  val postRideSeatsBookedSuffix: String
  val postRideCollectFarePrefix: String
  val postRideConfirmDateTitle: String
  val postRideConfirmTimeTitle: String
  val postRideNextTimeButton: String
  val postRideDoneButton: String
  // Phase 6 — Live Rider Geohash Queries, Atomic Booking Sheet & My Bookings
  val liveRidesLoadingLabel: String
  val liveRidesOfflineHint: String
  val liveRidesEmptyTitle: String
  val liveRidesEmptySubtitle: String
  val tapRideToViewRouteHint: String
  val showingRideRouteBadge: String
  val clearRoutePreviewButton: String
  val bookingPickupNoteLabel: String
  val bookingPickupNoteHint: String
  val bookingPayCashUpiNote: String
  val bookingConfirmingLabel: String
  val bookingSoldOutAlert: String
  val bookingRideUnavailableAlert: String
  val bookingOfflineError: String
  val bookingPhoneMissingError: String
  val bookingPermissionDeniedError: String
  val bookingServerUnavailableError: String
  val bookingNotCancellableError: String
  val bookingNoPickupPinWarning: String
  val bookingRefreshRidesButton: String
  val bookingsLoadErrorTitle: String
  val bookingGenericError: String
  val myBookingsTitle: String
  val myBookingsSubtitle: String
  val myBookingsActiveSection: String
  val myBookingsPastSection: String
  val myBookingsEmptyTitle: String
  val myBookingsEmptySubtitle: String
  val myBookingsLoadingLabel: String
  val myBookingsOfflineBadge: String
  val boardingPinShareInstruction: String
  val callDriverFullButton: String
  val shareWhatsAppButton: String
  val cancelSeatButton: String
  val cancellingSeatLabel: String
  val cancelSeatDialogTitle: String
  val cancelSeatDialogBody: String
  val keepSeatButton: String
  val confirmCancelSeatButton: String
  val seatCancelledToast: String
  val statusConfirmedLabel: String
  val statusOnboardLabel: String
  val statusCompletedLabel: String
  val statusCancelledLabel: String
  val bookingConfirmedNotifTitle: String
  val gpsLocatingLabel: String
  val gpsRefiningLabel: String
  val defaultCityWaitingLabel: String
  val gpsPermissionDeniedError: String
  val gpsDisabledError: String
  val gpsUnavailableError: String
  val enableGpsAction: String
  val gpsApproximateBannerTitle: String
  val gpsApproximateBannerAction: String
  val gpsWeakAccuracyHint: String
  fun gpsAccuracyChip(meters: Int): String
  val stepOneOfTwoLabel: String
  val stepTwoOfTwoLabel: String
  val orEnterManuallyLabel: String
  val phoneVerifiedViaGoogleChip: String
  val phoneManualEntryChip: String
  val phoneErrorIncomplete: String
  val phoneErrorStartDigit: String
  val phoneErrorDummy: String
  val manualConfirmDialogTitle: String
  val manualConfirmDialogBody: String
  val manualConfirmYesButton: String
  val manualConfirmEditButton: String
  val phoneAlreadyLinkedError: String
  val trustFreeBadge: String
  val trustNoOtpBadge: String
  val trustNoPermissionBadge: String
  val changeNumberInlineButton: String
  val setupMissingChecklistTitle: String
  val setupCheckNameItem: String
  val setupCheckSelfieItem: String
  val setupCheckPinItem: String
  val accountRoleTitle: String
  val accountRoleRiderTitle: String
  val accountRoleRiderSubtitle: String
  val accountRoleDriverTitle: String
  val accountRoleDriverSubtitle: String
  val profileUpgradeToDriver: String
  val profileUpgradePromptTitle: String
  val profileUpgradePromptBody: String
  val profileUpgradeConfirmButton: String
  val profileUpgradeSuccess: String
  val roleBadgeRider: String
  val roleBadgeDriver: String
  // Live Driver Tracking
  val driverLiveGpsActiveLabel: String
  val driverLiveGpsPausedLabel: String
  val driverLiveGpsToggleOnDesc: String
  val driverLiveGpsToggleOffDesc: String
  val trackLiveDriverButton: String
  val liveTrackingTitle: String
  val liveTrackingSubtitleApproaching: String
  val liveTrackingSubtitleOnboard: String
  val liveTrackingWaitingGpsLabel: String
  val liveTrackingUpdatedPrefix: String
  val liveTrackingSignalStaleLabel: String
  val liveTrackingRecenterDriverButton: String
  // Daily-use shortcuts & compact driver strip
  val recentRoutesTitle: String
  val driverStatBookedLabel: String
  val driverStatFareLabel: String
  val driverStatOnboardLabel: String

  fun liveDistanceEtaSummary(distanceKm: Double, etaMinutes: Int, isToDrop: Boolean): String =
    if (language == AppLanguage.HINDI) {
      val km = "%.1f".format(distanceKm)
      if (isToDrop) "गंतव्य $km किमी दूर • ~$etaMinutes मिनट"
      else "ड्राइवर $km किमी दूर • ~$etaMinutes मिनट में"
    } else {
      val km = "%.1f".format(distanceKm)
      if (isToDrop) "$km km to drop • ~$etaMinutes min"
      else "$km km away • ~$etaMinutes min"
    }

  fun seatsAvailableLabel(available: Int, total: Int): String =
    when {
      available <= 0 -> fullSeatsLabel
      available == 1 ->
        if (language == AppLanguage.HINDI) "1 सीट बची (कुल $total)" else "1 seat left (of $total)"
      else ->
        if (language == AppLanguage.HINDI) "$available सीटें बचीं (कुल $total)"
        else "$available seats left (of $total)"
    }

  fun bookingSuccessMessage(seats: Int, driverName: String): String =
    if (language == AppLanguage.HINDI) {
      "$seats सीट बुक हो गई! $driverName से पिकअप के लिए कॉल करें।"
    } else {
      "Booked $seats seat(s)! Call $driverName for pickup."
    }

  fun sessionBookingsSummary(count: Int): String =
    if (language == AppLanguage.HINDI) {
      "इस सत्र में बुक की गई सीटें: $count"
    } else {
      "Seats booked in this session: $count"
    }

  fun routeDurationSummary(distanceKm: Double, minutes: Int): String {
    val kmStr = "%.1f".format(distanceKm)
    return if (language == AppLanguage.HINDI) {
      "$kmStr किमी • $minutes मि"
    } else {
      "$kmStr km • $minutes min"
    }
  }

  fun payDirectlyBanner(totalFare: Int): String =
    if (language == AppLanguage.HINDI) {
      "ड्राइवर को सीधे ₹$totalFare नकद या UPI दें"
    } else {
      "Pay ₹$totalFare Cash or UPI directly to Driver"
    }

  fun boardingPinBadgeText(pin: String): String =
    if (language == AppLanguage.HINDI) {
      "बोर्डिंग PIN: $pin — ड्राइवर को यह पिन बताएं"
    } else {
      "Boarding PIN: $pin — Share with Driver"
    }

  val firebaseMissingTitle: String
  val firebaseMissingBody: String
  val firebaseMissingActionTitle: String
  val firebaseMissingActionBody: String
  val firebaseMissingPackageLabel: String
  // Multi-stop via-point route planning
  val addStopButton: String
  val stopLabelPrefix: String
  val stopPlaceholder: String
  val searchStopTitle: String
  val pickStopPinButton: String
  val viaStopsHeader: String
  // Google Sign-In diagnostics & classic fallback
  val authClassicGoogleButton: String
  val authCancelDiagnosticHint: String
  val authSha1MismatchTitle: String
  val authSha1CopyButton: String
  val authSha1CopiedToast: String
  val authDeveloperErrorDetail: String
  val authNetworkErrorDetail: String
  val authConsentErrorDetail: String
  val authRetryHint: String
  // Automatic Phone OTP verification fallback
  val authUsePhoneButton: String
  val phoneFallbackBannerTitle: String
  val phoneFallbackTitle: String
  val phoneFallbackSubtitle: String
  val phoneFallbackInputLabel: String
  val phoneFallbackHintButton: String
  val phoneFallbackSendOtpButton: String
  val phoneFallbackSendingOtpLabel: String
  val phoneFallbackOtpTitle: String
  val phoneFallbackOtpSubtitlePrefix: String
  val phoneFallbackOtpPlaceholder: String
  val phoneFallbackVerifyOtpButton: String
  val phoneFallbackVerifyingOtpLabel: String
  val phoneFallbackResendOtpButton: String
  val phoneFallbackResendInPrefix: String
  val phoneFallbackChangeNumberButton: String
  val phoneFallbackBackToGoogleButton: String
  val phoneFallbackInvalidPhoneError: String
  val phoneFallbackInvalidOtpError: String
  val phoneFallbackNotEnabledError: String
  val phoneFallbackQuotaExceededError: String
  val phoneFallbackSha1Error: String
  val phoneFallbackCodeSentToast: String
  val phoneFallbackVerifiedToast: String
  // In-app update alert
  val updateAvailableTitle: String
  val updateAvailableSubtitlePrefix: String
  val updateDownloadButton: String
  val updateOnPhonePeButton: String
  val updateForceNotice: String
  val updateLaterButton: String
  // Rider smart enhancements
  val badgeCheapest: String
  val badgeFastest: String
  val badgeClosest: String
  val pickupAutoGpsTag: String
  val destinationFocusPrompt: String
  val pickupNotePresetsLabel: String
  val driverArrivingNowTitle: String
  val quickRebookButton: String
  val shareTripButton: String
  // v1.1.0 multi-seat, exact pickup pin, location reliability & zero-cost verification
  val ownRideBadgeLabel: String
  val ownRideBookingBlockedError: String
  val startTripConfirmTitle: String
  val startTripConfirmConfirmButton: String
  val viewPickupPinButton: String
  val navigatePickupButton: String
  val riderPickupPinTitle: String
  val bookedPickupPrefix: String
  val mapsAppUnavailableError: String
  val simPickedVerifiedChip: String
  val verifyByCallChip: String
  val verifyByCallButton: String
  val callVerifiedDoneBadge: String
  val zeroCostVerificationNote: String
  val retrySearchButton: String
  val useTypedPlacePrefix: String
  val samePickupDropError: String
  // Admin account block/unblock & lockout screen
  val accountBlockedTitle: String
  val accountBlockedBody: String
  val accountBlockedReasonPrefix: String
  val accountBlockedPhonePrefix: String
  val accountBlockedWaitHint: String
  val accountBlockedSupportNote: String
  val accountBlockedSignOutButton: String
  val adminBlockSuccessNotice: String
  val adminUnblockSuccessNotice: String
  val adminCannotBlockSelfError: String
  // Instant ride dispatch (Rapido/Uber/Ola model) & Google Maps return flow
  val bookingModeInstantLabel: String
  val bookingModeSharedLabel: String
  val instantDispatchTitle: String
  val instantDispatchSubtitle: String
  val instantVehicleAnyLabel: String
  val instantPickupNotePlaceholder: String
  val requestInstantRideButton: String
  val requestingRideLabel: String
  val findingDriverTitle: String
  val findingDriverSubtitle: String
  val cancelRequestButton: String
  val driverAcceptedRedirectToast: String
  val requestCancelledToast: String
  val requestExpiredNotice: String
  val requestNeedRouteHint: String
  val nearbyRequestsSectionTitle: String
  val nearbyRequestsOnRouteBadge: String
  val acceptRideRequestButton: String
  val skipRideRequestButton: String
  val acceptingRequestLabel: String
  val requestAcceptedToast: String
  val requestAlreadyTakenToast: String
  val noNearbyRequestsHint: String
  val openGoogleMapsRouteButton: String
  val navigateDropButton: String
  val welcomeBackMapsTitle: String
  val welcomeBackPickupAction: String
  val welcomeBackDropAction: String
  val dismissBannerButton: String
  val alongRouteStopsHint: String

  // Smart Auto-Stop Discovery & Smart Match (No 5-Star Ratings)
  val autoStopsFindingLabel: String
  val autoStopsEmptyHint: String
  val autoStopsSectionTitle: String
  val smartBestMatchBadge: String
  val smartMatchScoreSuffix: String
  val smartBookBestMatchButton: String
  val smartRankedRidesHeader: String
  val smartReasonClosest: String
  val smartReasonFastest: String
  val smartReasonMovingNow: String
  val smartReasonBestValue: String
  val smartReasonExactCorridor: String
  val smartEtaPickupPrefix: String
  val smartTripLiveBadge: String
  val smartStationaryLabel: String
  val smartAlongSegmentPrefix: String

  // Nearest-Driver Off-Path Fallback (Rider & Driver)
  val nearestFallbackBannerTitle: String
  val nearestFallbackBannerBody: String
  val nearestFallbackBestMatchBadge: String
  val nearestFallbackListHeader: String
  val smartReasonNearestFallback: String
  val bookingOffPathWarningTitle: String
  val driverOffPathAlertTitle: String
  val driverOffPathDetailPickup: String
  val driverOffPathDetailDrop: String
  val driverOffPathDetailBoth: String
  val driverOffPathDetailDirection: String
  val bookedDropPrefix: String
  // Driver accept timer & auto-reassign
  val bookingTimedOutToast: String
  val urgentAcceptLabel: String
  val riderAutoReassignHint: String
  val autoReassigningBannerText: String
  val autoReassignedBannerTitle: String
  val autoReassignNoDriverTitle: String
  val findAnotherRideButton: String
  // Daily commuter UX helpers
  val searchCardGreeting: String
  val quickPlacesTitle: String
  val tripStepRequested: String
  val tripStepAccepted: String
  val tripStepOnboard: String
  val driverStepPostHint: String
  // Driver Online/Offline Duty Mode (30 km dispatch)
  val dutyOnlineLabel: String
  val dutyOfflineLabel: String
  val dutyOfflineTitle: String
  val dutyOfflineSubtitle: String
  val dutyGoOnlineButton: String
  val dutyPostRouteSecondary: String
  val dutyRadarStripLabel: String
  val dutyWaitingTitle: String
  val dutyWaitingSubtitle: String
  val dutyRequestsHeader: String
  val dutyOnRouteRequestsHeader: String
  val dutyAcceptButton: String
  val dutySkipButton: String
  val dutyGoOfflineConfirmTitle: String
  val dutyGoOfflineConfirmBody: String
  val dutyGoOfflineConfirmAction: String
  val dutyAdminShortcutCd: String

  fun driverAcceptTimerLabel(seconds: Int): String =
    if (language == AppLanguage.HINDI) {
      "स्वीकार करने का समय: ${seconds} सेकंड"
    } else {
      "Accept within ${seconds}s"
    }

  fun riderWaitingAcceptTimerLabel(seconds: Int): String =
    if (language == AppLanguage.HINDI) {
      "ड्राइवर की पुष्टि का इंतज़ार • ${seconds} सेकंड"
    } else {
      "Waiting for driver accept • ${seconds}s"
    }

  fun reassignedFromDriverTag(previousDriverName: String): String =
    if (language == AppLanguage.HINDI) {
      "${previousDriverName.ifBlank { "पिछले ड्राइवर" }} से ऑटो-शिफ्ट"
    } else {
      "Auto-moved from ${previousDriverName.ifBlank { "previous driver" }}"
    }

  fun autoReassignedBannerBody(
    oldDriverName: String,
    newDriverName: String,
    boardingPin: String,
  ): String =
    if (language == AppLanguage.HINDI) {
      "${oldDriverName.ifBlank { "पिछले ड्राइवर" }} ने समय पर स्वीकार नहीं किया — आपकी सीट अब $newDriverName के साथ पक्की हो गई है। नया PIN: $boardingPin"
    } else {
      "${oldDriverName.ifBlank { "Previous driver" }} didn't confirm in time — moved your booking to $newDriverName. New PIN: $boardingPin"
    }

  fun autoReassignNoDriverBody(
    oldDriverName: String,
    reachedAttemptLimit: Boolean,
  ): String =
    if (language == AppLanguage.HINDI) {
      if (reachedAttemptLimit) {
        "कई ड्राइवरों ने समय पर स्वीकार नहीं किया। कृपया नज़दीकी सवारी फिर से खोजें।"
      } else {
        "${oldDriverName.ifBlank { "ड्राइवर" }} के बाद अभी कोई और खाली सीट वाला ड्राइवर उपलब्ध नहीं है। कृपया सवारी खोजें पर टैप करें।"
      }
    } else {
      if (reachedAttemptLimit) {
        "Tried multiple nearby drivers without confirmation. Tap below to refresh available shared rides."
      } else {
        "No other open-seat driver matched right now after ${oldDriverName.ifBlank { "the previous driver" }}. Tap below to check newly posted rides."
      }
    }

  fun offPathDetourBadge(detourKm: Double): String {
    val formatted = "%.1f".format(detourKm.coerceAtLeast(0.1))
    return if (language == AppLanguage.HINDI) {
      "रास्ते से अलग • +$formatted कि.मी."
    } else {
      "Off-path • +$formatted km"
    }
  }

  fun bookingOffPathWarningBody(detourKm: Double): String {
    val formatted = "%.1f".format(detourKm.coerceAtLeast(0.1))
    return if (language == AppLanguage.HINDI) {
      "इस ड्राइवर का मुख्य रास्ता आपके पिकअप/ड्रॉप से नहीं गुजरता (~$formatted कि.मी. अलग)। ड्राइवर को सूचना भेजी जाएगी ताकि वह स्वीकार या अस्वीकार कर सके।"
    } else {
      "This driver's main route doesn't pass directly by your pickup or drop (~$formatted km off-path). The driver will be notified clearly so they can accept or decline."
    }
  }

  fun autoStopsCountBadge(count: Int): String =
    if (language == AppLanguage.HINDI) {
      "$count स्टॉप"
    } else {
      "$count stops"
    }

  fun alreadyBookedSummary(bookedSeats: Int, remainingSeats: Int): String =
    if (language == AppLanguage.HINDI) {
      "$bookedSeats बुक • $remainingSeats खाली"
    } else {
      "$bookedSeats booked • $remainingSeats open"
    }

  fun driverOpenSeatsBanner(bookedSeats: Int, totalSeats: Int, availableSeats: Int): String =
    if (language == AppLanguage.HINDI) {
      "$availableSeats सीट खाली"
    } else {
      "$availableSeats seats open"
    }

  fun startTripConfirmBody(availableSeats: Int): String =
    if (language == AppLanguage.HINDI) {
      if (availableSeats > 0) {
        "यात्रा शुरू करने पर आपकी सवारी लाइव हो जाएगी। बाकी $availableSeats खाली सीटें रास्ते के यात्रियों के लिए खुली रहेंगी। क्या अभी निकलना है?"
      } else {
        "क्या आप यात्रा शुरू करने के लिए तैयार हैं?"
      }
    } else {
      if (availableSeats > 0) {
        "Starting sets your ride live on the map. The remaining $availableSeats open seat(s) stay open for riders along your route. Ready to depart?"
      } else {
        "Ready to start the trip now?"
      }
    }

  fun completeTripUnboardedWarning(unboardedCount: Int): String =
    if (language == AppLanguage.HINDI) {
      "$unboardedCount यात्री बोर्ड नहीं हुए हैं — रद्द हो जाएँगे।"
    } else {
      "$unboardedCount unboarded booking(s) will be cancelled."
    }

  fun liveDriverDistanceText(distanceLabel: String): String = distanceLabel

  fun standDistanceText(distanceLabel: String): String = distanceLabel

  fun riderDistanceAwayEtaText(distanceLabel: String, etaMinutes: Int): String =
    if (language == AppLanguage.HINDI) {
      "आपसे $distanceLabel दूर • लगभग $etaMinutes मिनट"
    } else {
      "$distanceLabel away • ~$etaMinutes min"
    }

  fun liveEtaBannerText(etaMinutes: Int, distanceLabel: String): String =
    if (language == AppLanguage.HINDI) {
      if (etaMinutes == 0) "ड्राइवर आपके पास पहुंच चुके हैं ($distanceLabel)"
      else "लगभग $etaMinutes मिनट में पहुंच रहे हैं ($distanceLabel)"
    } else {
      if (etaMinutes == 0) "Driver has arrived nearby ($distanceLabel)"
      else "Arriving in ~$etaMinutes min ($distanceLabel)"
    }

  fun stopoverFeeSummary(stopCount: Int, totalStopFee: Int, feePerStop: Int): String =
    if (language == AppLanguage.HINDI) {
      "$stopCount स्टॉप • +₹$totalStopFee (₹$feePerStop/स्टॉप)"
    } else {
      val noun = if (stopCount == 1) "stop" else "stops"
      "$stopCount $noun • +₹$totalStopFee (₹$feePerStop/stop)"
    }

  fun whatsappShareMessage(
    driverName: String,
    vehicleNumber: String,
    fromName: String,
    toName: String,
    driverPhone: String,
  ): String =
    if (language == AppLanguage.HINDI) {
      "Desiride लाइव सवारी अपडेट:\nड्राइवर: $driverName\nगाड़ी नंबर: $vehicleNumber\nरूट: $fromName → $toName\nड्राइवर फ़ोन: $driverPhone"
    } else {
      "Desiride Live Ride Details:\nDriver: $driverName\nVehicle Plate: $vehicleNumber\nRoute: $fromName → $toName\nDriver Phone: $driverPhone"
    }

  fun bookingConfirmedNotifBody(pin: String, driverName: String, totalFare: Int): String =
    if (language == AppLanguage.HINDI) {
      "PIN: $pin • ड्राइवर: $driverName • ₹$totalFare नकद/UPI दें।"
    } else {
      "PIN: $pin • Driver: $driverName • Pay ₹$totalFare Cash/UPI."
    }
}

private object HindiCopy : LocalizedCopy {
  override val language = AppLanguage.HINDI
  override val appTitle = "Desiride"
  override val riderTab = "यात्री"
  override val driverTab = "ड्राइवर"
  override val bookingsTab = "मेरी बुकिंग"
  override val riderSubtitle = "पूरे भारत में गाँव-शहर की साझा सवारी"
  override val riderGreetingPrefix = "नमस्ते,"
  override val zeroCommissionBannerTitle = "सीधे नकद / UPI"
  override val zeroCommissionBannerSubtitle = ""
  override val fromLabel = "कहाँ से"
  override val toLabel = "कहाँ तक"
  override val pickupBarPlaceholder = "पिकअप स्थान चुनें"
  override val dropBarPlaceholder = "ड्रॉप स्थान चुनें"
  override val allStopsLabel = "सभी स्थान"
  override val clearFiltersLabel = "साफ़ करें"
  override val availableRidesHeader = "उपलब्ध सवारियाँ"
  override val verifiedDriverBadge = "सत्यापित"
  override val localDriverLabel = "स्थानीय ड्राइवर"
  override val villagePrefix = ""
  override val perSeatSuffix = "/ सीट"
  override val bookSeatButton = "बुक करें"
  override val callDriverButton = "कॉल"
  override val fullSeatsLabel = "सीट भरी"
  override val bookedSessionBadge = "सीट बुक"
  override val emptyFilterTitle = "इस रूट पर सवारी नहीं है"
  override val emptyFilterSubtitle = "दूसरा स्टॉप चुनें।"
  override val showAllRidesButton = "सभी सवारियाँ"
  override val dialogTitle = "सीट बुकिंग"
  override val dialogSelectSeats = "कितनी सीटें?"
  override val dialogTotalFare = "कुल किराया"
  override val dialogCancel = "रद्द करें"
  override val dialogConfirm = "बुक करें"
  override val driverPlaceholderTitle = "ड्राइवर मोड"
  override val driverPlaceholderSubtitle = "सवारी देने के लिए KYC पूरा करें।"
  override val driverPlaceholderChip = "ड्राइवर KYC"
  override val driverPlaceholderAction = "सवारी दें"
  override val bookingsPlaceholderTitle = "मेरी बुकिंग"
  override val bookingsPlaceholderSubtitle = "यात्री टैब से सीट बुक करें।"
  override val bookingsPlaceholderChip = "बुकिंग"
  override val bookingsFindRideButton = "सवारी खोजें"
  override val dialerErrorText = "फ़ोन डायलर उपलब्ध नहीं है।"
  override val departureLabel = "समय"
  override val offlineErrorMessage = "इंटरनेट बंद है। दोबारा कोशिश करें।"
  override val myLocationButton = "मेरी लोकेशन"
  override val pickOnMapButton = "मैप पर चुनें"
  override val pickPickupPinButton = "पिकअप चुनें"
  override val pickDropPinButton = "ड्रॉप चुनें"
  override val dragMapToPinHint = "पिन रखने के लिए मैप खिसकाएँ"
  override val reverseGeocodingLoading = "पता खोज रहे हैं..."
  override val searchPickupTitle = "पिकअप स्थान"
  override val searchDropTitle = "ड्रॉप स्थान"
  override val searchInputPlaceholder = "गाँव, स्टेशन या शहर..."
  override val useCurrentGpsLabel = "वर्तमान लोकेशन"
  override val popularNearbyHeader = "आस-पास के स्थान"
  override val searchingPlacesLabel = "खोज रहे हैं..."
  override val noPlacesFoundLabel = "कोई स्थान नहीं मिला"
  override val suggestedFareTitle = "अनुमानित किराया"
  override val calculatingRouteLabel = "रूट लोड हो रहा है..."
  override val offlineRouteBadge = "अनुमानित"
  override val allVehiclesFilterLabel = "सभी"
  override val pickupCorridorTitle = "नज़दीकी रूट"
  override val authWelcomeTitle = "Desiride"
  override val authWelcomeSubtitle = "जारी रखने के लिए साइन इन करें।"
  override val authGoogleButton = "Google से साइन इन करें"
  override val authSigningInLabel = "साइन इन हो रहा है..."
  override val simVerifiedBadgeText = "सत्यापित"
  override val profileRebindLabel = "प्रोफ़ाइल"
  override val sessionDialogTitle = "खाता"
  override val sessionDialogHint = ""
  override val switchGoogleAccountButton = "खाता बदलें"
  override val logoutRebindSimButton = "नंबर बदलें / लॉगआउट"
  override val closeButton = "बंद करें"
  override val simBindingHeroTitle = "मोबाइल नंबर"
  override val simBindingHeroSubtitle = "पुराने यूज़र अपने-आप लॉगिन हो जाएंगे"
  override val simNotVerifiedError = "6–9 से शुरू 10 अंकों का नंबर डालें।"
  override val simNumberMismatchError = "सही 10 अंकों का नंबर डालें।"
  override val simSwapLockedNotice = "नए फ़ोन पर अपना नंबर दोबारा चुनें।"
  override val simPermissionTitle = "फ़ोन से चुनें"
  override val simPermissionBody = "या नीचे टाइप करें"
  override val simPermissionButton = "फ़ोन से नंबर चुनें"
  override val selectSimSlotLabel = "मोबाइल नंबर"
  override val simSlotActiveCarrier = "चयनित"
  override val simSlotNoSimLabel = "नीचे 10 अंक टाइप करें।"
  override val demoSimButtonLabel = "फ़ोन से नंबर चुनें"
  override val demoSimActiveLabel = "चयनित"
  override val missedCallVerifyButton = "मिस कॉल से वेरीफाई करें"
  override val missedCallDialogTitle = "मिस कॉल वेरिफिकेशन"
  override val missedCallDialogBody = "इस नंबर पर मिस कॉल दें — हमारा सिस्टम 3 सेकंड में आपका नंबर वेरीफाई कर लेगा:"
  override val missedCallDialButton = "मिस कॉल दें (डायल करें)"
  override val phoneInputTitle = "10 अंकों का नंबर"
  override val verifySimActionButton = "आगे बढ़ें"
  override val zeroOtpTrustNote = ""
  override val setupScreenTitle = "प्रोफ़ाइल और पिन"
  override val setupScreenSubtitle = "नाम, सेल्फ़ी और 4-अंकों का पिन।"
  override val setupRiderTitle = "यात्री प्रोफ़ाइल"
  override val setupRiderSubtitle = "केवल नाम और सेल्फ़ी डालें।"
  override val setupDriverTitle = "ड्राइवर प्रोफ़ाइल और लॉक"
  override val setupDriverSubtitle = "नाम, सेल्फ़ी, 4-अंकों का पिन और फ़िंगरप्रिंट।"
  override val setupDriverLockTitle = "ड्राइवर सुरक्षा लॉक"
  override val setupFullNameLabel = "पूरा नाम"
  override val setupSelfieTitle = "सेल्फ़ी"
  override val setupCaptureSelfieButton = "सेल्फ़ी लें"
  override val setupRetakeSelfieButton = "बदलें"
  override val setupPinLabel = "4-अंकों का पिन"
  override val setupPinHelper = "अनलॉक पिन"
  override val setupBiometricTitle = "फ़िंगरप्रिंट लॉक"
  override val setupBiometricSubtitle = "ड्राइवर के लिए तुरंत अनलॉक"
  override val setupCompleteButton = "सेव करें"
  override val setupRiderCompleteButton = "DesiRide शुरू करें"
  override val setupDriverCompleteButton = "ड्राइवर प्रोफ़ाइल सेव करें"
  override val setupSavingLabel = "सेव हो रहा है..."
  override val setupValidationError = "सभी ज़रूरी जानकारी पूरी करें।"
  override val setupCameraUnavailableError = "कैमरा उपलब्ध नहीं है।"
  override val checkingExistingAccountLabel = "खाता जांच रहे हैं..."
  override val existingAccountAutoNote = "पुराने उपयोगकर्ता नंबर या Gmail से अपने-आप लॉगिन हो जाएंगे।"
  override val unlockScreenTitle = "ड्राइवर अनलॉक"
  override val unlockSimLockedBadge = "ड्राइवर लॉक"
  override val unlockBiometricButton = "फ़िंगरप्रिंट से खोलें"
  override val unlockEnterPinPrompt = "4-अंकों का पिन डालें"
  override val unlockWrongPinError = "गलत पिन।"
  override val unlockConfirmButton = "खोलें"
  override val unlockRebindButton = "नंबर बदलें"
  override val driverGateTitle = "ड्राइवर KYC"
  override val driverGateSubtitle = "सवारी पोस्ट करने के लिए 1-बार सत्यापन।"
  override val driverStartKycButton = "KYC शुरू करें"
  override val driverOpenAdminButton = "एडमिन KYC"
  override val driverPendingTitle = "समीक्षा जारी"
  override val driverPendingSubtitle = "आवेदन जांच में है।"
  override val driverRefreshStatusButton = "रीफ़्रेश"
  override val driverUpdateKycButton = "KYC बदलें"
  override val driverRejectedTitle = "KYC दोबारा जमा करें"
  override val driverResubmitKycButton = "दोबारा जमा करें"
  override val driverVerifiedTitle = "सत्यापित ड्राइवर"
  override val driverVerifiedSubtitle = "आपका ड्राइवर खाता और वाहन सत्यापित है।"
  override val driverPhase5ReadyNote = ""
  override val kycScreenTitle = "ड्राइवर KYC फ़ॉर्म"
  override val kycScreenSubtitle = "साफ़ फ़ोटो और सही गाड़ी विवरण डालें।"
  override val kycDriverNameLabel = "ड्राइवर का पूरा नाम"
  override val kycVillageLabel = "गाँव / चौक"
  override val kycVehicleTypeLabel = "वाहन चुनें"
  override val kycVehicleNumberLabel = "गाड़ी नंबर (BR-32 AB 1234)"
  override val kycVehicleNumberHint = "BR-32 AB 1234"
  override val kycLicenseNumberLabel = "ड्राइविंग लाइसेंस (BR32 20200012345)"
  override val kycPhotoSectionTitle = "3 ज़रूरी फ़ोटो"
  override val kycSelfieLabel = "1. ड्राइवर सेल्फ़ी"
  override val kycPlatePhotoLabel = "2. गाड़ी नंबर प्लेट"
  override val kycIdPhotoLabel = "3. ड्राइविंग लाइसेंस फ़ोटो"
  override val kycSelectPhotoButton = "गैलरी"
  override val kycCameraPhotoButton = "कैमरा"
  override val kycRetakeButton = "बदलें / Retake"
  override val kycSubmitButton = "KYC जमा करें"
  override val kycSubmittingLabel = "अपलोड हो रहा है..."
  override val kycValidationError = "सभी जानकारी और तीनों फ़ोटो भरें।"
  override val kycSubmitSuccess = "ड्राइवर KYC जमा हो गया!"
  override val adminTitle = "एडमिन KYC अनुमोदन"
  override val adminSubtitle = "फ़ोटो पर टैप करके जांचें, फिर स्वीकृत या अस्वीकार करें।"
  override val adminFilterPending = "लंबित"
  override val adminFilterApproved = "स्वीकृत"
  override val adminFilterRejected = "अस्वीकृत"
  override val adminEmptyPending = "कोई लंबित आवेदन नहीं।"
  override val adminEmptyFiltered = "कोई आवेदन नहीं।"
  override val adminApproveButton = "स्वीकृत करें"
  override val adminRejectButton = "अस्वीकार करें"
  override val adminTapToExpandHint = "बड़ा देखने के लिए टैप करें"
  override val adminRejectDialogTitle = "अस्वीकार का कारण"
  override val adminRejectReasonLabel = "कारण लिखें"
  override val adminConfirmRejectButton = "अस्वीकार करें"
  override val adminApprovedToast = "KYC स्वीकृत!"
  override val adminRejectedToast = "आवेदन अस्वीकार।"
  override val driverOpenDashboardButton = "ड्राइवर डैशबोर्ड"
  override val driverPostRideButton = "नई सवारी पोस्ट करें"
  override val driverDashboardTitle = "मेरी सवारी"
  override val driverDashboardSubtitle = "सवारी और यात्री"
  override val liveOnMapBadge = "लाइव"
  override val tripInProgressBadge = "जारी"
  override val noActiveRideTitle = "कोई लाइव सवारी नहीं"
  override val noActiveRideSubtitle = "नई सवारी पोस्ट करें और सीधे नकद/UPI किराया लें।"
  override val activeRideAlreadyExistsWarning = "आपकी एक सवारी पहले से लाइव है। नई पोस्ट करने से पहले उसे पूरा या रद्द करें।"
  override val geohashIndexedLabel = "सक्रिय"
  override val expectedCollectionLabel = "कुल वसूली (नकद/UPI)"
  override val passengerManifestTitle = "यात्री सूची"
  override val passengerManifestEmptyTitle = "अभी कोई बुकिंग नहीं"
  override val passengerManifestEmptySubtitle = "यात्रियों की बुकिंग यहाँ दिखेगी।"
  override val callPassengerButton = "कॉल"
  override val verifyBoardingPinButton = "पिन जांचें"
  override val boardingPinLabel = "बोर्डिंग PIN"
  override val boardingStatusConfirmed = "कन्फ़र्म"
  override val boardingStatusOnboard = "सवार"
  override val boardingStatusCompleted = "पूरा हुआ"
  override val boardingStatusCancelled = "रद्द"
  override val pinDialogTitle = "बोर्डिंग PIN जांचें"
  override val pinDialogSubtitle = "यात्री का 4-अंकों का पिन डालें।"
  override val pinDialogInputLabel = "4-अंकों का पिन"
  override val pinDialogConfirmButton = "सत्यापित करें"
  override val pinDialogWrongError = "गलत पिन! सही 4-अंकों का पिन डालें।"
  override val passengerOnboardSuccess = "पिन सत्यापित! यात्री सवार।"
  override val startTripButton = "यात्रा शुरू करें"
  override val completeTripButton = "यात्रा पूरी करें"
  override val cancelRideButton = "सवारी रद्द करें"
  override val cancelBlockedOnboardNote = "यात्री सवार है — यात्रा पूरी करें।"
  override val confirmCompleteTitle = "यात्रा पूरी करें?"
  override val confirmCompleteBody = "सुनिश्चित करें कि किराया प्राप्त हो गया है।"
  override val confirmCancelTitle = "सवारी रद्द करें?"
  override val confirmCancelBody = "सवारी मैप से हट जाएगी।"
  override val tripStartedToast = "यात्रा शुरू हुई!"
  override val tripCompletedToast = "यात्रा पूरी हुई!"
  override val rideCancelledToast = "सवारी रद्द की गई।"
  override val postRideTitle = "नई सवारी पोस्ट करें"
  override val postRideSubtitle = "रूट, किराया और सीटें चुनें।"
  override val postRideLandmarkLabel = "लैंडमार्क नोट (वैकल्पिक)"
  override val postRideLandmarkHint = "जैसे: स्टेशन चौक के पास"
  override val postRideRoutePreviewTitle = "रूट प्रीव्यू"
  override val postRideSmartFareTitle = "सुझाया किराया"
  override val postRideSmartFareSubtitle = "अनुमानित प्रति-सीट किराया:"
  override val postRideCustomFareLabel = "किराया प्रति सीट (₹)"
  override val postRideApplySuggested = "सुझाव लागू करें"
  override val postRideDepartureTitle = "प्रस्थान समय"
  override val postRideDepartNow = "अभी"
  override val postRideDepart15m = "15 मिनट"
  override val postRideDepart30m = "30 मिनट"
  override val postRideDepart1h = "1 घंटा"
  override val postRideScheduleCustom = "समय चुनें"
  override val postRideSeatsTitle = "खाली सीटें"
  override val postRidePublishButton = "सवारी लाइव करें"
  override val postRidePublishingLabel = "पोस्ट हो रहा है..."
  override val postRideSuccessToast = "सवारी लाइव हो गई!"
  override val postRideValidationError = "पिकअप, ड्रॉप, किराया और सीटें चुनें।"
  override val postRidePickupNotePrefix = "पिकअप:"
  override val postRideSeatsBookedSuffix = "सीट बुक"
  override val postRideCollectFarePrefix = "किराया:"
  override val postRideConfirmDateTitle = "तारीख चुनें"
  override val postRideConfirmTimeTitle = "समय चुनें"
  override val postRideNextTimeButton = "समय चुनें"
  override val postRideDoneButton = "तय करें"
  override val liveRidesLoadingLabel = "आस-पास सवारियाँ खोज रहे हैं..."
  override val liveRidesOfflineHint = "इंटरनेट बंद या धीमा है।"
  override val liveRidesEmptyTitle = "आस-पास कोई सवारी नहीं मिली"
  override val liveRidesEmptySubtitle = "दूसरा स्टॉप चुनें या दोबारा जांचें।"
  override val tapRideToViewRouteHint = "रूट देखने के लिए कार्ड पर टैप करें"
  override val showingRideRouteBadge = "चयनित रूट"
  override val clearRoutePreviewButton = "हटाएँ"
  override val bookingPickupNoteLabel = "पिकअप नोट (वैकल्पिक)"
  override val bookingPickupNoteHint = "जैसे: शिव मंदिर के पास"
  override val bookingPayCashUpiNote = "ड्राइवर को सीधे नकद या UPI दें।"
  override val bookingConfirmingLabel = "बुक हो रहा है..."
  override val bookingSoldOutAlert = "माफ़ करें, सीट अभी बुक हो गई है।"
  override val bookingRideUnavailableAlert = "यह सवारी अब उपलब्ध नहीं है। दूसरी सवारी चुनें।"
  override val bookingOfflineError = "इंटरनेट बंद है। नेटवर्क चालू करके दोबारा कोशिश करें।"
  override val bookingPhoneMissingError = "बुकिंग से पहले अपना मोबाइल नंबर सत्यापित करें।"
  override val bookingPermissionDeniedError = "यह बुकिंग अनुमति नहीं है। अपना अकाउंट जांचें या फिर से साइन इन करें।"
  override val bookingServerUnavailableError = "सर्वर से अभी संपर्क नहीं हो पा रहा। कुछ सेकंड बाद दोबारा कोशिश करें।"
  override val bookingNotCancellableError = "यह बुकिंग अब रद्द नहीं की जा सकती (यात्रा शुरू या पूरी हो चुकी है)।"
  override val bookingNoPickupPinWarning = "आपका पिकअप पिन सेट नहीं है। ड्राइवर को खोजने में आसानी के लिए नीचे लैंडमार्क लिखें।"
  override val bookingRefreshRidesButton = "सवारियाँ रिफ़्रेश करें"
  override val bookingsLoadErrorTitle = "बुकिंग लोड नहीं हो सकीं"
  override val bookingGenericError = "बुकिंग नहीं हो सकी। दोबारा कोशिश करें।"
  override val myBookingsTitle = "मेरी बुकिंग"
  override val myBookingsSubtitle = "PIN और स्थिति"
  override val myBookingsActiveSection = "सक्रिय"
  override val myBookingsPastSection = "पिछली"
  override val myBookingsEmptyTitle = "कोई बुकिंग नहीं"
  override val myBookingsEmptySubtitle = "यात्री टैब से सीट बुक करें।"
  override val myBookingsLoadingLabel = "लोड हो रहा है..."
  override val myBookingsOfflineBadge = "सेव"
  override val boardingPinShareInstruction = "बैठते समय PIN बताएं"
  override val callDriverFullButton = "कॉल"
  override val shareWhatsAppButton = "WhatsApp"
  override val cancelSeatButton = "रद्द करें"
  override val cancellingSeatLabel = "रद्द हो रहा है..."
  override val cancelSeatDialogTitle = "सीट रद्द करें?"
  override val cancelSeatDialogBody = "आपकी सीट वापस उपलब्ध हो जाएगी।"
  override val keepSeatButton = "नहीं"
  override val confirmCancelSeatButton = "रद्द करें"
  override val seatCancelledToast = "सीट रद्द हो गई।"
  override val statusConfirmedLabel = "पक्की"
  override val statusOnboardLabel = "सवार"
  override val statusCompletedLabel = "पूरी"
  override val statusCancelledLabel = "रद्द"
  override val bookingConfirmedNotifTitle = "सीट पक्की!"
  override val gpsLocatingLabel = "GPS..."
  override val gpsRefiningLabel = "सटीक GPS…"
  override val defaultCityWaitingLabel = "लोकेशन चुनें"
  override val gpsPermissionDeniedError = "लोकेशन अनुमति दें।"
  override val gpsDisabledError = "GPS चालू करें।"
  override val gpsUnavailableError = "GPS नहीं मिला।"
  override val enableGpsAction = "GPS चालू करें"
  override val gpsApproximateBannerTitle = "अनुमानित लोकेशन चालू है"
  override val gpsApproximateBannerAction = "सटीक करें"
  override val gpsWeakAccuracyHint = "कमज़ोर सिग्नल • टैप कर सुधारें"
  override fun gpsAccuracyChip(meters: Int): String = "±${meters} मी."
  override val stepOneOfTwoLabel = "1 / 2 • नंबर"
  override val stepTwoOfTwoLabel = "2 / 2 • प्रोफ़ाइल"
  override val orEnterManuallyLabel = "या टाइप करें"
  override val phoneVerifiedViaGoogleChip = "फ़ोन से चयनित"
  override val phoneManualEntryChip = "मैनुअल"
  override val phoneErrorIncomplete = "पूरे 10 अंक डालें।"
  override val phoneErrorStartDigit = "6–9 से शुरू होना चाहिए।"
  override val phoneErrorDummy = "सही मोबाइल नंबर डालें।"
  override val manualConfirmDialogTitle = "नंबर जांचें"
  override val manualConfirmDialogBody = "क्या यह नंबर सही है?"
  override val manualConfirmYesButton = "हाँ"
  override val manualConfirmEditButton = "बदलें"
  override val phoneAlreadyLinkedError = "यह नंबर अभी जोड़ा नहीं जा सकता। दूसरा नंबर आज़माएँ या साइन इन करें।"
  override val trustFreeBadge = ""
  override val trustNoOtpBadge = ""
  override val trustNoPermissionBadge = ""
  override val changeNumberInlineButton = "बदलें"
  override val setupMissingChecklistTitle = "बाकी:"
  override val setupCheckNameItem = "नाम"
  override val setupCheckSelfieItem = "सेल्फ़ी"
  override val setupCheckPinItem = "4-अंक पिन"
  override val accountRoleTitle = "खाता प्रकार"
  override val accountRoleRiderTitle = "यात्री"
  override val accountRoleRiderSubtitle = "सवारी खोजें और बुक करें।"
  override val accountRoleDriverTitle = "ड्राइवर"
  override val accountRoleDriverSubtitle = "सवारी पोस्ट करें और कमाएँ।"
  override val profileUpgradeToDriver = "ड्राइवर बनें"
  override val profileUpgradePromptTitle = "ड्राइवर खाता खोलें?"
  override val profileUpgradePromptBody = "KYC सत्यापन शुरू होगा।"
  override val profileUpgradeConfirmButton = "हाँ"
  override val profileUpgradeSuccess = "अब ड्राइवर KYC पूरा करें।"
  override val roleBadgeRider = "यात्री"
  override val roleBadgeDriver = "ड्राइवर"
  override val savedPlacesTitle = "सहेजे स्थान"
  override val saveFavoritePrompt = "त्वरित स्थान"
  override val homePlaceTitle = "घर"
  override val workPlaceTitle = "कार्यस्थल"
  override val stationPlaceTitle = "स्टेशन"
  override val marketPlaceTitle = "बाज़ार"
  override val saveAsFavoriteButton = "सहेजें"
  override val savedPlaceAddedToast = "स्थान सहेजा गया!"
  override val sosButtonLabel = "SOS"
  override val sosDialogTitle = "आपातकालीन SOS"
  override val sosDialogBody = "112 पर कॉल करें या लोकेशन भेजें।"
  override val call112Button = "112 कॉल"
  override val sendWhatsAppSosButton = "WhatsApp SOS"
  override val sendSmsSosButton = "SMS SOS"
  override val emergencyContactsHeader = "आपातकालीन नंबर"
  override val addContactButton = "जोड़ें"
  override val darkModeLabel = "डार्क मोड"
  override val lightModeLabel = "लाइट मोड"
  override val boardingStatusWaiting = "स्वीकृति बाकी"
  override val boardingStatusAccepted = "स्वीकृत"
  override val acceptBookingButton = "स्वीकार करें"
  override val declineBookingButton = "अस्वीकार"
  override val declineDialogTitle = "बुकिंग अस्वीकार करें?"
  override val declineDialogBody = "सीट वापस उपलब्ध हो जाएगी।"
  override val declineDialogConfirm = "अस्वीकार करें"
  override val bookingAcceptedToast = "बुकिंग स्वीकार की गई।"
  override val bookingDeclinedToast = "बुकिंग अस्वीकार की गई।"
  override val statusWaitingForDriverLabel = "स्वीकृति की प्रतीक्षा"
  override val statusAcceptedByDriverLabel = "ड्राइवर तैयार"
  override val pinWaitForAcceptInstruction = "स्वीकृति के बाद बैठते समय बताएं।"
  override val pinAcceptedShareInstruction = "बैठते समय ड्राइवर को बताएं।"
  override val notifSettingsTitle = "अलर्ट सेटिंग"
  override val notifAlertsToggle = "सवारी अलर्ट"
  override val notifSoundToggle = "ध्वनि"
  override val notifVibrationToggle = "वाइब्रेशन"
  override val notifTestButton = "टेस्ट अलर्ट"
  override val notifPermissionHint = "अलर्ट के लिए अनुमति दें।"
  override val notifOpenSettingsButton = "चालू करें"
  override val notifTestTitle = "Desiride अलर्ट"
  override val notifTestBody = "साउंड और वाइब्रेशन काम कर रहे हैं।"
  override val payViaUpiButton = "UPI से भुगतान"
  override val upiFallbackDialogTitle = "UPI ऐप नहीं मिला"
  override val upiFallbackDialogBody = "UPI ID कॉपी हो गई है:"
  override val upiCopiedToast = "UPI ID कॉपी!"
  override val showQrCodeButton = "QR दिखाएं"
  override val driverQrDialogTitle = "पेमेंट QR"
  override val driverVpaLabel = "UPI ID"
  override val copyUpiIdButton = "कॉपी करें"
  override val zeroCommissionNote = ""
  override val dialogClose = "बंद करें"
  override val offlineMapBadge = "ऑफ़लाइन मैप"
  override val driverLiveGpsActiveLabel = "लाइव GPS चालू"
  override val driverLiveGpsPausedLabel = "लाइव GPS बंद"
  override val driverLiveGpsToggleOnDesc = "यात्री आपकी लोकेशन देख सकते हैं"
  override val driverLiveGpsToggleOffDesc = "चालू करने के लिए टैप करें"
  override val trackLiveDriverButton = "लाइव ट्रैक करें"
  override val liveTrackingTitle = "लाइव ट्रैकिंग"
  override val liveTrackingSubtitleApproaching = "ड्राइवर पिकअप की ओर"
  override val liveTrackingSubtitleOnboard = "गंतव्य की ओर"
  override val liveTrackingWaitingGpsLabel = "GPS की प्रतीक्षा..."
  override val liveTrackingUpdatedPrefix = "अपडेट:"
  override val liveTrackingSignalStaleLabel = "सिग्नल पुराना"
  override val liveTrackingRecenterDriverButton = "ड्राइवर"
  override val recentRoutesTitle = "हाल के रूट"
  override val driverStatBookedLabel = "बुक सीटें"
  override val driverStatFareLabel = "किराया"
  override val driverStatOnboardLabel = "सवार"
  override val firebaseMissingTitle = "Firebase कॉन्फ़िगरेशन अधूरा है"
  override val firebaseMissingBody =
    "इस APK में Firebase सेटअप फ़ाइल (google-services.json) शामिल नहीं है, इसलिए लॉगिन और लाइव राइड सेवा अभी चालू नहीं हो सकी।"
  override val firebaseMissingActionTitle = "ठीक कैसे करें?"
  override val firebaseMissingActionBody =
    "GitHub Repository Secrets में GOOGLE_SERVICES_JSON जोड़ें (या app/google-services.json के साथ ऐप दोबारा बिल्ड करें) और नया APK इंस्टॉल करें।"
  override val firebaseMissingPackageLabel = "पैकेज ID"
  override val addStopButton = "स्टॉप जोड़ें"
  override val stopLabelPrefix = "स्टॉप"
  override val stopPlaceholder = "बीच का स्टॉप चुनें"
  override val searchStopTitle = "स्टॉप स्थान"
  override val pickStopPinButton = "स्टॉप चुनें"
  override val viaStopsHeader = "रास्ते के स्टॉप"
  override val authClassicGoogleButton = "क्लासिक Google लॉगिन आज़माएं"
  override val authCancelDiagnosticHint =
    "Google लॉगिन पूरा नहीं हो सका। नीचे क्लासिक Google लॉगिन आज़माएं या ऐप का SHA-1 जांचें।"
  override val authSha1MismatchTitle = "ऐप फ़िंगरप्रिंट (SHA-1) विवरण"
  override val authSha1CopyButton = "SHA-1 कॉपी करें"
  override val authSha1CopiedToast = "SHA-1 कॉपी हो गया!"
  override val authDeveloperErrorDetail =
    "Google Sign-In कॉन्फ़िगरेशन एरर (कोड 10 / 28444): इस APK का SHA-1 Firebase Console में नहीं जुड़ा है।"
  override val authNetworkErrorDetail =
    "Google सर्वर से कनेक्शन नहीं हो सका। इंटरनेट जांचें और फिर प्रयास करें।"
  override val authConsentErrorDetail =
    "Google लॉगिन विफल (कोड 12500): Firebase में Google Sign-In और Support Email जांचें।"
  override val authRetryHint = "पैकेज ID: com.desiride"
  override val authUsePhoneButton = "मोबाइल नंबर (OTP) से लॉगिन करें"
  override val phoneFallbackBannerTitle =
    "Google लॉगिन पूरा नहीं हुआ — अब आप मोबाइल नंबर OTP से जारी रख सकते हैं।"
  override val phoneFallbackTitle = "मोबाइल नंबर सत्यापन"
  override val phoneFallbackSubtitle = "अपना 10 अंकों का भारतीय मोबाइल नंबर दर्ज करें। हम SMS द्वारा 6 अंकों का OTP भेजेंगे।"
  override val phoneFallbackInputLabel = "मोबाइल नंबर"
  override val phoneFallbackHintButton = "सिम से नंबर चुनें"
  override val phoneFallbackSendOtpButton = "OTP भेजें"
  override val phoneFallbackSendingOtpLabel = "OTP भेजा जा रहा है..."
  override val phoneFallbackOtpTitle = "OTP दर्ज करें"
  override val phoneFallbackOtpSubtitlePrefix = "6 अंकों का कोड इस नंबर पर भेजा गया:"
  override val phoneFallbackOtpPlaceholder = "6 अंकों का OTP"
  override val phoneFallbackVerifyOtpButton = "OTP सत्यापित करें"
  override val phoneFallbackVerifyingOtpLabel = "सत्यापित किया जा रहा है..."
  override val phoneFallbackResendOtpButton = "OTP दोबारा भेजें"
  override val phoneFallbackResendInPrefix = "दोबारा भेजें"
  override val phoneFallbackChangeNumberButton = "नंबर बदलें"
  override val phoneFallbackBackToGoogleButton = "Google लॉगिन पर वापस जाएं"
  override val phoneFallbackInvalidPhoneError = "कृपया सही 10 अंकों का भारतीय मोबाइल नंबर (6–9 से शुरू) दर्ज करें।"
  override val phoneFallbackInvalidOtpError = "कृपया पूरा 6 अंकों का OTP दर्ज करें।"
  override val phoneFallbackNotEnabledError =
    "SMS OTP सेवा अभी उपलब्ध नहीं है। कृपया Google लॉगिन से जारी रखें।"
  override val phoneFallbackQuotaExceededError =
    "बहुत अधिक OTP अनुरोध हो चुके हैं। कृपया कुछ समय बाद फिर प्रयास करें।"
  override val phoneFallbackSha1Error =
    "अभी OTP सत्यापन पूरा नहीं हो सका। कृपया कुछ देर बाद फिर प्रयास करें या Google लॉगिन चुनें।"
  override val phoneFallbackCodeSentToast = "OTP सफलतापूर्वक भेज दिया गया!"
  override val phoneFallbackVerifiedToast = "मोबाइल नंबर सत्यापित हो गया!"
  override val updateAvailableTitle = "नया अपडेट उपलब्ध है!"
  override val updateAvailableSubtitlePrefix = "नया वर्जन तैयार है:"
  override val updateDownloadButton = "अपडेट डाउनलोड करें"
  override val updateOnPhonePeButton = "PhonePe Appstore पर अपडेट करें"
  override val updateForceNotice = "आगे जारी रखने के लिए यह अपडेट ज़रूरी है।"
  override val updateLaterButton = "बाद में"
  override val badgeCheapest = "सबसे सस्ता"
  override val badgeFastest = "सबसे तेज़"
  override val badgeClosest = "सबसे नज़दीक"
  override val pickupAutoGpsTag = "वर्तमान GPS"
  override val destinationFocusPrompt = "कहाँ जाना है? टैप करें"
  override val pickupNotePresetsLabel = "तुरंत नोट चुनें:"
  override val driverArrivingNowTitle = "ड्राइवर पास पहुंच गए हैं!"
  override val quickRebookButton = "फिर से बुक करें"
  override val shareTripButton = "यात्रा शेयर करें"
  override val ownRideBadgeLabel = "आपकी सवारी"
  override val ownRideBookingBlockedError = "आप अपनी खुद की सवारी में सीट बुक नहीं कर सकते।"
  override val startTripConfirmTitle = "यात्रा शुरू करें?"
  override val startTripConfirmConfirmButton = "हाँ, शुरू करें"
  override val viewPickupPinButton = "मैप देखें"
  override val navigatePickupButton = "रास्ता"
  override val riderPickupPinTitle = "यात्री पिकअप पिन"
  override val bookedPickupPrefix = "पिकअप पिन:"
  override val mapsAppUnavailableError = "नेविगेशन के लिए मैप्स ऐप नहीं मिला।"
  override val simPickedVerifiedChip = "SIM सत्यापित"
  override val verifyByCallChip = "कॉल से जांचें"
  override val verifyByCallButton = "कॉल जांच"
  override val callVerifiedDoneBadge = "कॉल जांचा गया"
  override val zeroCostVerificationNote = "बिना किसी SMS OTP शुल्क के तेज़ सत्यापन: Google अकाउंट + फ़ोन SIM चयन + बोर्डिंग PIN।"
  override val retrySearchButton = "फिर से खोजें"
  override val useTypedPlacePrefix = "चुनें:"
  override val samePickupDropError = "पिकअप और ड्रॉप कम से कम 100 मीटर अलग होने चाहिए।"
  override val accountBlockedTitle = "खाता ब्लॉक किया गया है"
  override val accountBlockedBody =
    "एडमिन द्वारा आपका Desiride खाता ब्लॉक कर दिया गया है, इसलिए अभी आप सवारी बुक या पोस्ट नहीं कर सकते।"
  override val accountBlockedReasonPrefix = "कारण:"
  override val accountBlockedPhonePrefix = "पंजीकृत नंबर:"
  override val accountBlockedWaitHint = "एडमिन द्वारा अनब्लॉक करते ही आपका खाता अपने-आप फिर से चालू हो जाएगा।"
  override val accountBlockedSupportNote =
    "सहायता या खाता अनब्लॉक कराने के लिए ईमेल करें: laxmirasoi56@gmail.com"
  override val accountBlockedSignOutButton = "साइन आउट करें"
  override val adminBlockSuccessNotice = "खाता सफलतापूर्वक ब्लॉक कर दिया गया।"
  override val adminUnblockSuccessNotice = "खाता अनब्लॉक कर दिया गया है।"
  override val adminCannotBlockSelfError = "आप अपना खुद का सक्रिय एडमिन खाता ब्लॉक नहीं कर सकते।"
  override val bookingModeInstantLabel = "तुरंत राइड"
  override val bookingModeSharedLabel = "शेयर्ड सवारियाँ"
  override val instantDispatchTitle = "नज़दीकी ड्राइवर तुरंत बुलाएँ"
  override val instantDispatchSubtitle = "आस-पास के सत्यापित ड्राइवर आपकी रिक्वेस्ट स्वीकार करेंगे • वही 4-अंकों का PIN"
  override val instantVehicleAnyLabel = "कोई भी"
  override val instantPickupNotePlaceholder = "पिकअप नोट (जैसे: चाय दुकान के पास)"
  override val requestInstantRideButton = "तुरंत सवारी मंगाएँ"
  override val requestingRideLabel = "भेज रहे हैं..."
  override val findingDriverTitle = "नज़दीकी ड्राइवर खोज रहे हैं..."
  override val findingDriverSubtitle = "सत्यापित ड्राइवर स्वीकार करते ही आपका 4-अंकों का PIN तैयार होगा।"
  override val cancelRequestButton = "रिक्वेस्ट रद्द करें"
  override val driverAcceptedRedirectToast = "ड्राइवर मिल गया! मेरी बुकिंग में PIN देखें।"
  override val requestCancelledToast = "रिक्वेस्ट रद्द की गई।"
  override val requestExpiredNotice = "कोई ड्राइवर अभी उपलब्ध नहीं मिला — फिर से कोशिश करें या शेयर्ड सवारी चुनें।"
  override val requestNeedRouteHint = "तुरंत सवारी के लिए ऊपर पिकअप और ड्रॉप चुनें।"
  override val nearbyRequestsSectionTitle = "नज़दीकी राइड रिक्वेस्ट"
  override val nearbyRequestsOnRouteBadge = "आपके रास्ते के स्टॉप"
  override val acceptRideRequestButton = "स्वीकार करें"
  override val skipRideRequestButton = "छोड़ें"
  override val acceptingRequestLabel = "स्वीकार हो रहा..."
  override val requestAcceptedToast = "राइड स्वीकार हुई! यात्री को PIN से सत्यापित करें।"
  override val requestAlreadyTakenToast = "यह राइड किसी अन्य ड्राइवर ने ले ली है।"
  override val noNearbyRequestsHint = "अभी आसपास कोई नई राइड रिक्वेस्ट नहीं है।"
  override val openGoogleMapsRouteButton = "मैप खोलें"
  override val navigateDropButton = "ड्रॉप रास्ता"
  override val welcomeBackMapsTitle = "Google Maps से वापसी"
  override val welcomeBackPickupAction = "PIN सत्यापित करें"
  override val welcomeBackDropAction = "यात्रा पूरी करें"
  override val dismissBannerButton = "बंद करें"
  override val alongRouteStopsHint = "रास्ते के स्टॉप शामिल हैं"
  override val autoStopsFindingLabel = "स्टॉप खोज रहे हैं..."
  override val autoStopsEmptyHint = "पिकअप व ड्रॉप चुनें।"
  override val autoStopsSectionTitle = "स्टॉप"
  override val smartBestMatchBadge = "बेस्ट"
  override val smartMatchScoreSuffix = ""
  override val smartBookBestMatchButton = "बुक करें"
  override val smartRankedRidesHeader = "अन्य सवारियाँ"
  override val smartReasonClosest = "नज़दीक"
  override val smartReasonFastest = "तेज़"
  override val smartReasonMovingNow = "जारी"
  override val smartReasonBestValue = "किफ़ायती"
  override val smartReasonExactCorridor = "सही रूट"
  override val smartEtaPickupPrefix = "ETA"
  override val smartTripLiveBadge = "लाइव"
  override val smartStationaryLabel = "स्टैंड"
  override val smartAlongSegmentPrefix = "रास्ता:"
  override val nearestFallbackBannerTitle = "इस रास्ते पर सीधी सवारी नहीं मिली"
  override val nearestFallbackBannerBody =
    "खाली सीट वाले सबसे नज़दीकी ड्राइवर दिखाए जा रहे हैं। ड्राइवर को साफ़ सूचना मिलेगी कि आपकी बुकिंग उनके रास्ते से अलग है।"
  override val nearestFallbackBestMatchBadge = "नज़दीकी ड्राइवर • रास्ते से अलग"
  override val nearestFallbackListHeader = "अन्य नज़दीकी उपलब्ध सवारियाँ"
  override val smartReasonNearestFallback = "रास्ते से अलग"
  override val bookingOffPathWarningTitle = "ड्राइवर को सूचना: रास्ते से अलग"
  override val driverOffPathAlertTitle = "आपके रास्ते से अलग"
  override val driverOffPathDetailPickup = "यात्री का पिकअप आपके रास्ते से बाहर है।"
  override val driverOffPathDetailDrop = "यात्री का ड्रॉप आपके रास्ते से बाहर है।"
  override val driverOffPathDetailBoth = "पिकअप और ड्रॉप दोनों आपके रास्ते से बाहर हैं।"
  override val driverOffPathDetailDirection = "यात्री दूसरी दिशा में जाना चाहता है।"
  override val bookedDropPrefix = "ड्रॉप:"
  override val bookingTimedOutToast = "45 सेकंड में स्वीकार न होने से बुकिंग अपने-आप रद्द होकर सीट खाली हुई।"
  override val urgentAcceptLabel = "जल्दी करें"
  override val riderAutoReassignHint = "जवाब न मिलने पर बुकिंग अपने-आप अगले बेस्ट ड्राइवर को जाएगी"
  override val autoReassigningBannerText = "समय समाप्त • अगले बेस्ट ड्राइवर को सीट शिफ्ट कर रहे हैं..."
  override val autoReassignedBannerTitle = "नया ड्राइवर अपने-आप चुना गया!"
  override val autoReassignNoDriverTitle = "अभी कोई अन्य ड्राइवर उपलब्ध नहीं"
  override val findAnotherRideButton = "अन्य सवारी खोजें"
  override val searchCardGreeting = "आज कहाँ जाना है?"
  override val quickPlacesTitle = "त्वरित स्थान"
  override val tripStepRequested = "रिक्वेस्ट"
  override val tripStepAccepted = "मंज़ूर"
  override val tripStepOnboard = "सवार"
  override val driverStepPostHint = "1. रास्ता चुनें  •  2. किराया व समय  •  3. पब्लिश करें"
  override val dutyOnlineLabel = "ऑनलाइन"
  override val dutyOfflineLabel = "ऑफलाइन"
  override val dutyOfflineTitle = "आप ऑफलाइन हैं"
  override val dutyOfflineSubtitle = "30 किमी में सवारी पाने के लिए ऑनलाइन हों"
  override val dutyGoOnlineButton = "ऑनलाइन हों"
  override val dutyPostRouteSecondary = "रास्ता डालें"
  override val dutyRadarStripLabel = "ऑनलाइन • 30 किमी • लाइव GPS"
  override val dutyWaitingTitle = "सवारी का इंतज़ार है"
  override val dutyWaitingSubtitle = "30 किमी के अंदर सभी नई रिक्वेस्ट यहाँ दिखेंगी"
  override val dutyRequestsHeader = "आस-पास की सवारियाँ"
  override val dutyOnRouteRequestsHeader = "रास्ते की नई रिक्वेस्ट"
  override val dutyAcceptButton = "स्वीकार करें"
  override val dutySkipButton = "छोड़ें"
  override val dutyGoOfflineConfirmTitle = "ऑफलाइन जाएँ?"
  override val dutyGoOfflineConfirmBody = "आपकी चल रही सवारी जारी रहेगी, पर नई रिक्वेस्ट रुक जाएँगी।"
  override val dutyGoOfflineConfirmAction = "ऑफलाइन हों"
  override val dutyAdminShortcutCd = "एडमिन अप्रूवल"
}

private object EnglishCopy : LocalizedCopy {
  override val language = AppLanguage.ENGLISH
  override val appTitle = "Desiride"
  override val riderTab = "Rider"
  override val driverTab = "Driver"
  override val bookingsTab = "My Bookings"
  override val riderSubtitle = "Shared rides across villages & cities in India"
  override val riderGreetingPrefix = "Namaste,"
  override val zeroCommissionBannerTitle = "Direct Cash / UPI"
  override val zeroCommissionBannerSubtitle = ""
  override val fromLabel = "Pickup"
  override val toLabel = "Drop"
  override val pickupBarPlaceholder = "Pickup location"
  override val dropBarPlaceholder = "Drop location"
  override val allStopsLabel = "All Stops"
  override val clearFiltersLabel = "Clear"
  override val availableRidesHeader = "Available Rides"
  override val verifiedDriverBadge = "Verified"
  override val localDriverLabel = "Local Driver"
  override val villagePrefix = ""
  override val perSeatSuffix = "/ seat"
  override val bookSeatButton = "Book Seat"
  override val callDriverButton = "Call"
  override val fullSeatsLabel = "Full"
  override val bookedSessionBadge = "Booked"
  override val emptyFilterTitle = "No rides on this route"
  override val emptyFilterSubtitle = "Try another stop."
  override val showAllRidesButton = "All Rides"
  override val dialogTitle = "Confirm Booking"
  override val dialogSelectSeats = "Seats"
  override val dialogTotalFare = "Total Fare"
  override val dialogCancel = "Cancel"
  override val dialogConfirm = "Book Seat"
  override val driverPlaceholderTitle = "Driver Mode"
  override val driverPlaceholderSubtitle = "Complete KYC to post rides."
  override val driverPlaceholderChip = "Driver KYC"
  override val driverPlaceholderAction = "Offer Ride"
  override val bookingsPlaceholderTitle = "My Bookings"
  override val bookingsPlaceholderSubtitle = "Book a ride from the Rider tab."
  override val bookingsPlaceholderChip = "Bookings"
  override val bookingsFindRideButton = "Find a Ride"
  override val dialerErrorText = "Phone dialer unavailable."
  override val departureLabel = "Time"
  override val offlineErrorMessage = "No internet. Try again."
  override val myLocationButton = "My Location"
  override val pickOnMapButton = "Pick on Map"
  override val pickPickupPinButton = "Confirm Pickup"
  override val pickDropPinButton = "Confirm Drop"
  override val dragMapToPinHint = "Drag map to place pin"
  override val reverseGeocodingLoading = "Finding address..."
  override val searchPickupTitle = "Pickup"
  override val searchDropTitle = "Drop"
  override val searchInputPlaceholder = "Village, station, or city..."
  override val useCurrentGpsLabel = "Current Location"
  override val popularNearbyHeader = "Nearby Places"
  override val searchingPlacesLabel = "Searching..."
  override val noPlacesFoundLabel = "No places found"
  override val suggestedFareTitle = "Estimated Fare"
  override val calculatingRouteLabel = "Loading route..."
  override val offlineRouteBadge = "Estimate"
  override val allVehiclesFilterLabel = "All"
  override val pickupCorridorTitle = "Nearby match"
  override val authWelcomeTitle = "Desiride"
  override val authWelcomeSubtitle = "Sign in to continue."
  override val authGoogleButton = "Sign in with Google"
  override val authSigningInLabel = "Signing in..."
  override val simVerifiedBadgeText = "Verified"
  override val profileRebindLabel = "Profile"
  override val sessionDialogTitle = "Account"
  override val sessionDialogHint = ""
  override val switchGoogleAccountButton = "Switch Account"
  override val logoutRebindSimButton = "Change Number / Logout"
  override val closeButton = "Close"
  override val simBindingHeroTitle = "Mobile Number"
  override val simBindingHeroSubtitle = "Returning users sign in automatically"
  override val simNotVerifiedError = "Enter 10 digits starting with 6–9."
  override val simNumberMismatchError = "Enter a valid 10-digit number."
  override val simSwapLockedNotice = "Re-select your number on this device."
  override val simPermissionTitle = "Pick from Phone"
  override val simPermissionBody = "Or type below"
  override val simPermissionButton = "Pick Number"
  override val selectSimSlotLabel = "Mobile Number"
  override val simSlotActiveCarrier = "Selected"
  override val simSlotNoSimLabel = "Type your 10-digit number below."
  override val demoSimButtonLabel = "Pick Number"
  override val demoSimActiveLabel = "Selected"
  override val missedCallVerifyButton = "Verify via Missed Call (Flash Call)"
  override val missedCallDialogTitle = "Missed Call (Flash Call) Verification"
  override val missedCallDialogBody = "Give a free missed call to our number. The system will auto-verify your caller ID instantly:"
  override val missedCallDialButton = "Give Missed Call (Dial)"
  override val phoneInputTitle = "10-Digit Number"
  override val verifySimActionButton = "Continue"
  override val zeroOtpTrustNote = ""
  override val setupScreenTitle = "Profile & PIN"
  override val setupScreenSubtitle = "Name, selfie, and 4-digit PIN."
  override val setupRiderTitle = "Rider Profile"
  override val setupRiderSubtitle = "Quick setup — name & selfie only."
  override val setupDriverTitle = "Driver Profile & Lock"
  override val setupDriverSubtitle = "Name, selfie, 4-digit PIN & fingerprint."
  override val setupDriverLockTitle = "Driver Security Lock"
  override val setupFullNameLabel = "Full Name"
  override val setupSelfieTitle = "Selfie"
  override val setupCaptureSelfieButton = "Take Selfie"
  override val setupRetakeSelfieButton = "Change"
  override val setupPinLabel = "4-Digit PIN"
  override val setupPinHelper = "Unlock PIN"
  override val setupBiometricTitle = "Fingerprint Lock"
  override val setupBiometricSubtitle = "Quick unlock for drivers"
  override val setupCompleteButton = "Save"
  override val setupRiderCompleteButton = "Continue to DesiRide"
  override val setupDriverCompleteButton = "Save Driver Profile"
  override val setupSavingLabel = "Saving..."
  override val setupValidationError = "Complete all required details."
  override val setupCameraUnavailableError = "Camera unavailable."
  override val checkingExistingAccountLabel = "Checking account..."
  override val existingAccountAutoNote = "Returning users sign in automatically with their number or Gmail."
  override val unlockScreenTitle = "Driver Unlock"
  override val unlockSimLockedBadge = "Driver Lock"
  override val unlockBiometricButton = "Unlock with Fingerprint"
  override val unlockEnterPinPrompt = "Enter 4-Digit PIN"
  override val unlockWrongPinError = "Incorrect PIN."
  override val unlockConfirmButton = "Unlock"
  override val unlockRebindButton = "Switch Number"
  override val driverGateTitle = "Driver KYC"
  override val driverGateSubtitle = "One-time verification to post rides."
  override val driverStartKycButton = "Start KYC"
  override val driverOpenAdminButton = "Admin Approval"
  override val driverPendingTitle = "Under Review"
  override val driverPendingSubtitle = "Application awaiting review."
  override val driverRefreshStatusButton = "Refresh"
  override val driverUpdateKycButton = "Edit KYC"
  override val driverRejectedTitle = "KYC Rejected"
  override val driverResubmitKycButton = "Resubmit KYC"
  override val driverVerifiedTitle = "Verified Driver"
  override val driverVerifiedSubtitle = "Your driver account and vehicle are verified."
  override val driverPhase5ReadyNote = ""
  override val kycScreenTitle = "Driver KYC"
  override val kycScreenSubtitle = "Upload clear photos and vehicle details."
  override val kycDriverNameLabel = "Driver Full Name"
  override val kycVillageLabel = "Village / Chowk"
  override val kycVehicleTypeLabel = "Vehicle Type"
  override val kycVehicleNumberLabel = "Vehicle Plate (BR-32 AB 1234)"
  override val kycVehicleNumberHint = "BR-32 AB 1234"
  override val kycLicenseNumberLabel = "Driving Licence (BR32 20200012345)"
  override val kycPhotoSectionTitle = "3 Required Photos"
  override val kycSelfieLabel = "1. Driver Selfie"
  override val kycPlatePhotoLabel = "2. Vehicle Plate"
  override val kycIdPhotoLabel = "3. Driving Licence Photo"
  override val kycSelectPhotoButton = "Gallery"
  override val kycCameraPhotoButton = "Camera"
  override val kycRetakeButton = "Retake / बदलें"
  override val kycSubmitButton = "Submit KYC"
  override val kycSubmittingLabel = "Uploading..."
  override val kycValidationError = "Fill all fields and upload all 3 photos."
  override val kycSubmitSuccess = "KYC submitted!"
  override val adminTitle = "Admin KYC Approval"
  override val adminSubtitle = "Tap any photo to zoom before approving."
  override val adminFilterPending = "Pending"
  override val adminFilterApproved = "Approved"
  override val adminFilterRejected = "Rejected"
  override val adminEmptyPending = "No pending applications."
  override val adminEmptyFiltered = "No matching applications."
  override val adminApproveButton = "Approve"
  override val adminRejectButton = "Reject"
  override val adminTapToExpandHint = "Tap photo to zoom"
  override val adminRejectDialogTitle = "Rejection Reason"
  override val adminRejectReasonLabel = "Reason"
  override val adminConfirmRejectButton = "Reject"
  override val adminApprovedToast = "Driver KYC approved!"
  override val adminRejectedToast = "Application rejected."
  override val driverOpenDashboardButton = "Driver Dashboard"
  override val driverPostRideButton = "Post Ride"
  override val driverDashboardTitle = "My Ride"
  override val driverDashboardSubtitle = "Ride & passengers"
  override val liveOnMapBadge = "Live"
  override val tripInProgressBadge = "Active"
  override val noActiveRideTitle = "No Active Ride"
  override val noActiveRideSubtitle = "Post a ride and collect Cash or UPI directly."
  override val activeRideAlreadyExistsWarning = "Complete or cancel your active ride before posting a new one."
  override val geohashIndexedLabel = "Live"
  override val expectedCollectionLabel = "Total Collection (Cash/UPI)"
  override val passengerManifestTitle = "Passengers"
  override val passengerManifestEmptyTitle = "No bookings yet"
  override val passengerManifestEmptySubtitle = "Booked passengers appear here."
  override val callPassengerButton = "Call"
  override val verifyBoardingPinButton = "Verify PIN"
  override val boardingPinLabel = "Boarding PIN"
  override val boardingStatusConfirmed = "Confirmed"
  override val boardingStatusOnboard = "Onboard"
  override val boardingStatusCompleted = "Completed"
  override val boardingStatusCancelled = "Cancelled"
  override val pinDialogTitle = "Verify Boarding PIN"
  override val pinDialogSubtitle = "Enter passenger's 4-digit PIN."
  override val pinDialogInputLabel = "4-digit PIN"
  override val pinDialogConfirmButton = "Verify & Board"
  override val pinDialogWrongError = "Incorrect PIN. Try again."
  override val passengerOnboardSuccess = "Passenger marked onboard!"
  override val startTripButton = "Start Trip"
  override val completeTripButton = "Complete Trip"
  override val cancelRideButton = "Cancel Ride"
  override val cancelBlockedOnboardNote = "Passenger onboard — complete the trip."
  override val confirmCompleteTitle = "Complete Trip?"
  override val confirmCompleteBody = "Confirm all fares are collected."
  override val confirmCancelTitle = "Cancel Ride?"
  override val confirmCancelBody = "Your ride will be removed from the map."
  override val tripStartedToast = "Trip started!"
  override val tripCompletedToast = "Trip completed!"
  override val rideCancelledToast = "Ride cancelled."
  override val postRideTitle = "Post Ride"
  override val postRideSubtitle = "Select route, fare, and seats."
  override val postRideLandmarkLabel = "Landmark Note (Optional)"
  override val postRideLandmarkHint = "e.g., Near Station Chowk"
  override val postRideRoutePreviewTitle = "Route Preview"
  override val postRideSmartFareTitle = "Suggested Fare"
  override val postRideSmartFareSubtitle = "Per-seat estimate:"
  override val postRideCustomFareLabel = "Fare per seat (₹)"
  override val postRideApplySuggested = "Apply Suggested"
  override val postRideDepartureTitle = "Departure Time"
  override val postRideDepartNow = "Now"
  override val postRideDepart15m = "15 mins"
  override val postRideDepart30m = "30 mins"
  override val postRideDepart1h = "1 hour"
  override val postRideScheduleCustom = "Custom Time"
  override val postRideSeatsTitle = "Available Seats"
  override val postRidePublishButton = "Publish Ride"
  override val postRidePublishingLabel = "Publishing..."
  override val postRideSuccessToast = "Ride is live!"
  override val postRideValidationError = "Select Pickup, Drop, fare, and seats."
  override val postRidePickupNotePrefix = "Pickup:"
  override val postRideSeatsBookedSuffix = "booked"
  override val postRideCollectFarePrefix = "Collect:"
  override val postRideConfirmDateTitle = "Departure Date"
  override val postRideConfirmTimeTitle = "Departure Time"
  override val postRideNextTimeButton = "Next: Time"
  override val postRideDoneButton = "Done"
  override val liveRidesLoadingLabel = "Finding nearby rides..."
  override val liveRidesOfflineHint = "Offline or slow network."
  override val liveRidesEmptyTitle = "No rides nearby"
  override val liveRidesEmptySubtitle = "Try another pickup point or refresh."
  override val tapRideToViewRouteHint = "Tap a ride card to preview its route"
  override val showingRideRouteBadge = "Selected ride route"
  override val clearRoutePreviewButton = "Clear"
  override val bookingPickupNoteLabel = "Pickup Note (Optional)"
  override val bookingPickupNoteHint = "e.g., Near Shiv Mandir"
  override val bookingPayCashUpiNote = "Pay Cash or UPI directly to driver."
  override val bookingConfirmingLabel = "Booking..."
  override val bookingSoldOutAlert = "Seat just sold out."
  override val bookingRideUnavailableAlert = "This ride is no longer available. Please pick another ride."
  override val bookingOfflineError = "You are offline. Check internet and try again."
  override val bookingPhoneMissingError = "Please verify your mobile number before booking."
  override val bookingPermissionDeniedError = "Booking was not permitted. Please check your account or sign in again."
  override val bookingServerUnavailableError = "Server temporarily unavailable. Please try again in a moment."
  override val bookingNotCancellableError = "This booking can no longer be cancelled."
  override val bookingNoPickupPinWarning = "No pickup pin attached. Add a landmark below so the driver can find you."
  override val bookingRefreshRidesButton = "Refresh Rides"
  override val bookingsLoadErrorTitle = "Could not load bookings"
  override val bookingGenericError = "Booking failed. Try again."
  override val myBookingsTitle = "My Bookings"
  override val myBookingsSubtitle = "PIN & status"
  override val myBookingsActiveSection = "Active"
  override val myBookingsPastSection = "Past"
  override val myBookingsEmptyTitle = "No bookings"
  override val myBookingsEmptySubtitle = "Book a ride on the Rider tab."
  override val myBookingsLoadingLabel = "Loading..."
  override val myBookingsOfflineBadge = "Saved"
  override val boardingPinShareInstruction = "Share PIN when boarding"
  override val callDriverFullButton = "Call"
  override val shareWhatsAppButton = "WhatsApp"
  override val cancelSeatButton = "Cancel"
  override val cancellingSeatLabel = "Cancelling..."
  override val cancelSeatDialogTitle = "Cancel seat?"
  override val cancelSeatDialogBody = "Your seat will become available again."
  override val keepSeatButton = "No"
  override val confirmCancelSeatButton = "Cancel"
  override val seatCancelledToast = "Seat cancelled."
  override val statusConfirmedLabel = "Confirmed"
  override val statusOnboardLabel = "Onboard"
  override val statusCompletedLabel = "Done"
  override val statusCancelledLabel = "Cancelled"
  override val bookingConfirmedNotifTitle = "Seat Booked"
  override val gpsLocatingLabel = "GPS..."
  override val gpsRefiningLabel = "Refining GPS…"
  override val defaultCityWaitingLabel = "Location"
  override val gpsPermissionDeniedError = "Allow location access."
  override val gpsDisabledError = "Turn on GPS."
  override val gpsUnavailableError = "GPS unavailable."
  override val enableGpsAction = "Turn on GPS"
  override val gpsApproximateBannerTitle = "Approximate location is on"
  override val gpsApproximateBannerAction = "Turn on Precise"
  override val gpsWeakAccuracyHint = "Weak signal • Tap to refine"
  override fun gpsAccuracyChip(meters: Int): String = "±${meters} m"
  override val stepOneOfTwoLabel = "1 / 2 • Number"
  override val stepTwoOfTwoLabel = "2 / 2 • Profile"
  override val orEnterManuallyLabel = "Or type"
  override val phoneVerifiedViaGoogleChip = "Selected"
  override val phoneManualEntryChip = "Manual"
  override val phoneErrorIncomplete = "Enter 10 digits."
  override val phoneErrorStartDigit = "Must start with 6–9."
  override val phoneErrorDummy = "Enter a valid number."
  override val manualConfirmDialogTitle = "Check number"
  override val manualConfirmDialogBody = "Is this number correct?"
  override val manualConfirmYesButton = "Yes"
  override val manualConfirmEditButton = "Edit"
  override val phoneAlreadyLinkedError = "Unable to link this number. Try another or sign in."
  override val trustFreeBadge = ""
  override val trustNoOtpBadge = ""
  override val trustNoPermissionBadge = ""
  override val changeNumberInlineButton = "Edit"
  override val setupMissingChecklistTitle = "Missing:"
  override val setupCheckNameItem = "Name"
  override val setupCheckSelfieItem = "Selfie"
  override val setupCheckPinItem = "4-digit PIN"
  override val accountRoleTitle = "Account Role"
  override val accountRoleRiderTitle = "Rider"
  override val accountRoleRiderSubtitle = "Find and book rides."
  override val accountRoleDriverTitle = "Driver"
  override val accountRoleDriverSubtitle = "Post rides and earn."
  override val profileUpgradeToDriver = "Become a Driver"
  override val profileUpgradePromptTitle = "Switch to Driver?"
  override val profileUpgradePromptBody = "Starts KYC verification."
  override val profileUpgradeConfirmButton = "Continue"
  override val profileUpgradeSuccess = "Complete Driver KYC next."
  override val roleBadgeRider = "Rider"
  override val roleBadgeDriver = "Driver"
  override val savedPlacesTitle = "Saved Places"
  override val saveFavoritePrompt = "Quick places"
  override val homePlaceTitle = "Home"
  override val workPlaceTitle = "Work"
  override val stationPlaceTitle = "Station"
  override val marketPlaceTitle = "Market"
  override val saveAsFavoriteButton = "Save"
  override val savedPlaceAddedToast = "Saved!"
  override val sosButtonLabel = "SOS"
  override val sosDialogTitle = "Emergency SOS"
  override val sosDialogBody = "Call 112 or share location."
  override val call112Button = "Call 112"
  override val sendWhatsAppSosButton = "WhatsApp SOS"
  override val sendSmsSosButton = "SMS SOS"
  override val emergencyContactsHeader = "Emergency Numbers"
  override val addContactButton = "Add"
  override val darkModeLabel = "Dark Mode"
  override val lightModeLabel = "Light Mode"
  override val boardingStatusWaiting = "Pending"
  override val boardingStatusAccepted = "Accepted"
  override val acceptBookingButton = "Accept"
  override val declineBookingButton = "Decline"
  override val declineDialogTitle = "Decline booking?"
  override val declineDialogBody = "Seat will become available again."
  override val declineDialogConfirm = "Decline"
  override val bookingAcceptedToast = "Booking accepted."
  override val bookingDeclinedToast = "Booking declined."
  override val statusWaitingForDriverLabel = "Waiting for driver"
  override val statusAcceptedByDriverLabel = "Driver ready"
  override val pinWaitForAcceptInstruction = "Share after driver accepts."
  override val pinAcceptedShareInstruction = "Share when boarding."
  override val notifSettingsTitle = "Alerts"
  override val notifAlertsToggle = "Ride alerts"
  override val notifSoundToggle = "Sound"
  override val notifVibrationToggle = "Vibration"
  override val notifTestButton = "Test Alert"
  override val notifPermissionHint = "Allow notifications for alerts."
  override val notifOpenSettingsButton = "Allow"
  override val notifTestTitle = "Desiride Alert"
  override val notifTestBody = "Sound and vibration are working."
  override val payViaUpiButton = "Pay via UPI"
  override val upiFallbackDialogTitle = "No UPI app found"
  override val upiFallbackDialogBody = "UPI ID copied:"
  override val upiCopiedToast = "UPI ID copied!"
  override val showQrCodeButton = "Show QR"
  override val driverQrDialogTitle = "Payment QR"
  override val driverVpaLabel = "UPI ID"
  override val copyUpiIdButton = "Copy ID"
  override val zeroCommissionNote = ""
  override val dialogClose = "Close"
  override val offlineMapBadge = "Offline map"
  override val driverLiveGpsActiveLabel = "Live GPS On"
  override val driverLiveGpsPausedLabel = "Live GPS Off"
  override val driverLiveGpsToggleOnDesc = "Riders can see your location"
  override val driverLiveGpsToggleOffDesc = "Tap to resume"
  override val trackLiveDriverButton = "Track Live"
  override val liveTrackingTitle = "Live Tracking"
  override val liveTrackingSubtitleApproaching = "Heading to pickup"
  override val liveTrackingSubtitleOnboard = "Heading to drop"
  override val liveTrackingWaitingGpsLabel = "Waiting for GPS..."
  override val liveTrackingUpdatedPrefix = "Updated:"
  override val liveTrackingSignalStaleLabel = "Signal stale"
  override val liveTrackingRecenterDriverButton = "Driver"
  override val recentRoutesTitle = "Recent Routes"
  override val driverStatBookedLabel = "Booked"
  override val driverStatFareLabel = "Fare"
  override val driverStatOnboardLabel = "Onboard"
  override val firebaseMissingTitle = "Firebase configuration missing"
  override val firebaseMissingBody =
    "This APK was built without Firebase configuration (google-services.json), so sign-in and live ride sync cannot start yet."
  override val firebaseMissingActionTitle = "How to fix"
  override val firebaseMissingActionBody =
    "Add GOOGLE_SERVICES_JSON to your GitHub Repository Secrets (or bundle app/google-services.json), trigger a new build, and install the updated APK."
  override val firebaseMissingPackageLabel = "Package ID"
  override val addStopButton = "Add Stop"
  override val stopLabelPrefix = "Stop"
  override val stopPlaceholder = "Select via-stop"
  override val searchStopTitle = "Via-Stop"
  override val pickStopPinButton = "Confirm Stop"
  override val viaStopsHeader = "Via Stops"
  override val authClassicGoogleButton = "Try Classic Google Sign-In"
  override val authCancelDiagnosticHint =
    "Google Sign-In did not complete. Try Classic Google Sign-In below or verify this APK's SHA-1."
  override val authSha1MismatchTitle = "App Signing SHA-1 Details"
  override val authSha1CopyButton = "Copy SHA-1"
  override val authSha1CopiedToast = "SHA-1 copied!"
  override val authDeveloperErrorDetail =
    "Google Sign-In config error (code 10 / 28444): This APK's SHA-1 fingerprint is not registered in Firebase Console."
  override val authNetworkErrorDetail =
    "Could not reach Google servers. Check your internet connection and retry."
  override val authConsentErrorDetail =
    "Google Sign-In failed (code 12500): Check Google provider & Support Email in Firebase Console."
  override val authRetryHint = "Package ID: com.desiride"
  override val authUsePhoneButton = "Verify with Mobile Number (OTP)"
  override val phoneFallbackBannerTitle =
    "Google Sign-In did not complete — continue with mobile number OTP verification."
  override val phoneFallbackTitle = "Phone Number Verification"
  override val phoneFallbackSubtitle = "Enter your 10-digit Indian mobile number. We will send a 6-digit OTP via SMS."
  override val phoneFallbackInputLabel = "Mobile Number"
  override val phoneFallbackHintButton = "Pick SIM Number"
  override val phoneFallbackSendOtpButton = "Send OTP"
  override val phoneFallbackSendingOtpLabel = "Sending OTP..."
  override val phoneFallbackOtpTitle = "Enter OTP Code"
  override val phoneFallbackOtpSubtitlePrefix = "We sent a 6-digit code to"
  override val phoneFallbackOtpPlaceholder = "6-digit OTP"
  override val phoneFallbackVerifyOtpButton = "Verify OTP"
  override val phoneFallbackVerifyingOtpLabel = "Verifying..."
  override val phoneFallbackResendOtpButton = "Resend OTP"
  override val phoneFallbackResendInPrefix = "Resend in"
  override val phoneFallbackChangeNumberButton = "Change Number"
  override val phoneFallbackBackToGoogleButton = "Back to Google Sign-In"
  override val phoneFallbackInvalidPhoneError = "Please enter a valid 10-digit Indian mobile number starting with 6–9."
  override val phoneFallbackInvalidOtpError = "Please enter the full 6-digit OTP code."
  override val phoneFallbackNotEnabledError =
    "SMS OTP service is temporarily unavailable. Please continue with Google Sign-In."
  override val phoneFallbackQuotaExceededError =
    "Too many OTP requests right now. Please wait a bit and try again."
  override val phoneFallbackSha1Error =
    "Could not complete OTP verification right now. Please try again shortly or use Google Sign-In."
  override val phoneFallbackCodeSentToast = "OTP sent successfully!"
  override val phoneFallbackVerifiedToast = "Phone number verified!"
  override val updateAvailableTitle = "New Update Available!"
  override val updateAvailableSubtitlePrefix = "A newer version is ready:"
  override val updateDownloadButton = "Download Update"
  override val updateOnPhonePeButton = "Update on PhonePe Appstore"
  override val updateForceNotice = "This update is required to continue using the app."
  override val updateLaterButton = "Later"
  override val badgeCheapest = "Cheapest"
  override val badgeFastest = "Fastest"
  override val badgeClosest = "Closest"
  override val pickupAutoGpsTag = "Current GPS"
  override val destinationFocusPrompt = "Where to? Tap to choose"
  override val pickupNotePresetsLabel = "Quick presets:"
  override val driverArrivingNowTitle = "Driver is arriving nearby!"
  override val quickRebookButton = "Book Again"
  override val shareTripButton = "Share Trip"
  override val ownRideBadgeLabel = "Your Ride"
  override val ownRideBookingBlockedError = "You cannot book seats on your own published ride."
  override val startTripConfirmTitle = "Start Trip Now?"
  override val startTripConfirmConfirmButton = "Start Trip"
  override val viewPickupPinButton = "Pickup Map"
  override val navigatePickupButton = "Navigate"
  override val riderPickupPinTitle = "Rider Pickup Pin"
  override val bookedPickupPrefix = "Pickup pin:"
  override val mapsAppUnavailableError = "No maps app available for turn-by-turn navigation."
  override val simPickedVerifiedChip = "SIM Picked"
  override val verifyByCallChip = "Verify by Call"
  override val verifyByCallButton = "Call Check"
  override val callVerifiedDoneBadge = "Call Checked"
  override val zeroCostVerificationNote = "Fast ₹0 verification: Google Sign-In + SIM phone picker + 4-digit Boarding PIN."
  override val retrySearchButton = "Search Again"
  override val useTypedPlacePrefix = "Use"
  override val samePickupDropError = "Pickup and Drop must be at least 100 m apart."
  override val accountBlockedTitle = "Account Blocked"
  override val accountBlockedBody =
    "Your Desiride account has been blocked by the administrator, so booking or posting rides is currently disabled."
  override val accountBlockedReasonPrefix = "Reason:"
  override val accountBlockedPhonePrefix = "Registered Phone:"
  override val accountBlockedWaitHint = "Access resumes automatically as soon as an admin unblocks your account."
  override val accountBlockedSupportNote =
    "To appeal or request an unblock, email support at laxmirasoi56@gmail.com"
  override val accountBlockedSignOutButton = "Sign Out"
  override val adminBlockSuccessNotice = "Account blocked successfully."
  override val adminUnblockSuccessNotice = "Account unblocked successfully."
  override val adminCannotBlockSelfError = "You cannot block your own active admin account."
  override val bookingModeInstantLabel = "Instant Ride"
  override val bookingModeSharedLabel = "Shared Rides"
  override val instantDispatchTitle = "Dispatch Nearby Driver"
  override val instantDispatchSubtitle = "Nearby verified drivers accept live • same 4-digit Boarding PIN"
  override val instantVehicleAnyLabel = "Any"
  override val instantPickupNotePlaceholder = "Pickup landmark (e.g. near tea stall)"
  override val requestInstantRideButton = "Request Nearby Ride"
  override val requestingRideLabel = "Sending..."
  override val findingDriverTitle = "Finding nearby drivers..."
  override val findingDriverSubtitle = "As soon as a driver accepts, your 4-digit PIN opens automatically."
  override val cancelRequestButton = "Cancel Request"
  override val driverAcceptedRedirectToast = "Driver accepted! View your PIN in My Bookings."
  override val requestCancelledToast = "Ride request cancelled."
  override val requestExpiredNotice = "No nearby driver accepted yet — retry or pick a shared ride."
  override val requestNeedRouteHint = "Select Pickup and Drop above to request an instant ride."
  override val nearbyRequestsSectionTitle = "Nearby Ride Requests"
  override val nearbyRequestsOnRouteBadge = "Along your route stops"
  override val acceptRideRequestButton = "Accept Ride"
  override val skipRideRequestButton = "Skip"
  override val acceptingRequestLabel = "Accepting..."
  override val requestAcceptedToast = "Ride accepted! Verify the rider's 4-digit PIN on arrival."
  override val requestAlreadyTakenToast = "Another driver already accepted this request."
  override val noNearbyRequestsHint = "No matching nearby ride requests right now."
  override val openGoogleMapsRouteButton = "Open Map"
  override val navigateDropButton = "Navigate Drop"
  override val welcomeBackMapsTitle = "Back from Google Maps"
  override val welcomeBackPickupAction = "Verify PIN"
  override val welcomeBackDropAction = "Complete Trip"
  override val dismissBannerButton = "Dismiss"
  override val alongRouteStopsHint = "Includes stops along the route"
  override val autoStopsFindingLabel = "Finding stops..."
  override val autoStopsEmptyHint = "Select Pickup & Drop."
  override val autoStopsSectionTitle = "Stops"
  override val smartBestMatchBadge = "Best"
  override val smartMatchScoreSuffix = ""
  override val smartBookBestMatchButton = "Book"
  override val smartRankedRidesHeader = "More Rides"
  override val smartReasonClosest = "Nearby"
  override val smartReasonFastest = "Fastest"
  override val smartReasonMovingNow = "Live"
  override val smartReasonBestValue = "Best Value"
  override val smartReasonExactCorridor = "On Route"
  override val smartEtaPickupPrefix = "ETA"
  override val smartTripLiveBadge = "Live"
  override val smartStationaryLabel = "Stand"
  override val smartAlongSegmentPrefix = "Via:"
  override val nearestFallbackBannerTitle = "No exact route match right now"
  override val nearestFallbackBannerBody =
    "Showing nearest driver(s) with open seats. Your driver will be clearly notified that this trip is off their route."
  override val nearestFallbackBestMatchBadge = "Nearest Driver • Off-Path"
  override val nearestFallbackListHeader = "More Nearest Available Rides"
  override val smartReasonNearestFallback = "Off-Path Nearest"
  override val bookingOffPathWarningTitle = "Driver will be notified: Off-Path"
  override val driverOffPathAlertTitle = "Not on your route"
  override val driverOffPathDetailPickup = "Rider pickup is outside your main route."
  override val driverOffPathDetailDrop = "Rider drop is outside your main route."
  override val driverOffPathDetailBoth = "Both pickup and drop are outside your main route."
  override val driverOffPathDetailDirection = "Rider is travelling in a different direction."
  override val bookedDropPrefix = "Drop:"
  override val bookingTimedOutToast = "Pending booking expired after 45s and the seat is open again."
  override val urgentAcceptLabel = "Hurry"
  override val riderAutoReassignHint = "Auto-moves to next best driver if no reply"
  override val autoReassigningBannerText = "Accept time ended • Moving booking to next best driver..."
  override val autoReassignedBannerTitle = "Auto-Assigned to Next Driver!"
  override val autoReassignNoDriverTitle = "No Other Driver Free Right Now"
  override val findAnotherRideButton = "Find Another Ride"
  override val searchCardGreeting = "Where to today?"
  override val quickPlacesTitle = "Quick Places"
  override val tripStepRequested = "Requested"
  override val tripStepAccepted = "Accepted"
  override val tripStepOnboard = "Onboard"
  override val driverStepPostHint = "1. Route  •  2. Fare & Time  •  3. Publish"
  override val dutyOnlineLabel = "Online"
  override val dutyOfflineLabel = "Offline"
  override val dutyOfflineTitle = "You are Offline"
  override val dutyOfflineSubtitle = "Go online to get rides within 30 km"
  override val dutyGoOnlineButton = "Go Online"
  override val dutyPostRouteSecondary = "Post Route"
  override val dutyRadarStripLabel = "Online • 30 km • Live GPS"
  override val dutyWaitingTitle = "Waiting for rides"
  override val dutyWaitingSubtitle = "New ride requests within 30 km will appear here"
  override val dutyRequestsHeader = "Nearby Requests"
  override val dutyOnRouteRequestsHeader = "Along Route Requests"
  override val dutyAcceptButton = "Accept"
  override val dutySkipButton = "Skip"
  override val dutyGoOfflineConfirmTitle = "Go Offline?"
  override val dutyGoOfflineConfirmBody = "Your active trip will continue, but new ride requests will pause."
  override val dutyGoOfflineConfirmAction = "Go Offline"
  override val dutyAdminShortcutCd = "Admin Approvals"
}

fun localizedCopy(language: AppLanguage): LocalizedCopy =
  when (language) {
    AppLanguage.HINDI -> HindiCopy
    AppLanguage.ENGLISH -> EnglishCopy
  }
