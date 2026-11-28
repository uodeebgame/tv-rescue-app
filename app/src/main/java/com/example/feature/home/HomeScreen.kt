package com.example.feature.home

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.egyphs.tvrescue.R
import com.example.design.LiveStatusAnnouncer
import com.example.design.LocalLargeTextMode
import com.example.design.LocalReduceMotion
import com.example.design.TelemetryMonoFontFamily
import com.example.design.TvFeedbackBanner
import com.example.design.TvIconActionButton
import com.example.design.TvRescueColors
import com.example.design.TvSecondaryActionButton
import com.example.design.tvPointerClick
import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.model.CapabilityMode
import com.example.domain.model.PressureBand
import com.example.domain.model.RescueUiState
import com.example.domain.model.ThermalStatusBand
import com.example.domain.model.UserSymptom
import kotlin.math.roundToInt

@Composable
fun HomeScreen(
    uiState: RescueUiState,
    onStartRescue: (UserSymptom) -> Unit,
    onStartCloseAppsQueue: () -> Unit = {},
    onOpenApps: () -> Unit = onStartCloseAppsQueue,
    onOpenActiveApps: () -> Unit = onOpenApps,
    onRamClear: () -> Unit = onOpenApps,
    onOpenCacheStorage: () -> Unit = {},
    onCacheClean: () -> Unit = onOpenCacheStorage,
    onOpenDeepScan: () -> Unit = {},
    onOpenRestartGuide: () -> Unit = {},
    onOpenNetwork: () -> Unit = {},
    onOpenTweaks: () -> Unit = {},
    onOpenBloatware: () -> Unit = {},
    onOpenTierSetup: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onToggleLanguage: () -> Unit = {},
    onRefreshTelemetry: () -> Unit = {},
    onDismissFeedback: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val playFocusRequester = remember { FocusRequester() }
    val toolsFirstFocusRequester = remember { FocusRequester() }
    val reduceMotion = LocalReduceMotion.current
    val largeText = LocalLargeTextMode.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val dirSign = if (isRtl) -1f else 1f
    var showToolsMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = showToolsMenu) {
        showToolsMenu = false
    }

    LaunchedEffect(Unit) {
        runCatching { playFocusRequester.requestFocus() }
    }

    LaunchedEffect(showToolsMenu) {
        if (showToolsMenu) {
            runCatching { toolsFirstFocusRequester.requestFocus() }
        }
    }

    val snap = uiState.snapshot
    val memAvail = snap?.memoryAvailableBytes
    val memTotal = snap?.memoryTotalBytes
    val memUsedPercent = if (memAvail != null && memTotal != null && memTotal > 0L) {
        (((memTotal - memAvail).toDouble() / memTotal.toDouble()) * 100.0)
            .roundToInt()
            .coerceIn(0, 100)
    } else null
    val storAvailStr = snap?.storageAvailableBytes?.let(HeadroomAnalyzer::formatBytes)
    val thermalBand = snap?.thermalStatus ?: ThermalStatusBand.UNAVAILABLE
    val activeAppsCount = uiState.activeUserAppsCount
    val unstoppedAppsCount = uiState.unstoppedUserAppsCount
    val hasUsageAccess = uiState.permissionsStatus.hasUsageStatsAccess

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            LiveStatusAnnouncer(announcement = uiState.liveAnnouncement)

            // Minimal Top Header: Clean Hamburger Button only (Language & Settings live inside)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvIconActionButton(
                    icon = if (showToolsMenu) Icons.Rounded.Close else Icons.Rounded.Menu,
                    contentDescription = stringResource(R.string.nav_menu),
                    onClick = { showToolsMenu = !showToolsMenu },
                    testTag = "nav_menu_button",
                    tint = TvRescueColors.brassHighlight,
                )
            }

            if (uiState.feedbackText != null || uiState.feedbackMessageRes != null) {
                TvFeedbackBanner(
                    message = uiState.feedbackText,
                    messageRes = uiState.feedbackMessageRes,
                    isError = uiState.feedbackIsError,
                    onDismiss = onDismissFeedback,
                )
            }

            // Symmetrical Non-Overlapping 3-Column Stage: Left Wing Stack | Center Logo | Right Command Card
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                val stageW = maxWidth
                val stageH = maxHeight
                val compactHeight = stageH < 450.dp
                val wingSpacing = if (compactHeight) 10.dp else 13.dp
                val laneGap = (stageW * 0.02f).coerceIn(12.dp, 24.dp)
                val centerLogoMax = minOf(stageW * 0.27f, stageH * 0.72f).coerceIn(180.dp, 265.dp)

                // Soft centered ambient glow radiating behind the falcon crest
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width * 0.50f, size.height * 0.48f)
                    val outerRadius = size.minDimension * 0.68f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0x3EE4BB66),
                                Color(0x1CC9A45C),
                                Color(0x089B7530),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = outerRadius,
                        ),
                        radius = outerRadius,
                        center = center,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(laneGap),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // LEFT LANE: Symmetrical 3D Fanned Frosted Glass Menu Stack
                    Column(
                        modifier = Modifier
                            .weight(1.06f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(wingSpacing, Alignment.CenterVertically),
                    ) {
                        val ramTaskActive = uiState.isRamCleaning || (uiState.isRescueRunning && uiState.progress.phaseIndex in 1..2)
                        val ramTaskProgress = uiState.ramCleanProgress ?: if (uiState.isRescueRunning && uiState.progress.phaseIndex in 1..2) {
                            (uiState.progress.progressFraction / 0.48f).coerceIn(0.08f, 1f)
                        } else null
                        val ramPct = ramTaskProgress?.let { (it * 100f).roundToInt().coerceIn(0, 100) }
                        val ramValue = when {
                            ramTaskActive && ramPct != null -> stringResource(R.string.home_wing_ram_cleaning_pct, ramPct)
                            ramTaskActive -> stringResource(R.string.home_wing_ram_cleaning)
                            memUsedPercent != null -> stringResource(R.string.home_wing_ram_used, memUsedPercent)
                            else -> stringResource(R.string.not_available_on_tv)
                        }

                        val cacheTaskActive = uiState.isCacheCleaning || (uiState.isRescueRunning && uiState.progress.phaseIndex == 3)
                        val cacheTaskProgress = uiState.cacheCleanProgress ?: if (uiState.isRescueRunning && uiState.progress.phaseIndex == 3) {
                            ((uiState.progress.progressFraction - 0.46f) / 0.20f).coerceIn(0.08f, 1f)
                        } else null
                        val cachePct = cacheTaskProgress?.let { (it * 100f).roundToInt().coerceIn(0, 100) }
                        val cacheValue = when {
                            cacheTaskActive && cachePct != null -> stringResource(R.string.home_wing_cache_cleaning_pct, cachePct)
                            cacheTaskActive -> stringResource(R.string.home_wing_cache_cleaning)
                            storAvailStr != null -> stringResource(R.string.home_wing_cache_free, storAvailStr)
                            else -> stringResource(R.string.not_available_on_tv)
                        }

                        val appsValue = when {
                            activeAppsCount > 0 -> stringResource(R.string.home_wing_apps_running, activeAppsCount)
                            !hasUsageAccess && unstoppedAppsCount > 0 ->
                                stringResource(R.string.home_wing_apps_unstopped, unstoppedAppsCount)
                            !hasUsageAccess -> stringResource(R.string.home_wing_apps_needs_usage)
                            else -> stringResource(R.string.home_wing_apps_clear)
                        }

                        val hasAttention =
                            uiState.memoryPressure == PressureBand.CRITICAL ||
                                uiState.memoryPressure == PressureBand.ELEVATED ||
                                uiState.storagePressure == PressureBand.CRITICAL ||
                                thermalBand == ThermalStatusBand.SEVERE ||
                                thermalBand == ThermalStatusBand.CRITICAL
                        val scanValue = if (hasAttention) {
                            stringResource(R.string.home_wing_scan_needed)
                        } else {
                            stringResource(R.string.home_wing_scan_idle)
                        }

                        WingModuleBlade(
                            title = stringResource(R.string.home_wing_ram_title),
                            subtitle = ramValue,
                            iconRes = R.drawable.ic_wing_ram,
                            testTag = "home_wing_ram",
                            fanTiltZDeg = if (reduceMotion) 0f else 4.2f * dirSign,
                            xStagger = if (reduceMotion) 0.dp else 10.dp,
                            isRtl = isRtl,
                            largeText = largeText,
                            compactHeight = compactHeight,
                            isTaskActive = ramTaskActive,
                            taskProgress = ramTaskProgress,
                            onClick = onRamClear,
                        )
                        WingModuleBlade(
                            title = stringResource(R.string.home_wing_cache_title),
                            subtitle = cacheValue,
                            iconRes = R.drawable.ic_wing_cache,
                            testTag = "home_wing_cache",
                            fanTiltZDeg = if (reduceMotion) 0f else 1.4f * dirSign,
                            xStagger = 0.dp,
                            isRtl = isRtl,
                            largeText = largeText,
                            compactHeight = compactHeight,
                            isTaskActive = cacheTaskActive,
                            taskProgress = cacheTaskProgress,
                            onClick = onCacheClean,
                        )
                        WingModuleBlade(
                            title = stringResource(R.string.home_wing_apps_title),
                            subtitle = appsValue,
                            iconRes = R.drawable.ic_wing_signal,
                            testTag = "home_wing_apps",
                            fanTiltZDeg = if (reduceMotion) 0f else -1.4f * dirSign,
                            xStagger = 0.dp,
                            isRtl = isRtl,
                            largeText = largeText,
                            compactHeight = compactHeight,
                            onClick = onOpenActiveApps,
                        )
                        WingModuleBlade(
                            title = stringResource(R.string.home_wing_scan_title),
                            subtitle = scanValue,
                            iconRes = R.drawable.ic_wing_scan,
                            testTag = "home_wing_scan",
                            fanTiltZDeg = if (reduceMotion) 0f else -4.2f * dirSign,
                            xStagger = if (reduceMotion) 0.dp else 10.dp,
                            isRtl = isRtl,
                            largeText = largeText,
                            compactHeight = compactHeight,
                            onClick = onOpenDeepScan,
                        )
                    }

                    // CENTER LANE: Clear, Unobscured Gold Falcon Crest + TV RESCUE Logo
                    Box(
                        modifier = Modifier
                            .weight(0.88f)
                            .fillMaxHeight()
                            .zIndex(3f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_tv_rescue_logo_trans),
                            contentDescription = stringResource(R.string.brand_lockup_title),
                            modifier = Modifier
                                .testTag("home_center_logo")
                                .size(centerLogoMax),
                            contentScale = ContentScale.Fit,
                        )
                    }

                    // RIGHT LANE: Symmetrical Curved Action Card with Single Glowing Play Trigger
                    RightActionWingPanel(
                        isRtl = isRtl,
                        reduceMotion = reduceMotion,
                        compactHeight = compactHeight,
                        onStartRescue = { onStartRescue(uiState.selectedSymptom) },
                        playFocusRequester = playFocusRequester,
                        modifier = Modifier
                            .weight(1.06f)
                            .fillMaxHeight(0.82f),
                    )
                }
            }
        }

        // Unobtrusive Translucent Quick Tools Drawer
        if (showToolsMenu) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(18f)
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = { showToolsMenu = false })
                    },
            )
        }
        AnimatedVisibility(
            visible = showToolsMenu,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(top = 56.dp)
                .zIndex(20f),
        ) {
            QuickToolsOverlayPanel(
                firstItemFocusRequester = toolsFirstFocusRequester,
                onOpenDeepScan = {
                    showToolsMenu = false
                    onOpenDeepScan()
                },
                onOpenApps = {
                    showToolsMenu = false
                    onOpenApps()
                },
                onOpenStorage = {
                    showToolsMenu = false
                    onOpenCacheStorage()
                },
                onOpenNetwork = {
                    showToolsMenu = false
                    onOpenNetwork()
                },
                onOpenTweaks = {
                    showToolsMenu = false
                    onOpenTweaks()
                },
                onOpenBloatware = {
                    showToolsMenu = false
                    onOpenBloatware()
                },
                onOpenTierSetup = {
                    showToolsMenu = false
                    onOpenTierSetup()
                },
                onOpenRestart = {
                    showToolsMenu = false
                    onOpenRestartGuide()
                },
                onOpenHistory = {
                    showToolsMenu = false
                    onOpenHistory()
                },
                onToggleLanguage = {
                    showToolsMenu = false
                    onToggleLanguage()
                },
                onOpenSettings = {
                    showToolsMenu = false
                    onOpenSettings()
                },
            )
        }
    }
}

@Composable
private fun QuickToolsOverlayPanel(
    firstItemFocusRequester: FocusRequester,
    onOpenDeepScan: () -> Unit,
    onOpenApps: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenNetwork: () -> Unit,
    onOpenTweaks: () -> Unit,
    onOpenBloatware: () -> Unit,
    onOpenTierSetup: () -> Unit,
    onOpenRestart: () -> Unit,
    onOpenHistory: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    // Focus chaining for D-pad navigation through all quick-tool buttons
    val deepScanFocus = remember { FocusRequester() }
    val appsFocus = remember { FocusRequester() }
    val storageFocus = remember { FocusRequester() }
    val networkFocus = remember { FocusRequester() }
    val tweaksFocus = remember { FocusRequester() }
    val bloatwareFocus = remember { FocusRequester() }
    val tierSetupFocus = remember { FocusRequester() }
    val restartFocus = remember { FocusRequester() }
    val historyFocus = remember { FocusRequester() }

    Column(
        modifier = Modifier
            .width(468.dp)
            .heightIn(max = 468.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xF2151C25))
            .border(1.dp, TvRescueColors.brass.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.home_quick_tools_title),
            style = MaterialTheme.typography.labelMedium,
            color = TvRescueColors.brassHighlight,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TvSecondaryActionButton(
                label = stringResource(R.string.nav_deep_scan),
                icon = Icons.Rounded.HealthAndSafety,
                onClick = onOpenDeepScan,
                testTag = "nav_deep_scan",
                height = 48.dp,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(firstItemFocusRequester),
            )
            TvSecondaryActionButton(
                label = stringResource(R.string.nav_apps),
                icon = Icons.Rounded.Apps,
                onClick = onOpenApps,
                testTag = "nav_apps",
                height = 48.dp,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(appsFocus),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TvSecondaryActionButton(
                label = stringResource(R.string.nav_storage),
                icon = Icons.Rounded.Storage,
                onClick = onOpenStorage,
                testTag = "nav_storage",
                height = 48.dp,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(storageFocus),
            )
            TvSecondaryActionButton(
                label = stringResource(R.string.nav_network),
                icon = Icons.Rounded.NetworkCheck,
                onClick = onOpenNetwork,
                testTag = "nav_network",
                height = 48.dp,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(networkFocus),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TvSecondaryActionButton(
                label = stringResource(R.string.nav_tweaks),
                icon = Icons.Rounded.Tune,
                onClick = onOpenTweaks,
                testTag = "nav_tweaks",
                height = 48.dp,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(tweaksFocus),
            )
            TvSecondaryActionButton(
                label = stringResource(R.string.nav_bloatware),
                icon = Icons.Rounded.Block,
                onClick = onOpenBloatware,
                testTag = "nav_bloatware",
                height = 48.dp,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(bloatwareFocus),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TvSecondaryActionButton(
                label = stringResource(R.string.nav_tier_setup),
                icon = Icons.Rounded.Shield,
                onClick = onOpenTierSetup,
                testTag = "nav_tier_setup",
                height = 48.dp,
                accentColor = TvRescueColors.brassHighlight,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(tierSetupFocus),
            )
            TvSecondaryActionButton(
                label = stringResource(R.string.nav_restart),
                icon = Icons.Rounded.RestartAlt,
                onClick = onOpenRestart,
                testTag = "nav_restart",
                height = 48.dp,
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(restartFocus),
            )
        }
        TvSecondaryActionButton(
            label = stringResource(R.string.nav_history),
            icon = Icons.Rounded.History,
            onClick = onOpenHistory,
            testTag = "nav_history",
            height = 48.dp,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(historyFocus),
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp)
                .height(1.dp)
                .background(TvRescueColors.line),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TvSecondaryActionButton(
                label = stringResource(R.string.lang_quick_toggle_label),
                icon = Icons.Rounded.Translate,
                onClick = onToggleLanguage,
                testTag = "language_quick_toggle",
                height = 48.dp,
                accentColor = TvRescueColors.brassHighlight,
                modifier = Modifier.weight(1f),
            )
            TvSecondaryActionButton(
                label = stringResource(R.string.nav_settings),
                icon = Icons.Rounded.Settings,
                onClick = onOpenSettings,
                testTag = "nav_settings",
                height = 48.dp,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun WingModuleBlade(
    title: String,
    subtitle: String,
    @DrawableRes iconRes: Int,
    testTag: String,
    fanTiltZDeg: Float,
    xStagger: Dp,
    isRtl: Boolean,
    largeText: Boolean,
    compactHeight: Boolean,
    isTaskActive: Boolean = false,
    taskProgress: Float? = null,
    onClick: () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val focused by interactionSource.collectIsFocusedAsState()
    val active = focused || hovered || isTaskActive

    val smoothProgress by animateFloatAsState(
        targetValue = (taskProgress ?: 0.38f).coerceIn(0.05f, 1f),
        animationSpec = tween(durationMillis = if (reduceMotion) 60 else 220),
        label = "wingTaskProgress",
    )

    val sweepRotation: Float
    val pulseAlpha: Float
    if (isTaskActive && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "wingProgressAnim")
        val rot by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "wingSweepRot",
        )
        val alpha by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 0.94f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "wingPulseAlpha",
        )
        sweepRotation = rot
        pulseAlpha = alpha
    } else {
        sweepRotation = -90f
        pulseAlpha = 0.78f
    }

    val progressSemanticsLabel = stringResource(R.string.home_wing_progress_semantics, title)

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = if (compactHeight) 54.dp else 62.dp)
            .offset(x = xStagger)
            .graphicsLayer {
                rotationZ = fanTiltZDeg
                transformOrigin = TransformOrigin(if (isRtl) 1f else 0f, 0.5f)
            }
            .testTag(testTag)
            .hoverable(interactionSource = interactionSource)
            .tvPointerClick(onClick = onClick),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(14.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = Color.Transparent,
            contentColor = TvRescueColors.text,
            focusedContainerColor = Color.Transparent,
            focusedContentColor = TvRescueColors.text,
            pressedContainerColor = Color.Transparent,
            pressedContentColor = TvRescueColors.text,
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (reduceMotion) 1f else 1.03f,
            pressedScale = if (reduceMotion) 1f else 0.98f,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    width = if (isTaskActive) 1.dp else 0.dp,
                    color = if (isTaskActive) TvRescueColors.brassHighlight.copy(alpha = 0.52f) else Color.Transparent,
                )
            ),
            focusedBorder = Border(BorderStroke(2.5.dp, TvRescueColors.brassHighlight)),
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow(
                elevationColor = if (isTaskActive) TvRescueColors.brass.copy(alpha = 0.36f) else Color.Black.copy(alpha = 0.45f),
                elevation = if (isTaskActive) 14.dp else 10.dp,
            ),
            focusedGlow = Glow(elevationColor = TvRescueColors.brass.copy(alpha = 0.45f), elevation = 16.dp),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val w = size.width
                    val h = size.height
                    val radius = 14.dp.toPx()
                    val glassPath = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = 0f,
                                right = w,
                                bottom = h,
                                cornerRadius = CornerRadius(radius, radius),
                            )
                        )
                    }

                    val baseAlpha = if (active) 0.95f else 0.88f
                    val outerColor = if (active) Color(0xFF283442) else Color(0xFF1D2531)
                    val midColor = if (active) Color(0xFF1C2430) else Color(0xFF141B23)
                    val innerFade = if (active) Color(0x6610151C) else Color(0x280A0E14)
                    val glassBrush = if (!isRtl) {
                        Brush.horizontalGradient(
                            0.0f to outerColor.copy(alpha = baseAlpha),
                            0.55f to midColor.copy(alpha = 0.80f),
                            0.88f to Color(0x4410151D),
                            1.0f to innerFade,
                        )
                    } else {
                        Brush.horizontalGradient(
                            0.0f to innerFade,
                            0.12f to Color(0x4410151D),
                            0.45f to midColor.copy(alpha = 0.80f),
                            1.0f to outerColor.copy(alpha = baseAlpha),
                        )
                    }
                    drawPath(path = glassPath, brush = glassBrush)

                    val rimBrush = if (!isRtl) {
                        Brush.horizontalGradient(
                            0.0f to if (isTaskActive) Color(0x9EF3D285) else Color(0x7099A8BA),
                            0.65f to if (isTaskActive) Color(0x52C9A45C) else Color(0x33586574),
                            0.95f to Color.Transparent,
                        )
                    } else {
                        Brush.horizontalGradient(
                            0.05f to Color.Transparent,
                            0.35f to if (isTaskActive) Color(0x52C9A45C) else Color(0x33586574),
                            1.0f to if (isTaskActive) Color(0x9EF3D285) else Color(0x7099A8BA),
                        )
                    }
                    drawPath(
                        path = glassPath,
                        brush = rimBrush,
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    val specStart = if (!isRtl) radius * 0.4f else w * 0.14f
                    val specEnd = if (!isRtl) w * 0.86f else w - radius * 0.4f
                    drawLine(
                        brush = Brush.horizontalGradient(
                            colors = if (!isRtl) {
                                listOf(
                                    Color(0xD6FFFFFF),
                                    Color(0x66DCE5F0),
                                    Color(0x00FFFFFF),
                                )
                            } else {
                                listOf(
                                    Color(0x00FFFFFF),
                                    Color(0x66DCE5F0),
                                    Color(0xD6FFFFFF),
                                )
                            },
                            startX = specStart,
                            endX = specEnd,
                        ),
                        start = Offset(specStart, 1.dp.toPx()),
                        end = Offset(specEnd, 1.dp.toPx()),
                        strokeWidth = 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )

                    // Subtle bottom hairline frosted-gold progress track while task runs
                    if (isTaskActive) {
                        val trackStartX = if (!isRtl) 16.dp.toPx() else w * 0.18f
                        val trackEndX = if (!isRtl) w * 0.82f else w - 16.dp.toPx()
                        val trackY = h - 2.5.dp.toPx()
                        drawLine(
                            color = Color(0x2DF3D285),
                            start = Offset(trackStartX, trackY),
                            end = Offset(trackEndX, trackY),
                            strokeWidth = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        val span = (trackEndX - trackStartX).coerceAtLeast(1f)
                        val fillEndX = if (!isRtl) {
                            trackStartX + (span * smoothProgress)
                        } else {
                            trackEndX - (span * smoothProgress)
                        }
                        val fillStartX = if (!isRtl) trackStartX else trackEndX
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = if (!isRtl) {
                                    listOf(
                                        Color(0xB8C9A45C),
                                        Color(0xFFF3D285),
                                        Color(0xFFFFF4D2),
                                    )
                                } else {
                                    listOf(
                                        Color(0xFFFFF4D2),
                                        Color(0xFFF3D285),
                                        Color(0xB8C9A45C),
                                    )
                                },
                                startX = minOf(fillStartX, fillEndX),
                                endX = maxOf(fillStartX, fillEndX).coerceAtLeast(minOf(fillStartX, fillEndX) + 1f),
                            ),
                            start = Offset(fillStartX, trackY),
                            end = Offset(fillEndX, trackY),
                            strokeWidth = 2.2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawCircle(
                            color = Color(0xFFFFF6DA).copy(alpha = pulseAlpha),
                            radius = 2.6.dp.toPx(),
                            center = Offset(fillEndX, trackY),
                        )
                    }
                }
                .padding(
                    horizontal = 16.dp,
                    vertical = if (compactHeight) 8.dp else 10.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier.size(if (compactHeight) 36.dp else 40.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isTaskActive) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val ringRadius = size.minDimension * 0.48f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0x45F3D285).copy(alpha = pulseAlpha * 0.45f),
                                    Color.Transparent,
                                )
                            ),
                            radius = ringRadius * 1.15f,
                        )
                        drawCircle(
                            color = Color(0x33F3D285),
                            radius = ringRadius,
                            style = Stroke(width = 1.4.dp.toPx()),
                        )
                        drawArc(
                            color = Color(0xFFF6DF9E).copy(alpha = pulseAlpha),
                            startAngle = sweepRotation - 90f,
                            sweepAngle = if (taskProgress != null && reduceMotion) smoothProgress * 360f else 115f,
                            useCenter = false,
                            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
                Image(
                    painter = painterResource(id = iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(if (compactHeight) 30.dp else 34.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = if (largeText) 15.sp else 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                    letterSpacing = 0.7.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = if (largeText) 13.sp else 12.sp,
                    color = if (isTaskActive) TvRescueColors.brassHighlight else Color(0xFFB5BFC9),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isTaskActive) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .testTag("${testTag}_progress")
                        .semantics {
                            contentDescription = progressSemanticsLabel
                            progressBarRangeInfo = if (taskProgress != null) {
                                ProgressBarRangeInfo(smoothProgress, 0f..1f)
                            } else {
                                ProgressBarRangeInfo.Indeterminate
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            color = Color(0x3AF3D285),
                            style = Stroke(width = 2.dp.toPx()),
                        )
                        drawArc(
                            color = Color(0xFFF6E0A2),
                            startAngle = if (taskProgress != null) -90f else sweepRotation - 90f,
                            sweepAngle = if (taskProgress != null) (smoothProgress * 360f).coerceAtLeast(28f) else 120f,
                            useCenter = false,
                            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
                        )
                        drawCircle(
                            color = Color(0xFFFFF4D2).copy(alpha = pulseAlpha),
                            radius = 2.4.dp.toPx(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RightActionWingPanel(
    isRtl: Boolean,
    reduceMotion: Boolean,
    compactHeight: Boolean,
    onStartRescue: () -> Unit,
    playFocusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .drawBehind {
                val w = size.width
                val h = size.height
                val innerInsetY = h * 0.08f
                val corner = 20.dp.toPx()

                // Curved perspective glass card balanced symmetrically against the left fanned wing stack
                val wingPath = Path().apply {
                    if (!isRtl) {
                        moveTo(corner, innerInsetY)
                        lineTo(w - corner, 0f)
                        quadraticTo(w, 0f, w, corner)
                        lineTo(w, h - corner)
                        quadraticTo(w, h, w - corner, h)
                        lineTo(corner, h - innerInsetY)
                        quadraticTo(0f, h - innerInsetY, 0f, h - innerInsetY - corner)
                        lineTo(0f, innerInsetY + corner)
                        quadraticTo(0f, innerInsetY, corner, innerInsetY)
                        close()
                    } else {
                        moveTo(corner, 0f)
                        lineTo(w - corner, innerInsetY)
                        quadraticTo(w, innerInsetY, w, innerInsetY + corner)
                        lineTo(w, h - innerInsetY - corner)
                        quadraticTo(w, h - innerInsetY, w - corner, h - innerInsetY)
                        lineTo(corner, h)
                        quadraticTo(0f, h, 0f, h - corner)
                        lineTo(0f, corner)
                        quadraticTo(0f, 0f, corner, 0f)
                        close()
                    }
                }

                drawPath(
                    path = wingPath,
                    brush = Brush.horizontalGradient(
                        colors = if (!isRtl) {
                            listOf(
                                Color(0x64121922),
                                Color(0xCC171F2A),
                                Color(0xEE1E2734),
                            )
                        } else {
                            listOf(
                                Color(0xEE1E2734),
                                Color(0xCC171F2A),
                                Color(0x64121922),
                            )
                        }
                    ),
                )

                drawPath(
                    path = wingPath,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0x468695A8),
                            Color(0x66C9A45C),
                            Color(0x909BA9B8),
                        ),
                        start = Offset.Zero,
                        end = Offset(w, h),
                    ),
                    style = Stroke(width = 1.2.dp.toPx()),
                )

                val topLeftY = if (!isRtl) innerInsetY else 0f
                val topRightY = if (!isRtl) 0f else innerInsetY
                drawLine(
                    brush = Brush.horizontalGradient(
                        0.0f to Color(0x18FFFFFF),
                        0.45f to Color(0xE8FFFFFF),
                        0.72f to Color(0xB8FFF3D2),
                        1.0f to Color(0x33FFFFFF),
                    ),
                    start = Offset(corner, topLeftY + 1.dp.toPx()),
                    end = Offset(w - corner, topRightY + 1.dp.toPx()),
                    strokeWidth = 2.0.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            .padding(horizontal = 24.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compactHeight) 14.dp else 18.dp, Alignment.CenterVertically),
        ) {
            // Single Luminous Neon-Gold Glowing Play Orb (primary rescue trigger)
            val orbSize = if (compactHeight) 96.dp else 112.dp
            val orbInteraction = remember { MutableInteractionSource() }
            val orbHovered by orbInteraction.collectIsHoveredAsState()

            Surface(
                onClick = onStartRescue,
                interactionSource = orbInteraction,
                modifier = Modifier
                    .focusRequester(playFocusRequester)
                    .size(orbSize)
                    .testTag("home_play_orb_button")
                    .hoverable(interactionSource = orbInteraction)
                    .tvPointerClick(onClick = onStartRescue),
                shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
                colors = ClickableSurfaceDefaults.colors(
                    containerColor = if (orbHovered) Color(0xFF282217) else Color(0xFF1A1712),
                    contentColor = Color(0xFFFFF5D4),
                    focusedContainerColor = Color(0xFF2F271A),
                    focusedContentColor = Color.White,
                ),
                scale = ClickableSurfaceDefaults.scale(
                    focusedScale = if (reduceMotion) 1f else 1.06f,
                    pressedScale = if (reduceMotion) 1f else 0.96f,
                ),
                border = ClickableSurfaceDefaults.border(
                    border = Border(BorderStroke(2.5.dp, Color(0xFFF5DF9E))),
                    focusedBorder = Border(BorderStroke(3.8.dp, Color(0xFFFFF7D8))),
                ),
                glow = ClickableSurfaceDefaults.glow(
                    glow = Glow(elevationColor = Color(0xB4EBC875), elevation = 24.dp),
                    focusedGlow = Glow(elevationColor = Color(0xF5F6E1A4), elevation = 30.dp),
                ),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color(0x6AF7DF9C),
                                    Color(0x2EC9A45C),
                                    Color.Transparent,
                                )
                            ),
                            radius = size.minDimension * 0.49f,
                        )
                        drawCircle(
                            color = Color(0xE0F9E8B2),
                            radius = size.minDimension * 0.37f,
                            style = Stroke(width = 2.dp.toPx()),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.home_start_rescue_title),
                        tint = Color(0xFFFFF7DE),
                        modifier = Modifier.size(if (compactHeight) 42.dp else 48.dp),
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_start_rescue_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = if (compactHeight) 17.sp else 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = 1.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.home_start_rescue_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    fontSize = if (compactHeight) 12.5.sp else 13.5.sp,
                    color = Color(0xFFD2DAE3),
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 260.dp),
                )
            }
        }
    }
}

@Composable
fun formatRatioOrUnavailable(avail: Long?, total: Long?): String {
    if (avail == null || total == null || total <= 0L) {
        return stringResource(R.string.not_available_on_tv)
    }
    return stringResource(
        R.string.health_headroom_format,
        HeadroomAnalyzer.formatBytes(avail),
        HeadroomAnalyzer.formatBytes(total),
    )
}

fun computeUsedOrFreeRatio(avail: Long?, total: Long?): Float {
    if (avail == null || total == null || total <= 0L) return 0f
    return (avail.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}

fun pressureColor(band: PressureBand): Color = when (band) {
    PressureBand.HEALTHY -> TvRescueColors.healthyMint
    PressureBand.ELEVATED -> TvRescueColors.attentionAmber
    PressureBand.CRITICAL -> TvRescueColors.recoveryCoral
    PressureBand.UNAVAILABLE -> TvRescueColors.muted
}

fun pressureIcon(band: PressureBand): ImageVector = when (band) {
    PressureBand.HEALTHY -> Icons.Rounded.CheckCircle
    PressureBand.ELEVATED -> Icons.Rounded.WarningAmber
    PressureBand.CRITICAL -> Icons.Rounded.ErrorOutline
    PressureBand.UNAVAILABLE -> Icons.Rounded.Block
}

@Composable
fun pressureLabel(band: PressureBand): String = when (band) {
    PressureBand.HEALTHY -> stringResource(R.string.pressure_healthy)
    PressureBand.ELEVATED -> stringResource(R.string.pressure_elevated)
    PressureBand.CRITICAL -> stringResource(R.string.pressure_critical)
    PressureBand.UNAVAILABLE -> stringResource(R.string.pressure_unavailable)
}

fun thermalColor(band: ThermalStatusBand): Color = when (band) {
    ThermalStatusBand.COOL -> TvRescueColors.healthyMint
    ThermalStatusBand.LIGHT -> TvRescueColors.brassHighlight
    ThermalStatusBand.MODERATE -> TvRescueColors.attentionAmber
    ThermalStatusBand.SEVERE, ThermalStatusBand.CRITICAL -> TvRescueColors.recoveryCoral
    ThermalStatusBand.UNAVAILABLE -> TvRescueColors.muted
}

@Composable
fun thermalLabel(band: ThermalStatusBand): String = when (band) {
    ThermalStatusBand.COOL -> stringResource(R.string.thermal_cool)
    ThermalStatusBand.LIGHT -> stringResource(R.string.thermal_light)
    ThermalStatusBand.MODERATE -> stringResource(R.string.thermal_moderate)
    ThermalStatusBand.SEVERE -> stringResource(R.string.thermal_severe)
    ThermalStatusBand.CRITICAL -> stringResource(R.string.thermal_critical)
    ThermalStatusBand.UNAVAILABLE -> stringResource(R.string.thermal_unavailable)
}

@Composable
fun capabilityLabel(mode: CapabilityMode?): String = when (mode) {
    CapabilityMode.SYSTEM_STORAGE_AVAILABLE -> stringResource(R.string.cap_system_storage)
    CapabilityMode.MANAGED_DEVICE -> stringResource(R.string.cap_managed_device)
    CapabilityMode.STANDARD_TV, null -> stringResource(R.string.cap_standard_tv)
}
