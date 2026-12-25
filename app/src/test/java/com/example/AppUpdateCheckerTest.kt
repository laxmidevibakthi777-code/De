package com.example

import com.example.data.model.AppLanguage
import com.example.ui.state.localizedCopy
import com.example.util.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateCheckerTest {

  @Test
  fun isSafeUpdateUrl_allowsHttpsPhonePeIndusFirebaseAndGitHubOnly() {
    assertTrue(AppUpdateChecker.isSafeUpdateUrl("https://www.phonepeappstore.com"))
    assertTrue(AppUpdateChecker.isSafeUpdateUrl("https://indusappstore.com/app/com.desiride"))
    assertTrue(AppUpdateChecker.isSafeUpdateUrl("https://desiride-full-app.web.app/update.json"))
    assertTrue(
      AppUpdateChecker.isSafeUpdateUrl(
        "https://raw.githubusercontent.com/example/desiride/main/update.json"
      )
    )
    assertTrue(
      AppUpdateChecker.isSafeUpdateUrl(
        "https://github.com/example/desiride/releases/latest/download/desiride-latest.apk"
      )
    )
    assertTrue(
      AppUpdateChecker.isSafeUpdateUrl(
        "https://objects.githubusercontent.com/github-production-release-asset/apk"
      )
    )

    assertFalse(AppUpdateChecker.isSafeUpdateUrl("http://www.phonepeappstore.com"))
    assertFalse(
      AppUpdateChecker.isSafeUpdateUrl(
        "http://github.com/example/desiride/releases/latest/download/desiride-latest.apk"
      )
    )
    assertFalse(AppUpdateChecker.isSafeUpdateUrl("https://evil.example.com/app.apk"))
    assertFalse(AppUpdateChecker.isSafeUpdateUrl("https://user:pass@github.com/app.apk"))
  }

  @Test
  fun parseUpdateManifest_supportsPhonePeAppstoreSchemaAndForceUpdate() {
    val manifestJson =
      """
      {
        "latestVersionCode": 2,
        "latestVersionName": "1.1.0",
        "forceUpdate": true,
        "phonepeStoreUrl": "https://www.phonepeappstore.com",
        "whatsNew": "Faster map loading and bug fixes."
      }
      """.trimIndent()

    val info = AppUpdateChecker.parseUpdateManifest(manifestJson, currentVersionCode = 1)
    assertNotNull(info)
    assertEquals(2, info?.latestVersionCode)
    assertEquals("1.1.0", info?.latestVersionName)
    assertTrue(info!!.forceUpdate)
    assertEquals("https://www.phonepeappstore.com", info.phonepeStoreUrl)
    assertEquals("Faster map loading and bug fixes.", info.whatsNew)

    assertNull(AppUpdateChecker.parseUpdateManifest(manifestJson, currentVersionCode = 2))
    assertNull(AppUpdateChecker.parseUpdateManifest(manifestJson, currentVersionCode = 3))
  }

  @Test
  fun parseUpdateManifest_remainsCompatibleWithLegacyGitHubReleaseSchema() {
    val newerJson =
      """
      {
        "versionCode": 5,
        "versionName": "1.0.4",
        "apkUrl": "https://github.com/example/desiride/releases/latest/download/desiride-latest.apk",
        "notes": "Faster route search and bug fixes"
      }
      """.trimIndent()
    val info = AppUpdateChecker.parseUpdateManifest(newerJson, currentVersionCode = 4)
    assertNotNull(info)
    assertEquals(5, info?.versionCode)
    assertEquals("1.0.4", info?.versionName)
    assertFalse(info!!.forceUpdate)
    assertEquals("Faster route search and bug fixes", info.notes)

    val unsafeJson =
      """
      {
        "latestVersionCode": 9,
        "latestVersionName": "2.0.0",
        "phonepeStoreUrl": "https://attacker.invalid/desiride.apk",
        "whatsNew": "Tampered"
      }
      """.trimIndent()
    assertNull(AppUpdateChecker.parseUpdateManifest(unsafeJson, currentVersionCode = 1))
    assertNull(AppUpdateChecker.parseUpdateManifest("not json", currentVersionCode = 1))
  }

  @Test
  fun updateDialogStrings_areLocalizedInHindiAndEnglish() {
    val en = localizedCopy(AppLanguage.ENGLISH)
    val hi = localizedCopy(AppLanguage.HINDI)
    assertTrue(en.updateAvailableTitle.isNotBlank())
    assertTrue(en.updateOnPhonePeButton.isNotBlank())
    assertTrue(en.updateForceNotice.isNotBlank())
    assertTrue(hi.updateAvailableTitle.isNotBlank())
    assertTrue(hi.updateOnPhonePeButton.isNotBlank())
    assertTrue(hi.updateForceNotice.isNotBlank())
    assertFalse(en.updateAvailableTitle == hi.updateAvailableTitle)
  }
}
