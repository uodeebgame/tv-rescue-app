package com.example.design

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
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
import com.example.domain.action.HeadroomAnalyzer
import com.example.domain.model.ActionProvenance
import com.example.domain.model.ActionState
import com.example.domain.model.DeviceSnapshot
import com.example.domain.model.RescueCoreState
import com.example.domain.model.RescueOutcomeType
import com.example.domain.model.RescueProgressState
import com.example.domain.model.RescueResult
import com.example.domain.model.RescueStepState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val MotionPullInEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val MotionCompleteEasing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f)

private val idleOrbitSteps = listOf(
    RescueStepState(1, R.string.orbit_step_apps, ActionState.SKIPPED, ActionProvenance.AUTOMATIC),
    RescueStepState(2, R.string.orbit_step_ram, ActionState.SKIPPED, ActionProvenance.AUTOMATIC),
    RescueStepState(3, R.string.orbit_step_own_files, ActionState.SKIPPED, ActionProvenance.AUTOMATIC),
    RescueStepState(4, R.string.orbit_step_system_cache, ActionState.SKIPPED, ActionProvenance.SYSTEM_MEDIATED),
    RescueStepState(5, R.string.orbit_step_restart, ActionState.SKIPPED, ActionProvenance.SYSTEM_MEDIATED),
    RescueStepState(6, R.string.orbit_step_updates, ActionState.SKIPPED, ActionProvenance.SYSTEM_MEDIATED),
)

private val sixOrbitAnglesDeg = doubleArrayOf(-120.0, -60.0, 0.0, 60.0, 120.0, 180.0)

@Composable
fun OrbitalRescueStage(
    steps: List<RescueStepState>,
    progress: RescueProgressState,
    coreState: RescueCoreState,
    isRescueRunning: Boolean,
    result: RescueResult?,
    activeUserAppsCount: Int,
    onStartRescue: () -> Unit,
    onPrimaryPostResultAction: () -> Unit,
    onOrbitNodeClick: (Int) -> Unit = {},
    snapshot: DeviceSnapshot? = null,
    isCacheCleaning: Boolean = false,
    centerFocusModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val largeText = LocalLargeTextMode.current
    val runningLabel = stringResource(R.string.status_running)
    val baseSteps = if (steps.size == 6) steps else idleOrbitSteps
    val displaySteps = if (isCacheCleaning && !isRescueRunning) {
        baseSteps.map { s ->
            if (s.stepIndex == 3) s.copy(state = ActionState.RUNNING, metricBadge = runningLabel) else s
        }
    } else {
        baseSteps
    }
    val activeStep = displaySteps.firstOrNull { it.state == ActionState.RUNNING }

    val infiniteTransition = rememberInfiniteTransition(label = "rescueOrbitMotion")
    val spinDegreesRaw by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "sweepAngle",
    )
    val idleBreathRaw by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "idleBreath",
    )

    val spinDegrees = if (reduceMotion) 0f else spinDegreesRaw
    val idleBreath = if (reduceMotion) 1f else idleBreathRaw

    val animatedProgress by animateFloatAsState(
        targetValue = when (coreState) {
            RescueCoreState.SYSTEM_CONFIRMATION -> 0.75f
            RescueCoreState.ACTIVE -> progress.progressFraction.coerceIn(0.06f, 1f)
            RescueCoreState.COMPLETE -> 1f
            RescueCoreState.IDLE, RescueCoreState.UNAVAILABLE -> 0f
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 180 else 280),
        label = "orbitProgressArc",
    )

    val completeBloomScale by animateFloatAsState(
        targetValue = if (coreState == RescueCoreState.COMPLETE) 1f else 0.94f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 180 else 320,
            easing = MotionCompleteEasing,
        ),
        label = "completeBloom",
    )

    val parentLayoutDirection = LocalLayoutDirection.current
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val stageMin = minOf(maxWidth, maxHeight)
        val centerDiameter = (stageMin * 0.36f).coerceIn(136.dp, 196.dp)
        val nodeWidth = (maxWidth * 0.135f).coerceIn(96.dp, 128.dp)
        val nodeHeight = (maxHeight * 0.16f).coerceIn(58.dp, 78.dp)

        val maxSafeRadiusY = ((maxHeight - nodeHeight - 16.dp) / (2f * 0.866f)).coerceAtLeast(72.dp)
        val minClearRadiusY = ((centerDiameter / 2f) + (nodeHeight / 2f) + 12.dp) / 0.866f
        val orbitRadiusY = (maxHeight * 0.36f)
            .coerceAtMost(maxSafeRadiusY)
            .coerceAtLeast(minOf(minClearRadiusY, maxSafeRadiusY))

        val maxSafeRadiusX = ((maxWidth - nodeWidth - 24.dp) / 2f).coerceAtLeast(140.dp)
        val minClearRadiusX = maxOf(
            (centerDiameter / 2f) + (nodeWidth / 2f) + 18.dp,
            nodeWidth + 20.dp,
        )
        val orbitRadiusX = (maxWidth * 0.34f)
            .coerceAtMost(maxSafeRadiusX)
            .coerceAtLeast(minOf(minClearRadiusX, maxSafeRadiusX))

        val centerOffsetYPx = 0f
        val orbitRxPx = with(density) { orbitRadiusX.toPx() }
        val orbitRyPx = with(density) { orbitRadiusY.toPx() }
        val activeCenterRunning = coreState == RescueCoreState.ACTIVE && activeStep != null

        // Background Orbit Canvas + Brass Energy Tether Layer
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, (size.height / 2f) + centerOffsetYPx)
            val innerRingRadius = with(density) { (centerDiameter * 0.56f).toPx() }

            drawOval(
                color = TvRescueColors.line.copy(alpha = 0.65f),
                topLeft = Offset(center.x - orbitRxPx, center.y - orbitRyPx),
                size = Size(orbitRxPx * 2f, orbitRyPx * 2f),
                style = Stroke(
                    width = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        intervals = floatArrayOf(8f, 10f),
                        phase = if (isRescueRunning && !reduceMotion) spinDegrees * 0.4f else 0f,
                    ),
                ),
            )

            val haloColor = when (coreState) {
                RescueCoreState.COMPLETE -> TvRescueColors.healthyMint.copy(alpha = 0.24f)
                RescueCoreState.SYSTEM_CONFIRMATION -> TvRescueColors.attentionAmber.copy(alpha = 0.24f)
                RescueCoreState.ACTIVE -> TvRescueColors.brass.copy(alpha = 0.28f)
                RescueCoreState.UNAVAILABLE -> TvRescueColors.line.copy(alpha = 0.3f)
                RescueCoreState.IDLE -> TvRescueColors.brass.copy(alpha = 0.16f)
            }
            drawCircle(
                color = haloColor,
                radius = innerRingRadius * idleBreath,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )

            if (animatedProgress > 0f) {
                val arcColor = when (coreState) {
                    RescueCoreState.COMPLETE -> TvRescueColors.healthyMint
                    RescueCoreState.SYSTEM_CONFIRMATION -> TvRescueColors.attentionAmber
                    else -> TvRescueColors.brassHighlight
                }
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = Offset(center.x - innerRingRadius, center.y - innerRingRadius),
                    size = Size(innerRingRadius * 2f, innerRingRadius * 2f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            if (activeCenterRunning && !reduceMotion) {
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            Color.Transparent,
                            TvRescueColors.brass.copy(alpha = 0.45f),
                            TvRescueColors.healthyMint.copy(alpha = 0.85f),
                            Color.Transparent,
                        ),
                        center = center,
                    ),
                    startAngle = spinDegrees,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = Offset(center.x - innerRingRadius - 6.dp.toPx(), center.y - innerRingRadius - 6.dp.toPx()),
                    size = Size((innerRingRadius + 6.dp.toPx()) * 2f, (innerRingRadius + 6.dp.toPx()) * 2f),
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            displaySteps.forEachIndexed { idx, step ->
                val angleRad = (sixOrbitAnglesDeg[idx] * PI) / 180.0
                val slotOffset = Offset(
                    x = center.x + (cos(angleRad) * orbitRxPx).toFloat(),
                    y = center.y + (sin(angleRad) * orbitRyPx).toFloat(),
                )
                val isStepActive = isRescueRunning && step.state == ActionState.RUNNING
                val lineColor = when (step.state) {
                    ActionState.DONE -> TvRescueColors.healthyMint.copy(alpha = 0.35f)
                    ActionState.RUNNING -> TvRescueColors.brassHighlight.copy(alpha = 0.85f)
                    ActionState.WAITING_FOR_USER -> TvRescueColors.attentionAmber.copy(alpha = 0.45f)
                    else -> TvRescueColors.line.copy(alpha = 0.28f)
                }

                if (isStepActive) {
                    val dx = slotOffset.x - center.x
                    val dy = slotOffset.y - center.y
                    val control = Offset(
                        x = center.x + dx * 0.48f - dy * 0.24f,
                        y = center.y + dy * 0.48f + dx * 0.24f,
                    )
                    val path = Path().apply {
                        moveTo(slotOffset.x, slotOffset.y)
                        quadraticTo(control.x, control.y, center.x, center.y)
                    }
                    drawPath(
                        path = path,
                        color = TvRescueColors.brassHighlight.copy(alpha = 0.72f),
                        style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                } else {
                    drawLine(
                        color = lineColor,
                        start = center,
                        end = slotOffset,
                        strokeWidth = 1.2.dp.toPx(),
                    )
                }
            }
        }

        // Center Rescue Core anchored cleanly at center + centerOffsetYPx
        AnimatedVisibility(
            visible = !activeCenterRunning || reduceMotion,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(140)),
            modifier = Modifier
                .zIndex(6f)
                .offset { IntOffset(0, centerOffsetYPx.roundToInt()) }
                .testTag("orbit_center_stage")
                .graphicsLayer {
                    scaleX = if (coreState == RescueCoreState.COMPLETE) completeBloomScale else 1f
                    scaleY = if (coreState == RescueCoreState.COMPLETE) completeBloomScale else 1f
                },
        ) {
            CompositionLocalProvider(LocalLayoutDirection provides parentLayoutDirection) {
                when {
                    activeStep != null && coreState == RescueCoreState.ACTIVE && reduceMotion -> {
                        ActiveCenterProcessCore(
                            step = activeStep,
                            progress = progress,
                            spinDegrees = 0f,
                            reduceMotion = true,
                            diameter = centerDiameter,
                        )
                    }
                    coreState == RescueCoreState.SYSTEM_CONFIRMATION -> {
                        SystemConfirmationCenterCore(
                            diameter = centerDiameter,
                            modifier = centerFocusModifier,
                        )
                    }
                    coreState == RescueCoreState.COMPLETE && result != null -> {
                        CompleteResultCenterCore(
                            result = result,
                            snapshot = snapshot,
                            activeUserAppsCount = activeUserAppsCount,
                            diameter = centerDiameter,
                            onActionClick = onPrimaryPostResultAction,
                            modifier = centerFocusModifier,
                        )
                    }
                    coreState == RescueCoreState.UNAVAILABLE -> {
                        UnavailableCenterCore(
                            diameter = centerDiameter,
                            onActionClick = onStartRescue,
                            modifier = centerFocusModifier,
                        )
                    }
                    else -> {
                        IdleRescueCenterCore(
                            diameter = centerDiameter,
                            onClick = onStartRescue,
                            modifier = centerFocusModifier,
                        )
                    }
                }
            }
        }

        // 6 Orbit Process Nodes around the shifted center
        displaySteps.forEachIndexed { index, step ->
            val isInCenter = isRescueRunning && step.state == ActionState.RUNNING && !reduceMotion
            val angleRad = (sixOrbitAnglesDeg[index] * PI) / 180.0
            val slotX = (cos(angleRad) * orbitRxPx).toFloat()
            val slotY = (sin(angleRad) * orbitRyPx).toFloat()

            val pullFraction by animateFloatAsState(
                targetValue = if (isInCenter) 1f else 0f,
                animationSpec = tween(
                    durationMillis = if (reduceMotion) 0 else if (isInCenter) 360 else 420,
                    easing = MotionPullInEasing,
                ),
                label = "pullFraction_${step.stepIndex}",
            )

            val bezierT = pullFraction.coerceIn(0f, 1f)
            val oneMinusT = 1f - bezierT
            val ctrlX = slotX * 0.48f - slotY * 0.24f
            val ctrlY = slotY * 0.48f + slotX * 0.24f
            val curvedX = (oneMinusT * oneMinusT * slotX) + (2f * oneMinusT * bezierT * ctrlX)
            val curvedY = centerOffsetYPx + (oneMinusT * oneMinusT * slotY) + (2f * oneMinusT * bezierT * ctrlY)

            val transitScale = if (!reduceMotion && bezierT > 0.01f && bezierT < 0.99f) {
                1f + 0.25f * sin(PI * bezierT).toFloat()
            } else 1f

            val animW by animateDpAsState(
                targetValue = if (isInCenter) centerDiameter else nodeWidth,
                animationSpec = tween(durationMillis = if (reduceMotion) 180 else 360, easing = MotionPullInEasing),
                label = "nodeW_${step.stepIndex}",
            )
            val animH by animateDpAsState(
                targetValue = if (isInCenter) centerDiameter else nodeHeight,
                animationSpec = tween(durationMillis = if (reduceMotion) 180 else 360, easing = MotionPullInEasing),
                label = "nodeH_${step.stepIndex}",
            )

            val targetAlpha = if (isRescueRunning && step.state != ActionState.RUNNING) 0.55f else 1f
            val nodeAlpha by animateFloatAsState(
                targetValue = targetAlpha,
                animationSpec = tween(durationMillis = 180),
                label = "nodeAlpha_${step.stepIndex}",
            )

            Box(
                modifier = Modifier
                    .zIndex(if (isInCenter || pullFraction > 0.15f) 12f else 3f)
                    .offset { IntOffset(curvedX.roundToInt(), curvedY.roundToInt()) }
                    .size(width = animW, height = animH)
                    .graphicsLayer {
                        scaleX = transitScale
                        scaleY = transitScale
                        alpha = nodeAlpha
                    },
                contentAlignment = Alignment.Center,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides parentLayoutDirection) {
                    if (isInCenter) {
                        ActiveCenterProcessCore(
                            step = step,
                            progress = progress,
                            spinDegrees = spinDegrees,
                            reduceMotion = false,
                            diameter = animW,
                        )
                    } else {
                        OrbitProcessNode(
                            step = step,
                            largeText = largeText,
                            onClick = { onOrbitNodeClick(step.stepIndex) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IdleRescueCenterCore(
    diameter: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .size(diameter)
            .testTag("rescue_my_tv_button")
            .hoverable(interactionSource = interactionSource)
            .tvPointerClick(onClick = onClick),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (hovered) TvRescueColors.panelSoft else TvRescueColors.panelRaised,
            contentColor = TvRescueColors.text,
            focusedContainerColor = TvRescueColors.panelSoft,
            focusedContentColor = TvRescueColors.text,
            pressedContainerColor = TvRescueColors.panel,
            pressedContentColor = TvRescueColors.text,
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (reduceMotion) 1f else 1.03f,
            pressedScale = if (reduceMotion) 1f else 0.97f,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(2.5.dp, Color(0xFFF3DC9B))),
            focusedBorder = Border(BorderStroke(4.dp, Color(0xFFFFF7D8))),
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow(elevationColor = TvRescueColors.brass.copy(alpha = 0.32f), elevation = 18.dp),
            focusedGlow = Glow(elevationColor = TvRescueColors.brassHighlight.copy(alpha = 0.65f), elevation = 26.dp),
        ),
    ) {
        val compactCore = diameter < 165.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (compactCore) 10.dp else 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_tv_rescue_logo_trans),
                contentDescription = stringResource(R.string.rescue_my_tv),
                modifier = Modifier.size((diameter * 0.33f).coerceIn(44.dp, 64.dp)),
                contentScale = ContentScale.Fit,
            )
            Spacer(modifier = Modifier.height(if (compactCore) 4.dp else 6.dp))
            Text(
                text = stringResource(R.string.rescue_my_tv),
                style = MaterialTheme.typography.titleMedium,
                fontSize = if (compactCore) 12.sp else 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = TvRescueColors.brassHighlight,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.hub_tap_to_scan),
                style = MaterialTheme.typography.labelMedium,
                fontSize = if (compactCore) 10.sp else 11.5.sp,
                color = TvRescueColors.muted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActiveCenterProcessCore(
    step: RescueStepState,
    progress: RescueProgressState,
    spinDegrees: Float,
    reduceMotion: Boolean,
    diameter: Dp,
) {
    val activeTitle = stringResource(activeTitleRes(step.stepIndex))
    val detailText = resolveUiText(progress.statusText).ifBlank { stringResource(step.titleRes) }
    val pct = (progress.progressFraction.coerceIn(0f, 1f) * 100f).roundToInt()
    val accent = stepAccentColor(step.stepIndex)
    val compactCore = diameter < 165.dp

    Box(
        modifier = Modifier
            .size(diameter)
            .clip(CircleShape)
            .background(TvRescueColors.panelRaised)
            .border(3.dp, TvRescueColors.brass, CircleShape)
            .padding(if (compactCore) 12.dp else 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (!reduceMotion) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawPerProcessEffect(stepIndex = step.stepIndex, spinDegrees = spinDegrees, accent = accent)
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = stepIcon(step.stepIndex),
                    contentDescription = activeTitle,
                    tint = accent,
                    modifier = Modifier.size(if (compactCore) 18.dp else 22.dp),
                )
                Text(
                    text = "${progress.phaseIndex.coerceAtLeast(1)}/${progress.totalPhases.coerceAtLeast(1)} · $pct%",
                    style = MaterialTheme.typography.labelLarge,
                    fontSize = if (compactCore) 11.sp else 12.5.sp,
                    fontFamily = TelemetryMonoFontFamily,
                    color = accent,
                )
            }
            Spacer(modifier = Modifier.height(if (compactCore) 4.dp else 6.dp))
            Text(
                text = activeTitle,
                style = MaterialTheme.typography.titleMedium,
                fontSize = if (compactCore) 12.sp else 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = TvRescueColors.brassHighlight,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(if (compactCore) 2.dp else 4.dp))
            Text(
                text = detailText,
                style = MaterialTheme.typography.labelMedium,
                fontSize = if (compactCore) 10.sp else 11.5.sp,
                color = TvRescueColors.text,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SystemConfirmationCenterCore(
    diameter: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(diameter)
            .clip(CircleShape)
            .background(TvRescueColors.panelRaised)
            .border(3.dp, TvRescueColors.attentionAmber, CircleShape)
            .padding(16.dp)
            .testTag("core_system_confirmation"),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = stringResource(R.string.android_confirmation_title),
                tint = TvRescueColors.attentionAmber,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.android_confirmation_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TvRescueColors.attentionAmber,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.android_confirmation_detail),
                style = MaterialTheme.typography.labelMedium,
                color = TvRescueColors.text,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CompleteResultCenterCore(
    result: RescueResult,
    snapshot: DeviceSnapshot?,
    activeUserAppsCount: Int,
    diameter: Dp,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val accent = when {
        activeUserAppsCount > 0 && result.outcomeType != RescueOutcomeType.POWER_CYCLE -> TvRescueColors.attentionAmber
        result.outcomeType == RescueOutcomeType.RECOVERED -> TvRescueColors.healthyMint
        result.outcomeType == RescueOutcomeType.SYSTEM_CACHE_AVAILABLE -> TvRescueColors.supportBlue
        result.outcomeType == RescueOutcomeType.RESTART_RECOMMENDED ||
            result.outcomeType == RescueOutcomeType.POWER_CYCLE -> TvRescueColors.recoveryCoral
        else -> TvRescueColors.healthyMint
    }
    val snap = result.delta?.currentSnapshot ?: snapshot
    val baseSnap = result.delta?.baselineSnapshot
    val beforeRam = baseSnap?.memoryAvailableBytes?.let(HeadroomAnalyzer::formatBytes)
    val afterRam = snap?.memoryAvailableBytes?.let(HeadroomAnalyzer::formatBytes)
    val storFree = snap?.storageAvailableBytes?.let(HeadroomAnalyzer::formatBytes) ?: "--"
    val cacheCleaned = HeadroomAnalyzer.formatBytes(result.ownCacheDeletedBytes)
    val durableStr = HeadroomAnalyzer.formatBytes(result.durableReclaimedBytes.coerceAtLeast(result.ramReclaimedBytes))
    val headlineText = when (result.outcomeType) {
        RescueOutcomeType.RECOVERED -> stringResource(R.string.result_recovered_title)
        RescueOutcomeType.SYSTEM_CACHE_AVAILABLE -> stringResource(R.string.system_cleanup_available)
        RescueOutcomeType.FROZEN_APP -> stringResource(R.string.result_frozen_app_title)
        RescueOutcomeType.RESTART_RECOMMENDED -> stringResource(R.string.result_restart_title)
        RescueOutcomeType.POWER_CYCLE -> stringResource(R.string.result_power_cycle_title)
    }

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Surface(
        onClick = onActionClick,
        interactionSource = interactionSource,
        modifier = modifier
            .size(diameter)
            .testTag("result_primary_cta")
            .hoverable(interactionSource = interactionSource)
            .tvPointerClick(onClick = onActionClick),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (hovered) TvRescueColors.panelSoft else TvRescueColors.panelRaised,
            contentColor = TvRescueColors.text,
            focusedContainerColor = TvRescueColors.panelSoft,
            focusedContentColor = TvRescueColors.text,
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (reduceMotion) 1f else 1.03f,
            pressedScale = if (reduceMotion) 1f else 0.97f,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(2.5.dp, accent)),
            focusedBorder = Border(BorderStroke(4.dp, TvRescueColors.brassHighlight)),
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow(elevationColor = accent.copy(alpha = 0.22f), elevation = 16.dp),
            focusedGlow = Glow(elevationColor = TvRescueColors.brass.copy(alpha = 0.50f), elevation = 22.dp),
        ),
    ) {
        val compactCore = diameter < 165.dp
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(PaddingValues(if (compactCore) 11.dp else 15.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = when (result.outcomeType) {
                        RescueOutcomeType.POWER_CYCLE -> Icons.Rounded.PowerSettingsNew
                        RescueOutcomeType.RESTART_RECOMMENDED -> Icons.Rounded.RestartAlt
                        else -> Icons.Rounded.CheckCircle
                    },
                    contentDescription = stringResource(R.string.hub_optimized_title),
                    tint = accent,
                    modifier = Modifier.size(if (compactCore) 17.dp else 20.dp),
                )
                Text(
                    text = stringResource(R.string.hub_optimized_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = if (compactCore) 12.5.sp else 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                )
            }
            Spacer(modifier = Modifier.height(if (compactCore) 2.dp else 4.dp))
            Text(
                text = headlineText,
                style = MaterialTheme.typography.labelLarge,
                fontSize = if (compactCore) 11.sp else 12.sp,
                lineHeight = if (compactCore) 13.5.sp else 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = TvRescueColors.text,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(if (compactCore) 3.dp else 5.dp))
            Text(
                text = "+$durableStr RAM · $cacheCleaned",
                style = MaterialTheme.typography.labelMedium,
                fontSize = if (compactCore) 10.sp else 11.sp,
                fontFamily = TelemetryMonoFontFamily,
                color = TvRescueColors.brassHighlight,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val ramDeltaLine = if (beforeRam != null && afterRam != null) {
                "$beforeRam → $afterRam"
            } else {
                "Storage: $storFree"
            }
            Text(
                text = ramDeltaLine,
                style = MaterialTheme.typography.labelMedium,
                fontSize = if (compactCore) 9.5.sp else 10.5.sp,
                fontFamily = TelemetryMonoFontFamily,
                color = TvRescueColors.muted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (result.restartedAfterSettleCount > 0) {
                Text(
                    text = stringResource(R.string.rescue_restarted_settle_note, result.restartedAfterSettleCount),
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = if (compactCore) 9.sp else 10.sp,
                    color = TvRescueColors.attentionAmber,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun UnavailableCenterCore(
    diameter: Dp,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvFocusableCard(
        onClick = onActionClick,
        testTag = "core_unavailable",
        modifier = modifier.size(diameter),
        accentColor = TvRescueColors.muted,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = stringResource(R.string.not_available_on_tv),
                tint = TvRescueColors.muted,
                modifier = Modifier.size(28.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.not_available_on_tv),
                style = MaterialTheme.typography.titleMedium,
                color = TvRescueColors.text,
                textAlign = TextAlign.Center,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun OrbitProcessNode(
    step: RescueStepState,
    largeText: Boolean,
    onClick: () -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val accent = when (step.state) {
        ActionState.DONE -> TvRescueColors.healthyMint
        ActionState.RUNNING -> TvRescueColors.brassHighlight
        ActionState.WAITING_FOR_USER -> TvRescueColors.attentionAmber
        ActionState.NOT_AVAILABLE, ActionState.FAILED_SAFE -> TvRescueColors.muted
        ActionState.SKIPPED -> TvRescueColors.line
    }
    val nodeLabel = stringResource(step.titleRes)
    val stateLabel = when (step.state) {
        ActionState.DONE -> stringResource(R.string.status_done)
        ActionState.RUNNING -> stringResource(R.string.status_running)
        ActionState.WAITING_FOR_USER -> stringResource(R.string.waiting_for_your_confirmation)
        ActionState.NOT_AVAILABLE, ActionState.FAILED_SAFE -> stringResource(R.string.not_available_on_tv)
        ActionState.SKIPPED -> stringResource(R.string.status_tv_ready)
    }
    val semanticText = stringResource(R.string.orbit_node_semantics, nodeLabel, step.stepIndex, stateLabel)

    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()
    val stateGlyph: ImageVector? = when (step.state) {
        ActionState.DONE -> Icons.Rounded.CheckCircle
        ActionState.WAITING_FOR_USER -> Icons.Rounded.HourglassTop
        else -> null
    }

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = Modifier
            .fillMaxSize()
            .testTag("orbit_node_${step.stepIndex}")
            .semantics(mergeDescendants = true) {
                contentDescription = semanticText
            }
            .hoverable(interactionSource = interactionSource)
            .tvPointerClick(onClick = onClick),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(16.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (hovered) Color(0xEB222C39) else Color(0xDF171F29),
            contentColor = TvRescueColors.text,
            focusedContainerColor = Color(0xF525303E),
            focusedContentColor = TvRescueColors.text,
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (reduceMotion) 1f else 1.04f,
            pressedScale = if (reduceMotion) 1f else 0.96f,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.3.dp, accent.copy(alpha = 0.72f))),
            focusedBorder = Border(BorderStroke(2.8.dp, TvRescueColors.brassHighlight)),
        ),
        glow = ClickableSurfaceDefaults.glow(
            glow = Glow(elevationColor = Color.Black.copy(alpha = 0.4f), elevation = 8.dp),
            focusedGlow = Glow(elevationColor = TvRescueColors.brass.copy(alpha = 0.45f), elevation = 14.dp),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = stepIcon(step.stepIndex),
                    contentDescription = null,
                    tint = if (step.state == ActionState.SKIPPED) TvRescueColors.brass else accent,
                    modifier = Modifier.size(18.dp),
                )
                if (stateGlyph != null) {
                    Icon(
                        imageVector = stateGlyph,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = nodeLabel,
                style = MaterialTheme.typography.labelMedium,
                fontSize = if (largeText) 12.sp else 11.sp,
                lineHeight = if (largeText) 14.sp else 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = TvRescueColors.text,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!step.metricBadge.isNullOrBlank()) {
                Text(
                    text = step.metricBadge,
                    style = MaterialTheme.typography.labelMedium,
                    fontSize = 10.sp,
                    fontFamily = TelemetryMonoFontFamily,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun DrawScope.drawPerProcessEffect(
    stepIndex: Int,
    spinDegrees: Float,
    accent: Color,
) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val r = size.minDimension / 2f
    when (stepIndex) {
        1 -> {
            for (k in 0 until 4) {
                val a = ((k * 90f + spinDegrees) * PI) / 180.0
                val px = c.x + (cos(a) * r * 0.84f).toFloat()
                val py = c.y + (sin(a) * r * 0.84f).toFloat()
                drawCircle(
                    color = TvRescueColors.supportBlue.copy(alpha = 0.8f),
                    radius = 3.dp.toPx(),
                    center = Offset(px, py),
                )
            }
        }
        2 -> {
            val offsetFraction = sin((spinDegrees * PI) / 180.0).toFloat()
            val y = c.y + offsetFraction * (r * 0.65f)
            drawLine(
                color = accent.copy(alpha = 0.55f),
                start = Offset(c.x - r * 0.58f, y),
                end = Offset(c.x + r * 0.58f, y),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
        3 -> {
            val phase = (spinDegrees % 180f) / 180f
            val dist = r * (0.85f - 0.45f * phase)
            for (k in 0 until 6) {
                val a = ((k * 60f + spinDegrees * 0.25f) * PI) / 180.0
                val px = c.x + (cos(a) * dist).toFloat()
                val py = c.y + (sin(a) * dist).toFloat()
                drawRect(
                    color = TvRescueColors.brassHighlight.copy(alpha = (1f - phase) * 0.7f),
                    topLeft = Offset(px - 2.dp.toPx(), py - 2.dp.toPx()),
                    size = Size(4.dp.toPx(), 4.dp.toPx()),
                )
            }
        }
        4 -> {
            val shrink = 0.85f - ((spinDegrees % 180f) / 180f) * 0.18f
            drawCircle(
                color = TvRescueColors.attentionAmber.copy(alpha = 0.45f),
                radius = r * shrink,
                center = c,
                style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f))),
            )
        }
        5 -> {
            drawArc(
                color = TvRescueColors.brass.copy(alpha = 0.75f),
                startAngle = spinDegrees,
                sweepAngle = 140f,
                useCenter = false,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        else -> {
            val phase = (spinDegrees % 180f) / 180f
            val yStart = c.y - r * 0.55f + phase * (r * 0.45f)
            drawLine(
                color = TvRescueColors.supportBlue.copy(alpha = 0.7f),
                start = Offset(c.x, yStart),
                end = Offset(c.x, yStart + 14.dp.toPx()),
                strokeWidth = 2.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun stepIcon(stepIndex: Int): ImageVector = when (stepIndex) {
    1 -> Icons.Rounded.Apps
    2 -> Icons.Rounded.Memory
    3 -> Icons.Rounded.CleaningServices
    4 -> Icons.Rounded.Storage
    5 -> Icons.Rounded.RestartAlt
    else -> Icons.Rounded.SystemUpdate
}

private fun stepAccentColor(stepIndex: Int): Color = when (stepIndex) {
    1 -> TvRescueColors.supportBlue
    2 -> TvRescueColors.healthyMint
    3 -> TvRescueColors.brass
    4 -> TvRescueColors.attentionAmber
    5 -> TvRescueColors.brassHighlight
    else -> TvRescueColors.supportBlue
}

private fun activeTitleRes(stepIndex: Int): Int = when (stepIndex) {
    1 -> R.string.close_apps_active_title
    2 -> R.string.ram_reclaim_active_title
    3 -> R.string.own_files_active_title
    4 -> R.string.tv_storage_active_title
    5 -> R.string.restart_checking_title
    else -> R.string.updates_checking_title
}
