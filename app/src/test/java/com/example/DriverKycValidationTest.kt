package com.example

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Base64
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AppLanguage
import com.example.data.model.VehicleType
import com.example.domain.KycFieldError
import com.example.domain.KycValidationRules
import com.example.ui.screens.DriverKycScreen
import com.example.ui.state.localizedCopy
import com.example.ui.theme.DesiRideTheme
import com.example.ui.viewmodel.DriverViewModel
import com.example.ui.viewmodel.KycPhotoSlot
import com.example.util.KycPhotoIssue
import com.example.util.KycPhotoValidator
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DriverKycValidationTest {

  @get:Rule val composeRule = createComposeRule()

  private fun encodeBmp(bmp: Bitmap, quality: Int = 85): String {
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
  }

  private fun texturedBitmap(seed: Int, width: Int = 400, height: Int = 300): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val pixels = IntArray(width * height)
    for (y in 0 until height) {
      for (x in 0 until width) {
        val checker = ((x / (7 + seed * 2)) + (y / (7 + seed * 3))) % 2
        val noise = ((x * 13 + y * (seed + 5)) * 19) % 100
        val r = if (checker == 0) 35 + noise else 210 - (noise / 2)
        val g = if (checker == 0) 50 + ((seed * 31 + x) % 100) else 220 - ((y + seed * 17) % 85)
        val b = if (checker == 0) 70 + ((y * 3 + seed * 29) % 120) else 230 - ((x * 5) % 95)
        pixels[y * width + x] = Color.rgb(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
      }
    }
    bmp.setPixels(pixels, 0, width, 0, 0, width, height)
    return bmp
  }

  @Test
  fun fieldRulesAcceptValidInputsAndRejectJunk() {
    // Names
    assertNull(KycValidationRules.validateDriverName("Ramesh Kumar Yadav"))
    assertNull(KycValidationRules.validateDriverName("रमेश कुमार यादव"))
    assertEquals(KycFieldError.NAME_INVALID_CHARS, KycValidationRules.validateDriverName("Driver123"))
    assertEquals(KycFieldError.NAME_PLACEHOLDER, KycValidationRules.validateDriverName("test"))
    assertEquals(KycFieldError.NAME_TOO_SHORT, KycValidationRules.validateDriverName("ab"))

    // Villages
    assertNull(KycValidationRules.validateVillageName("Rahika Chowk"))
    assertNull(KycValidationRules.validateVillageName("रहिखा चौक, वार्ड 5"))
    assertEquals(KycFieldError.VILLAGE_INVALID_CHARS, KycValidationRules.validateVillageName("847211"))

    // Indian RTO & BH Plates
    assertNull(KycValidationRules.validateVehicleNumber("BR-32 AB 1234"))
    assertNull(KycValidationRules.validateVehicleNumber("BR32ER4108"))
    assertNull(KycValidationRules.validateVehicleNumber("22-BH-1234-AA"))
    assertEquals(KycFieldError.VEHICLE_NUMBER_FORMAT, KycValidationRules.validateVehicleNumber("BR529259227"))
    assertEquals(KycFieldError.VEHICLE_NUMBER_FORMAT, KycValidationRules.validateVehicleNumber("BR-32 AB 0000"))
    assertEquals(KycFieldError.VEHICLE_STATE_INVALID, KycValidationRules.validateVehicleNumber("XX-12 AB 1234"))

    // Indian Driving Licence
    assertNull(KycValidationRules.validateLicenseNumber("BR32 20200012345"))
    assertNull(KycValidationRules.validateLicenseNumber("BR3220210004567"))
    assertEquals(KycFieldError.LICENSE_NUMBER_FORMAT, KycValidationRules.validateLicenseNumber("BR32-2024-9911"))
    assertEquals(KycFieldError.LICENSE_STATE_INVALID, KycValidationRules.validateLicenseNumber("ZZ1220200012345"))
    assertEquals(KycFieldError.LICENSE_YEAR_INVALID, KycValidationRules.validateLicenseNumber("BR3219500012345"))

    // Vehicle types
    assertNull(KycValidationRules.validateVehicleType(VehicleType.AUTO))
    assertNull(KycValidationRules.validateVehicleType(VehicleType.BIKE))
  }

  @Test
  fun photoValidatorRejectsInvalidDarkFlatDuplicateAndAcceptsSharpDistinct() {
    val sharp1 = encodeBmp(texturedBitmap(seed = 1))
    val sharp2 = encodeBmp(texturedBitmap(seed = 2))
    val ok1 = KycPhotoValidator.validateBase64Photo(KycPhotoSlot.SELFIE, sharp1)
    assertTrue("Expected sharp photo to pass, got ${ok1.issue}", ok1.isValid)

    // Duplicate check
    val dup = KycPhotoValidator.validateBase64Photo(
      slot = KycPhotoSlot.VEHICLE_PLATE,
      base64 = sharp1,
      otherSlotHashes = setOf(ok1.sha256Hash),
    )
    assertFalse(dup.isValid)
    assertEquals(KycPhotoIssue.DUPLICATE_PHOTO, dup.issue)

    // Distinct sharp photo passes
    val ok2 = KycPhotoValidator.validateBase64Photo(
      slot = KycPhotoSlot.VEHICLE_PLATE,
      base64 = sharp2,
      otherSlotHashes = setOf(ok1.sha256Hash),
    )
    assertTrue(ok2.isValid)

    // Non-JPEG garbage rejected
    val badFormat = KycPhotoValidator.validateBase64Photo(KycPhotoSlot.ID_CARD, "not-a-jpeg-string")
    assertFalse(badFormat.isValid)
    assertEquals(KycPhotoIssue.INVALID_FORMAT, badFormat.issue)

    // Solid black photo rejected (too small or dark)
    val darkBmp = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)
    darkBmp.eraseColor(Color.rgb(5, 5, 5))
    val darkResult = KycPhotoValidator.validateBase64Photo(KycPhotoSlot.SELFIE, encodeBmp(darkBmp))
    assertFalse(darkResult.isValid)
    assertNotNull(darkResult.issue)

    // Low-resolution photo rejected
    val tinyBmp = texturedBitmap(seed = 3, width = 100, height = 100)
    val tinyResult = KycPhotoValidator.validateBase64Photo(KycPhotoSlot.SELFIE, encodeBmp(tinyBmp))
    assertFalse(tinyResult.isValid)
  }

  @OptIn(ExperimentalCoroutinesApi::class)
  @Test
  fun viewModelBlocksInvalidFieldsAndDuplicatePhotos() = runTest {
    val vm = DriverViewModel(repository = null, onlineChecker = { true })
    vm.onDriverNameChanged("Ramesh Kumar")
    vm.onVillageNameChanged("Rahika")
    vm.onVehicleTypeSelected(VehicleType.AUTO)
    vm.onVehicleNumberChanged("BR529259227") // bogus plate
    vm.onLicenseNumberChanged("BR3220200012345")
    vm.onTermsAcceptedChanged(true)

    assertFalse(vm.uiState.value.isFormValid)
    assertEquals(KycFieldError.VEHICLE_NUMBER_FORMAT, vm.uiState.value.fieldValidation.vehicleNumberError)

    vm.onVehicleNumberChanged("BR-32 AB 1234")
    val bmp1 = texturedBitmap(seed = 1)
    vm.attachPhotoFromBitmap(KycPhotoSlot.SELFIE, bmp1)
    val deadline1 = System.currentTimeMillis() + 5_000
    while (vm.uiState.value.selfiePhotoBase64.isBlank() &&
      vm.uiState.value.selfiePhotoIssue == null &&
      System.currentTimeMillis() < deadline1
    ) {
      Thread.sleep(25)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
    assertTrue("Expected selfie to pass, issue=${vm.uiState.value.selfiePhotoIssue}", vm.uiState.value.selfiePhotoBase64.isNotBlank())
    assertNull(vm.uiState.value.selfiePhotoIssue)

    // Uploading same bitmap to plate slot must be rejected as duplicate
    vm.attachPhotoFromBitmap(KycPhotoSlot.VEHICLE_PLATE, bmp1)
    val deadline2 = System.currentTimeMillis() + 5_000
    while (vm.uiState.value.vehiclePlatePhotoIssue == null &&
      vm.uiState.value.vehiclePlatePhotoBase64.isBlank() &&
      System.currentTimeMillis() < deadline2
    ) {
      Thread.sleep(25)
      org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
    assertTrue(vm.uiState.value.vehiclePlatePhotoBase64.isBlank())
    assertEquals(KycPhotoIssue.DUPLICATE_PHOTO, vm.uiState.value.vehiclePlatePhotoIssue)
  }

  @Test
  fun kycScreenShowsExampleDialogAndDisablesSubmitForInvalidData() {
    val vm = DriverViewModel(repository = null, onlineChecker = { true })
    vm.onVehicleNumberChanged("BR529259227")

    composeRule.setContent {
      DesiRideTheme {
        val state = vm.uiState.collectAsStateWithLifecycle().value
        DriverKycScreen(
          uiState = state,
          language = AppLanguage.ENGLISH,
          copy = localizedCopy(AppLanguage.ENGLISH),
          onBackClick = {},
          onDriverNameChanged = vm::onDriverNameChanged,
          onVillageNameChanged = vm::onVillageNameChanged,
          onVehicleTypeSelected = vm::onVehicleTypeSelected,
          onVehicleNumberChanged = vm::onVehicleNumberChanged,
          onLicenseNumberChanged = vm::onLicenseNumberChanged,
          onAttachPhotoUri = { _, _ -> },
          onAttachPhotoBitmap = vm::attachPhotoFromBitmap,
          onSubmitKyc = {},
          onTermsAcceptedChanged = vm::onTermsAcceptedChanged,
        )
      }
    }

    composeRule.onNodeWithTag("kyc_example_selfie").performScrollTo().performClick()
    composeRule.waitForIdle()
    composeRule.onNodeWithTag("kyc_example_dialog").assertIsDisplayed()
    composeRule.onNodeWithTag("close_kyc_example_dialog").performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("kyc_verification_checklist").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("submit_kyc_button").performScrollTo().assertIsNotEnabled()
  }
}
