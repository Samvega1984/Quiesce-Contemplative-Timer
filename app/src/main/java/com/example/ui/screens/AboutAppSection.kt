package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.AppIcons
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

internal object AboutAppLinks {
    const val GITHUB_REPO_URL = "https://github.com/Samvega1984/Quiesce-Contemplative-Timer"
    const val GITHUB_NEW_ISSUE_BASE_URL = "$GITHUB_REPO_URL/issues/new"
    const val WEBSITE_URL = "https://sites.google.com/view/quiesce"

    fun formatVersionLabel(
        versionName: String = BuildConfig.VERSION_NAME,
        versionCode: Int = BuildConfig.VERSION_CODE,
    ): String = "$versionName ($versionCode)"

    fun formatDeviceModel(
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        model: String = Build.MODEL.orEmpty(),
    ): String {
        val cleanManufacturer = manufacturer.trim()
        val cleanModel = model.trim()
        return when {
            cleanModel.isEmpty() -> cleanManufacturer.ifEmpty { "Unknown device" }
            cleanManufacturer.isEmpty() -> cleanModel
            cleanModel.startsWith(cleanManufacturer, ignoreCase = true) -> cleanModel
            else -> "$cleanManufacturer $cleanModel"
        }
    }

    fun buildDiagnosticsSummary(
        versionName: String = BuildConfig.VERSION_NAME,
        versionCode: Int = BuildConfig.VERSION_CODE,
        androidRelease: String = Build.VERSION.RELEASE.orEmpty(),
        sdkInt: Int = Build.VERSION.SDK_INT,
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        model: String = Build.MODEL.orEmpty(),
    ): String {
        val device = formatDeviceModel(manufacturer, model)
        val androidLabel = if (androidRelease.isNotBlank()) {
            "Android $androidRelease (API $sdkInt)"
        } else {
            "API $sdkInt"
        }
        return "Quiesce v$versionName (build $versionCode) · $androidLabel · $device"
    }

    /**
     * Builds a GitHub new-issue URL pre-filled with non-identifying environment details
     * (app version, Android version, and device model) matching `.github/ISSUE_TEMPLATE/bug_report.md`.
     */
    fun buildReportIssueUrl(
        versionName: String = BuildConfig.VERSION_NAME,
        versionCode: Int = BuildConfig.VERSION_CODE,
        androidRelease: String = Build.VERSION.RELEASE.orEmpty(),
        sdkInt: Int = Build.VERSION.SDK_INT,
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        model: String = Build.MODEL.orEmpty(),
    ): String {
        val device = formatDeviceModel(manufacturer, model)
        val androidVersion = if (androidRelease.isNotBlank()) {
            "Android $androidRelease (API $sdkInt)"
        } else {
            "API $sdkInt"
        }
        val body = buildString {
            appendLine("## Summary")
            appendLine("Describe what happened or what you'd like to improve.")
            appendLine()
            appendLine("## Steps to Reproduce")
            appendLine("1. ")
            appendLine("2. ")
            appendLine()
            appendLine("## Expected Behavior")
            appendLine()
            appendLine("## Environment")
            appendLine("- **App version:** $versionName (build $versionCode)")
            appendLine("- **Android version:** $androidVersion")
            appendLine("- **Device model:** $device")
        }
        val encodedBody = URLEncoder.encode(body, StandardCharsets.UTF_8.name())
            .replace("+", "%20")
        return "$GITHUB_NEW_ISSUE_BASE_URL?labels=bug&body=$encodedBody"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AboutAppSection(
    context: Context,
    onShowMessage: (String) -> Unit,
) {
    val versionName = BuildConfig.VERSION_NAME
    val versionCode = BuildConfig.VERSION_CODE
    val copiedMessage = stringResource(R.string.about_copied_version_info)
    val browserUnavailableMessage = stringResource(R.string.about_browser_unavailable)

    CollapsibleSettingsSectionCard(
        title = stringResource(R.string.about_section_title),
        summary = stringResource(R.string.about_section_summary, versionName, versionCode),
        headerTestTag = "section_about_app_header",
        initiallyExpanded = false,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .semantics(mergeDescendants = true) {}
                        .testTag("about_app_version_info"),
                ) {
                    Text(
                        text = stringResource(R.string.about_version_label, versionName),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.about_build_label, versionCode),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = {
                        val summary = AboutAppLinks.buildDiagnosticsSummary()
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        if (clipboard != null) {
                            clipboard.setPrimaryClip(ClipData.newPlainText("Quiesce Version Info", summary))
                            onShowMessage(copiedMessage)
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("about_copy_version_button"),
                ) {
                    Icon(
                        imageVector = AppIcons.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_version_info),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.about_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(modifier = Modifier.height(14.dp))
        OutlinedButton(
            onClick = {
                openExternalUrl(
                    context = context,
                    url = AboutAppLinks.buildReportIssueUrl(),
                    onFailureMessage = { onShowMessage(browserUnavailableMessage) },
                )
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("about_report_issue_button"),
        ) {
            Icon(
                imageVector = AppIcons.BugReport,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.about_report_issue))
        }

        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(
                onClick = {
                    openExternalUrl(
                        context = context,
                        url = AboutAppLinks.GITHUB_REPO_URL,
                        onFailureMessage = { onShowMessage(browserUnavailableMessage) },
                    )
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("about_github_repo_button"),
            ) {
                Icon(
                    imageVector = AppIcons.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.about_github_repo))
            }

            TextButton(
                onClick = {
                    openExternalUrl(
                        context = context,
                        url = AboutAppLinks.WEBSITE_URL,
                        onFailureMessage = { onShowMessage(browserUnavailableMessage) },
                    )
                },
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("about_website_button"),
            ) {
                Icon(
                    imageVector = AppIcons.OpenInNew,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.about_website))
            }
        }
    }
}

private fun openExternalUrl(
    context: Context,
    url: String,
    onFailureMessage: () -> Unit,
) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        onFailureMessage()
    }
}
