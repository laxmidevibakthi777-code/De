package com.example.ui.legal

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.AppLanguage

/**
 * Single mandatory unchecked-by-default consent checkbox shared identically across
 * Customer registration, Driver registration, and Driver KYC submission.
 *
 * Contains NO marketing consent and NO extra checkboxes.
 */
@Composable
fun SingleConsentCheckbox(
  checked: Boolean,
  language: AppLanguage,
  enabled: Boolean = true,
  onCheckedChange: (Boolean) -> Unit,
  onOpenTerms: () -> Unit,
  onOpenPrivacy: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val fullText = LegalPolicies.consentText(language)
  val termsLabel = LegalPolicies.termsLinkText(language)
  val privacyLabel = LegalPolicies.privacyLinkText(language)
  val linkColor = MaterialTheme.colorScheme.primary
  val textColor = MaterialTheme.colorScheme.onSurface

  val annotated =
    remember(fullText, termsLabel, privacyLabel, linkColor, onOpenTerms, onOpenPrivacy) {
      buildAnnotatedString {
        append(fullText)
        val linkStyle =
          TextLinkStyles(
            style =
              SpanStyle(
                color = linkColor,
                fontWeight = FontWeight.Bold,
                textDecoration = TextDecoration.Underline,
              ),
          )
        val termsStart = fullText.indexOf(termsLabel)
        if (termsStart >= 0) {
          addLink(
            clickable =
              LinkAnnotation.Clickable(
                tag = "terms_link",
                styles = linkStyle,
                linkInteractionListener = { onOpenTerms() },
              ),
            start = termsStart,
            end = termsStart + termsLabel.length,
          )
        }
        val privacyStart = fullText.indexOf(privacyLabel)
        if (privacyStart >= 0) {
          addLink(
            clickable =
              LinkAnnotation.Clickable(
                tag = "privacy_link",
                styles = linkStyle,
                linkInteractionListener = { onOpenPrivacy() },
              ),
            start = privacyStart,
            end = privacyStart + privacyLabel.length,
          )
        }
      }
    }

  Surface(
    shape = RoundedCornerShape(14.dp),
    color =
      if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
      else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = 1.5.dp,
        color =
          if (checked) MaterialTheme.colorScheme.primary
          else MaterialTheme.colorScheme.outlineVariant,
      ),
    modifier = modifier.fillMaxWidth().testTag("legal_consent_card"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
      verticalAlignment = Alignment.Top,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Checkbox(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        colors =
          CheckboxDefaults.colors(
            checkedColor = MaterialTheme.colorScheme.primary,
            uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
          ),
        modifier = Modifier.testTag("legal_consent_checkbox"),
      )
      Column(
        modifier = Modifier.weight(1f).padding(top = 10.dp, end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = annotated,
          style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
          color = textColor,
          modifier = Modifier.testTag("legal_consent_text"),
        )
      }
    }
  }
}

@Composable
fun TermsAndConditionsScreen(
  language: AppLanguage,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LegalDocumentScreen(
    title = LegalPolicies.termsTitle(language),
    version = LegalPolicies.TERMS_VERSION,
    language = language,
    sections = LegalPolicies.termsSections(language),
    isPrivacy = false,
    onBack = onBack,
    modifier = modifier.testTag("terms_screen"),
  )
}

@Composable
fun PrivacyPolicyScreen(
  language: AppLanguage,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LegalDocumentScreen(
    title = LegalPolicies.privacyTitle(language),
    version = LegalPolicies.PRIVACY_POLICY_VERSION,
    language = language,
    sections = LegalPolicies.privacySections(language),
    isPrivacy = true,
    onBack = onBack,
    modifier = modifier.testTag("privacy_policy_screen"),
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LegalDocumentScreen(
  title: String,
  version: String,
  language: AppLanguage,
  sections: List<LegalPolicies.LegalSection>,
  isPrivacy: Boolean,
  onBack: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  val effectiveDate =
    if (language == AppLanguage.HINDI) LegalPolicies.EFFECTIVE_DATE_HI
    else LegalPolicies.EFFECTIVE_DATE_EN
  val versionLabel =
    if (language == AppLanguage.HINDI) "संस्करण $version • प्रभावी: $effectiveDate"
    else "Version $version • Effective: $effectiveDate"

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = MaterialTheme.colorScheme.background,
    contentWindowInsets = WindowInsets.safeDrawing,
    topBar = {
      TopAppBar(
        colors =
          TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.primary,
            titleContentColor = MaterialTheme.colorScheme.onPrimary,
            navigationIconContentColor = MaterialTheme.colorScheme.onPrimary,
          ),
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("legal_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.cd_back),
            )
          }
        },
        title = {
          Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .padding(innerPadding)
          .verticalScroll(rememberScrollState()),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(
        modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = if (isPrivacy) Icons.Rounded.PrivacyTip else Icons.Rounded.Description,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "DesiRide — $title",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
              Text(
                text = versionLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
              )
            }
          }
        }

        sections.forEach { section ->
          Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(16.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = "${section.number}. ${section.title}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
              )
              Text(
                text = section.body,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}
