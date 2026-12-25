package com.example

import com.example.ui.screens.AboutAppLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

class AboutAppLinksTest {

    @Test
    fun githubRepoAndWebsiteUrlsPointToOfficialDestinations() {
        assertEquals(
            "https://github.com/Samvega1984/Quiesce-Contemplative-Timer",
            AboutAppLinks.GITHUB_REPO_URL,
        )
        assertEquals(
            "https://github.com/Samvega1984/Quiesce-Contemplative-Timer/issues/new",
            AboutAppLinks.GITHUB_NEW_ISSUE_BASE_URL,
        )
        assertEquals(
            "https://sites.google.com/view/quiesce",
            AboutAppLinks.WEBSITE_URL,
        )
    }

    @Test
    fun formatDeviceModelAvoidsDuplicatingManufacturerPrefix() {
        assertEquals("Google Pixel 9", AboutAppLinks.formatDeviceModel("Google", "Pixel 9"))
        assertEquals("Pixel 9", AboutAppLinks.formatDeviceModel("Pixel", "Pixel 9"))
        assertEquals("Samsung SM-S928U", AboutAppLinks.formatDeviceModel("Samsung", "SM-S928U"))
        assertEquals("Unknown device", AboutAppLinks.formatDeviceModel("", ""))
    }

    @Test
    fun buildDiagnosticsSummaryIncludesAppAndDeviceWithoutPersonalData() {
        val summary = AboutAppLinks.buildDiagnosticsSummary(
            versionName = "36.0",
            versionCode = 36,
            androidRelease = "15",
            sdkInt = 35,
            manufacturer = "Google",
            model = "Pixel 9",
        )
        assertEquals("Quiesce v36.0 (build 36) · Android 15 (API 35) · Google Pixel 9", summary)
    }

    @Test
    fun buildReportIssueUrlPreFillsEnvironmentAndMatchesGitHubRepo() {
        val url = AboutAppLinks.buildReportIssueUrl(
            versionName = "36.0",
            versionCode = 36,
            androidRelease = "16",
            sdkInt = 36,
            manufacturer = "Google",
            model = "Pixel 9 Pro",
        )
        assertTrue(url.startsWith("${AboutAppLinks.GITHUB_NEW_ISSUE_BASE_URL}?labels=bug&body="))
        assertFalse("URL should encode spaces as %20 instead of raw spaces", url.contains(" "))
        assertFalse("URL should not contain raw newlines", url.contains("\n"))

        val encodedBody = url.substringAfter("body=")
        val decodedBody = URLDecoder.decode(encodedBody, StandardCharsets.UTF_8.name())
        assertTrue(decodedBody.contains("## Environment"))
        assertTrue(decodedBody.contains("- **App version:** 36.0 (build 36)"))
        assertTrue(decodedBody.contains("- **Android version:** Android 16 (API 36)"))
        assertTrue(decodedBody.contains("- **Device model:** Google Pixel 9 Pro"))
    }
}
