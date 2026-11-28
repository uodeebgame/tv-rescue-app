package com.example.feature.rescue

import android.content.Context
import android.media.AudioManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.tv.material3.Text
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Save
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.egyphs.tvrescue.R
import com.example.design.GuidedCloseQueueCard
import com.example.design.LiveStatusAnnouncer
import com.example.design.OrbitalRescueStage
import com.example.design.TvCompactChipButton
import com.example.design.TvFeedbackBanner
import com.example.design.TvHeader
import com.example.design.TvPrimaryActionButton
import com.example.design.TvRescueColors
import com.example.design.TvSecondaryActionButton
import com.example.design.TvStaticPanel
import com.example.domain.model.RescueOutcomeType
import com.example.domain.model.RescueUiState

@Composable
fun RescueScreen(
    uiState: RescueUiState,
    onCancelRescue: () -> Unit,
    onRunAgain: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onCleanOwnCache: () -> Unit,
    onOpenSystemCleanup: () -> Unit,
    onOpenAppRecovery: () -> Unit,
    onStartCloseAppsQueue: () -> Unit,
    onLaunchCurrentQueueApp: () -> Unit,
    onSkipCurrentQueueApp: () -> Unit,
    onFinishCloseAppsQueue: () -> Unit,
    onLaunchAppDetails: (String) -> Unit,
    onOpenRestartGuide: () -> Unit,
    onReturnHome: () -> Unit,
    onDismissFeedback: () -> Unit,
    onOpenStorage: () -> Unit = onOpenSystemCleanup,
    onOpenDeepScan: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onToggleLanguage: () -> Unit = {},
    onOpenPlayUpdates: () -> Unit = onOpenRestartGuide,
    onSaveRepairReport: () -> Unit = {},
    onReportInaccurateAiAdvice: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val resultActionFocus = remember { FocusRequester() }
    val rescueEmptyFocusRequester = remember { FocusRequester() }
    val result = uiState.result
    var wasRunning by remember { mutableStateOf(uiState.isRescueRunning) }

    BackHandler {
        when {
            uiState.closeAppsQueue.isActive -> onFinishCloseAppsQueue()
            uiState.isRescueRunning -> onCancelRescue()
            else -> onReturnHome()
        }
    }

    LaunchedEffect(uiState.isRescueRunning, result?.outcomeType) {
        if (wasRunning && !uiState.isRescueRunning && result != null && !uiState.soundMuted) {
            runCatching {
                val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                audioManager?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.6f)
            }
        }
        wasRunning = uiState.isRescueRunning
        if (result != null && !uiState.isRescueRunning) {
            runCatching { resultActionFocus.requestFocus() }
        }
    }

    val actionableAppsCount = if (uiState.activeUserAppsCount > 0) {
        uiState.activeUserAppsCount
    } else if (!uiState.permissionsStatus.hasUsageStatsAccess) {
        uiState.unstoppedUserAppsCount
    } else {
        0
    }

    val primaryPostResultAction: () -> Unit = {
        when {
            result == null -> onRunAgain()
            result.outcomeType == RescueOutcomeType.POWER_CYCLE ||
                result.outcomeType == RescueOutcomeType.RESTART_RECOMMENDED -> onOpenRestartGuide()
            actionableAppsCount > 0 -> onStartCloseAppsQueue()
            result.outcomeType == RescueOutcomeType.SYSTEM_CACHE_AVAILABLE -> onOpenStorage()
            else -> onRunAgain()
        }
    }

    val handleStepClick: (Int) -> Unit = { stepIdx ->
        when (stepIdx) {
            1 -> if (actionableAppsCount > 0) onStartCloseAppsQueue() else onOpenAppRecovery()
            2 -> onRefreshTelemetry()
            3 -> onCleanOwnCache()
            4 -> onOpenStorage()
            5 -> onOpenRestartGuide()
            6 -> onOpenPlayUpdates()
            else -> onRefreshTelemetry()
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LiveStatusAnnouncer(announcement = uiState.liveAnnouncement)

        TvHeader(
            onToggleLanguage = onToggleLanguage,
            onOpenSettings = onOpenSettings,
            isRefreshing = uiState.isRefreshing,
            onRefreshTelemetry = null,
            onBackClick = if (uiState.isRescueRunning) onCancelRescue else onReturnHome,
            backTitle = stringResource(R.string.rescue_screen_title),
        )

        if (uiState.feedbackText != null || uiState.feedbackMessageRes != null) {
            TvFeedbackBanner(
                message = uiState.feedbackText,
                messageRes = uiState.feedbackMessageRes,
                isError = uiState.feedbackIsError,
                onDismiss = onDismissFeedback,
            )
        }

        // Empty state: no rescue has run yet
        if (result == null && !uiState.isRescueRunning) {
            TvStaticPanel(
                backgroundColor = TvRescueColors.panelRaised,
                contentPadding = PaddingValues(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .focusRequester(rescueEmptyFocusRequester),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HealthAndSafety,
                        contentDescription = null,
                        tint = TvRescueColors.muted,
                        modifier = Modifier.size(64.dp),
                    )
                    Text(
                        text = stringResource(R.string.health_never_run),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = TvRescueColors.text,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.rescue_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                    )
                    TvPrimaryActionButton(
                        label = stringResource(R.string.rescue_my_tv),
                        icon = Icons.Rounded.Replay,
                        onClick = onRunAgain,
                        testTag = "rescue_empty_start",
                        height = 48.dp,
                        modifier = Modifier.fillMaxWidth().widthIn(max = 340.dp),
                    )
                }
            }
        }

        // Full-Screen Orbital Stage: owns 100% of middle vertical space, structurally separated from footer toolbar.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width * 0.50f, size.height * 0.50f)
                val radius = size.minDimension * 0.74f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x36E2B862),
                            Color(0x16C9A45C),
                            Color.Transparent,
                        ),
                        center = center,
                        radius = radius,
                    ),
                    radius = radius,
                    center = center,
                )
            }

            OrbitalRescueStage(
                steps = uiState.steps,
                progress = uiState.progress,
                coreState = uiState.rescueCoreState,
                isRescueRunning = uiState.isRescueRunning,
                result = result,
                activeUserAppsCount = uiState.activeUserAppsCount,
                onStartRescue = onRunAgain,
                onPrimaryPostResultAction = primaryPostResultAction,
                onOrbitNodeClick = { idx ->
                    if (!uiState.isRescueRunning && !(idx == 3 && uiState.isCacheCleaning)) {
                        handleStepClick(idx)
                    }
                },
                snapshot = uiState.snapshot,
                isCacheCleaning = uiState.isCacheCleaning,
                centerFocusModifier = Modifier.focusRequester(resultActionFocus),
                modifier = Modifier.fillMaxSize(),
            )

            // Guided close queue overlays cleanly over a dim scrim without crushing the orbit
            if (uiState.closeAppsQueue.isActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xD8090D12))
                        .zIndex(20f),
                    contentAlignment = Alignment.Center,
                ) {
                    GuidedCloseQueueCard(
                        queueState = uiState.closeAppsQueue,
                        onLaunchCurrentApp = onLaunchCurrentQueueApp,
                        onSkipCurrentApp = onSkipCurrentQueueApp,
                        onFinishQueue = onFinishCloseAppsQueue,
                        modifier = Modifier.widthIn(max = 760.dp),
                    )
                }
            }
        }

        // Dedicated non-overlapping footer bar beneath the orbital stage
        if (!uiState.closeAppsQueue.isActive && (uiState.isRescueRunning || result != null)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 4.dp)
                    .padding(bottom = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (uiState.isRescueRunning) {
                    TvSecondaryActionButton(
                        label = stringResource(R.string.cancel_action),
                        icon = Icons.Rounded.Close,
                        onClick = onCancelRescue,
                        testTag = "cancel_rescue_button",
                        height = 48.dp,
                        accentColor = TvRescueColors.recoveryCoral,
                    )
                } else if (result != null) {
                    val quickApps = uiState.candidateApps
                        .filter { it.isLikelyActive }
                        .ifEmpty {
                            if (!uiState.permissionsStatus.hasUsageStatsAccess) {
                                uiState.candidateApps.filter { it.isNotForceStopped }
                            } else {
                                emptyList()
                            }
                        }
                        .take(1)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .testTag("rescue_bottom_actions"),
                    ) {
                        if (actionableAppsCount > 0) {
                            TvPrimaryActionButton(
                                label = stringResource(R.string.force_stop_remaining_cta, actionableAppsCount),
                                icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                onClick = onStartCloseAppsQueue,
                                testTag = "rescue_close_apps_queue_button",
                                height = 48.dp,
                            )
                        }
                        quickApps.forEach { app ->
                            TvCompactChipButton(
                                label = app.label,
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                onClick = { onLaunchAppDetails(app.packageName) },
                                testTag = "quick_app_chip_${app.packageName}",
                                accentColor = TvRescueColors.attentionAmber,
                            )
                        }
                        TvSecondaryActionButton(
                            label = stringResource(R.string.nav_deep_scan),
                            icon = Icons.Rounded.HealthAndSafety,
                            onClick = onOpenDeepScan,
                            testTag = "rescue_deep_scan_button",
                            height = 48.dp,
                            accentColor = TvRescueColors.supportBlue,
                        )
                        TvSecondaryActionButton(
                            label = stringResource(R.string.save_repair_report_cta),
                            icon = Icons.Rounded.Save,
                            onClick = onSaveRepairReport,
                            testTag = "save_repair_report_button",
                            height = 48.dp,
                            accentColor = TvRescueColors.healthyMint,
                        )
                        TvSecondaryActionButton(
                            label = stringResource(R.string.run_rescue_again),
                            icon = Icons.Rounded.Replay,
                            onClick = onRunAgain,
                            testTag = "run_rescue_again_button",
                            height = 48.dp,
                            accentColor = TvRescueColors.brassHighlight,
                        )
                        TvSecondaryActionButton(
                            label = stringResource(R.string.done_cta),
                            icon = Icons.Rounded.Home,
                            onClick = onReturnHome,
                            testTag = "result_return_home_button",
                            height = 48.dp,
                            accentColor = TvRescueColors.muted,
                        )
                        TvCompactChipButton(
                            label = stringResource(R.string.report_inaccurate_ai_advice_cta),
                            icon = Icons.Rounded.Flag,
                            onClick = {
                                val summary = "outcome=${result.outcomeType},ram=${result.ramReclaimedBytes}"
                                onReportInaccurateAiAdvice(summary)
                                Toast.makeText(
                                    context,
                                    context.getString(R.string.ai_feedback_logged_toast),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            },
                            testTag = "rescue_report_inaccurate_ai_button",
                            accentColor = TvRescueColors.muted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun outcomeHeadline(outcomeType: RescueOutcomeType): String = when (outcomeType) {
    RescueOutcomeType.RECOVERED -> stringResource(R.string.result_recovered_title)
    RescueOutcomeType.SYSTEM_CACHE_AVAILABLE -> stringResource(R.string.result_system_cache_title)
    RescueOutcomeType.FROZEN_APP -> stringResource(R.string.result_frozen_app_title)
    RescueOutcomeType.RESTART_RECOMMENDED -> stringResource(R.string.result_restart_title)
    RescueOutcomeType.POWER_CYCLE -> stringResource(R.string.result_power_cycle_title)
}
