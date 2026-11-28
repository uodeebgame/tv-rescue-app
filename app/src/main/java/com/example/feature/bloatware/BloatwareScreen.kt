package com.example.feature.bloatware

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.shell.CapabilityTier
import com.example.design.TelemetryMonoFontFamily
import com.example.design.TvFeedbackBanner
import com.example.design.TvFocusableCard
import com.example.design.TvPrimaryActionButton
import com.example.design.TvRescueColors
import com.example.design.TvSecondaryActionButton
import com.example.design.TvStaticPanel
import com.example.design.TvStatusPill
import com.example.domain.model.BloatwareCandidate
import com.example.domain.model.BloatwareSafety
import com.example.domain.model.RescueUiState

@Composable
fun BloatwareScreen(
    uiState: RescueUiState,
    onDisablePackage: (String) -> Unit,
    onEnablePackage: (String) -> Unit,
    onRestoreAll: () -> Unit,
    onOpenAppDetails: (String) -> Unit,
    onOpenTierSetup: () -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val candidates = uiState.modules.bloatwareCandidates
    val isTier1Ready = uiState.modules.shellStatus.tier != CapabilityTier.TIER_0_STANDARD
    val disabledCount = uiState.modules.bloatwareDisabledCount
    var selectedPkg by remember(candidates) { mutableStateOf(candidates.firstOrNull()?.packageName) }
    val selected = candidates.firstOrNull { it.packageName == selectedPkg } ?: candidates.firstOrNull()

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
                    text = stringResource(R.string.bloatware_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                )
                Text(
                    text = stringResource(R.string.bloatware_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvRescueColors.muted,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (disabledCount > 0) {
                    TvPrimaryActionButton(
                        label = stringResource(R.string.bloatware_restore_all_cta, disabledCount),
                        icon = Icons.Rounded.Restore,
                        onClick = onRestoreAll,
                        testTag = "bloatware_restore_all_button",
                        height = 48.dp,
                    )
                }
                if (!isTier1Ready) {
                    TvSecondaryActionButton(
                        label = stringResource(R.string.tier_setup_short_cta),
                        icon = Icons.Rounded.VerifiedUser,
                        onClick = onOpenTierSetup,
                        testTag = "bloatware_tier_setup_button",
                        height = 48.dp,
                        accentColor = TvRescueColors.brassHighlight,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (candidates.isEmpty()) {
                TvStaticPanel(
                    modifier = Modifier
                        .weight(1.05f)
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
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = TvRescueColors.healthyMint,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.bloatware_empty_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = TvRescueColors.text,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.bloatware_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TvRescueColors.muted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.widthIn(max = 400.dp),
                        )
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 240.dp),
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                        .testTag("bloatware_grid"),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    items(candidates, key = { it.packageName }) { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(min = 190.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            BloatwareRow(
                                item = item,
                                selected = selected?.packageName == item.packageName,
                                onClick = { selectedPkg = item.packageName },
                            )
                        }
                    }
                }
            }

            // Right Detail & Reversible Toggle Card
            TvStaticPanel(
                modifier = Modifier
                    .weight(0.95f)
                    .fillMaxHeight(),
                backgroundColor = TvRescueColors.panel,
                accentBorder = TvRescueColors.brass.copy(alpha = 0.35f),
                contentPadding = PaddingValues(18.dp),
            ) {
                if (selected == null) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.bloatware_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TvRescueColors.muted,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    val safetyAccent = safetyColor(selected.safety)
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
                            TvStatusPill(
                                label = selected.brandTag,
                                accentColor = TvRescueColors.supportBlue,
                            )
                            TvStatusPill(
                                label = safetyLabel(selected.safety),
                                accentColor = safetyAccent,
                                leadingIcon = safetyIcon(selected.safety),
                            )
                        }
                        Text(
                            text = selected.label,
                            style = MaterialTheme.typography.headlineMedium,
                            color = TvRescueColors.text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = selected.packageName,
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = TelemetryMonoFontFamily,
                            color = TvRescueColors.muted,
                        )
                        Text(
                            text = selected.description,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TvRescueColors.text,
                        )

                        Spacer(modifier = Modifier.weight(1f))

                        if (selected.safety == BloatwareSafety.DO_NOT_TOUCH) {
                            TvStatusPill(
                                label = stringResource(R.string.bloatware_protected_notice),
                                accentColor = TvRescueColors.recoveryCoral,
                                leadingIcon = Icons.Rounded.Lock,
                            )
                        } else if (selected.isDisabled) {
                            TvPrimaryActionButton(
                                label = stringResource(R.string.bloatware_enable_cta),
                                icon = Icons.Rounded.Restore,
                                onClick = {
                                    if (isTier1Ready) onEnablePackage(selected.packageName) else onOpenAppDetails(selected.packageName)
                                },
                                testTag = "bloatware_enable_button",
                                height = 52.dp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else if (isTier1Ready) {
                            TvPrimaryActionButton(
                                label = stringResource(R.string.bloatware_disable_cta),
                                icon = Icons.Rounded.Block,
                                onClick = { onDisablePackage(selected.packageName) },
                                testTag = "bloatware_disable_button",
                                height = 52.dp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            TvSecondaryActionButton(
                                label = stringResource(R.string.continue_to_android),
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                onClick = { onOpenAppDetails(selected.packageName) },
                                testTag = "bloatware_open_details_button",
                                height = 52.dp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BloatwareRow(
    item: BloatwareCandidate,
    selected: Boolean,
    onClick: () -> Unit,
) {
    TvFocusableCard(
        onClick = onClick,
        selected = selected,
        testTag = "bloatware_item_${item.packageName}",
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
                    text = item.label,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TvRescueColors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${item.brandTag} · ${item.packageName}",
                    style = MaterialTheme.typography.labelMedium,
                    fontFamily = TelemetryMonoFontFamily,
                    color = TvRescueColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (item.isDisabled) {
                    TvStatusPill(
                        label = stringResource(R.string.bloatware_state_disabled),
                        accentColor = TvRescueColors.healthyMint,
                    )
                }
                TvStatusPill(
                    label = safetyLabel(item.safety),
                    accentColor = safetyColor(item.safety),
                )
            }
        }
    }
}

private fun safetyColor(safety: BloatwareSafety) = when (safety) {
    BloatwareSafety.SAFE -> TvRescueColors.healthyMint
    BloatwareSafety.CAUTION -> TvRescueColors.attentionAmber
    BloatwareSafety.DO_NOT_TOUCH -> TvRescueColors.recoveryCoral
}

private fun safetyIcon(safety: BloatwareSafety) = when (safety) {
    BloatwareSafety.SAFE -> Icons.Rounded.VerifiedUser
    BloatwareSafety.CAUTION -> Icons.Rounded.WarningAmber
    BloatwareSafety.DO_NOT_TOUCH -> Icons.Rounded.Lock
}

@Composable
private fun safetyLabel(safety: BloatwareSafety): String = when (safety) {
    BloatwareSafety.SAFE -> stringResource(R.string.bloatware_safety_safe)
    BloatwareSafety.CAUTION -> stringResource(R.string.bloatware_safety_caution)
    BloatwareSafety.DO_NOT_TOUCH -> stringResource(R.string.bloatware_safety_locked)
}
