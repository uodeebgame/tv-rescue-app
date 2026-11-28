package com.example.feature.deepscan

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.OndemandVideo
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.egyphs.tvrescue.R
import com.example.design.TelemetryMonoFontFamily
import com.example.design.TvCompactChipButton
import com.example.design.TvFeedbackBanner
import com.example.design.TvMetricGauge
import com.example.design.TvPrimaryActionButton
import com.example.design.TvRescueColors
import com.example.design.TvSecondaryActionButton
import com.example.design.TvStaticPanel
import com.example.design.TvStatusPill
import com.example.design.resolveUiText
import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.model.AppActivityStatus
import com.example.domain.model.DeepScanActionType
import com.example.domain.model.DeepScanSeverity
import com.example.domain.model.KernelMemoryAudit
import com.example.domain.model.RecommendationActionType
import com.example.domain.model.RescueUiState
import com.example.domain.model.ThermalStatusBand
import com.example.feature.home.computeUsedOrFreeRatio
import com.example.feature.home.formatRatioOrUnavailable
import com.example.feature.home.pressureColor
import com.example.feature.home.pressureLabel
import com.example.feature.home.thermalColor
import com.example.feature.home.thermalLabel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DeepScanScreen(
    uiState: RescueUiState,
    onStartDeepScan: () -> Unit,
    onExecuteFindingAction: (DeepScanActionType, String?) -> Unit,
    onDismissFeedback: () -> Unit,
    onOpenAppDetails: (String) -> Unit = {},
    onExecuteRecommendation: (RecommendationActionType) -> Unit = {},
    onWatchRewardedForScans: () -> Unit = {},
    onSaveRepairReport: () -> Unit = {},
    onDone: () -> Unit = {},
    onReportInaccurateAiAdvice: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val rescanFocusRequester = remember { FocusRequester() }
    val emptyStateFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (uiState.deepScanReport == null && !uiState.isDeepScanning && !uiState.ads.isQuotaReached) {
            onStartDeepScan()
        }
        runCatching { rescanFocusRequester.requestFocus() }
    }

    val report = uiState.deepScanReport
    val snapshot = report?.snapshot ?: uiState.snapshot
    val kernel = report?.kernelAudit ?: KernelMemoryAudit()
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (uiState.feedbackMessageRes != null) {
            TvFeedbackBanner(
                messageRes = uiState.feedbackMessageRes,
                onDismiss = onDismissFeedback,
            )
        }

        // Empty state: no scan has run yet (and none is in progress)
        if (uiState.deepScanReport == null && !uiState.isDeepScanning) {
            TvStaticPanel(
                backgroundColor = TvRescueColors.panelRaised,
                contentPadding = PaddingValues(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .focusRequester(emptyStateFocusRequester),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = TvRescueColors.muted,
                        modifier = Modifier.size(64.dp),
                    )
                    Text(
                        text = stringResource(R.string.deep_scan_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TvRescueColors.text,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.deep_scan_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                    )
                    TvPrimaryActionButton(
                        label = stringResource(R.string.deep_scan_start_cta),
                        icon = Icons.Rounded.Refresh,
                        onClick = onStartDeepScan,
                        testTag = "deep_scan_empty_start",
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth().widthIn(max = 340.dp),
                    )
                }
            }
        }

        // Top Audit Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.deep_scan_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.deep_scan_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvRescueColors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val score = report?.healthScorePercent
                TvStatusPill(
                    label = "${stringResource(R.string.deep_scan_score_label)}: ${score?.let { "$it%" } ?: "--"}",
                    accentColor = when {
                        score == null -> TvRescueColors.muted
                        score >= 72 -> TvRescueColors.healthyMint
                        score >= 48 -> TvRescueColors.attentionAmber
                        else -> TvRescueColors.recoveryCoral
                    },
                    modifier = Modifier.testTag("deep_scan_score_pill"),
                )

                val thermalBand = snapshot?.thermalStatus ?: ThermalStatusBand.UNAVAILABLE
                TvStatusPill(
                    label = thermalLabel(thermalBand),
                    accentColor = thermalColor(thermalBand),
                    leadingIcon = Icons.Rounded.DeviceThermostat,
                    modifier = Modifier.testTag("deep_scan_thermal_pill"),
                )

                TvStatusPill(
                    label = if (uiState.ads.isAdFreeUser) {
                        stringResource(R.string.ai_scans_unlimited_badge)
                    } else {
                        stringResource(R.string.ai_scans_remaining_badge, uiState.ads.remainingAiScansToday)
                    },
                    accentColor = when {
                        uiState.ads.isAdFreeUser -> TvRescueColors.healthyMint
                        uiState.ads.remainingAiScansToday > 0 -> TvRescueColors.supportBlue
                        else -> TvRescueColors.attentionAmber
                    },
                    modifier = Modifier.testTag("ai_scans_remaining_badge"),
                )

                val quotaLockedWaitingAd = !uiState.ads.isAdFreeUser && uiState.ads.isQuotaReached && !uiState.ads.isRewardedReady
                val quotaUnlockReady = !uiState.ads.isAdFreeUser && uiState.ads.isQuotaReached && uiState.ads.isRewardedReady
                TvPrimaryActionButton(
                    label = when {
                        uiState.isDeepScanning -> stringResource(R.string.refreshing_telemetry)
                        quotaUnlockReady -> stringResource(R.string.watch_video_plus_scans_cta)
                        else -> stringResource(R.string.deep_scan_rescan)
                    },
                    icon = if (quotaUnlockReady) Icons.Rounded.OndemandVideo else Icons.Rounded.Refresh,
                    onClick = {
                        if (quotaUnlockReady) onWatchRewardedForScans() else onStartDeepScan()
                    },
                    enabled = !uiState.isDeepScanning && !quotaLockedWaitingAd,
                    testTag = "deep_scan_rescan_button",
                    height = 48.dp,
                    modifier = Modifier.focusRequester(rescanFocusRequester),
                )
            }
        }

        // Daily Scan Quota (1/day) & Clear Rewarded Ad Trigger (+1 Scan)
        if (!uiState.ads.isAdFreeUser && (uiState.ads.isQuotaReached || uiState.ads.isRewardedReady)) {
            TvStaticPanel(
                accentBorder = (if (uiState.ads.isQuotaReached) TvRescueColors.attentionAmber else TvRescueColors.brassHighlight).copy(alpha = 0.65f),
                backgroundColor = TvRescueColors.panelRaised,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("unlock_deep_hardware_check_card"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (uiState.ads.isQuotaReached) {
                                stringResource(R.string.ai_scans_quota_reached_title)
                            } else {
                                stringResource(R.string.unlock_deep_hardware_check_title)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TvRescueColors.brassHighlight,
                        )
                        Text(
                            text = when {
                                uiState.ads.isQuotaReached && !uiState.ads.isRewardedReady ->
                                    "${stringResource(R.string.ai_scans_quota_reached_desc)} ${stringResource(R.string.ad_loading_hint)}"
                                uiState.ads.isQuotaReached ->
                                    stringResource(R.string.ai_scans_quota_reached_desc)
                                else ->
                                    stringResource(R.string.unlock_deep_hardware_check_desc)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvRescueColors.muted,
                        )
                    }

                    // Show explicit opt-in Rewarded Ad CTA immediately whenever loaded
                    if (uiState.ads.isRewardedReady) {
                        TvPrimaryActionButton(
                            label = stringResource(R.string.watch_video_plus_scans_cta),
                            icon = Icons.Rounded.OndemandVideo,
                            onClick = onWatchRewardedForScans,
                            testTag = "watch_rewarded_scans_button",
                            height = 48.dp,
                        )
                    }
                }
            }
        }

        // Live 4-phase forensic scanner card (shown both on initial scan and rescans)
        if (uiState.isDeepScanning) {
            val statusLine = resolveUiText(uiState.deepScanStatusText).ifBlank {
                stringResource(R.string.deep_scan_running_title)
            }
            val scanPct = (uiState.deepScanProgressFraction.coerceIn(0f, 1f) * 100f).roundToInt()
            TvStaticPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deep_scan_progress_card"),
                accentBorder = TvRescueColors.brassHighlight.copy(alpha = 0.6f),
                backgroundColor = TvRescueColors.panelRaised,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = statusLine,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TvRescueColors.brassHighlight,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "$scanPct%",
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = TvRescueColors.brassHighlight,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                TvMetricGauge(
                    progress = uiState.deepScanProgressFraction.coerceIn(0.05f, 1f),
                    barColor = TvRescueColors.brassHighlight,
                )
            }
        }

        // Hardware & Kernel Identity Strip
        if (report != null && (kernel.deviceModel.isNotBlank() || kernel.cpuLoad1m != null || kernel.reservedSystemStorageBytes != null)) {
            TvStaticPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deep_scan_hw_strip"),
                accentBorder = TvRescueColors.brass.copy(alpha = 0.35f),
                backgroundColor = TvRescueColors.panelRaised,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (kernel.deviceModel.isNotBlank()) {
                        TvStatusPill(
                            label = stringResource(
                                R.string.deep_scan_hw_summary,
                                kernel.deviceModel,
                                kernel.androidVersion.ifBlank { "Android TV" },
                                kernel.cpuCores.coerceAtLeast(1),
                            ),
                            accentColor = TvRescueColors.brassHighlight,
                            leadingIcon = Icons.Rounded.Tv,
                        )
                    }
                    if (!kernel.cpuLoad1m.isNullOrBlank()) {
                        TvStatusPill(
                            label = stringResource(
                                R.string.deep_scan_cpu_load_label,
                                kernel.cpuLoad1m,
                                kernel.cpuLoad5m ?: kernel.cpuLoad1m,
                            ),
                            accentColor = TvRescueColors.supportBlue,
                        )
                    }
                    if (kernel.reservedSystemStorageBytes != null && kernel.reservedSystemStorageBytes > 0L) {
                        TvStatusPill(
                            label = stringResource(
                                R.string.deep_scan_reserved_storage,
                                HeadroomAnalyzer.formatBytes(kernel.reservedSystemStorageBytes),
                            ),
                            accentColor = TvRescueColors.muted,
                        )
                    }
                }
            }
        }

        // Weighted Health Score Breakdown (Storage 30%, BG Load 25%, RAM/PSI 15%, Thermal 10%, Uptime 10%, Network 10%)
        val weighted = report?.weightedHealthBreakdown ?: uiState.modules.weightedHealth
        if (weighted != null) {
            TvStaticPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deep_scan_weighted_breakdown"),
                accentBorder = TvRescueColors.healthyMint.copy(alpha = 0.35f),
                backgroundColor = TvRescueColors.panelRaised,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.deep_scan_weighted_title, weighted.overallScore),
                    style = MaterialTheme.typography.labelMedium,
                    color = TvRescueColors.brassHighlight,
                )
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    TvStatusPill(
                        label = stringResource(R.string.weight_storage, weighted.storageScore),
                        accentColor = if (weighted.storageScore >= 70) TvRescueColors.healthyMint else TvRescueColors.attentionAmber,
                    )
                    TvStatusPill(
                        label = stringResource(R.string.weight_background, weighted.backgroundScore),
                        accentColor = if (weighted.backgroundScore >= 70) TvRescueColors.healthyMint else TvRescueColors.attentionAmber,
                    )
                    TvStatusPill(
                        label = stringResource(R.string.weight_ram_psi, weighted.ramPsiScore),
                        accentColor = if (weighted.ramPsiScore >= 70) TvRescueColors.healthyMint else TvRescueColors.attentionAmber,
                    )
                    TvStatusPill(
                        label = stringResource(R.string.weight_thermal, weighted.thermalScore),
                        accentColor = if (weighted.thermalScore >= 70) TvRescueColors.healthyMint else TvRescueColors.attentionAmber,
                    )
                    TvStatusPill(
                        label = stringResource(R.string.weight_uptime, weighted.uptimeScore),
                        accentColor = if (weighted.uptimeScore >= 70) TvRescueColors.healthyMint else TvRescueColors.attentionAmber,
                    )
                    TvStatusPill(
                        label = stringResource(R.string.weight_network, weighted.networkScore),
                        accentColor = if (weighted.networkScore >= 70) TvRescueColors.healthyMint else TvRescueColors.attentionAmber,
                    )
                }
            }
        }

        // Row 1: Kernel Memory & ZRAM Swap | CPU Load, Thermal & Hardware
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .testTag("deep_scan_mem_card"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = pressureColor(report?.memoryPressure ?: uiState.memoryPressure).copy(alpha = 0.45f),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = TvRescueColors.supportBlue,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.deep_scan_mem_card),
                            style = MaterialTheme.typography.labelMedium,
                            color = TvRescueColors.supportBlue,
                        )
                    }
                    TvStatusPill(
                        label = pressureLabel(report?.memoryPressure ?: uiState.memoryPressure),
                        accentColor = pressureColor(report?.memoryPressure ?: uiState.memoryPressure),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = formatRatioOrUnavailable(
                        avail = snapshot?.memoryAvailableBytes,
                        total = snapshot?.memoryTotalBytes,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = TelemetryMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                )
                Spacer(modifier = Modifier.height(6.dp))
                TvMetricGauge(
                    progress = computeUsedOrFreeRatio(
                        avail = snapshot?.memoryAvailableBytes,
                        total = snapshot?.memoryTotalBytes,
                    ),
                    barColor = pressureColor(report?.memoryPressure ?: uiState.memoryPressure),
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (kernel.swapUsedBytes != null && kernel.swapTotalBytes != null && kernel.swapTotalBytes > 0L) {
                    val swapRatio = kernel.swapUsedBytes!!.toDouble() / kernel.swapTotalBytes.toDouble()
                    Text(
                        text = stringResource(
                            R.string.deep_scan_swap_label,
                            HeadroomAnalyzer.formatBytes(kernel.swapUsedBytes!!),
                            HeadroomAnalyzer.formatBytes(kernel.swapTotalBytes),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = if (swapRatio >= 0.72) TvRescueColors.attentionAmber else TvRescueColors.text,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                }
                if (kernel.pageCacheBytes != null) {
                    val slabSum = (kernel.reclaimableSlabBytes ?: 0L) + (kernel.buffersBytes ?: 0L)
                    Text(
                        text = stringResource(
                            R.string.deep_scan_kernel_cache_label,
                            HeadroomAnalyzer.formatBytes(kernel.pageCacheBytes),
                            HeadroomAnalyzer.formatBytes(slabSum),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = TvRescueColors.muted,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                }
                if (kernel.psiSomeAvg10 != null || kernel.psiFullAvg10 != null) {
                    Text(
                        text = stringResource(
                            R.string.deep_scan_psi_label,
                            kernel.psiSomeAvg10 ?: 0f,
                            kernel.psiFullAvg10 ?: 0f,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = if ((kernel.psiFullAvg10 ?: 0f) >= 2f) TvRescueColors.recoveryCoral else TvRescueColors.supportBlue,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.deep_scan_processes_label, snapshot?.runningProcessesCount ?: 0),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = TvRescueColors.muted,
                    )
                    if (snapshot?.memoryClassMb != null) {
                        Text(
                            text = stringResource(R.string.deep_scan_memory_class, snapshot.memoryClassMb),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = TelemetryMonoFontFamily,
                            color = TvRescueColors.muted,
                        )
                    }
                }
            }

            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .testTag("deep_scan_thermal_card"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = thermalColor(snapshot?.thermalStatus ?: ThermalStatusBand.UNAVAILABLE).copy(alpha = 0.45f),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeviceThermostat,
                            contentDescription = null,
                            tint = thermalColor(snapshot?.thermalStatus ?: ThermalStatusBand.UNAVAILABLE),
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.deep_scan_thermal_card),
                            style = MaterialTheme.typography.labelMedium,
                            color = thermalColor(snapshot?.thermalStatus ?: ThermalStatusBand.UNAVAILABLE),
                        )
                    }
                    TvStatusPill(
                        label = thermalLabel(snapshot?.thermalStatus ?: ThermalStatusBand.UNAVAILABLE),
                        accentColor = thermalColor(snapshot?.thermalStatus ?: ThermalStatusBand.UNAVAILABLE),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val uptimeText = HeadroomAnalyzer.formatUptime(snapshot?.systemUptimeMillis)
                    ?: stringResource(R.string.not_available_on_tv)
                Text(
                    text = stringResource(R.string.deep_scan_uptime_label, uptimeText),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = TelemetryMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                )
                Spacer(modifier = Modifier.height(6.dp))
                if (kernel.thermalHeadroomFraction != null) {
                    val headroomPct = (kernel.thermalHeadroomFraction * 100f).roundToInt()
                    Text(
                        text = stringResource(R.string.deep_scan_thermal_headroom, headroomPct),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = if (headroomPct >= 85) TvRescueColors.attentionAmber else TvRescueColors.healthyMint,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                if (!kernel.cpuLoad1m.isNullOrBlank()) {
                    Text(
                        text = stringResource(
                            R.string.deep_scan_cpu_load_label,
                            kernel.cpuLoad1m,
                            kernel.cpuLoad5m ?: kernel.cpuLoad1m,
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = TvRescueColors.muted,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val powerSaveText = when (snapshot?.isPowerSaveMode) {
                        true -> stringResource(R.string.deep_scan_powersave_on)
                        false -> stringResource(R.string.deep_scan_powersave_off)
                        null -> stringResource(R.string.not_available_on_tv)
                    }
                    TvStatusPill(
                        label = powerSaveText,
                        accentColor = if (snapshot?.isPowerSaveMode == true) TvRescueColors.attentionAmber else TvRescueColors.muted,
                    )
                    if (snapshot?.isLowRamDevice == true) {
                        TvStatusPill(
                            label = stringResource(R.string.health_low_ram_badge),
                            accentColor = TvRescueColors.brassHighlight,
                        )
                    }
                }
            }
        }

        // Row 2: Partitions & App Caches | Per-App Cache & Activity Audit
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .testTag("deep_scan_storage_card"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = pressureColor(report?.storagePressure ?: uiState.storagePressure).copy(alpha = 0.45f),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storage,
                            contentDescription = null,
                            tint = TvRescueColors.brassHighlight,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.deep_scan_storage_card),
                            style = MaterialTheme.typography.labelMedium,
                            color = TvRescueColors.brassHighlight,
                        )
                    }
                    TvStatusPill(
                        label = pressureLabel(report?.storagePressure ?: uiState.storagePressure),
                        accentColor = pressureColor(report?.storagePressure ?: uiState.storagePressure),
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = formatRatioOrUnavailable(
                        avail = snapshot?.storageAvailableBytes,
                        total = snapshot?.storageTotalBytes,
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    fontFamily = TelemetryMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                )
                Spacer(modifier = Modifier.height(6.dp))
                TvMetricGauge(
                    progress = computeUsedOrFreeRatio(
                        avail = snapshot?.storageAvailableBytes,
                        total = snapshot?.storageTotalBytes,
                    ),
                    barColor = pressureColor(report?.storagePressure ?: uiState.storagePressure),
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${stringResource(R.string.storage_own_cache_label)}: ${HeadroomAnalyzer.formatBytes(snapshot?.ownCacheBytes ?: 0L)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = TvRescueColors.healthyMint,
                    )
                    if (snapshot?.cacheQuotaBytes != null) {
                        Text(
                            text = stringResource(
                                R.string.deep_scan_cache_quota,
                                HeadroomAnalyzer.formatBytes(snapshot.cacheQuotaBytes),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = TelemetryMonoFontFamily,
                            color = TvRescueColors.muted,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                if (report?.totalAppsCacheBytes != null) {
                    Text(
                        text = stringResource(
                            R.string.deep_scan_total_app_cache,
                            HeadroomAnalyzer.formatBytes(report.totalAppsCacheBytes),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = TvRescueColors.attentionAmber,
                    )
                } else if (!uiState.permissionsStatus.hasUsageStatsAccess) {
                    Text(
                        text = stringResource(R.string.deep_scan_cache_usage_prompt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.supportBlue,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .testTag("deep_scan_consumers_card"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = TvRescueColors.line,
                contentPadding = PaddingValues(16.dp),
            ) {
                val activeCount = report?.activeApps?.size ?: uiState.activeUserAppsCount
                val unstoppedCount = report?.unstoppedAppsCount ?: uiState.unstoppedUserAppsCount
                val totalApps = report?.totalDiscoveredApps ?: uiState.candidateApps.size
                val headerCount = if (activeCount > 0 || uiState.permissionsStatus.hasUsageStatsAccess) {
                    "$activeCount / $totalApps"
                } else {
                    "$unstoppedCount / $totalApps"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = TvRescueColors.attentionAmber,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.deep_scan_consumers_card),
                            style = MaterialTheme.typography.labelMedium,
                            color = TvRescueColors.attentionAmber,
                        )
                    }
                    TvStatusPill(
                        label = headerCount,
                        accentColor = if (activeCount > 0 || unstoppedCount > 0) TvRescueColors.attentionAmber else TvRescueColors.healthyMint,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                val previewApps = remember(
                    report?.cacheHogApps,
                    report?.activeApps,
                    report?.heaviestApps,
                    uiState.candidateApps,
                ) {
                    val hogs = report?.cacheHogApps.orEmpty()
                    val active = report?.activeApps.orEmpty()
                    val heavy = report?.heaviestApps.orEmpty()
                    (hogs + active + heavy)
                        .distinctBy { it.packageName }
                        .take(3)
                        .ifEmpty { uiState.candidateApps.take(3) }
                }
                if (previewApps.isEmpty()) {
                    Text(
                        text = stringResource(R.string.apps_empty_title),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        previewApps.forEach { app ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TvRescueColors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val metricText = buildString {
                                        if (app.cacheBytes != null) {
                                            append(
                                                stringResource(
                                                    R.string.apps_cache_data_format,
                                                    HeadroomAnalyzer.formatBytes(app.cacheBytes),
                                                    HeadroomAnalyzer.formatBytes(app.dataBytes ?: 0L),
                                                )
                                            )
                                        } else if (app.apkFootprintBytes > 0L) {
                                            append(HeadroomAnalyzer.formatBytes(app.apkFootprintBytes))
                                        }
                                        val statusLabel = when (app.activityStatus) {
                                            AppActivityStatus.LIVE_PROCESS -> stringResource(R.string.apps_status_live)
                                            AppActivityStatus.USAGE_ACTIVE -> stringResource(R.string.apps_status_usage_active)
                                            AppActivityStatus.USAGE_RECENT -> stringResource(R.string.apps_status_recent)
                                            AppActivityStatus.UNSTOPPED -> stringResource(R.string.apps_status_unstopped)
                                            AppActivityStatus.FORCE_STOPPED -> stringResource(R.string.apps_status_force_stopped)
                                        }
                                        if (isNotEmpty()) append(" · ")
                                        append(statusLabel)
                                    }
                                    Text(
                                        text = metricText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = TelemetryMonoFontFamily,
                                        color = if (app.isLikelyActive) TvRescueColors.attentionAmber else TvRescueColors.muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (app.supportsAppDetails) {
                                    TvCompactChipButton(
                                        label = stringResource(R.string.deep_scan_open_app_cta),
                                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                        onClick = { onOpenAppDetails(app.packageName) },
                                        testTag = "deep_scan_manage_app_${app.packageName}",
                                        accentColor = if ((app.cacheBytes ?: 0L) >= 64L * 1024L * 1024L) {
                                            TvRescueColors.attentionAmber
                                        } else {
                                            TvRescueColors.brassHighlight
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Findings & Recommended Actions Section
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.deep_scan_findings_title),
                style = MaterialTheme.typography.labelMedium,
                color = TvRescueColors.brass,
            )
            if (report != null && !uiState.isDeepScanning) {
                TvCompactChipButton(
                    label = stringResource(R.string.report_inaccurate_ai_advice_cta),
                    icon = Icons.Rounded.Flag,
                    onClick = {
                        val summary = "score=${report.healthScorePercent},findings=${report.findings.size}"
                        onReportInaccurateAiAdvice(summary)
                        Toast.makeText(
                            context,
                            context.getString(R.string.ai_feedback_logged_toast),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    testTag = "deep_scan_report_inaccurate_ai_button",
                    accentColor = TvRescueColors.muted,
                )
            }
        }

        val findings = report?.findings.orEmpty()
        if (findings.isEmpty() && !uiState.isDeepScanning) {
            TvStaticPanel(
                modifier = Modifier.fillMaxWidth(),
                accentBorder = TvRescueColors.healthyMint.copy(alpha = 0.45f),
                backgroundColor = TvRescueColors.panel,
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = TvRescueColors.healthyMint,
                    )
                    Text(
                        text = stringResource(R.string.deep_scan_no_issues),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvRescueColors.text,
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deep_scan_findings_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                findings.forEach { finding ->
                    val accent = severityColor(finding.severity)
                    TvStaticPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("deep_scan_finding_${finding.id}"),
                        accentBorder = accent.copy(alpha = 0.48f),
                        backgroundColor = TvRescueColors.panel,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = severityIcon(finding.severity),
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp),
                                )
                                Column {
                                    Text(
                                        text = stringResource(finding.titleRes),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TvRescueColors.text,
                                    )
                                    Text(
                                        text = resolveUiText(finding.detailText),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TvRescueColors.muted,
                                    )
                                }
                            }
                            if (finding.actionType != null && finding.actionLabelRes != null) {
                                TvSecondaryActionButton(
                                    label = stringResource(finding.actionLabelRes),
                                    icon = actionIcon(finding.actionType),
                                    onClick = { onExecuteFindingAction(finding.actionType, finding.targetPackageName) },
                                    testTag = "deep_scan_action_${finding.id}",
                                    height = 48.dp,
                                    accentColor = accent,
                                )
                            }
                        }
                    }
                }
            }
        }
        // Priority Maintenance Recommendations (with 1-Click Fixes)
        val recommendations = report?.priorityRecommendations
            ?.ifEmpty { uiState.modules.priorityRecommendations }
            ?: uiState.modules.priorityRecommendations
        if (recommendations.isNotEmpty()) {
            Text(
                text = stringResource(R.string.deep_scan_recommendations_title),
                style = MaterialTheme.typography.labelMedium,
                color = TvRescueColors.brassHighlight,
                modifier = Modifier.padding(top = 4.dp),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("deep_scan_recommendations_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                recommendations.forEach { rec ->
                    val accent = severityColor(rec.severity)
                    TvStaticPanel(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("deep_scan_rec_${rec.id}"),
                        accentBorder = accent.copy(alpha = 0.52f),
                        backgroundColor = TvRescueColors.panelRaised,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = stringResource(rec.titleRes),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TvRescueColors.text,
                                    )
                                    TvStatusPill(
                                        label = stringResource(rec.impactLabelRes),
                                        accentColor = accent,
                                    )
                                }
                                Text(
                                    text = resolveUiText(rec.detailText),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TvRescueColors.muted,
                                )
                            }
                            TvSecondaryActionButton(
                                label = stringResource(rec.actionLabelRes),
                                icon = recommendationIcon(rec.actionType),
                                onClick = { onExecuteRecommendation(rec.actionType) },
                                testTag = "deep_scan_rec_action_${rec.id}",
                                height = 48.dp,
                                accentColor = accent,
                            )
                        }
                    }
                }
            }
        }

        // Post-diagnosis natural completion actions (trigger eligible Interstitials cleanly)
        if (report != null && !uiState.isDeepScanning) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .padding(bottom = 8.dp)
                    .testTag("deep_scan_completion_actions"),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvSecondaryActionButton(
                    label = stringResource(R.string.save_repair_report_cta),
                    icon = Icons.Rounded.Save,
                    onClick = onSaveRepairReport,
                    testTag = "deep_scan_save_report_button",
                    height = 48.dp,
                    accentColor = TvRescueColors.healthyMint,
                )
                TvPrimaryActionButton(
                    label = stringResource(R.string.done_cta),
                    icon = Icons.Rounded.CheckCircle,
                    onClick = onDone,
                    testTag = "deep_scan_done_button",
                    height = 48.dp,
                )
            }
        }
    }
}

private fun severityColor(severity: DeepScanSeverity): Color = when (severity) {
    DeepScanSeverity.GOOD -> TvRescueColors.healthyMint
    DeepScanSeverity.INFO -> TvRescueColors.supportBlue
    DeepScanSeverity.ATTENTION -> TvRescueColors.attentionAmber
    DeepScanSeverity.CRITICAL -> TvRescueColors.recoveryCoral
}

private fun severityIcon(severity: DeepScanSeverity): ImageVector = when (severity) {
    DeepScanSeverity.GOOD -> Icons.Rounded.CheckCircle
    DeepScanSeverity.INFO -> Icons.Rounded.Info
    DeepScanSeverity.ATTENTION -> Icons.Rounded.WarningAmber
    DeepScanSeverity.CRITICAL -> Icons.Rounded.ErrorOutline
}

private fun actionIcon(actionType: DeepScanActionType): ImageVector = when (actionType) {
    DeepScanActionType.CLOSE_ACTIVE_APPS -> Icons.Rounded.Apps
    DeepScanActionType.CLEAN_OWN_CACHE -> Icons.Rounded.CleaningServices
    DeepScanActionType.OPEN_STORAGE_SETTINGS -> Icons.Rounded.Storage
    DeepScanActionType.GRANT_USAGE_ACCESS -> Icons.Rounded.Security
    DeepScanActionType.OPEN_APP_DETAILS -> Icons.AutoMirrored.Rounded.OpenInNew
    DeepScanActionType.RESTART_TV -> Icons.Rounded.RestartAlt
}

private fun recommendationIcon(actionType: RecommendationActionType): ImageVector = when (actionType) {
    RecommendationActionType.FREE_STORAGE -> Icons.Rounded.Storage
    RecommendationActionType.TRIM_BACKGROUND -> Icons.Rounded.Apps
    RecommendationActionType.RESTART_TV -> Icons.Rounded.RestartAlt
    RecommendationActionType.OPTIMIZE_DNS -> Icons.Rounded.NetworkCheck
    RecommendationActionType.REDUCE_ANIMATIONS -> Icons.Rounded.Tune
    RecommendationActionType.TIER_SETUP -> Icons.Rounded.Shield
    RecommendationActionType.USAGE_ACCESS -> Icons.Rounded.Security
}
