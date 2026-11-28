package com.example.feature.storage

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.domain.model.HandoffType
import com.example.domain.model.RescueUiState
import com.example.feature.home.computeUsedOrFreeRatio
import com.example.feature.home.formatRatioOrUnavailable
import com.example.feature.home.pressureColor
import com.example.feature.home.pressureLabel

@Composable
fun StorageScreen(
    uiState: RescueUiState,
    onCleanOwnCache: () -> Unit,
    onOpenSystemCleanup: () -> Unit,
    onOpenManageStorage: () -> Unit,
    onRefreshTelemetry: () -> Unit,
    onDismissFeedback: () -> Unit,
    onPickSafFolder: () -> Unit = {},
    onDeleteSafJunk: () -> Unit = {},
    onUninstallPackage: (String) -> Unit = {},
    onTrimCachesTier1: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val snapshot = uiState.snapshot
    val modules = uiState.modules
    val saf = modules.safJunkSummary
    val cleanFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { cleanFocusRequester.requestFocus() }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (uiState.feedbackText != null || uiState.feedbackMessageRes != null) {
            TvFeedbackBanner(
                message = uiState.feedbackText,
                messageRes = uiState.feedbackMessageRes,
                isError = uiState.feedbackIsError,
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
                    text = stringResource(R.string.storage_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                )
                Text(
                    text = stringResource(R.string.storage_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvRescueColors.muted,
                )
            }
            if (modules.storageBelow20Percent) {
                TvStatusPill(
                    label = stringResource(R.string.storage_below_20_banner, modules.storageFreePercent ?: 0),
                    accentColor = TvRescueColors.recoveryCoral,
                    leadingIcon = Icons.Rounded.WarningAmber,
                    modifier = Modifier.testTag("storage_low_warning_banner"),
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Left: Live Storage Breakdown, <20% Target & Cache Cleanup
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
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.health_storage),
                            style = MaterialTheme.typography.labelMedium,
                            color = TvRescueColors.muted,
                        )
                        TvStatusPill(
                            label = pressureLabel(uiState.storagePressure),
                            accentColor = pressureColor(uiState.storagePressure),
                        )
                    }

                    Text(
                        text = formatRatioOrUnavailable(
                            avail = snapshot?.storageAvailableBytes,
                            total = snapshot?.storageTotalBytes,
                        ),
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        color = TvRescueColors.text,
                    )

                    TvMetricGauge(
                        progress = computeUsedOrFreeRatio(
                            avail = snapshot?.storageAvailableBytes,
                            total = snapshot?.storageTotalBytes,
                        ),
                        barColor = pressureColor(uiState.storagePressure),
                    )

                    if (modules.storageCategories.isNotEmpty() && (snapshot?.storageTotalBytes ?: 0L) > 0L) {
                        val totalBytes = snapshot?.storageTotalBytes ?: 1L
                        TvStaticPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("storage_category_breakdown"),
                            backgroundColor = TvRescueColors.panelRaised,
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.storage_breakdown_header),
                                style = MaterialTheme.typography.labelMedium,
                                color = TvRescueColors.brassHighlight,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            modules.storageCategories.forEach { item ->
                                val pct = ((item.bytes.toDouble() / totalBytes.toDouble()) * 100.0).toInt().coerceIn(0, 100)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = stringResource(item.labelRes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TvRescueColors.text,
                                    )
                                    Text(
                                        text = "${HeadroomAnalyzer.formatBytes(item.bytes)} ($pct%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = TelemetryMonoFontFamily,
                                        color = if (item.id == "free") TvRescueColors.healthyMint else TvRescueColors.muted,
                                    )
                                }
                            }
                        }
                    }

                    TvStaticPanel(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = TvRescueColors.panelRaised,
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.storage_own_cache_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = TvRescueColors.muted,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${HeadroomAnalyzer.formatBytes(snapshot?.ownCacheBytes ?: 0L)} (${snapshot?.ownCacheFileCount ?: 0})",
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = TelemetryMonoFontFamily,
                            color = TvRescueColors.healthyMint,
                        )
                        val liveStatus = resolveUiText(uiState.progress.statusText)
                        if (liveStatus.isNotBlank()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = liveStatus,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvRescueColors.brassHighlight,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f, fill = false))

                    TvPrimaryActionButton(
                        label = stringResource(R.string.clean_own_cache),
                        icon = Icons.Rounded.CleaningServices,
                        onClick = onCleanOwnCache,
                        testTag = "storage_clean_own_cache_button",
                        height = 50.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(cleanFocusRequester),
                    )
                    if (modules.shellStatus.hasPrivilegedShell) {
                        TvSecondaryActionButton(
                            label = stringResource(R.string.storage_tier1_trim_cta),
                            icon = Icons.Rounded.DeleteSweep,
                            onClick = onTrimCachesTier1,
                            testTag = "storage_tier1_trim_button",
                            height = 48.dp,
                            accentColor = TvRescueColors.healthyMint,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            // Right: Unused Apps + SAF Folder Cleaner + Android Storage Mediation
            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                backgroundColor = TvRescueColors.panel,
                accentBorder = TvRescueColors.supportBlue.copy(alpha = 0.35f),
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // SAF Play-safe Folder Scanner
                    TvStaticPanel(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = TvRescueColors.panelRaised,
                        contentPadding = PaddingValues(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.storage_saf_header),
                            style = MaterialTheme.typography.labelMedium,
                            color = TvRescueColors.brassHighlight,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val safSummaryLine = if (saf.treeUriString == null) {
                            stringResource(R.string.storage_saf_idle)
                        } else {
                            stringResource(
                                R.string.storage_saf_summary,
                                saf.treeDisplayName ?: "Folder",
                                saf.apkCount,
                                saf.tempOrLogCount,
                                saf.emptyDirCount,
                                HeadroomAnalyzer.formatBytes(saf.totalReclaimableBytes),
                            )
                        }
                        Text(
                            text = safSummaryLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvRescueColors.text,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TvSecondaryActionButton(
                                label = stringResource(R.string.storage_saf_pick_cta),
                                icon = Icons.Rounded.FolderOpen,
                                onClick = onPickSafFolder,
                                enabled = !saf.isScanning && !saf.isDeleting,
                                testTag = "storage_saf_scan_button",
                                height = 48.dp,
                                modifier = Modifier.weight(1f),
                            )
                            if (saf.files.isNotEmpty()) {
                                TvPrimaryActionButton(
                                    label = stringResource(R.string.storage_saf_delete_cta, saf.files.size),
                                    icon = Icons.Rounded.Delete,
                                    onClick = onDeleteSafJunk,
                                    enabled = !saf.isDeleting,
                                    testTag = "storage_saf_delete_button",
                                    height = 48.dp,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    // Unused Apps Uninstall Finder
                    if (modules.unusedApps.isNotEmpty()) {
                        TvStaticPanel(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("storage_unused_apps_list"),
                            backgroundColor = TvRescueColors.panelRaised,
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.storage_unused_apps_header),
                                style = MaterialTheme.typography.labelMedium,
                                color = TvRescueColors.attentionAmber,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 220.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 400.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                items(
                                    items = modules.unusedApps.take(8),
                                    key = { it.packageName },
                                ) { unused ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .widthIn(min = 180.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = unused.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = TvRescueColors.text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                        val daysText = unused.daysSinceUsed?.let {
                                            stringResource(R.string.storage_days_unused, it)
                                        } ?: stringResource(R.string.storage_no_recent_use)
                                        Text(
                                            text = "${HeadroomAnalyzer.formatBytes(unused.totalBytes)} · $daysText",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontFamily = TelemetryMonoFontFamily,
                                            color = TvRescueColors.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                        )
                                        if (unused.canUninstall) {
                                            TvCompactChipButton(
                                                label = stringResource(R.string.storage_uninstall_cta),
                                                icon = Icons.Rounded.Delete,
                                                onClick = { onUninstallPackage(unused.packageName) },
                                                testTag = "storage_uninstall_${unused.packageName}",
                                                accentColor = TvRescueColors.recoveryCoral,
                                                modifier = Modifier.fillMaxWidth(),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val delta = uiState.latestDelta
                    if (delta != null &&
                        (delta.visitedHandoff == HandoffType.STORAGE_SETTINGS ||
                            delta.visitedHandoff == HandoffType.SYSTEM_CLEAR_CACHE)
                    ) {
                        TvStaticPanel(
                            modifier = Modifier.fillMaxWidth(),
                            accentBorder = TvRescueColors.healthyMint.copy(alpha = 0.45f),
                            backgroundColor = TvRescueColors.panelSoft,
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.delta_visited_system),
                                style = MaterialTheme.typography.labelMedium,
                                color = TvRescueColors.healthyMint,
                            )
                            val storageDelta = delta.storageDeltaBytes?.let(HeadroomAnalyzer::formatSignedDeltaBytes)
                                ?: stringResource(R.string.not_available_on_tv)
                            Text(
                                text = stringResource(R.string.delta_storage_change, storageDelta),
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = TelemetryMonoFontFamily,
                                color = TvRescueColors.text,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f, fill = false))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (snapshot?.canLaunchAllCacheClear == true) {
                            TvPrimaryActionButton(
                                label = stringResource(R.string.storage_clear_all_cta),
                                icon = Icons.Rounded.DeleteSweep,
                                onClick = onOpenSystemCleanup,
                                testTag = "storage_clear_all_dialog_button",
                                height = 50.dp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        if (snapshot?.canLaunchStorageSettings == true || uiState.permissionsStatus.canOpenStorageSettings) {
                            TvSecondaryActionButton(
                                label = stringResource(R.string.storage_manage_cta),
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                onClick = onOpenManageStorage,
                                testTag = "storage_manage_button",
                                height = 50.dp,
                                accentColor = TvRescueColors.supportBlue,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else if (snapshot?.canLaunchAllCacheClear != true) {
                            Text(
                                text = stringResource(R.string.storage_unavailable_fallback),
                                style = MaterialTheme.typography.bodyMedium,
                                color = TvRescueColors.muted,
                            )
                        }
                    }
                }
            }
        }
    }
}
