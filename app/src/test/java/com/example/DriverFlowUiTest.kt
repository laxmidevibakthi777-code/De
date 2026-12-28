package com.example

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.model.VehicleType
import com.example.data.repository.DriverKycApplicationDoc
import com.example.data.repository.DriverKycGateway
import com.example.data.repository.DriverKycSubmission
import com.example.ui.screens.AdminApprovalScreen
import com.example.ui.screens.DriverGateScreen
import com.example.ui.screens.DriverKycScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DriverSubRoute
import com.example.ui.viewmodel.DriverViewModel
import com.example.ui.viewmodel.KycPhotoSlot
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DriverFlowUiTest {

  @get:Rule val composeTestRule = createComposeRule()

  private fun createSampleBase64(): String {
    val bmp = Bitmap.createBitmap(40, 40, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(Color.GREEN)
    val stream = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 70, stream)
    bmp.recycle()
    return Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
  }

  private class FakeDriverKycGateway(
    initialApps: List<DriverKycApplicationDoc> = emptyList(),
  ) : DriverKycGateway {
    private val appsFlow = MutableStateFlow(initialApps)

    override fun observeMyKycApplication(userId: String): Flow<DriverKycApplicationDoc?> =
      appsFlow.map { list -> list.firstOrNull { it.userId == userId } }

    override fun observeAllKycApplications(): Flow<List<DriverKycApplicationDoc>> = appsFlow

    var lastSubmitted: DriverKycSubmission? = null

    override suspend fun submitKycApplication(submission: DriverKycSubmission): Result<Unit> {
      lastSubmitted = submission
      val doc =
        DriverKycApplicationDoc(
          userId = "uid_driver",
          verifiedPhoneNumber = submission.verifiedPhoneNumber,
          driverName = submission.driverName.trim(),
          villageName = submission.villageName.trim(),
          vehicleType = submission.vehicleType.name,
          vehicleNumber = submission.vehicleNumber.trim().uppercase(),
          licenseNumber = submission.licenseNumber.trim().uppercase(),
          selfiePhotoData = submission.selfiePhotoData,
          vehiclePlatePhotoData = submission.vehiclePlatePhotoData,
          idCardPhotoData = submission.idCardPhotoData,
          status = "pending",
        )
      appsFlow.value = listOf(doc)
      return Result.success(Unit)
    }

    override suspend fun reviewKycApplication(
      verifiedPhoneNumber: String,
      approve: Boolean,
      rejectionReason: String,
    ): Result<Unit> {
      appsFlow.value =
        appsFlow.value.map {
          if (it.verifiedPhoneNumber == verifiedPhoneNumber) {
            it.copy(
              status = if (approve) "approved" else "rejected",
              rejectionReason = if (approve) "" else rejectionReason,
            )
          } else {
            it
          }
        }
      return Result.success(Unit)
    }
  }

  @Test
  fun `driver KYC form shows 3 photo thumbnails with Retake buttons and submits cleanly`() {
    val context = RuntimeEnvironment.getApplication()
    val fakeGateway = FakeDriverKycGateway()
    val viewModel = DriverViewModel(repository = fakeGateway, onlineChecker = { true })
    val sampleSelfie = createSharpTexturedBitmap(seed = 1)
    val samplePlate = createSharpTexturedBitmap(seed = 2)
    val sampleId = createSharpTexturedBitmap(seed = 3)

    composeTestRule.setContent {
      DesiRideTheme {
        LaunchedEffect(Unit) {
          viewModel.startObserving(userId = "uid_driver", isAdmin = false)
        }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val copy = localizedCopy(AppLanguage.ENGLISH)
        when (uiState.subRoute) {
          DriverSubRoute.GATE ->
            DriverGateScreen(
              uiState = uiState,
              language = AppLanguage.ENGLISH,
              copy = copy,
              onStartOrEditKyc = viewModel::openKycForm,
              onRefreshStatus = {},
              onOpenAdminApproval = viewModel::openAdminApproval,
            )
          DriverSubRoute.KYC_FORM ->
            DriverKycScreen(
              uiState = uiState,
              language = AppLanguage.ENGLISH,
              copy = copy,
              onBackClick = viewModel::backToGate,
              onDriverNameChanged = viewModel::onDriverNameChanged,
              onVillageNameChanged = viewModel::onVillageNameChanged,
              onVehicleTypeSelected = viewModel::onVehicleTypeSelected,
              onVehicleNumberChanged = viewModel::onVehicleNumberChanged,
              onLicenseNumberChanged = viewModel::onLicenseNumberChanged,
              onAttachPhotoUri = { _, _ -> },
              onAttachPhotoBitmap = viewModel::attachPhotoFromBitmap,
              onTermsAcceptedChanged = viewModel::onTermsAcceptedChanged,
              onSubmitKyc = { viewModel.submitKyc(context, "+919835012345") },
            )
          DriverSubRoute.ADMIN_APPROVAL -> {}
          DriverSubRoute.DRIVER_DASHBOARD -> {}
          DriverSubRoute.POST_RIDE -> {}
        }
      }
    }
    composeTestRule.waitForIdle()

    // Navigate from Driver Gate -> KYC Form
    composeTestRule.onNodeWithTag("start_driver_kyc_button").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("driver_kyc_screen").assertIsDisplayed()

    // Fill details
    composeTestRule.onNodeWithTag("kyc_driver_name_input").performTextInput("Ramesh Yadav")
    composeTestRule.onNodeWithTag("kyc_village_input").performTextInput("Benipatti")
    composeTestRule.onNodeWithTag("kyc_vehicle_${VehicleType.AUTO.name}").performClick()
    composeTestRule.onNodeWithTag("kyc_vehicle_number_input").performTextInput("BR-32 PA 4108")
    composeTestRule.onNodeWithTag("kyc_license_number_input").performTextInput("BR3220210004567")

    // Example photo guides visible for all 3 slots
    composeTestRule.onNodeWithTag("kyc_example_selfie").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("kyc_example_vehicle_plate").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("kyc_example_id_card").performScrollTo().assertIsDisplayed()

    // Attach 3 distinct sharp photos sequentially (mirrors real user picking one slot at a time)
    listOf(
      KycPhotoSlot.SELFIE to sampleSelfie,
      KycPhotoSlot.VEHICLE_PLATE to samplePlate,
      KycPhotoSlot.ID_CARD to sampleId,
    ).forEachIndexed { idx, (slot, bmp) ->
      viewModel.attachPhotoFromBitmap(slot, bmp)
      val deadline = System.currentTimeMillis() + 5_000
      while (System.currentTimeMillis() < deadline) {
        val s = viewModel.uiState.value
        if (s.uploadedPhotoCount == idx + 1 || s.selfiePhotoIssue != null ||
          s.vehiclePlatePhotoIssue != null || s.idCardPhotoIssue != null
        ) {
          break
        }
        Thread.sleep(25)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
      }
      val s = viewModel.uiState.value
      assertEquals(
        "Photo $slot rejected: selfie=${s.selfiePhotoIssue}, plate=${s.vehiclePlatePhotoIssue}, id=${s.idCardPhotoIssue}",
        idx + 1,
        s.uploadedPhotoCount,
      )
    }
    composeTestRule.waitForIdle()

    // Thumbnails & "Retake / बदलें" buttons visible for all 3 slots
    composeTestRule.onNodeWithTag("kyc_thumbnail_selfie").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("kyc_retake_selfie").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("kyc_thumbnail_vehicle_plate").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("kyc_retake_vehicle_plate").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("kyc_thumbnail_id_card").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("kyc_retake_id_card").performScrollTo().assertIsDisplayed()

    // Accept Terms & Conditions and Privacy Policy
    composeTestRule.onNodeWithTag("legal_consent_checkbox").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    // Submit KYC
    composeTestRule.onNodeWithTag("submit_kyc_button").performScrollTo().assertIsEnabled().performClick()
    composeTestRule.waitForIdle()

    assertEquals("BR-32 PA 4108", fakeGateway.lastSubmitted?.vehicleNumber)
    assertEquals(DriverSubRoute.GATE, viewModel.uiState.value.subRoute)
  }

  private fun createSharpTexturedBitmap(seed: Int): Bitmap {
    val w = 400
    val h = 300
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(w * h)
    for (y in 0 until h) {
      for (x in 0 until w) {
        val checker = ((x / (8 + seed * 2)) + (y / (8 + seed * 3))) % 2
        val stripe = ((x * 3 + y * (seed + 2)) * 17) % 90
        val r = if (checker == 0) 40 + stripe else 190 - (stripe / 2)
        val g = if (checker == 0) 55 + ((seed * 37 + x) % 100) else 210 - ((y + seed * 19) % 80)
        val b = if (checker == 0) 80 + ((y * 5 + seed * 23) % 110) else 220 - ((x * 3) % 90)
        pixels[y * w + x] = Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
      }
    }
    bmp.setPixels(pixels, 0, w, 0, 0, w, h)
    return bmp
  }

  @Test
  fun `admin approval opens full-screen expandable photo preview and approves driver`() {
    val context = RuntimeEnvironment.getApplication()
    val sampleB64 = createSampleBase64()
    val pendingDoc =
      DriverKycApplicationDoc(
        userId = "uid_driver",
        verifiedPhoneNumber = "+919835099887",
        driverName = "Suresh Mahto",
        villageName = "Pandaul",
        vehicleType = VehicleType.AUTO.name,
        vehicleNumber = "BR-32 ER 2210",
        licenseNumber = "BR3299887766",
        selfiePhotoData = sampleB64,
        vehiclePlatePhotoData = sampleB64,
        idCardPhotoData = sampleB64,
        status = "pending",
      )
    val fakeGateway = FakeDriverKycGateway(listOf(pendingDoc))
    val viewModel = DriverViewModel(repository = fakeGateway, onlineChecker = { true })
    viewModel.openAdminApproval()

    composeTestRule.setContent {
      DesiRideTheme {
        LaunchedEffect(Unit) {
          viewModel.startObserving(userId = "uid_admin", isAdmin = true)
        }
        val uiState by viewModel.uiState.collectAsStateWithLifecycle()
        val copy = localizedCopy(AppLanguage.ENGLISH)
        AdminApprovalScreen(
          uiState = uiState,
          language = AppLanguage.ENGLISH,
          copy = copy,
          onBackClick = {},
          onSelectFilter = viewModel::setAdminFilter,
          onApprove = { phone ->
            viewModel.reviewApplication(context, verifiedPhoneNumber = phone, approve = true)
          },
          onReject = { phone, reason ->
            viewModel.reviewApplication(
              context,
              verifiedPhoneNumber = phone,
              approve = false,
              rejectionReason = reason,
            )
          },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("admin_apps_list")
      .performScrollToNode(hasTestTag("admin_app_card_+919835099887"))
    composeTestRule.onNodeWithTag("admin_app_card_+919835099887").assertIsDisplayed()
    composeTestRule.onNodeWithText("BR-32 ER 2210").assertIsDisplayed()

    // Tap vehicle plate photo thumbnail to open full-screen expandable preview
    composeTestRule.onNodeWithTag("admin_photo_+919835099887_plate").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("fullscreen_photo_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("close_fullscreen_photo_button").performClick()
    composeTestRule.waitForIdle()

    // Approve driver and verify it moves out of Pending into Approved tab
    composeTestRule.onNodeWithTag("admin_approve_+919835099887").performScrollTo().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("admin_filter_approved").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule
      .onNodeWithTag("admin_apps_list")
      .performScrollToNode(hasTestTag("admin_app_card_+919835099887"))
    composeTestRule.onNodeWithTag("admin_app_card_+919835099887").assertIsDisplayed()
    assertTrue(viewModel.uiState.value.adminApplications.first().status == "approved")
  }
}
