package com.example.feature.restart

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.egyphs.tvrescue.R
import com.example.design.TvFeedbackBanner
import com.example.design.TvPrimaryActionButton
import com.example.design.TvRescueColors
import com.example.design.TvSecondaryActionButton
import com.example.design.TvStaticPanel
import com.example.design.TvStatusPill
import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.model.RescueUiState

@Composable
fun RestartScreen(
    uiState: RescueUiState,
    onOpenDeviceSettings: () -> Unit,
    onOpenPlayUpdates: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onDismissFeedback: () -> Unit,
    onRequestRestartConfirm: () -> Unit = {},
    onConfirmRestart: () -> Unit = {},
    onDismissRestartConfirm: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val cancelFocusRequester = remember { FocusRequester() }
    val primaryRestartFocusRequester = remember { FocusRequester() }

    BackHandler(enabled = uiState.showRestartConfirmDialog) {
        onDismissRestartConfirm()
    }

    LaunchedEffect(uiState.showRestartConfirmDialog) {
        if (uiState.showRestartConfirmDialog) {
            runCatching { cancelFocusRequester.requestFocus() }
        } else {
            runCatching { primaryRestartFocusRequester.requestFocus() }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (uiState.feedbackMessageRes != null) {
                TvFeedbackBanner(
                    messageRes = uiState.feedbackMessageRes,
                    onDismiss = onDismissFeedback,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.restart_screen_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = TvRescueColors.text,
                    )
                    Text(
                        text = stringResource(R.string.restart_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                    )
                }
                val uptimeLabel = HeadroomAnalyzer.formatUptime(uiState.snapshot?.systemUptimeMillis)
                if (uptimeLabel != null) {
                    TvStatusPill(
                        label = stringResource(R.string.deep_scan_uptime_label, uptimeLabel),
                        accentColor = TvRescueColors.supportBlue,
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                TvStaticPanel(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    accentBorder = TvRescueColors.attentionAmber.copy(alpha = 0.4f),
                    backgroundColor = TvRescueColors.panel,
                    contentPadding = PaddingValues(20.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.restart_guide_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = TvRescueColors.attentionAmber,
                        )
                        Text(
                            text = stringResource(R.string.restart_step_1),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvRescueColors.text,
                        )
                        Text(
                            text = stringResource(R.string.restart_step_2),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvRescueColors.text,
                        )
                        Text(
                            text = stringResource(R.string.restart_step_3),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvRescueColors.muted,
                        )

                        Spacer(modifier = Modifier.weight(1f, fill = false))

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (uiState.permissionsStatus.canOpenTvSettings || uiState.permissionsStatus.canDirectReboot) {
                                TvPrimaryActionButton(
                                    label = stringResource(R.string.restart_now_cta),
                                    icon = Icons.Rounded.PowerSettingsNew,
                                    onClick = onRequestRestartConfirm,
                                    testTag = "restart_now_button",
                                    height = 56.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(primaryRestartFocusRequester),
                                )
                            }
                            if (uiState.permissionsStatus.canOpenTvSettings) {
                                TvSecondaryActionButton(
                                    label = stringResource(R.string.open_device_settings),
                                    icon = Icons.Rounded.RestartAlt,
                                    onClick = onOpenDeviceSettings,
                                    testTag = "open_device_settings_button",
                                    height = 52.dp,
                                    accentColor = TvRescueColors.attentionAmber,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else if (!uiState.permissionsStatus.canDirectReboot) {
                                Text(
                                    text = stringResource(R.string.settings_intent_unavailable),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TvRescueColors.muted,
                                )
                            }
                        }
                    }
                }

                TvStaticPanel(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    accentBorder = TvRescueColors.recoveryCoral.copy(alpha = 0.4f),
                    backgroundColor = TvRescueColors.panel,
                    contentPadding = PaddingValues(20.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.power_cycle_guide_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = TvRescueColors.recoveryCoral,
                        )
                        Text(
                            text = stringResource(R.string.power_cycle_step_1),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvRescueColors.text,
                        )
                        Text(
                            text = stringResource(R.string.power_cycle_step_2),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvRescueColors.text,
                        )
                        Text(
                            text = stringResource(R.string.power_cycle_step_3),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvRescueColors.muted,
                        )

                        Spacer(modifier = Modifier.weight(1f, fill = false))

                        if (uiState.permissionsStatus.canOpenPlayStore) {
                            TvSecondaryActionButton(
                                label = stringResource(R.string.open_play_updates),
                                icon = Icons.Rounded.SystemUpdate,
                                onClick = onOpenPlayUpdates,
                                testTag = "open_play_updates_button",
                                height = 56.dp,
                                accentColor = TvRescueColors.supportBlue,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }

        if (uiState.showRestartConfirmDialog) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TvRescueColors.ink.copy(alpha = 0.84f))
                    .testTag("restart_confirm_dialog"),
                contentAlignment = Alignment.Center,
            ) {
                TvStaticPanel(
                    modifier = Modifier.widthIn(max = 560.dp),
                    accentBorder = TvRescueColors.attentionAmber.copy(alpha = 0.72f),
                    backgroundColor = TvRescueColors.panelRaised,
                    contentPadding = PaddingValues(26.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(
                            text = stringResource(R.string.restart_confirm_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = TvRescueColors.brassHighlight,
                        )
                        Text(
                            text = stringResource(R.string.restart_confirm_body),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvRescueColors.text,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            TvSecondaryActionButton(
                                label = stringResource(R.string.restart_cancel_cta),
                                icon = Icons.Rounded.Close,
                                onClick = onDismissRestartConfirm,
                                testTag = "restart_cancel_button",
                                height = 56.dp,
                                accentColor = TvRescueColors.muted,
                                modifier = Modifier
                                    .weight(1f)
                                    .focusRequester(cancelFocusRequester),
                            )
                            TvPrimaryActionButton(
                                label = stringResource(R.string.restart_confirm_cta),
                                icon = Icons.Rounded.PowerSettingsNew,
                                onClick = onConfirmRestart,
                                testTag = "restart_confirm_button",
                                height = 56.dp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}
