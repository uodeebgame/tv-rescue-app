package com.example.feature.tiersetup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.data.shell.CapabilityTier
import com.example.design.TelemetryMonoFontFamily
import com.example.design.TvFeedbackBanner
import com.example.design.TvPrimaryActionButton
import com.example.design.TvRescueColors
import com.example.design.TvSecondaryActionButton
import com.example.design.TvStaticPanel
import com.example.design.TvStatusPill
import com.example.domain.model.RescueUiState

@Composable
fun TierSetupScreen(
    uiState: RescueUiState,
    onProbeCapabilities: () -> Unit,
    onDiscoverAdbPort: () -> Unit,
    onConnectAdbPort: (Int) -> Unit,
    onDisconnectAdb: () -> Unit,
    onOpenShizuku: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shell = uiState.modules.shellStatus
    var customPort by remember(shell.discoveredAdbPort, shell.adbPort) {
        mutableStateOf(shell.adbPort ?: shell.discoveredAdbPort ?: 5555)
    }

    val tierColor = when (shell.tier) {
        CapabilityTier.TIER_2_ROOT_OR_OWNER -> TvRescueColors.healthyMint
        CapabilityTier.TIER_1_PRIVILEGED_SHELL -> TvRescueColors.brassHighlight
        CapabilityTier.TIER_0_STANDARD -> TvRescueColors.supportBlue
    }
    val tierTitle = when (shell.tier) {
        CapabilityTier.TIER_2_ROOT_OR_OWNER -> stringResource(R.string.tier_2_badge)
        CapabilityTier.TIER_1_PRIVILEGED_SHELL -> stringResource(R.string.tier_1_badge)
        CapabilityTier.TIER_0_STANDARD -> stringResource(R.string.tier_0_badge)
    }

    val reprobeFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { reprobeFocusRequester.requestFocus() }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (uiState.feedbackMessageRes != null) {
            TvFeedbackBanner(messageRes = uiState.feedbackMessageRes, onDismiss = onDismissFeedback)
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
                    text = stringResource(R.string.tier_setup_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                )
                Text(
                    text = stringResource(R.string.tier_setup_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvRescueColors.muted,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TvStatusPill(
                    label = "$tierTitle · ${shell.transport.name}",
                    accentColor = tierColor,
                    leadingIcon = Icons.Rounded.Security,
                    modifier = Modifier.testTag("tier_status_pill"),
                )
                TvSecondaryActionButton(
                    label = stringResource(R.string.tier_reprobe_cta),
                    icon = Icons.Rounded.Refresh,
                    onClick = onProbeCapabilities,
                    testTag = "tier_reprobe_button",
                    height = 48.dp,
                    modifier = Modifier.focusRequester(reprobeFocusRequester),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Left: Shizuku IPC + Tier Matrix
            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("tier_shizuku_card"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = TvRescueColors.supportBlue.copy(alpha = 0.42f),
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tier_shizuku_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = TvRescueColors.supportBlue,
                    )
                    Text(
                        text = stringResource(R.string.tier_shizuku_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TvStatusPill(
                            label = if (shell.shizukuInstalled) "Shizuku Installed" else "Shizuku Not Installed",
                            accentColor = if (shell.shizukuInstalled) TvRescueColors.healthyMint else TvRescueColors.muted,
                        )
                        TvStatusPill(
                            label = if (shell.shizukuBinderAlive) "Binder Active" else "Service Idle",
                            accentColor = if (shell.shizukuBinderAlive) TvRescueColors.healthyMint else TvRescueColors.attentionAmber,
                        )
                    }
                    if (shell.shizukuInstalled) {
                        TvSecondaryActionButton(
                            label = stringResource(R.string.tier_open_shizuku_cta),
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            onClick = onOpenShizuku,
                            testTag = "tier_open_shizuku_button",
                            height = 48.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.tier_unlock_matrix_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = TvRescueColors.brassHighlight,
                    )
                    Text(
                        text = stringResource(R.string.tier_unlock_matrix_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.text,
                    )
                }
            }

            // Right: Built-in Wireless ADB Loopback (127.0.0.1)
            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("tier_adb_card"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = TvRescueColors.brass.copy(alpha = 0.42f),
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.tier_adb_header),
                            style = MaterialTheme.typography.labelMedium,
                            color = TvRescueColors.brassHighlight,
                        )
                        TvStatusPill(
                            label = if (shell.adbConnected) "127.0.0.1:${shell.adbPort}" else "Disconnected",
                            accentColor = if (shell.adbConnected) TvRescueColors.healthyMint else TvRescueColors.muted,
                            leadingIcon = if (shell.adbConnected) Icons.Rounded.CheckCircle else Icons.Rounded.LinkOff,
                        )
                    }

                    Text(
                        text = stringResource(R.string.tier_adb_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                    )

                    Text(
                        text = stringResource(R.string.tier_adb_selected_port, customPort),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = TvRescueColors.brassHighlight,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(5555, shell.discoveredAdbPort ?: 37555).distinct().forEach { portOpt ->
                            TvSecondaryActionButton(
                                label = "Port $portOpt",
                                icon = null,
                                onClick = { customPort = portOpt },
                                selected = customPort == portOpt,
                                testTag = "tier_adb_port_$portOpt",
                                height = 48.dp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        TvSecondaryActionButton(
                            label = stringResource(R.string.tier_adb_discover_cta),
                            icon = Icons.Rounded.Bolt,
                            onClick = onDiscoverAdbPort,
                            testTag = "tier_adb_discover_button",
                            height = 48.dp,
                            accentColor = TvRescueColors.supportBlue,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (!shell.lastError.isNullOrBlank()) {
                        Text(
                            text = shell.lastError,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvRescueColors.recoveryCoral,
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f, fill = false))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (shell.adbConnected) {
                            TvSecondaryActionButton(
                                label = stringResource(R.string.tier_adb_disconnect_cta),
                                icon = Icons.Rounded.LinkOff,
                                onClick = onDisconnectAdb,
                                testTag = "tier_adb_disconnect_button",
                                height = 48.dp,
                                accentColor = TvRescueColors.recoveryCoral,
                                modifier = Modifier.weight(1f),
                            )
                        } else {
                            TvPrimaryActionButton(
                                label = stringResource(R.string.tier_adb_connect_cta),
                                icon = Icons.Rounded.Link,
                                onClick = { onConnectAdbPort(customPort) },
                                testTag = "tier_adb_connect_button",
                                height = 48.dp,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        TvSecondaryActionButton(
                            label = stringResource(R.string.tweaks_open_dev_options),
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            onClick = onOpenDeveloperOptions,
                            testTag = "tier_open_dev_options",
                            height = 48.dp,
                        )
                    }
                }
            }
        }
    }
}
