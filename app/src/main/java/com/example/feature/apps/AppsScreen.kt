package com.example.feature.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.SettingsApplications
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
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
import com.example.design.GuidedCloseQueueCard
import com.example.design.TelemetryMonoFontFamily
import com.example.design.TvFeedbackBanner
import com.example.design.TvFocusableCard
import com.example.design.TvPrimaryActionButton
import com.example.design.TvRescueColors
import com.example.design.TvSecondaryActionButton
import com.example.design.TvStaticPanel
import com.example.design.TvStatusPill
import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.model.AppActivityStatus
import com.example.domain.model.AppCandidate
import com.example.domain.model.AppCategory
import com.example.domain.model.AppFilter
import com.example.domain.model.HandoffType
import com.example.domain.model.RescueUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppsScreen(
    uiState: RescueUiState,
    onSelectFilter: (AppFilter) -> Unit,
    onSelectApp: (AppCandidate) -> Unit,
    onOpenAppControls: (String) -> Unit,
    onOpenAllAppsSettings: () -> Unit,
    onCloseBackgroundAppsNow: () -> Unit = {},
    onStartCloseAppsQueue: () -> Unit = {},
    onLaunchCurrentQueueApp: () -> Unit = {},
    onSkipCurrentQueueApp: () -> Unit = {},
    onFinishCloseAppsQueue: () -> Unit = {},
    onRefreshTelemetry: () -> Unit,
    onDismissFeedback: () -> Unit,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onGrantUsageAccess: () -> Unit = {},
    onToggleAppProtected: (AppCandidate) -> Unit = {},
    onForceStopAppTier1: (String) -> Unit = {},
    onRestrictBackgroundTier1: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val hasUsageStatsAccess = uiState.permissionsStatus.hasUsageStatsAccess
    val filteredApps = remember(uiState.candidateApps, uiState.appFilter, hasUsageStatsAccess) {
        when (uiState.appFilter) {
            AppFilter.ALL -> uiState.candidateApps
            AppFilter.ACTIVE -> {
                val liveActive = uiState.candidateApps.filter { it.isLikelyActive }
                if (liveActive.isNotEmpty() || hasUsageStatsAccess) {
                    liveActive
                } else {
                    uiState.candidateApps.filter { it.isNotForceStopped }
                }
            }
            AppFilter.STREAMING -> uiState.candidateApps.filter { it.category == AppCategory.STREAMING }
            AppFilter.GAMES -> uiState.candidateApps.filter { it.category == AppCategory.GAME }
            AppFilter.RECENTLY_UPDATED -> uiState.candidateApps.sortedByDescending { it.lastUpdateTimeMillis }
        }
    }

    val initialFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { initialFocusRequester.requestFocus() }
    }

    val activeApp = uiState.selectedApp?.takeIf { sel ->
        filteredApps.any { it.packageName == sel.packageName }
    } ?: filteredApps.firstOrNull()

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (uiState.feedbackMessageRes != null) {
            TvFeedbackBanner(
                messageRes = uiState.feedbackMessageRes,
                onDismiss = onDismissFeedback,
            )
        }

        // Clean Header: Title + Direct Top Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 16.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.apps_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.apps_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvRescueColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!uiState.closeAppsQueue.isActive) {
                val queueCount = if (uiState.activeUserAppsCount > 0) {
                    uiState.activeUserAppsCount
                } else if (!hasUsageStatsAccess) {
                    uiState.unstoppedUserAppsCount
                } else {
                    0
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TvPrimaryActionButton(
                        label = stringResource(R.string.apps_close_bg_now),
                        icon = Icons.Rounded.PowerSettingsNew,
                        onClick = onCloseBackgroundAppsNow,
                        testTag = "apps_close_bg_now_button",
                        height = 48.dp,
                    )
                    if (queueCount > 0) {
                        TvSecondaryActionButton(
                            label = stringResource(R.string.force_stop_remaining_cta, queueCount),
                            icon = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            onClick = onStartCloseAppsQueue,
                            testTag = "apps_start_close_queue_button",
                            height = 48.dp,
                            accentColor = TvRescueColors.attentionAmber,
                        )
                    }
                }
            }
        }

        // Compact Category Filter Chips
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(AppFilter.entries) { filter ->
                val selected = uiState.appFilter == filter
                TvSecondaryActionButton(
                    label = filterLabel(filter),
                    icon = if (selected) Icons.Rounded.Check else null,
                    onClick = { onSelectFilter(filter) },
                    testTag = "app_filter_${filter.name.lowercase()}",
                    height = 48.dp,
                    accentColor = if (selected) TvRescueColors.brassHighlight else TvRescueColors.brass,
                    selected = selected,
                    modifier = if (filter == AppFilter.ALL) {
                        Modifier.focusRequester(initialFocusRequester)
                    } else {
                        Modifier
                    },
                )
            }
        }

        // Compact Usage Access Strip (only when Active filter is selected without permission)
        if (uiState.appFilter == AppFilter.ACTIVE && !uiState.permissionsStatus.hasUsageStatsAccess) {
            TvStaticPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apps_usage_access_banner"),
                accentBorder = TvRescueColors.supportBlue.copy(alpha = 0.55f),
                backgroundColor = TvRescueColors.panelRaised,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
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
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.apps_usage_access_banner_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = TvRescueColors.supportBlue,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = stringResource(R.string.apps_usage_access_banner_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvRescueColors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    TvSecondaryActionButton(
                        label = stringResource(R.string.apps_usage_access_cta),
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = onGrantUsageAccess,
                        testTag = "apps_grant_usage_access_button",
                        height = 48.dp,
                        accentColor = TvRescueColors.supportBlue,
                    )
                }
            }
        }

        // Main Split Layout: Modern Multi-Column App Grid (Left) + Direct Action Pane (Right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Left: Multi-Column App Grid
            if (filteredApps.isEmpty()) {
                TvStaticPanel(
                    modifier = Modifier
                        .weight(1.32f)
                        .fillMaxHeight(),
                    backgroundColor = TvRescueColors.panel,
                    contentPadding = PaddingValues(24.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(TvRescueColors.panelRaised),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = null,
                                tint = TvRescueColors.brassHighlight,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(
                                if (uiState.appFilter == AppFilter.ACTIVE) R.string.apps_empty_active_title else R.string.apps_empty_title
                            ),
                            style = MaterialTheme.typography.titleLarge,
                            color = TvRescueColors.text,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                if (uiState.appFilter == AppFilter.ACTIVE) R.string.apps_empty_active_body else R.string.apps_empty_body
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvRescueColors.muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 420.dp),
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (uiState.appFilter != AppFilter.ALL) {
                                TvPrimaryActionButton(
                                    label = stringResource(R.string.apps_show_all_cta),
                                    icon = Icons.Rounded.Apps,
                                    onClick = { onSelectFilter(AppFilter.ALL) },
                                    testTag = "apps_show_all_filter_button",
                                    height = 48.dp,
                                )
                            }
                            if (uiState.permissionsStatus.canOpenAllAppsSettings) {
                                TvSecondaryActionButton(
                                    label = stringResource(R.string.open_all_apps_settings),
                                    icon = Icons.Rounded.SettingsApplications,
                                    onClick = onOpenAllAppsSettings,
                                    testTag = "open_all_apps_empty_button",
                                    height = 48.dp,
                                )
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 250.dp),
                    modifier = Modifier
                        .weight(1.32f)
                        .fillMaxHeight()
                        .testTag("apps_candidate_list"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    items(filteredApps, key = { it.packageName }) { app ->
                        val isSelected = activeApp?.packageName == app.packageName
                        AppCandidateTile(
                            app = app,
                            selected = isSelected,
                            loadAppIcon = loadAppIcon,
                            onClick = { onSelectApp(app) },
                        )
                    }
                }
            }

            // Right: Guided Close Queue OR Minimal Direct Action Panel
            if (uiState.closeAppsQueue.isActive) {
                Column(
                    modifier = Modifier
                        .weight(0.88f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) {
                    GuidedCloseQueueCard(
                        queueState = uiState.closeAppsQueue,
                        onLaunchCurrentApp = onLaunchCurrentQueueApp,
                        onSkipCurrentApp = onSkipCurrentQueueApp,
                        onFinishQueue = onFinishCloseAppsQueue,
                    )
                }
            } else {
                TvStaticPanel(
                    modifier = Modifier
                        .weight(0.88f)
                        .fillMaxHeight(),
                    accentBorder = TvRescueColors.brass.copy(alpha = 0.35f),
                    backgroundColor = TvRescueColors.panel,
                    contentPadding = PaddingValues(18.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (activeApp != null) {
                            val activeIcon by produceState<ImageBitmap?>(initialValue = null, key1 = activeApp.packageName) {
                                value = loadAppIcon(activeApp.packageName)
                            }
                            val (statusLabel, statusAccent) = statusPillSpec(activeApp)

                            // Selected App Identity Header
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(TvRescueColors.panelRaised),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (activeIcon != null) {
                                        Image(
                                            bitmap = activeIcon!!,
                                            contentDescription = activeApp.label,
                                            modifier = Modifier.size(38.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Rounded.Apps,
                                            contentDescription = activeApp.label,
                                            tint = TvRescueColors.brassHighlight,
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = activeApp.label,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = TvRescueColors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        TvStatusPill(
                                            label = statusLabel,
                                            accentColor = statusAccent,
                                        )
                                        if (activeApp.isProtected) {
                                            TvStatusPill(
                                                label = activeApp.protectedReasonRes?.let { stringResource(it) }
                                                    ?: stringResource(R.string.apps_protected_badge),
                                                accentColor = TvRescueColors.healthyMint,
                                                leadingIcon = Icons.Rounded.Lock,
                                            )
                                        }
                                    }
                                }
                            }

                            // Compact Metric Chips (only populated metrics shown, no wall of text)
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (activeApp.pssBytes != null && activeApp.pssBytes > 0L) {
                                    TvStatusPill(
                                        label = "RAM ${HeadroomAnalyzer.formatBytes(activeApp.pssBytes)}",
                                        accentColor = TvRescueColors.healthyMint,
                                    )
                                }
                                if (activeApp.cacheBytes != null) {
                                    TvStatusPill(
                                        label = stringResource(
                                            R.string.apps_cache_data_format,
                                            HeadroomAnalyzer.formatBytes(activeApp.cacheBytes),
                                            HeadroomAnalyzer.formatBytes(activeApp.dataBytes ?: 0L),
                                        ),
                                        accentColor = TvRescueColors.brassHighlight,
                                    )
                                } else if (activeApp.apkFootprintBytes > 0L) {
                                    TvStatusPill(
                                        label = stringResource(
                                            R.string.app_footprint_format,
                                            HeadroomAnalyzer.formatBytes(activeApp.apkFootprintBytes),
                                        ),
                                        accentColor = TvRescueColors.muted,
                                    )
                                }
                                if (activeApp.foregroundTimeTodayMillis >= 60_000L) {
                                    TvStatusPill(
                                        label = stringResource(
                                            R.string.apps_usage_today_format,
                                            HeadroomAnalyzer.formatUptime(activeApp.foregroundTimeTodayMillis) ?: "0m",
                                        ),
                                        accentColor = TvRescueColors.supportBlue,
                                    )
                                }
                            }

                            // Concise 1-line guidance
                            Text(
                                text = stringResource(R.string.app_pre_handoff_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvRescueColors.muted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.apps_empty_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = TvRescueColors.text,
                            )
                        }

                        // Compact Delta Strip when returning from Android App Settings
                        val delta = uiState.latestDelta
                        if (delta != null &&
                            (delta.visitedHandoff == HandoffType.APP_CONTROLS ||
                                delta.visitedHandoff == HandoffType.CLOSE_QUEUE_APP ||
                                delta.visitedHandoff == HandoffType.ALL_APPS_SETTINGS)
                        ) {
                            val deltaFormatted = delta.memoryDeltaBytes?.let(HeadroomAnalyzer::formatSignedDeltaBytes)
                                ?: stringResource(R.string.not_available_on_tv)
                            TvStatusPill(
                                label = stringResource(R.string.delta_memory_change, deltaFormatted),
                                accentColor = TvRescueColors.healthyMint,
                            )
                        }

                        Spacer(modifier = Modifier.weight(1f, fill = false))

                        // Direct-to-Task Controls
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (activeApp != null) {
                                if (uiState.modules.shellStatus.hasPrivilegedShell && !activeApp.isProtected) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        TvPrimaryActionButton(
                                            label = stringResource(R.string.apps_tier1_forcestop_cta),
                                            icon = Icons.Rounded.StopCircle,
                                            onClick = { onForceStopAppTier1(activeApp.packageName) },
                                            testTag = "apps_tier1_forcestop_button",
                                            height = 50.dp,
                                            modifier = Modifier.weight(1f),
                                        )
                                        TvSecondaryActionButton(
                                            label = stringResource(R.string.apps_tier1_restrict_cta),
                                            icon = Icons.Rounded.Block,
                                            onClick = { onRestrictBackgroundTier1(activeApp.packageName) },
                                            testTag = "apps_tier1_restrict_button",
                                            height = 50.dp,
                                            accentColor = TvRescueColors.attentionAmber,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }

                                TvPrimaryActionButton(
                                    label = stringResource(R.string.continue_to_android),
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    onClick = { onOpenAppControls(activeApp.packageName) },
                                    testTag = "open_app_controls_button",
                                    height = 52.dp,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            val protectableApp = activeApp?.takeIf { !it.isImmutableCore }
                            val showAllApps = uiState.permissionsStatus.canOpenAllAppsSettings
                            if (protectableApp != null || showAllApps) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    if (protectableApp != null) {
                                        TvSecondaryActionButton(
                                            label = stringResource(
                                                if (protectableApp.isProtected) R.string.apps_unprotect_cta else R.string.apps_protect_cta
                                            ),
                                            icon = if (protectableApp.isProtected) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                            onClick = { onToggleAppProtected(protectableApp) },
                                            testTag = "apps_toggle_protect_button",
                                            height = 48.dp,
                                            accentColor = if (protectableApp.isProtected) TvRescueColors.healthyMint else TvRescueColors.brassHighlight,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                    if (showAllApps) {
                                        TvSecondaryActionButton(
                                            label = stringResource(R.string.open_all_apps_settings),
                                            icon = Icons.Rounded.SettingsApplications,
                                            onClick = onOpenAllAppsSettings,
                                            testTag = "open_all_apps_button",
                                            height = 48.dp,
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppCandidateTile(
    app: AppCandidate,
    selected: Boolean,
    loadAppIcon: suspend (String) -> ImageBitmap?,
    onClick: () -> Unit,
) {
    val iconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = app.packageName) {
        value = loadAppIcon(app.packageName)
    }
    val (statusLabel, statusAccent) = statusPillSpec(app)

    TvFocusableCard(
        onClick = onClick,
        testTag = "app_candidate_${app.packageName}",
        selected = selected,
        contentPadding = PaddingValues(14.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(TvRescueColors.panelSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    if (iconBitmap != null) {
                        Image(
                            bitmap = iconBitmap!!,
                            contentDescription = app.label,
                            modifier = Modifier.size(34.dp),
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = app.label,
                            tint = TvRescueColors.brass,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (app.isProtected) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = stringResource(R.string.apps_protected_badge),
                            tint = TvRescueColors.healthyMint,
                            modifier = Modifier
                                .size(16.dp)
                                .testTag("app_protected_badge_${app.packageName}"),
                        )
                    }
                    TvStatusPill(
                        label = statusLabel,
                        accentColor = statusAccent,
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TvRescueColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val primaryMetric = when {
                    app.pssBytes != null && app.pssBytes > 0L ->
                        "RAM ${HeadroomAnalyzer.formatBytes(app.pssBytes)}"
                    app.cacheBytes != null ->
                        stringResource(
                            R.string.apps_cache_data_format,
                            HeadroomAnalyzer.formatBytes(app.cacheBytes),
                            HeadroomAnalyzer.formatBytes(app.dataBytes ?: 0L),
                        )
                    app.apkFootprintBytes > 0L ->
                        HeadroomAnalyzer.formatBytes(app.apkFootprintBytes)
                    else -> categoryLabel(app.category)
                }
                Text(
                    text = primaryMetric,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = TelemetryMonoFontFamily,
                    color = TvRescueColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun statusPillSpec(app: AppCandidate) = when (app.activityStatus) {
    AppActivityStatus.LIVE_PROCESS ->
        stringResource(R.string.apps_status_live) to TvRescueColors.recoveryCoral
    AppActivityStatus.USAGE_ACTIVE ->
        stringResource(R.string.apps_status_usage_active) to TvRescueColors.attentionAmber
    AppActivityStatus.USAGE_RECENT ->
        stringResource(R.string.apps_status_recent) to TvRescueColors.supportBlue
    AppActivityStatus.UNSTOPPED ->
        stringResource(R.string.apps_status_unstopped) to TvRescueColors.brassHighlight
    AppActivityStatus.FORCE_STOPPED ->
        stringResource(R.string.apps_status_force_stopped) to TvRescueColors.healthyMint
}

@Composable
private fun filterLabel(filter: AppFilter): String = when (filter) {
    AppFilter.ALL -> stringResource(R.string.filter_all_apps)
    AppFilter.ACTIVE -> stringResource(R.string.filter_active_apps)
    AppFilter.STREAMING -> stringResource(R.string.filter_streaming)
    AppFilter.GAMES -> stringResource(R.string.filter_games)
    AppFilter.RECENTLY_UPDATED -> stringResource(R.string.filter_recent)
}

@Composable
private fun categoryLabel(category: AppCategory): String = when (category) {
    AppCategory.STREAMING -> stringResource(R.string.filter_streaming)
    AppCategory.GAME -> stringResource(R.string.filter_games)
    AppCategory.UTILITY -> "TV"
}
