package com.example.ui.driver

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppLanguage
import com.example.domain.KycFieldError
import com.example.ui.state.LocalizedCopy
import com.example.ui.theme.VerifiedBadgeBg
import com.example.ui.theme.VerifiedBadgeFg
import com.example.ui.viewmodel.DriverUiState
import com.example.ui.viewmodel.KycPhotoSlot
import com.example.util.ImageCompressionHelper
import com.example.util.KycPhotoIssue

data class KycPhotoGuideSpec(
  @DrawableRes val exampleDrawable: Int,
  val shortCaption: String,
  val dialogTitle: String,
  val doTips: List<String>,
  val dontTips: List<String>,
)

fun kycPhotoGuideSpec(slot: KycPhotoSlot, language: AppLanguage): KycPhotoGuideSpec =
  when (slot) {
    KycPhotoSlot.SELFIE ->
      if (language == AppLanguage.HINDI) {
        KycPhotoGuideSpec(
          exampleDrawable = R.drawable.img_kyc_example_selfie,
          shortCaption = "ऐसी साफ़ सेल्फ़ी लें",
          dialogTitle = "1. सही ड्राइवर सेल्फ़ी का उदाहरण",
          doTips = listOf(
            "अच्छी रोशनी में सीधा कैमरे की तरफ़ देखें",
            "पूरा चेहरा और कंधे फ़्रेम में बीच में रखें",
            "बिना चश्मे, मास्क या टोपी के साफ़ फ़ोटो लें",
          ),
          dontTips = listOf(
            "अँधेरी, धुँधली या साइड फ़ोटो न डालें",
            "किसी दूसरे व्यक्ति या स्क्रीनशॉट की फ़ोटो न लगाएँ",
          ),
        )
      } else {
        KycPhotoGuideSpec(
          exampleDrawable = R.drawable.img_kyc_example_selfie,
          shortCaption = "Take a clear face photo like this",
          dialogTitle = "1. Correct Driver Selfie Example",
          doTips = listOf(
            "Look straight at the camera in bright light",
            "Keep full face and shoulders centered",
            "Remove sunglasses, mask, or cap",
          ),
          dontTips = listOf(
            "No dark, blurry, or side-angle photos",
            "No screenshots or someone else's photo",
          ),
        )
      }
    KycPhotoSlot.VEHICLE_PLATE ->
      if (language == AppLanguage.HINDI) {
        KycPhotoGuideSpec(
          exampleDrawable = R.drawable.img_kyc_example_plate,
          shortCaption = "नंबर साफ़ दिखना चाहिए",
          dialogTitle = "2. गाड़ी नंबर प्लेट का उदाहरण",
          doTips = listOf(
            "गाड़ी के आगे से सीधी और साफ़ फ़ोटो लें",
            "पूरा नंबर (जैसे BR 32 AB 1234) पढ़ने लायक हो",
            "दिन की रोशनी में बिना चमक के खींचें",
          ),
          dontTips = listOf(
            "कटा हुआ या धुँधला नंबर प्लेट न डालें",
            "दर्ज गाड़ी नंबर से अलग गाड़ी की फ़ोटो न लगाएँ",
          ),
        )
      } else {
        KycPhotoGuideSpec(
          exampleDrawable = R.drawable.img_kyc_example_plate,
          shortCaption = "Plate number must be readable",
          dialogTitle = "2. Correct Vehicle Plate Example",
          doTips = listOf(
            "Take a straight-on photo of the front of your vehicle",
            "Every character (e.g. BR 32 AB 1234) must be sharp",
            "Shoot in daylight with no shadow or glare",
          ),
          dontTips = listOf(
            "No cropped, tilted, or blurry plates",
            "Plate must match the number entered above",
          ),
        )
      }
    KycPhotoSlot.ID_CARD ->
      if (language == AppLanguage.HINDI) {
        KycPhotoGuideSpec(
          exampleDrawable = R.drawable.img_kyc_example_id,
          shortCaption = "लाइसेंस के चारों कोने दिखें",
          dialogTitle = "3. ड्राइविंग लाइसेंस का उदाहरण",
          doTips = listOf(
            "लाइसेंस को समतल सतह पर रखकर ऊपर से फ़ोटो लें",
            "कार्ड के चारों कोने और DL नंबर साफ़ दिखें",
            "फ़्लैश की चमक से बचें",
          ),
          dontTips = listOf(
            "अधूरा, मुड़ा हुआ या धुँधला कार्ड न डालें",
            "कोई दूसरा फोटो या रैंडम कागज़ न अपलोड करें",
          ),
        )
      } else {
        KycPhotoGuideSpec(
          exampleDrawable = R.drawable.img_kyc_example_id,
          shortCaption = "All 4 corners of DL must be visible",
          dialogTitle = "3. Correct Driving Licence Example",
          doTips = listOf(
            "Place your Driving Licence flat on a desk",
            "Show all 4 corners and readable DL number",
            "Avoid flash glare or harsh shadows",
          ),
          dontTips = listOf(
            "No cropped, bent, or blurry card photos",
            "Do not upload random papers or screenshots",
          ),
        )
      }
  }

fun kycFieldErrorMessage(error: KycFieldError, language: AppLanguage): String =
  when (error) {
    KycFieldError.NAME_TOO_SHORT ->
      if (language == AppLanguage.HINDI) "कम से कम 3 अक्षर का पूरा नाम लिखें" else "Enter full name (min 3 letters)"
    KycFieldError.NAME_INVALID_CHARS ->
      if (language == AppLanguage.HINDI) "नाम में केवल अक्षर लिखें (नंबर या चिह्न नहीं)" else "Use letters only (no numbers or symbols)"
    KycFieldError.NAME_PLACEHOLDER ->
      if (language == AppLanguage.HINDI) "कृपया अपना असली पूरा नाम लिखें" else "Please enter your real full name"
    KycFieldError.VILLAGE_TOO_SHORT ->
      if (language == AppLanguage.HINDI) "कम से कम 3 अक्षर का गाँव/चौक नाम लिखें" else "Enter village/chowk name (min 3 chars)"
    KycFieldError.VILLAGE_INVALID_CHARS ->
      if (language == AppLanguage.HINDI) "सही गाँव या चौक का नाम लिखें" else "Enter a valid village or chowk name"
    KycFieldError.VEHICLE_TYPE_UNSUPPORTED ->
      if (language == AppLanguage.HINDI) "केवल ऑटो या बाइक चुनें" else "Select Auto or Bike only"
    KycFieldError.VEHICLE_NUMBER_FORMAT ->
      if (language == AppLanguage.HINDI) "सही नंबर डालें (उदा: BR-32 AB 1234 या 22-BH-1234-AA)" else "Invalid format (e.g. BR-32 AB 1234 or 22-BH-1234-AA)"
    KycFieldError.VEHICLE_STATE_INVALID ->
      if (language == AppLanguage.HINDI) "सही भारतीय राज्य कोड डालें (जैसे BR, UP, DL)" else "Enter a valid Indian state code (e.g. BR, UP, DL)"
    KycFieldError.LICENSE_NUMBER_FORMAT ->
      if (language == AppLanguage.HINDI) "सही DL नंबर डालें (उदा: BR32 20200012345)" else "Invalid DL format (e.g. BR32 20200012345)"
    KycFieldError.LICENSE_STATE_INVALID ->
      if (language == AppLanguage.HINDI) "DL का राज्य कोड सही नहीं है (जैसे BR, UP, DL)" else "Invalid state code in Driving Licence"
    KycFieldError.LICENSE_YEAR_INVALID ->
      if (language == AppLanguage.HINDI) "DL का साल 1970–2030 के बीच होना चाहिए" else "DL issue year must be between 1970 and 2030"
  }

fun kycPhotoIssueMessage(issue: KycPhotoIssue, language: AppLanguage): String =
  when (issue) {
    KycPhotoIssue.INVALID_FORMAT ->
      if (language == AppLanguage.HINDI) "यह सही JPEG फ़ोटो नहीं है — दूसरी फ़ोटो चुनें" else "Invalid photo format — choose a valid JPG photo"
    KycPhotoIssue.TOO_SMALL_FILE ->
      if (language == AppLanguage.HINDI) "फ़ोटो बहुत छोटी या अधूरी है — साफ़ फ़ोटो लें" else "Photo file is too small — retake clearly"
    KycPhotoIssue.TOO_LOW_RESOLUTION ->
      if (language == AppLanguage.HINDI) "फ़ोटो की क्वालिटी कम है — कैमरे से पास की फ़ोटो लें" else "Photo resolution is too low — capture a clearer shot"
    KycPhotoIssue.BAD_ASPECT_RATIO ->
      if (language == AppLanguage.HINDI) "फ़ोटो का आकार गलत है (कटा हुआ स्क्रीनशॉट न डालें)" else "Wrong photo shape — avoid narrow cropped screenshots"
    KycPhotoIssue.TOO_DARK ->
      if (language == AppLanguage.HINDI) "फ़ोटो बहुत अँधेरी है — रोशनी में दोबारा लें" else "Photo is too dark — retake in brighter light"
    KycPhotoIssue.TOO_BRIGHT ->
      if (language == AppLanguage.HINDI) "फ़ोटो बहुत ज़्यादा चमक रही है — फ़्लैश बंद करके लें" else "Photo is overexposed — avoid glare and retake"
    KycPhotoIssue.BLANK_OR_FLAT ->
      if (language == AppLanguage.HINDI) "यह खाली दीवार या सादा रंग लगती है — असली फ़ोटो लें" else "Photo looks blank or flat — upload a real subject photo"
    KycPhotoIssue.TOO_BLURRY ->
      if (language == AppLanguage.HINDI) "फ़ोटो धुँधली है — हाथ स्थिर रखकर दोबारा खींचें" else "Photo is too blurry — hold steady and retake"
    KycPhotoIssue.DUPLICATE_PHOTO ->
      if (language == AppLanguage.HINDI) "यह फ़ोटो पहले से दूसरे बॉक्स में है — अलग फ़ोटो डालें" else "Duplicate photo — upload a different photo for each slot"
  }

@Composable
fun KycChecklistCard(
  uiState: DriverUiState,
  language: AppLanguage,
  modifier: Modifier = Modifier,
) {
  val validation = uiState.fieldValidation
  val items = listOf(
    Triple(
      validation.nameError == null && validation.villageError == null,
      if (language == AppLanguage.HINDI) "सही नाम और गाँव / चौक" else "Valid name & village/chowk",
      "check_name_village",
    ),
    Triple(
      validation.vehicleNumberError == null,
      if (language == AppLanguage.HINDI) "गाड़ी नंबर (BR-32 AB 1234)" else "Valid Indian plate (BR-32 AB 1234)",
      "check_plate",
    ),
    Triple(
      validation.licenseNumberError == null,
      if (language == AppLanguage.HINDI) "ड्राइविंग लाइसेंस (BR32 20200012345)" else "Valid DL (BR32 20200012345)",
      "check_dl",
    ),
    Triple(
      uiState.allPhotosValidAndUnique,
      if (language == AppLanguage.HINDI) "3 साफ़ और अलग फ़ोटो (${uiState.uploadedPhotoCount}/3)" else "3 clear unique photos (${uiState.uploadedPhotoCount}/3)",
      "check_photos",
    ),
    Triple(
      uiState.termsAccepted,
      if (language == AppLanguage.HINDI) "नियम व गोपनीयता स्वीकृति" else "Terms & Privacy accepted",
      "check_terms",
    ),
  )

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    border = BorderStroke(
      1.dp,
      if (uiState.isFormValid) VerifiedBadgeFg else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = modifier.fillMaxWidth().testTag("kyc_verification_checklist"),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.VerifiedUser,
          contentDescription = null,
          tint = if (uiState.isFormValid) VerifiedBadgeFg else MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = if (language == AppLanguage.HINDI) "KYC जाँच सूची" else "KYC Verification Checklist",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      items.forEach { (passed, label, tag) ->
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.testTag(tag),
        ) {
          Icon(
            imageVector = if (passed) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
            contentDescription = null,
            tint = if (passed) VerifiedBadgeFg else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = if (passed) FontWeight.SemiBold else FontWeight.Normal,
            color = if (passed) VerifiedBadgeFg else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
fun KycPhotoSlotCard(
  slot: KycPhotoSlot,
  title: String,
  base64Data: String,
  issue: KycPhotoIssue?,
  isEncoding: Boolean,
  isDisabled: Boolean,
  language: AppLanguage,
  copy: LocalizedCopy,
  onPickFromGallery: () -> Unit,
  onTakePhoto: () -> Unit,
  onViewExample: () -> Unit,
) {
  val guide = kycPhotoGuideSpec(slot, language)
  val previewBitmap = androidx.compose.runtime.remember(base64Data) {
    ImageCompressionHelper.decodeBase64ToBitmap(base64Data)?.asImageBitmap()
  }
  val hasValidPhoto = base64Data.isNotBlank() && issue == null
  val slotTag = slot.name.lowercase()
  val examplePreviewPainter =
    if (LocalInspectionMode.current) painterResource(guide.exampleDrawable) else null

  val borderColor = when {
    issue != null -> MaterialTheme.colorScheme.error
    hasValidPhoto -> VerifiedBadgeFg
    else -> MaterialTheme.colorScheme.outlineVariant
  }

  Card(
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.5.dp, borderColor),
    modifier = Modifier.fillMaxWidth().testTag("kyc_photo_card_$slotTag"),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.weight(1f),
        )
        when {
          issue != null -> {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.errorContainer,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ErrorOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = if (language == AppLanguage.HINDI) "बदलें" else "Fix",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.error,
                )
              }
            }
          }
          hasValidPhoto -> {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = VerifiedBadgeBg,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = VerifiedBadgeFg,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = if (language == AppLanguage.HINDI) "साफ़ है" else "Verified",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = VerifiedBadgeFg,
                )
              }
            }
          }
        }
      }

      // Side-by-side Example Guide + Uploaded Photo slot
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top,
      ) {
        // Example Thumbnail (tappable for full guide)
        Column(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .clickable(onClick = onViewExample)
            .testTag("kyc_example_$slotTag"),
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .aspectRatio(4f / 3f)
              .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)),
          ) {
            AsyncImage(
              model = guide.exampleDrawable,
              contentDescription = stringResource(R.string.cd_kyc_example_photo),
              placeholder = examplePreviewPainter,
              error = examplePreviewPainter,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
            Surface(
              shape = RoundedCornerShape(bottomEnd = 8.dp),
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.align(Alignment.TopStart),
            ) {
              Text(
                text = if (language == AppLanguage.HINDI) "उदाहरण" else "EXAMPLE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 34.dp)
              .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Visibility,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = guide.shortCaption,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        // Uploaded Photo Preview OR Empty Placeholder Box
        Box(
          modifier = Modifier
            .weight(1f)
            .aspectRatio(4f / 3f)
            .clip(RoundedCornerShape(12.dp))
            .background(
              if (issue != null) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
              else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            ),
          contentAlignment = Alignment.Center,
        ) {
          when {
            isEncoding -> CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            hasValidPhoto && previewBitmap != null -> {
              Image(
                bitmap = previewBitmap,
                contentDescription = stringResource(R.string.cd_kyc_photo_preview),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().testTag("kyc_thumbnail_$slotTag"),
              )
              Surface(
                shape = RoundedCornerShape(bottomStart = 8.dp),
                color = VerifiedBadgeFg,
                modifier = Modifier.align(Alignment.TopEnd),
              ) {
                Text(
                  text = if (language == AppLanguage.HINDI) "आपकी फ़ोटो" else "YOUR PHOTO",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = Color.White,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
            else -> {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(8.dp),
              ) {
                Icon(
                  imageVector = if (issue != null) Icons.Rounded.ErrorOutline else Icons.Rounded.CameraAlt,
                  contentDescription = null,
                  tint = if (issue != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(28.dp),
                )
                Text(
                  text = if (language == AppLanguage.HINDI) "उदाहरण जैसी\nफ़ोटो डालें" else "Upload photo\nlike example",
                  style = MaterialTheme.typography.labelSmall,
                  color = if (issue != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }
      }

      if (issue != null) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth().testTag("kyc_photo_error_$slotTag"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ErrorOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = kycPhotoIssueMessage(issue, language),
              style = MaterialTheme.typography.bodySmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (hasValidPhoto) {
          OutlinedButton(
            onClick = onPickFromGallery,
            enabled = !isDisabled && !isEncoding,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("kyc_retake_$slotTag"),
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(copy.kycRetakeButton, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          }
          OutlinedButton(
            onClick = onTakePhoto,
            enabled = !isDisabled && !isEncoding,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.heightIn(min = 48.dp).testTag("kyc_camera_$slotTag"),
          ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = copy.kycCameraPhotoButton, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(copy.kycCameraPhotoButton, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          }
        } else {
          Button(
            onClick = onPickFromGallery,
            enabled = !isDisabled && !isEncoding,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("kyc_pick_$slotTag"),
          ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(copy.kycSelectPhotoButton, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          }
          OutlinedButton(
            onClick = onTakePhoto,
            enabled = !isDisabled && !isEncoding,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier.heightIn(min = 48.dp).testTag("kyc_camera_$slotTag"),
          ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = copy.kycCameraPhotoButton, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(copy.kycCameraPhotoButton, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
fun KycExampleGuideDialog(
  slot: KycPhotoSlot,
  language: AppLanguage,
  copy: LocalizedCopy,
  onDismiss: () -> Unit,
  onTakePhoto: () -> Unit,
  onPickFromGallery: () -> Unit,
) {
  val guide = kycPhotoGuideSpec(slot, language)
  val previewPainter =
    if (LocalInspectionMode.current) painterResource(guide.exampleDrawable) else null

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp)
        .testTag("kyc_example_dialog"),
    ) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = guide.dialogTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("close_kyc_example_dialog"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_close_preview),
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        AsyncImage(
          model = guide.exampleDrawable,
          contentDescription = stringResource(R.string.cd_kyc_example_photo),
          placeholder = previewPainter,
          error = previewPainter,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f)
            .clip(RoundedCornerShape(14.dp)),
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = if (language == AppLanguage.HINDI) "ऐसी फ़ोटो लें (सही)" else "DO (Accepted)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = VerifiedBadgeFg,
          )
          guide.doTips.forEach { tip ->
            Row(
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = VerifiedBadgeFg,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = tip,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = if (language == AppLanguage.HINDI) "ऐसी फ़ोटो न डालें (गलत)" else "DON'T (Rejected)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error,
          )
          guide.dontTips.forEach { tip ->
            Row(
              verticalAlignment = Alignment.Top,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Cancel,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = tip,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(2.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = {
              onDismiss()
              onTakePhoto()
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(copy.kycCameraPhotoButton, fontWeight = FontWeight.Bold)
          }
          OutlinedButton(
            onClick = {
              onDismiss()
              onPickFromGallery()
            },
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(copy.kycSelectPhotoButton, fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}
