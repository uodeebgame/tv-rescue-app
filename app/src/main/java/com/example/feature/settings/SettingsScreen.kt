package com.example.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Switch
import androidx.tv.material3.SwitchDefaults
import androidx.tv.material3.Text
import com.egyphs.tvrescue.R
import com.example.design.TelemetryMonoFontFamily
import com.example.design.TvFeedbackBanner
import com.example.design.TvFocusableCard
import com.example.design.TvRescueColors
import com.example.design.TvSecondaryActionButton
import com.example.design.TvStaticPanel
import com.example.design.TvStatusPill
import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.model.AppLocaleOption
import com.example.domain.model.RescueUiState
import com.example.feature.home.capabilityLabel
import com.example.feature.home.thermalColor
import com.example.feature.home.thermalLabel

@Composable
fun SettingsScreen(
    uiState: RescueUiState,
    onSelectLocale: (AppLocaleOption) -> Unit,
    onToggleReduceMotion: (Boolean) -> Unit = {},
    onToggleLargeText: (Boolean) -> Unit = {},
    onToggleSoundMuted: (Boolean) -> Unit = {},
    onOpenUsageAccess: () -> Unit = {},
    onDismissFeedback: () -> Unit = {},
    onOpenPrivacyPreferences: () -> Unit = {},
    onToggleAdFreeUser: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val snapshot = uiState.snapshot
    val initialFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { initialFocusRequester.requestFocus() }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (uiState.feedbackMessageRes != null) {
            TvFeedbackBanner(
                messageRes = uiState.feedbackMessageRes,
                onDismiss = onDismissFeedback,
            )
        }
        Column {
            Text(
                text = stringResource(R.string.settings_screen_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = TvRescueColors.text,
            )
            Text(
                text = stringResource(R.string.settings_screen_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = TvRescueColors.muted,
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Left: Language Selection + Readability & Motion
            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                backgroundColor = TvRescueColors.panel,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = TvRescueColors.brass,
                        )
                        Text(
                            text = stringResource(R.string.settings_language_label),
                            style = MaterialTheme.typography.titleLarge,
                            color = TvRescueColors.text,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LanguageOptionCard(
                            label = stringResource(R.string.settings_lang_system),
                            selected = uiState.locale == AppLocaleOption.SYSTEM,
                            testTag = "locale_system_button",
                            onClick = { onSelectLocale(AppLocaleOption.SYSTEM) },
                            modifier = Modifier.focusRequester(initialFocusRequester),
                        )
                        LanguageOptionCard(
                            label = stringResource(R.string.settings_lang_en),
                            selected = uiState.locale == AppLocaleOption.ENGLISH,
                            testTag = "locale_english_button",
                            onClick = { onSelectLocale(AppLocaleOption.ENGLISH) },
                        )
                        LanguageOptionCard(
                            label = stringResource(R.string.settings_lang_ar),
                            selected = uiState.locale == AppLocaleOption.ARABIC,
                            testTag = "locale_arabic_button",
                            onClick = { onSelectLocale(AppLocaleOption.ARABIC) },
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            tint = TvRescueColors.brassHighlight,
                        )
                        Text(
                            text = stringResource(R.string.settings_accessibility_title),
                            style = MaterialTheme.typography.labelMedium,
                            color = TvRescueColors.brassHighlight,
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AccessibilityToggleCard(
                            title = stringResource(R.string.settings_reduce_motion),
                            description = stringResource(R.string.settings_reduce_motion_desc),
                            checked = uiState.reduceMotion,
                            testTag = "reduce_motion_toggle",
                            onToggle = { onToggleReduceMotion(!uiState.reduceMotion) },
                        )
                        AccessibilityToggleCard(
                            title = stringResource(R.string.settings_large_text),
                            description = stringResource(R.string.settings_large_text_desc),
                            checked = uiState.largeTextMode,
                            testTag = "large_text_toggle",
                            onToggle = { onToggleLargeText(!uiState.largeTextMode) },
                        )
                        AccessibilityToggleCard(
                            title = stringResource(R.string.settings_mute_chime),
                            description = stringResource(R.string.settings_mute_chime_desc),
                            checked = uiState.soundMuted,
                            testTag = "mute_chime_toggle",
                            onToggle = { onToggleSoundMuted(!uiState.soundMuted) },
                        )
                    }
                }
            }

            // Right: Live System Permissions & Hardware Diagnostics
            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                accentBorder = TvRescueColors.healthyMint.copy(alpha = 0.35f),
                backgroundColor = TvRescueColors.panel,
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = TvRescueColors.healthyMint,
                        )
                        Text(
                            text = stringResource(R.string.perm_section_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = TvRescueColors.text,
                        )
                    }

                    TvStaticPanel(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = TvRescueColors.panelRaised,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.perm_kill_bg),
                                style = MaterialTheme.typography.bodyLarge,
                                color = TvRescueColors.text,
                                modifier = Modifier.weight(1f),
                            )
                            TvStatusPill(
                                label = if (uiState.permissionsStatus.hasKillBackgroundPermission) {
                                    stringResource(R.string.perm_granted)
                                } else stringResource(R.string.perm_optional),
                                accentColor = if (uiState.permissionsStatus.hasKillBackgroundPermission) {
                                    TvRescueColors.healthyMint
                                } else TvRescueColors.attentionAmber,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.perm_usage_stats),
                                style = MaterialTheme.typography.bodyLarge,
                                color = TvRescueColors.text,
                                modifier = Modifier.weight(1f),
                            )
                            TvStatusPill(
                                label = if (uiState.permissionsStatus.hasUsageStatsAccess) {
                                    stringResource(R.string.perm_granted)
                                } else stringResource(R.string.perm_optional),
                                accentColor = if (uiState.permissionsStatus.hasUsageStatsAccess) {
                                    TvRescueColors.healthyMint
                                } else TvRescueColors.attentionAmber,
                            )
                        }
                        if (!uiState.permissionsStatus.hasUsageStatsAccess) {
                            Spacer(modifier = Modifier.height(12.dp))
                            TvSecondaryActionButton(
                                label = stringResource(R.string.perm_grant_usage_cta),
                                icon = Icons.Rounded.AdminPanelSettings,
                                onClick = onOpenUsageAccess,
                                testTag = "grant_usage_access_button",
                                height = 52.dp,
                                accentColor = TvRescueColors.supportBlue,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    TvStaticPanel(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = TvRescueColors.panelRaised,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.HealthAndSafety,
                                    contentDescription = null,
                                    tint = TvRescueColors.supportBlue,
                                )
                                Text(
                                    text = stringResource(R.string.health_capability_mode),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TvRescueColors.supportBlue,
                                )
                            }
                            if (snapshot != null) {
                                TvStatusPill(
                                    label = capabilityLabel(snapshot.capabilityMode),
                                    accentColor = TvRescueColors.brass,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(
                                            R.string.rescue_thermal_status,
                                            thermalLabel(snapshot.thermalStatus),
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = TelemetryMonoFontFamily,
                                        color = thermalColor(snapshot.thermalStatus),
                                    )
                                    val uptime = HeadroomAnalyzer.formatUptime(snapshot.systemUptimeMillis)
                                    if (uptime != null) {
                                        Text(
                                            text = stringResource(R.string.deep_scan_uptime_label, uptime),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontFamily = TelemetryMonoFontFamily,
                                            color = TvRescueColors.muted,
                                        )
                                    }
                                }
                            }
                            Text(
                                text = stringResource(R.string.settings_diagnostics_note),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvRescueColors.healthyMint,
                            )
                        }
                    }

                    // Privacy & Ad Preferences (UMP Consent + Ad-Free Demo Toggle)
                    TvStaticPanel(
                        modifier = Modifier
                            .fillMaxWidth(),
                        backgroundColor = TvRescueColors.panelRaised,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PrivacyTip,
                                    contentDescription = null,
                                    tint = TvRescueColors.brassHighlight,
                                )
                                Text(
                                    text = stringResource(R.string.settings_privacy_ads_title),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TvRescueColors.brassHighlight,
                                )
                            }

                            TvSecondaryActionButton(
                                label = stringResource(R.string.settings_privacy_ad_preferences_cta),
                                icon = Icons.Rounded.PrivacyTip,
                                onClick = onOpenPrivacyPreferences,
                                testTag = "privacy_ad_preferences_button",
                                height = 48.dp,
                                accentColor = TvRescueColors.supportBlue,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            AccessibilityToggleCard(
                                title = stringResource(R.string.settings_ad_free_title),
                                description = stringResource(R.string.settings_ad_free_desc),
                                checked = uiState.ads.isAdFreeUser,
                                testTag = "ad_free_user_toggle",
                                onToggle = { onToggleAdFreeUser(!uiState.ads.isAdFreeUser) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageOptionCard(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusableCard(
        onClick = onClick,
        testTag = testTag,
        selected = selected,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) TvRescueColors.brassHighlight else TvRescueColors.text,
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = TvRescueColors.brass,
                )
            }
        }
    }
}

@Composable
private fun AccessibilityToggleCard(
    title: String,
    description: String,
    checked: Boolean,
    testTag: String,
    onToggle: () -> Unit,
) {
    TvFocusableCard(
        onClick = onToggle,
        testTag = testTag,
        selected = checked,
        accentColor = TvRescueColors.brass,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TvRescueColors.text,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvRescueColors.muted,
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TvRescueColors.ink,
                    checkedTrackColor = TvRescueColors.brass,
                    uncheckedThumbColor = TvRescueColors.muted,
                    uncheckedTrackColor = TvRescueColors.panelSoft,
                ),
            )
        }
    }
}
