package com.example.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.egyphs.tvrescue.R
import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.model.ActionState
import com.example.domain.model.CloseAppsQueueState
import com.example.domain.model.RescueProgressState
import com.example.domain.model.RescueStepState

@Composable
fun RunStatusRail(
    steps: List<RescueStepState>,
    isRescueRunning: Boolean,
    hasResult: Boolean,
    onStepClick: ((Int) -> Unit)? = null,
    onCancelRescue: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.current_run_header),
                style = MaterialTheme.typography.labelMedium,
                color = TvRescueColors.brass,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            when {
                isRescueRunning && onCancelRescue != null -> {
                    TvCompactChipButton(
                        label = stringResource(R.string.cancel_action),
                        icon = Icons.Rounded.Close,
                        onClick = onCancelRescue,
                        testTag = "cancel_rescue_button",
                        accentColor = TvRescueColors.recoveryCoral,
                    )
                }
                hasResult -> {
                    TvStatusPill(
                        label = stringResource(R.string.hub_optimized_title),
                        accentColor = TvRescueColors.healthyMint,
                        leadingIcon = Icons.Rounded.CheckCircle,
                    )
                }
            }
        }

        steps.forEach { step ->
            RunRailStepRow(
                step = step,
                clickable = onStepClick != null,
                onClick = { onStepClick?.invoke(step.stepIndex) },
            )
        }
    }
}

@Composable
private fun RunRailStepRow(
    step: RescueStepState,
    clickable: Boolean,
    onClick: () -> Unit,
) {
    val accent: Color
    val stateGlyph: ImageVector
    val statusWord: String
    when (step.state) {
        ActionState.DONE -> {
            accent = TvRescueColors.healthyMint
            stateGlyph = Icons.Rounded.CheckCircle
            statusWord = step.metricBadge ?: stringResource(R.string.status_done)
        }
        ActionState.RUNNING -> {
            accent = TvRescueColors.brassHighlight
            stateGlyph = Icons.Rounded.PlayArrow
            statusWord = stringResource(R.string.status_running)
        }
        ActionState.WAITING_FOR_USER -> {
            accent = TvRescueColors.attentionAmber
            stateGlyph = Icons.Rounded.HourglassTop
            statusWord = step.metricBadge ?: stringResource(R.string.waiting_for_user)
        }
        ActionState.NOT_AVAILABLE, ActionState.FAILED_SAFE -> {
            accent = TvRescueColors.muted
            stateGlyph = Icons.Rounded.Block
            statusWord = step.metricBadge ?: stringResource(R.string.not_available_on_tv)
        }
        ActionState.SKIPPED -> {
            accent = TvRescueColors.muted
            stateGlyph = Icons.Rounded.RadioButtonUnchecked
            statusWord = step.metricBadge ?: stringResource(R.string.status_tv_ready)
        }
    }

    val titleText = "${step.stepIndex}. ${stringResource(step.titleRes)}"
    val detailText = resolveUiText(step.detailText).ifBlank { step.detailMessage }
    val showDetail = detailText.isNotBlank() &&
        (step.state == ActionState.RUNNING || step.state == ActionState.WAITING_FOR_USER)

    if (clickable) {
        TvFocusableCard(
            onClick = onClick,
            testTag = "run_rail_step_${step.stepIndex}",
            selected = step.state == ActionState.RUNNING,
            accentColor = accent,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
        ) {
            RunRailStepRowContent(
                titleText = titleText,
                statusWord = statusWord,
                detailText = if (showDetail) detailText else null,
                accent = accent,
                stateGlyph = stateGlyph,
            )
        }
    } else {
        TvStaticPanel(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            accentBorder = if (step.state == ActionState.RUNNING) accent.copy(alpha = 0.75f) else TvRescueColors.line,
            backgroundColor = if (step.state == ActionState.RUNNING) TvRescueColors.panelSoft else TvRescueColors.panel,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        ) {
            RunRailStepRowContent(
                titleText = titleText,
                statusWord = statusWord,
                detailText = if (showDetail) detailText else null,
                accent = accent,
                stateGlyph = stateGlyph,
            )
        }
    }
}

@Composable
private fun RunRailStepRowContent(
    titleText: String,
    statusWord: String,
    detailText: String?,
    accent: Color,
    stateGlyph: ImageVector,
) {
    Column(verticalArrangement = Arrangement.Center) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = stateGlyph,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = titleText,
                style = MaterialTheme.typography.labelLarge,
                color = TvRescueColors.text,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = statusWord,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = TelemetryMonoFontFamily,
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (detailText != null) {
            Text(
                text = detailText,
                style = MaterialTheme.typography.labelMedium,
                color = TvRescueColors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun LiveRescueProgressCard(
    progress: RescueProgressState,
    isRunning: Boolean,
    modifier: Modifier = Modifier,
) {
    val accent = if (isRunning) TvRescueColors.brass else TvRescueColors.healthyMint
    val statusLine = resolveUiText(progress.statusText).ifBlank {
        stringResource(R.string.status_running)
    }

    TvStaticPanel(
        modifier = modifier.fillMaxWidth(),
        accentBorder = accent.copy(alpha = 0.50f),
        backgroundColor = TvRescueColors.panelRaised,
        contentPadding = PaddingValues(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvStatusPill(
                label = stringResource(
                    R.string.progress_phase_badge,
                    progress.phaseIndex.coerceAtLeast(1),
                    progress.totalPhases.coerceAtLeast(1),
                ),
                accentColor = accent,
            )
            Text(
                text = "${(progress.progressFraction.coerceIn(0f, 1f) * 100).toInt()}%",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = TelemetryMonoFontFamily,
                color = accent,
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = statusLine,
            style = MaterialTheme.typography.titleMedium,
            color = TvRescueColors.text,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        if (!progress.currentTarget.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = progress.currentTarget,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = TelemetryMonoFontFamily,
                color = TvRescueColors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        TvMetricGauge(progress = progress.progressFraction, barColor = accent)

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TvStatusPill(
                label = stringResource(R.string.progress_counter_files, progress.filesScannedSoFar),
                accentColor = TvRescueColors.supportBlue,
                modifier = Modifier.weight(1f),
            )
            TvStatusPill(
                label = stringResource(
                    R.string.progress_counter_cleaned,
                    HeadroomAnalyzer.formatBytes(progress.bytesCleanedSoFar),
                ),
                accentColor = TvRescueColors.healthyMint,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
fun GuidedCloseQueueCard(
    queueState: CloseAppsQueueState,
    onLaunchCurrentApp: () -> Unit,
    onSkipCurrentApp: () -> Unit,
    onFinishQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentApp = queueState.currentApp
    val totalCount = queueState.queue.size

    TvStaticPanel(
        modifier = modifier.fillMaxWidth(),
        accentBorder = TvRescueColors.attentionAmber.copy(alpha = 0.65f),
        backgroundColor = TvRescueColors.panel,
        contentPadding = PaddingValues(14.dp),
    ) {
        if (queueState.isCompleted || currentApp == null) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.queue_complete_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = TvRescueColors.healthyMint,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(
                        R.string.queue_complete_body,
                        queueState.reviewedPackages.size,
                        HeadroomAnalyzer.formatSignedDeltaBytes(queueState.totalRamFreedBytes),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvRescueColors.text,
                )
                TvPrimaryActionButton(
                    label = stringResource(R.string.queue_finish_cta),
                    icon = Icons.Rounded.CheckCircle,
                    onClick = onFinishQueue,
                    testTag = "queue_finish_button",
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvStatusPill(
                        label = stringResource(
                            R.string.queue_header,
                            queueState.currentIndex + 1,
                            totalCount.coerceAtLeast(1),
                        ),
                        accentColor = TvRescueColors.attentionAmber,
                        leadingIcon = Icons.Rounded.HourglassTop,
                    )
                    if (currentApp.apkFootprintBytes > 0L) {
                        Text(
                            text = stringResource(
                                R.string.app_footprint_format,
                                HeadroomAnalyzer.formatBytes(currentApp.apkFootprintBytes),
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = TelemetryMonoFontFamily,
                            color = TvRescueColors.muted,
                        )
                    }
                }

                Text(
                    text = currentApp.label,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TvRescueColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = stringResource(R.string.queue_instruction, currentApp.label),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvRescueColors.muted,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )

                if (queueState.lastAppDeltaBytes != null) {
                    Text(
                        text = stringResource(
                            R.string.queue_last_app_delta,
                            HeadroomAnalyzer.formatSignedDeltaBytes(queueState.lastAppDeltaBytes),
                            HeadroomAnalyzer.formatSignedDeltaBytes(queueState.totalRamFreedBytes),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = TvRescueColors.healthyMint,
                    )
                }

                TvPrimaryActionButton(
                    label = stringResource(R.string.queue_open_app_cta, currentApp.label),
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = onLaunchCurrentApp,
                    testTag = "queue_launch_app_button",
                    height = 48.dp,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TvSecondaryActionButton(
                        label = stringResource(R.string.queue_skip_cta),
                        icon = Icons.Rounded.SkipNext,
                        onClick = onSkipCurrentApp,
                        testTag = "queue_skip_app_button",
                        height = 48.dp,
                        modifier = Modifier.weight(1f),
                    )
                    TvSecondaryActionButton(
                        label = stringResource(R.string.queue_finish_cta),
                        icon = Icons.Rounded.Check,
                        onClick = onFinishQueue,
                        testTag = "queue_finish_button",
                        height = 48.dp,
                        accentColor = TvRescueColors.muted,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
