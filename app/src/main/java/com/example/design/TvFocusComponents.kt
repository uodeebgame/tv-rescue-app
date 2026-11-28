package com.example.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Glow
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.egyphs.tvrescue.R
import com.example.domain.model.UiText

@Composable
fun resolveUiText(uiText: UiText?): String = when (uiText) {
    null -> ""
    is UiText.Plain -> uiText.text
    is UiText.Resource -> {
        val args = uiText.args.toTypedArray()
        stringResource(uiText.resId, *args)
    }
}

@Composable
fun TvOverscanCanvas(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF070A0E))
            .drawBehind {
                val center = Offset(size.width * 0.5f, size.height * 0.47f)
                val radius = size.maxDimension * 0.68f
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF131A22),
                            Color(0xFF0E1319),
                            Color(0xFF080B0F),
                            Color(0xFF05070A),
                        ),
                        center = center,
                        radius = radius,
                    )
                )
            }
    ) {
        // Respect TV safe overscan margin (24dp horizontal / 16dp bottom) + system navigation bar & safeDrawing insets
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 16.dp),
            content = content,
        )
    }
}

/**
 * Quiet top utility strip:
 * Start: Back button (when applicable) + TV Rescue crest + Screen Title
 * End: Clean Hamburger icon containing Language toggle & Settings
 */
@Composable
fun TvHeader(
    onToggleLanguage: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    isRefreshing: Boolean = false,
    onRefreshTelemetry: (() -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    backTitle: String? = null,
) {
    var showHeaderMenu by remember { mutableStateOf(false) }
    val firstMenuFocusRequester = remember { FocusRequester() }
    val density = LocalDensity.current
    val popupOffsetY = with(density) { 54.dp.roundToPx() }

    LaunchedEffect(showHeaderMenu) {
        if (showHeaderMenu) {
            runCatching { firstMenuFocusRequester.requestFocus() }
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (onBackClick != null) {
                TvIconActionButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.nav_back),
                    onClick = onBackClick,
                    testTag = "nav_back",
                )
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xAA171E27))
                    .border(1.dp, TvRescueColors.brass.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_tv_rescue_logo_trans),
                    contentDescription = stringResource(R.string.brand_lockup_title),
                    modifier = Modifier.size(32.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Text(
                text = backTitle ?: stringResource(R.string.brand_lockup_title),
                style = MaterialTheme.typography.titleLarge,
                color = TvRescueColors.text,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Box {
            TvIconActionButton(
                icon = if (showHeaderMenu) Icons.Rounded.Close else Icons.Rounded.Menu,
                contentDescription = stringResource(R.string.nav_menu),
                onClick = { showHeaderMenu = !showHeaderMenu },
                testTag = "nav_menu_button",
                tint = TvRescueColors.brassHighlight,
            )

            if (showHeaderMenu) {
                Popup(
                    alignment = Alignment.TopEnd,
                    offset = IntOffset(0, popupOffsetY),
                    onDismissRequest = { showHeaderMenu = false },
                    properties = PopupProperties(focusable = true),
                ) {
                    Column(
                        modifier = Modifier
                            .width(236.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xF5151C25))
                            .border(1.dp, TvRescueColors.brass.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        TvSecondaryActionButton(
                            label = stringResource(R.string.lang_quick_toggle_label),
                            icon = Icons.Rounded.Translate,
                            onClick = {
                                showHeaderMenu = false
                                onToggleLanguage()
                            },
                            testTag = "language_quick_toggle",
                            height = 48.dp,
                            accentColor = TvRescueColors.brassHighlight,
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(firstMenuFocusRequester),
                        )
                        TvSecondaryActionButton(
                            label = stringResource(R.string.nav_settings),
                            icon = Icons.Rounded.Settings,
                            onClick = {
                                showHeaderMenu = false
                                onOpenSettings()
                            },
                            testTag = "nav_settings",
                            height = 48.dp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EgyphsBrandHeader(
    modifier: Modifier = Modifier,
    isRefreshing: Boolean = false,
    onRefreshTelemetry: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TvRescueColors.panelRaised)
                    .border(1.dp, TvRescueColors.brass.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_tv_rescue_logo_trans),
                    contentDescription = stringResource(R.string.brand_lockup_title),
                    modifier = Modifier.size(26.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            Text(
                text = stringResource(R.string.brand_lockup_title),
                style = MaterialTheme.typography.titleLarge,
                color = TvRescueColors.text,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/**
 * Bottom Utility Rail: Apps, Storage, Restart, History + "Works offline" badge.
 */
@Composable
fun TvUtilityRail(
    onOpenApps: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenRestart: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TvSubtleUtilityPillButton(
                label = stringResource(R.string.nav_apps),
                icon = Icons.Rounded.Apps,
                onClick = onOpenApps,
                testTag = "nav_apps",
            )
            TvSubtleUtilityPillButton(
                label = stringResource(R.string.nav_storage),
                icon = Icons.Rounded.Storage,
                onClick = onOpenStorage,
                testTag = "nav_storage",
            )
            TvSubtleUtilityPillButton(
                label = stringResource(R.string.nav_restart),
                icon = Icons.Rounded.RestartAlt,
                onClick = onOpenRestart,
                testTag = "nav_restart",
            )
            TvSubtleUtilityPillButton(
                label = stringResource(R.string.nav_history),
                icon = Icons.Rounded.History,
                onClick = onOpenHistory,
                testTag = "nav_history",
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = TvRescueColors.healthyMint.copy(alpha = 0.85f),
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = stringResource(R.string.ready_works_offline),
                style = MaterialTheme.typography.labelMedium,
                color = TvRescueColors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun LiveStatusAnnouncer(
    announcement: UiText?,
    modifier: Modifier = Modifier,
) {
    val resolved = resolveUiText(announcement)
    Box(
        modifier = modifier
            .size(1.dp)
            .alpha(0.01f)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                if (resolved.isNotBlank()) {
                    contentDescription = resolved
                }
            },
    )
}

@Composable
fun TvFeedbackBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    @androidx.annotation.StringRes messageRes: Int? = null,
    message: UiText? = null,
    isError: Boolean = true,
) {
    val resolvedText = resolveUiText(message).ifBlank {
        messageRes?.let { stringResource(it) } ?: ""
    }
    if (resolvedText.isBlank()) return
    val accent = if (isError) TvRescueColors.recoveryCoral else TvRescueColors.healthyMint
    Row(
        modifier = modifier
            .fillMaxWidth()
            .testTag("feedback_banner")
            .clip(RoundedCornerShape(12.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (isError) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = resolvedText,
                style = MaterialTheme.typography.bodyMedium,
                color = TvRescueColors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("feedback_banner_text"),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        TvCompactChipButton(
            label = stringResource(R.string.dismiss_feedback),
            icon = Icons.Rounded.Close,
            onClick = onDismiss,
            testTag = "dismiss_feedback_button",
            accentColor = accent,
        )
    }
}

/**
 * Sequential cold-start splash:
 * Stage 0 -> Catchy animated Egyphs logo reveal (halo + brass sweep)
 * Stage 1 -> TV Rescue app logo reveal
 */
@Composable
fun EgyphsSplashOverlay(
    stage: Int = 0,
    onSkip: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val splashBrush = remember {
        Brush.radialGradient(
            colors = listOf(Color(0xFF1A2330), TvRescueColors.ink),
            radius = 950f,
        )
    }

    val haloPulse: Float
    val sweepFraction: Float
    if (reduceMotion) {
        haloPulse = 1f
        sweepFraction = 0.7f
    } else {
        val transition = rememberInfiniteTransition(label = "splashPulse")
        val pulse by transition.animateFloat(
            initialValue = 0.88f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 820, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "haloPulse",
        )
        val sweep by transition.animateFloat(
            initialValue = 0.25f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "sweepLine",
        )
        haloPulse = pulse
        sweepFraction = sweep
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(splashBrush)
            .tvPointerClick(onClick = onSkip),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.48f)
            val glowRadius = size.minDimension * 0.34f * haloPulse
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0x52E6BE68),
                        Color(0x22C9A45C),
                        Color.Transparent,
                    ),
                    center = c,
                    radius = glowRadius,
                ),
                radius = glowRadius,
                center = c,
            )
        }

        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(tween(180)).togetherWith(fadeOut(tween(140)))
                } else {
                    (fadeIn(tween(260)) + scaleIn(
                        initialScale = 0.86f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )).togetherWith(fadeOut(tween(200)))
                }
            },
            label = "splashStage",
        ) { currentStage ->
            if (currentStage == 0) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_egyphs_logo_dark),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier.size(196.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Box(
                        modifier = Modifier
                            .width((124f * sweepFraction).dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        TvRescueColors.brassHighlight,
                                        Color.Transparent,
                                    )
                                )
                            ),
                    )
                }
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_tv_rescue_logo_trans),
                        contentDescription = stringResource(R.string.brand_lockup_title),
                        modifier = Modifier.size(236.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Text(
                        text = stringResource(R.string.splash_logo_tagline),
                        style = MaterialTheme.typography.bodyLarge,
                        color = TvRescueColors.brassHighlight,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@Composable
fun Modifier.tvPointerClick(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    val currentOnClick by rememberUpdatedState(onClick)
    return this.pointerInput(enabled) {
        if (enabled) {
            detectTapGestures(onTap = { currentOnClick() })
        }
    }
}

@Composable
fun TvIconActionButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = TvRescueColors.brassHighlight,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .size(48.dp)
            .testTag(testTag)
            .hoverable(interactionSource = interactionSource, enabled = enabled)
            .tvPointerClick(enabled = enabled, onClick = onClick),
        shape = ClickableSurfaceDefaults.shape(shape = CircleShape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (hovered) TvRescueColors.panelSoft else TvRescueColors.panel,
            contentColor = tint,
            focusedContainerColor = TvRescueColors.panelSoft,
            focusedContentColor = TvRescueColors.brassHighlight,
            disabledContainerColor = TvRescueColors.panel,
            disabledContentColor = TvRescueColors.muted.copy(alpha = 0.5f),
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (reduceMotion) 1f else 1.03f,
            pressedScale = if (reduceMotion) 1f else 0.96f,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, TvRescueColors.line)),
            focusedBorder = Border(BorderStroke(3.dp, TvRescueColors.brass)),
        ),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(elevationColor = TvRescueColors.brass.copy(alpha = 0.35f), elevation = 12.dp),
        ),
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
fun TvSubtleUtilityPillButton(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    accentColor: Color = TvRescueColors.muted,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Button(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
            .hoverable(interactionSource = interactionSource)
            .tvPointerClick(onClick = onClick),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        shape = ButtonDefaults.shape(shape = RoundedCornerShape(999.dp)),
        colors = ButtonDefaults.colors(
            containerColor = if (hovered) TvRescueColors.panelRaised else TvRescueColors.panel,
            contentColor = accentColor.copy(alpha = 0.92f),
            focusedContainerColor = TvRescueColors.panelSoft,
            focusedContentColor = TvRescueColors.brassHighlight,
            pressedContainerColor = TvRescueColors.panelRaised,
            pressedContentColor = TvRescueColors.text,
        ),
        scale = ButtonDefaults.scale(
            focusedScale = if (reduceMotion) 1f else 1.03f,
            pressedScale = if (reduceMotion) 1f else 0.98f,
        ),
        border = ButtonDefaults.border(
            border = Border(BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))),
            focusedBorder = Border(BorderStroke(3.dp, accentColor.takeIf { it != TvRescueColors.muted } ?: TvRescueColors.brass)),
        ),
        glow = ButtonDefaults.glow(
            focusedGlow = Glow(elevationColor = TvRescueColors.brass.copy(alpha = 0.35f), elevation = 12.dp),
        ),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TvPrimaryActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    height: Dp = 52.dp,
    enabled: Boolean = true,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .height(height)
            .testTag(testTag)
            .hoverable(interactionSource = interactionSource, enabled = enabled)
            .tvPointerClick(enabled = enabled, onClick = onClick),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
        shape = ButtonDefaults.shape(shape = RoundedCornerShape(14.dp)),
        colors = ButtonDefaults.colors(
            containerColor = if (hovered) TvRescueColors.brassHighlight else TvRescueColors.brass,
            contentColor = TvRescueColors.ink,
            focusedContainerColor = TvRescueColors.brassHighlight,
            focusedContentColor = TvRescueColors.ink,
            pressedContainerColor = TvRescueColors.brass,
            pressedContentColor = TvRescueColors.ink,
            disabledContainerColor = TvRescueColors.panelSoft,
            disabledContentColor = TvRescueColors.muted,
        ),
        scale = ButtonDefaults.scale(
            focusedScale = if (reduceMotion) 1f else 1.03f,
            pressedScale = if (reduceMotion) 1f else 0.98f,
        ),
        border = ButtonDefaults.border(
            border = Border(BorderStroke(1.dp, TvRescueColors.brassHighlight.copy(alpha = 0.45f))),
            focusedBorder = Border(
                border = BorderStroke(3.dp, TvRescueColors.text),
                inset = 2.dp,
            ),
        ),
        glow = ButtonDefaults.glow(
            focusedGlow = Glow(
                elevationColor = TvRescueColors.brass.copy(alpha = 0.45f),
                elevation = 16.dp,
            ),
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TvSecondaryActionButton(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    height: Dp = 48.dp,
    accentColor: Color = TvRescueColors.brass,
    enabled: Boolean = true,
    selected: Boolean = false,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .height(height)
            .testTag(testTag)
            .hoverable(interactionSource = interactionSource, enabled = enabled)
            .tvPointerClick(enabled = enabled, onClick = onClick),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        shape = ButtonDefaults.shape(shape = RoundedCornerShape(12.dp)),
        colors = ButtonDefaults.colors(
            containerColor = when {
                selected && hovered -> accentColor.copy(alpha = 0.28f)
                selected -> accentColor.copy(alpha = 0.18f)
                hovered -> TvRescueColors.panelSoft
                else -> TvRescueColors.panelRaised
            },
            contentColor = if (selected) accentColor else TvRescueColors.text,
            focusedContainerColor = if (selected) accentColor.copy(alpha = 0.30f) else TvRescueColors.panelSoft,
            focusedContentColor = TvRescueColors.brassHighlight,
            pressedContainerColor = TvRescueColors.panel,
            pressedContentColor = TvRescueColors.text,
            disabledContainerColor = TvRescueColors.panel,
            disabledContentColor = TvRescueColors.muted.copy(alpha = 0.6f),
        ),
        scale = ButtonDefaults.scale(
            focusedScale = if (reduceMotion) 1f else 1.03f,
            pressedScale = if (reduceMotion) 1f else 0.98f,
        ),
        border = ButtonDefaults.border(
            border = Border(
                BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accentColor.copy(alpha = 0.85f) else TvRescueColors.line,
                )
            ),
            focusedBorder = Border(BorderStroke(3.dp, accentColor)),
        ),
        glow = ButtonDefaults.glow(
            focusedGlow = Glow(
                elevationColor = accentColor.copy(alpha = 0.35f),
                elevation = 12.dp,
            ),
        ),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TvCompactChipButton(
    label: String,
    icon: ImageVector?,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    accentColor: Color = TvRescueColors.brass,
    enabled: Boolean = true,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier
            .height(48.dp)
            .testTag(testTag)
            .hoverable(interactionSource = interactionSource, enabled = enabled)
            .tvPointerClick(enabled = enabled, onClick = onClick),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        shape = ButtonDefaults.shape(shape = RoundedCornerShape(999.dp)),
        colors = ButtonDefaults.colors(
            containerColor = if (hovered) TvRescueColors.panelSoft else accentColor.copy(alpha = 0.14f),
            contentColor = accentColor,
            focusedContainerColor = accentColor,
            focusedContentColor = TvRescueColors.ink,
            pressedContainerColor = TvRescueColors.panelSoft,
            pressedContentColor = accentColor,
            disabledContainerColor = TvRescueColors.panelRaised,
            disabledContentColor = TvRescueColors.muted,
        ),
        scale = ButtonDefaults.scale(
            focusedScale = if (reduceMotion) 1f else 1.03f,
            pressedScale = if (reduceMotion) 1f else 0.98f,
        ),
        border = ButtonDefaults.border(
            border = Border(BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))),
            focusedBorder = Border(BorderStroke(3.dp, TvRescueColors.brassHighlight)),
        ),
        glow = ButtonDefaults.glow(
            focusedGlow = Glow(elevationColor = TvRescueColors.brass.copy(alpha = 0.35f), elevation = 10.dp),
        ),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
            )
            Spacer(modifier = Modifier.width(5.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TvFocusableCard(
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentColor: Color = TvRescueColors.brass,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduceMotion = LocalReduceMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val hovered by interactionSource.collectIsHoveredAsState()

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .testTag(testTag)
            .hoverable(interactionSource = interactionSource)
            .tvPointerClick(onClick = onClick),
        shape = ClickableSurfaceDefaults.shape(shape = RoundedCornerShape(14.dp)),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = when {
                selected -> TvRescueColors.panelSoft
                hovered -> TvRescueColors.panelRaised
                else -> TvRescueColors.panel
            },
            contentColor = TvRescueColors.text,
            focusedContainerColor = TvRescueColors.panelRaised,
            focusedContentColor = TvRescueColors.text,
            pressedContainerColor = TvRescueColors.panelSoft,
            pressedContentColor = TvRescueColors.text,
        ),
        scale = ClickableSurfaceDefaults.scale(
            focusedScale = if (reduceMotion) 1f else 1.03f,
            pressedScale = if (reduceMotion) 1f else 0.99f,
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) accentColor.copy(alpha = 0.75f) else TvRescueColors.line,
                )
            ),
            focusedBorder = Border(BorderStroke(3.dp, TvRescueColors.brassHighlight)),
        ),
        glow = ClickableSurfaceDefaults.glow(
            focusedGlow = Glow(
                elevationColor = TvRescueColors.brass.copy(alpha = 0.35f),
                elevation = 12.dp,
            ),
        ),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

@Composable
fun TvStaticPanel(
    modifier: Modifier = Modifier,
    accentBorder: Color = TvRescueColors.line,
    backgroundColor: Color = TvRescueColors.panel,
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(backgroundColor)
            .border(1.dp, accentBorder, RoundedCornerShape(14.dp))
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun TvStatusPill(
    label: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(accentColor.copy(alpha = 0.14f))
            .border(1.dp, accentColor.copy(alpha = 0.50f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(13.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun TvMetricGauge(
    progress: Float,
    barColor: Color,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalReduceMotion.current
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 240),
        label = "metricGauge",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(TvRescueColors.panelSoft),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .clip(RoundedCornerShape(999.dp))
                .background(barColor),
        )
    }
}
