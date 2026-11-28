package com.example.feature.history

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.egyphs.tvrescue.R
import com.example.design.TelemetryMonoFontFamily
import com.example.design.TvRescueColors
import com.example.design.TvSecondaryActionButton
import com.example.design.TvStaticPanel
import com.example.design.TvStatusPill
import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.model.RescueUiState
import com.example.domain.model.UserSymptom
import com.example.feature.home.capabilityLabel
import com.example.feature.rescue.outcomeHeadline
import java.text.DateFormat
import java.util.Date

@Composable
fun HistoryScreen(
    uiState: RescueUiState,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val clearFocusRequester = remember { FocusRequester() }
    LaunchedEffect(uiState.history.isNotEmpty()) {
        if (uiState.history.isNotEmpty()) {
            runCatching { clearFocusRequester.requestFocus() }
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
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
                    text = stringResource(R.string.history_screen_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = TvRescueColors.text,
                )
                Text(
                    text = stringResource(R.string.history_screen_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TvRescueColors.muted,
                )
            }
            if (uiState.history.isNotEmpty()) {
                TvSecondaryActionButton(
                    label = stringResource(R.string.history_clear_cta),
                    icon = Icons.Rounded.DeleteSweep,
                    onClick = onClearHistory,
                    testTag = "clear_history_button",
                    accentColor = TvRescueColors.recoveryCoral,
                    height = 50.dp,
                    modifier = Modifier.focusRequester(clearFocusRequester),
                )
            }
        }

        if (uiState.history.isEmpty()) {
            TvStaticPanel(
                modifier = Modifier.fillMaxSize(),
                backgroundColor = TvRescueColors.panel,
                contentPadding = PaddingValues(28.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(TvRescueColors.panelRaised),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = TvRescueColors.brassHighlight,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.history_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = TvRescueColors.text,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.history_empty_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TvRescueColors.muted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 500.dp),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(uiState.history, key = { it.id }) { run ->
                    val dateLabel = remember(run.timestampMillis) {
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                            .format(Date(run.timestampMillis))
                    }
                    TvStaticPanel(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = TvRescueColors.panel,
                        contentPadding = PaddingValues(18.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = outcomeHeadline(run.outcomeType),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = TvRescueColors.text,
                                )
                                Text(
                                    text = "${symptomLabel(run.symptom)} · $dateLabel",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TvRescueColors.muted,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (run.appsClosedCount > 0) {
                                    TvStatusPill(
                                        label = stringResource(R.string.history_trim_signaled, run.appsClosedCount),
                                        accentColor = TvRescueColors.supportBlue,
                                    )
                                }
                                TvStatusPill(
                                    label = stringResource(
                                        R.string.cleaned_bytes_result,
                                        HeadroomAnalyzer.formatBytes(run.cleanedBytes),
                                    ),
                                    accentColor = TvRescueColors.healthyMint,
                                )
                                TvStatusPill(
                                    label = capabilityLabel(run.capabilityMode),
                                    accentColor = TvRescueColors.brass,
                                )
                            }
                        }
                        if (run.memoryDeltaBytes != null && run.memoryDeltaBytes != 0L) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(
                                    R.string.delta_memory_change,
                                    HeadroomAnalyzer.formatSignedDeltaBytes(run.memoryDeltaBytes),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                fontFamily = TelemetryMonoFontFamily,
                                color = TvRescueColors.supportBlue,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun symptomLabel(symptom: UserSymptom): String = when (symptom) {
    UserSymptom.SLOW_TV -> stringResource(R.string.symptom_slow_tv)
    UserSymptom.FROZEN_APP -> stringResource(R.string.symptom_frozen_app)
    UserSymptom.UNRESPONSIVE_TV -> stringResource(R.string.symptom_unresponsive_tv)
}
