package com.example.feature.tweaks

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.egyphs.tvrescue.R
import com.example.data.shell.CapabilityTier
import com.example.data.system.UsageAccessLaunchOutcome
import com.example.design.TelemetryMonoFontFamily
import com.example.design.TvFeedbackBanner
import com.example.design.TvFocusableCard
import com.example.design.TvPrimaryActionButton
import com.example.design.TvRescueColors
import com.example.design.TvSecondaryActionButton
import com.example.design.TvStaticPanel
import com.example.design.TvStatusPill
import com.example.domain.model.AnimationScaleOption
import com.example.domain.model.AppCategory
import com.example.domain.model.RescueUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TweaksScreen(
    uiState: RescueUiState,
    onApplyAnimationPreset: (AnimationScaleOption) -> Unit,
    onUndoAnimationPreset: () -> Unit,
    onLaunchStreamingMode: (String) -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onOpenTierSetup: () -> Unit,
    onDismissFeedback: () -> Unit,
    onSetScreenTestPatternActive: (Boolean) -> Unit = {},
    onGrantUsageAccess: (() -> UsageAccessLaunchOutcome)? = null,
    modifier: Modifier = Modifier,
) {
    BackHandler(enabled = uiState.isScreenTestPatternActive) {
        onSetScreenTestPatternActive(false)
    }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val usageAccessFallbackMessage = stringResource(R.string.usage_access_fallback_snackbar)

    val triggerGrantUsageAccess: () -> Unit = {
        val outcome = onGrantUsageAccess?.invoke() ?: launchUsageAccessWithFallbackDirect(context)
        if (outcome != UsageAccessLaunchOutcome.OPENED_USAGE_ACCESS) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(usageAccessFallbackMessage)
            }
        }
    }

    val tweaks = uiState.modules.speedUpTweaks
    val tier = uiState.modules.shellStatus.tier
    val canApplyDirectly = tweaks.canWriteSettingsDirectly || tier != CapabilityTier.TIER_0_STANDARD
    val streamingApps = uiState.candidateApps.filter { it.category == AppCategory.STREAMING }.take(5)

    val fastScaleFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { fastScaleFocusRequester.requestFocus() }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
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
                    text = stringResource(R.string.tweaks_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                )
                Text(
                    text = stringResource(R.string.tweaks_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvRescueColors.muted,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvSecondaryActionButton(
                    label = stringResource(R.string.tweaks_screen_test_cta),
                    icon = Icons.Rounded.Tv,
                    onClick = { onSetScreenTestPatternActive(true) },
                    testTag = "tweaks_screen_test_button",
                    height = 48.dp,
                    accentColor = TvRescueColors.supportBlue,
                )
                TvStatusPill(
                    label = if (canApplyDirectly) stringResource(R.string.tier_1_badge) else stringResource(R.string.tier_0_badge),
                    accentColor = if (canApplyDirectly) TvRescueColors.healthyMint else TvRescueColors.brassHighlight,
                    leadingIcon = Icons.Rounded.Tune,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Left: UI Animation Scales + Reversible Snapshot Restore
            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("tweaks_animation_card"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = TvRescueColors.brass.copy(alpha = 0.40f),
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tweaks_anim_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = TvRescueColors.brassHighlight,
                    )
                    Text(
                        text = stringResource(
                            R.string.tweaks_current_scales,
                            tweaks.windowScale,
                            tweaks.transitionScale,
                            tweaks.animatorScale,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = TvRescueColors.text,
                    )
                    Text(
                        text = stringResource(
                            if (canApplyDirectly) R.string.tweaks_anim_tier1_desc else R.string.tweaks_anim_tier0_desc
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val is05 = tweaks.windowScale in 0.45f..0.55f && tweaks.animatorScale in 0.45f..0.55f
                        val isOff = tweaks.windowScale == 0f && tweaks.animatorScale == 0f
                        val is1x = tweaks.windowScale >= 0.95f && tweaks.animatorScale >= 0.95f

                        TvSecondaryActionButton(
                            label = stringResource(R.string.tweaks_scale_1x),
                            icon = null,
                            onClick = { onApplyAnimationPreset(AnimationScaleOption.NORMAL_1X) },
                            selected = is1x,
                            testTag = "tweak_scale_1x",
                            height = 48.dp,
                            modifier = Modifier.weight(1f),
                        )
                        TvSecondaryActionButton(
                            label = stringResource(R.string.tweaks_scale_05x),
                            icon = Icons.Rounded.Bolt,
                            onClick = { onApplyAnimationPreset(AnimationScaleOption.FAST_0_5X) },
                            selected = is05,
                            testTag = "tweak_scale_05x",
                            height = 48.dp,
                            accentColor = TvRescueColors.healthyMint,
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(fastScaleFocusRequester),
                        )
                        TvSecondaryActionButton(
                            label = stringResource(R.string.tweaks_scale_off),
                            icon = null,
                            onClick = { onApplyAnimationPreset(AnimationScaleOption.OFF) },
                            selected = isOff,
                            testTag = "tweak_scale_off",
                            height = 48.dp,
                            accentColor = TvRescueColors.attentionAmber,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (tweaks.hasSnapshotBackup) {
                        TvPrimaryActionButton(
                            label = stringResource(R.string.tweaks_undo_cta),
                            icon = Icons.Rounded.Restore,
                            onClick = onUndoAnimationPreset,
                            testTag = "tweak_undo_button",
                            height = 48.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f, fill = false))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TvSecondaryActionButton(
                            label = stringResource(R.string.tweaks_open_dev_options),
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            onClick = onOpenDeveloperOptions,
                            testTag = "tweaks_open_dev_options",
                            height = 48.dp,
                        )
                        if (!uiState.permissionsStatus.hasUsageStatsAccess) {
                            TvSecondaryActionButton(
                                label = stringResource(R.string.usage_access_grant_cta),
                                icon = Icons.Rounded.Security,
                                onClick = triggerGrantUsageAccess,
                                testTag = "tweaks_grant_usage_access_button",
                                height = 48.dp,
                                accentColor = TvRescueColors.supportBlue,
                            )
                        }
                        if (!canApplyDirectly) {
                            TvSecondaryActionButton(
                                label = stringResource(R.string.tier_setup_short_cta),
                                icon = Icons.Rounded.Bolt,
                                onClick = onOpenTierSetup,
                                testTag = "tweaks_open_tier_setup",
                                height = 48.dp,
                                accentColor = TvRescueColors.brassHighlight,
                            )
                        }
                    }
                }
            }

            // Right: Streaming Mode Pre-Flight Cleaner + Launcher
            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("tweaks_streaming_card"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = TvRescueColors.healthyMint.copy(alpha = 0.35f),
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.tweaks_streaming_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = TvRescueColors.healthyMint,
                    )
                    Text(
                        text = stringResource(R.string.tweaks_streaming_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                    )

                    if (streamingApps.isEmpty()) {
                        TvStaticPanel(
                            modifier = Modifier.fillMaxWidth(),
                            backgroundColor = TvRescueColors.panelRaised,
                            contentPadding = PaddingValues(14.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.tweaks_no_streaming_apps),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvRescueColors.muted,
                            )
                        }
                    } else {
                        streamingApps.forEach { app ->
                            TvFocusableCard(
                                onClick = { onLaunchStreamingMode(app.packageName) },
                                testTag = "streaming_mode_${app.packageName}",
                                contentPadding = PaddingValues(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = app.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TvRescueColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = app.packageName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = TelemetryMonoFontFamily,
                                            color = TvRescueColors.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    TvStatusPill(
                                        label = stringResource(R.string.tweaks_launch_clean_cta),
                                        accentColor = TvRescueColors.healthyMint,
                                        leadingIcon = Icons.Rounded.PlayArrow,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .testTag("tweaks_snackbar_host"),
        )

        if (uiState.isScreenTestPatternActive) {
            ScreenTestPatternOverlay(
                onExit = { onSetScreenTestPatternActive(false) },
            )
        }
    }
}

internal fun launchUsageAccessWithFallbackDirect(context: Context): UsageAccessLaunchOutcome {
    val usageIntent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        if (usageIntent.resolveActivity(context.packageManager) == null) {
            throw ActivityNotFoundException("Usage Access settings hidden on firmware")
        }
        context.startActivity(usageIntent)
        UsageAccessLaunchOutcome.OPENED_USAGE_ACCESS
    } catch (_: ActivityNotFoundException) {
        val fallbackIntent = Intent(Settings.ACTION_APPLICATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            if (fallbackIntent.resolveActivity(context.packageManager) == null) {
                throw ActivityNotFoundException("Application settings unavailable")
            }
            context.startActivity(fallbackIntent)
            UsageAccessLaunchOutcome.FELL_BACK_TO_APP_SETTINGS
        } catch (_: ActivityNotFoundException) {
            UsageAccessLaunchOutcome.UNAVAILABLE
        } catch (_: SecurityException) {
            UsageAccessLaunchOutcome.UNAVAILABLE
        }
    } catch (_: SecurityException) {
        UsageAccessLaunchOutcome.UNAVAILABLE
    }
}

@Composable
private fun ScreenTestPatternOverlay(
    onExit: () -> Unit,
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { closeFocus.requestFocus() }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("screen_test_pattern_overlay"),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .border(3.dp, Color.White),
        ) {
            val topBars = listOf(
                Color(0xFFC0C0C0),
                Color(0xFFC0C000),
                Color(0xFF00C0C0),
                Color(0xFF00C000),
                Color(0xFFC000C0),
                Color(0xFFC00000),
                Color(0xFF0000C0),
            )
            val barWidth = size.width / topBars.size
            val topHeight = size.height * 0.67f
            topBars.forEachIndexed { idx, color ->
                drawRect(
                    color = color,
                    topLeft = Offset(idx * barWidth, 0f),
                    size = Size(barWidth + 1f, topHeight),
                )
            }
            val midColors = listOf(
                Color(0xFF0000C0),
                Color(0xFF131313),
                Color(0xFFC000C0),
                Color(0xFF131313),
                Color(0xFF00C0C0),
                Color(0xFF131313),
                Color(0xFFC0C0C0),
            )
            val midHeight = size.height * 0.08f
            midColors.forEachIndexed { idx, color ->
                drawRect(
                    color = color,
                    topLeft = Offset(idx * barWidth, topHeight),
                    size = Size(barWidth + 1f, midHeight),
                )
            }
            val bottomY = topHeight + midHeight
            val bottomHeight = (size.height - bottomY).coerceAtLeast(1f)
            val graySteps = 8
            val grayW = size.width / graySteps
            for (i in 0 until graySteps) {
                val lum = (i * 255 / (graySteps - 1)).coerceIn(0, 255)
                drawRect(
                    color = Color(lum, lum, lum),
                    topLeft = Offset(i * grayW, bottomY),
                    size = Size(grayW + 1f, bottomHeight),
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(24.dp)
                .background(Color(0xCC0D131A))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.tweaks_screen_test_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = TvRescueColors.text,
            )
            TvPrimaryActionButton(
                label = stringResource(R.string.done_cta),
                icon = Icons.Rounded.Close,
                onClick = onExit,
                testTag = "close_screen_test_pattern_button",
                height = 48.dp,
                modifier = Modifier.focusRequester(closeFocus),
            )
        }
    }
}
