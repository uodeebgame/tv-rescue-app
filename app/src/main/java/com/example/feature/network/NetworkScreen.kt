package com.example.feature.network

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.egyphs.tvrescue.R
import com.example.data.shell.CapabilityTier
import com.example.design.TelemetryMonoFontFamily
import com.example.design.TvFeedbackBanner
import com.example.design.TvFocusableCard
import com.example.design.TvMetricGauge
import com.example.design.TvPrimaryActionButton
import com.example.design.TvRescueColors
import com.example.design.TvSecondaryActionButton
import com.example.design.TvStaticPanel
import com.example.design.TvStatusPill
import com.example.domain.model.RescueUiState
import com.example.domain.model.StreamingVerdict
import java.util.Locale

@Composable
fun NetworkScreen(
    uiState: RescueUiState,
    onRunBenchmark: () -> Unit,
    onApplyPrivateDns: (String?) -> Unit,
    onOpenNetworkSettings: () -> Unit,
    onOpenTierSetup: () -> Unit,
    onDismissFeedback: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val net = uiState.modules.networkDiagnostics
    val tier = uiState.modules.shellStatus.tier
    val canApplyDns = tier != CapabilityTier.TIER_0_STANDARD || uiState.modules.shellStatus.hasWriteSecureSettings

    val verdictColor = when (net.streamingVerdict) {
        StreamingVerdict.READY_4K -> TvRescueColors.healthyMint
        StreamingVerdict.HD_ONLY -> TvRescueColors.brassHighlight
        StreamingVerdict.BUFFER_RISK, StreamingVerdict.OFFLINE -> TvRescueColors.recoveryCoral
        StreamingVerdict.UNMEASURED -> TvRescueColors.muted
    }
    val verdictLabel = when (net.streamingVerdict) {
        StreamingVerdict.READY_4K -> stringResource(R.string.network_verdict_4k)
        StreamingVerdict.HD_ONLY -> stringResource(R.string.network_verdict_hd)
        StreamingVerdict.BUFFER_RISK -> stringResource(R.string.network_verdict_buffer)
        StreamingVerdict.OFFLINE -> stringResource(R.string.network_verdict_offline)
        StreamingVerdict.UNMEASURED -> stringResource(R.string.network_verdict_unmeasured)
    }

    val benchmarkFocusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { benchmarkFocusRequester.requestFocus() }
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
                    text = stringResource(R.string.network_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                )
                Text(
                    text = stringResource(R.string.network_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvRescueColors.muted,
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TvStatusPill(
                    label = verdictLabel,
                    accentColor = verdictColor,
                    leadingIcon = Icons.Rounded.NetworkCheck,
                    modifier = Modifier.testTag("network_verdict_pill"),
                )
                TvPrimaryActionButton(
                    label = if (net.isMeasuring) {
                        stringResource(R.string.network_measuring_cta)
                    } else {
                        stringResource(R.string.network_run_test_cta)
                    },
                    icon = Icons.Rounded.Speed,
                    onClick = onRunBenchmark,
                    enabled = !net.isMeasuring,
                    testTag = "network_run_benchmark_button",
                    height = 48.dp,
                    modifier = Modifier.focusRequester(benchmarkFocusRequester),
                )
            }
        }

        if (net.isMeasuring) {
            TvStaticPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("network_measuring_panel"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = TvRescueColors.supportBlue.copy(alpha = 0.45f),
                contentPadding = PaddingValues(24.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.network_measuring_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvRescueColors.text,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.network_measuring_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else if (net.errorDetail != null) {
            TvStaticPanel(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("network_error_panel"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = TvRescueColors.recoveryCoral.copy(alpha = 0.45f),
                contentPadding = PaddingValues(24.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.network_error_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvRescueColors.text,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.network_error_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    TvSecondaryActionButton(
                        label = stringResource(R.string.network_run_test_cta),
                        icon = Icons.Rounded.Refresh,
                        onClick = onRunBenchmark,
                        testTag = "network_retry_button",
                        height = 48.dp,
                        accentColor = TvRescueColors.recoveryCoral,
                        modifier = Modifier.fillMaxWidth(),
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
            // Left: Wi-Fi / Ethernet Signal & Streaming Speed Card
            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("network_signal_card"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = verdictColor.copy(alpha = 0.42f),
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
                            text = stringResource(R.string.network_link_header),
                            style = MaterialTheme.typography.labelMedium,
                            color = TvRescueColors.supportBlue,
                        )
                        TvStatusPill(
                            label = net.transportLabel,
                            accentColor = if (net.isConnected) TvRescueColors.healthyMint else TvRescueColors.recoveryCoral,
                            leadingIcon = if (net.isWifi) Icons.Rounded.Wifi else Icons.Rounded.Router,
                        )
                    }

                    val speedText = net.downloadMbps?.let {
                        String.format(Locale.US, "%.1f Mbps", it)
                    } ?: "-- Mbps"
                    Text(
                        text = speedText,
                        style = MaterialTheme.typography.displayMedium,
                        fontFamily = TelemetryMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = verdictColor,
                    )

                    val speedProgress = ((net.downloadMbps ?: 0.0) / 50.0).toFloat().coerceIn(0f, 1f)
                    TvMetricGauge(progress = speedProgress, barColor = verdictColor)

                    val latencyText = net.latencyMs?.let { "$it ms" } ?: "--"
                    val jitterText = net.jitterMs?.let { "$it ms" } ?: "--"
                    val rssiText = net.rssiDbm?.let { "$it dBm" } ?: "--"
                    val linkSpeedText = net.linkSpeedMbps?.let { "$it Mbps" } ?: "--"

                    TvStaticPanel(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = TvRescueColors.panelRaised,
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.network_metrics_line1, latencyText, jitterText),
                            style = MaterialTheme.typography.bodyLarge,
                            fontFamily = TelemetryMonoFontFamily,
                            color = TvRescueColors.text,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(
                                R.string.network_metrics_line2,
                                net.wifiBandLabel ?: (if (net.isEthernet) "Wired" else "--"),
                                rssiText,
                                linkSpeedText,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            fontFamily = TelemetryMonoFontFamily,
                            color = TvRescueColors.muted,
                        )
                    }

                    val currentDnsLabel = when (net.privateDnsMode) {
                        "hostname" -> net.privateDnsSpecifier ?: "Custom"
                        "off" -> "Off"
                        else -> "Automatic"
                    }
                    Text(
                        text = stringResource(R.string.network_current_dns, currentDnsLabel),
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = TelemetryMonoFontFamily,
                        color = TvRescueColors.brassHighlight,
                    )

                    Spacer(modifier = Modifier.weight(1f, fill = false))

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TvSecondaryActionButton(
                            label = stringResource(R.string.network_open_wifi_settings),
                            icon = Icons.AutoMirrored.Rounded.OpenInNew,
                            onClick = onOpenNetworkSettings,
                            testTag = "network_open_wifi_settings",
                            height = 48.dp,
                            modifier = Modifier.weight(1f),
                        )
                        if (!canApplyDns) {
                            TvSecondaryActionButton(
                                label = stringResource(R.string.tier_setup_short_cta),
                                icon = Icons.Rounded.Refresh,
                                onClick = onOpenTierSetup,
                                testTag = "network_open_tier_setup",
                                height = 48.dp,
                                accentColor = TvRescueColors.brassHighlight,
                            )
                        }
                    }
                }
            }

            // Right: Live DNS RTT Benchmark & Private DNS Switcher
            TvStaticPanel(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("network_dns_card"),
                backgroundColor = TvRescueColors.panel,
                accentBorder = TvRescueColors.brass.copy(alpha = 0.35f),
                contentPadding = PaddingValues(18.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.network_dns_header),
                        style = MaterialTheme.typography.labelMedium,
                        color = TvRescueColors.brassHighlight,
                    )
                    Text(
                        text = stringResource(
                            if (canApplyDns) R.string.network_dns_tier1_note else R.string.network_dns_tier0_note
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                    )

                    val probes = net.dnsProbes.ifEmpty {
                        listOf(
                            com.example.domain.model.DnsServerProbe("cloudflare", "Cloudflare 1.1.1.1", "1.1.1.1", "one.one.one.one", null, false),
                            com.example.domain.model.DnsServerProbe("google", "Google 8.8.8.8", "8.8.8.8", "dns.google", null, false),
                            com.example.domain.model.DnsServerProbe("quad9", "Quad9 9.9.9.9", "9.9.9.9", "dns.quad9.net", null, false),
                        )
                    }

                    probes.forEach { probe ->
                        val isActiveDns = net.privateDnsMode == "hostname" &&
                            net.privateDnsSpecifier == probe.privateDnsHostname
                        TvFocusableCard(
                            onClick = {
                                if (canApplyDns) {
                                    onApplyPrivateDns(probe.privateDnsHostname)
                                } else {
                                    onOpenNetworkSettings()
                                }
                            },
                            selected = isActiveDns,
                            testTag = "dns_option_${probe.id}",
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
                                        text = probe.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TvRescueColors.text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = probe.privateDnsHostname,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = TelemetryMonoFontFamily,
                                        color = TvRescueColors.muted,
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val rttStr = probe.latencyMs?.let { "$it ms" } ?: "-- ms"
                                    TvStatusPill(
                                        label = rttStr,
                                        accentColor = when {
                                            probe.latencyMs == null -> TvRescueColors.muted
                                            probe.latencyMs <= 30L -> TvRescueColors.healthyMint
                                            probe.latencyMs <= 75L -> TvRescueColors.brassHighlight
                                            else -> TvRescueColors.attentionAmber
                                        },
                                        leadingIcon = if (isActiveDns) Icons.Rounded.CheckCircle else Icons.Rounded.Dns,
                                    )
                                }
                            }
                        }
                    }

                    if (canApplyDns) {
                        TvSecondaryActionButton(
                            label = stringResource(R.string.network_dns_reset_auto),
                            icon = Icons.Rounded.Refresh,
                            onClick = { onApplyPrivateDns(null) },
                            testTag = "dns_reset_auto_button",
                            height = 48.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}
