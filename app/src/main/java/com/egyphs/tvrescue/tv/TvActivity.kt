package com.egyphs.tvrescue.tv

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ads.AdManager
import com.example.design.EgyphsSplashOverlay
import com.example.design.TvRescueTheme
import com.example.domain.model.AppLocaleOption
import com.example.feature.rescue.RescueViewModel
import com.example.navigation.TvNavGraph
import kotlinx.coroutines.delay
import java.util.Locale

class TvActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AdManager.initializeConsentAndAds(this)
        setContent {
            val viewModel: RescueViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            val systemActivityLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult(),
            ) {
                viewModel.onSystemHandoffReturned()
            }

            val safTreeLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree(),
            ) { uri ->
                uri?.let { viewModel.scanSafFolder(it) }
            }

            val lifecycleOwner = LocalLifecycleOwner.current
            var hasCompletedInitialResume by remember { mutableStateOf(false) }
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        if (hasCompletedInitialResume) {
                            viewModel.onSystemHandoffReturned()
                        } else {
                            hasCompletedInitialResume = true
                        }
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val systemReduceMotion = remember {
                runCatching {
                    android.provider.Settings.Global.getFloat(
                        contentResolver,
                        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                        1f,
                    ) == 0f
                }.getOrDefault(false)
            }
            val effectiveReduceMotion = systemReduceMotion || uiState.reduceMotion

            var showColdSplash by remember { mutableStateOf(true) }
            var splashStage by remember { mutableStateOf(0) }
            LaunchedEffect(Unit) {
                delay(if (effectiveReduceMotion) 320 else 750)
                splashStage = 1
                delay(if (effectiveReduceMotion) 380 else 800)
                showColdSplash = false
            }

            LocalizedTvRoot(localeOption = uiState.locale) { isArabic ->
                TvRescueTheme(
                    isArabic = isArabic,
                    reduceMotion = effectiveReduceMotion,
                    largeTextMode = uiState.largeTextMode,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (!showColdSplash) {
                            TvNavGraph(
                                uiState = uiState,
                                viewModel = viewModel,
                                activity = this@TvActivity,
                                onPickSafFolder = { safTreeLauncher.launch(null) },
                                launchSystemIntentForResult = { intent ->
                                    runCatching {
                                        systemActivityLauncher.launch(intent)
                                    }.onFailure {
                                        viewModel.onSystemIntentLaunchFailed()
                                    }
                                },
                            )
                        }

                        AnimatedVisibility(
                            visible = showColdSplash,
                            enter = fadeIn(animationSpec = tween(120)),
                            exit = fadeOut(animationSpec = tween(if (effectiveReduceMotion) 140 else 220)),
                        ) {
                            EgyphsSplashOverlay(
                                stage = splashStage,
                                onSkip = { showColdSplash = false },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalizedTvRoot(
    localeOption: AppLocaleOption,
    content: @Composable (isArabic: Boolean) -> Unit,
) {
    val baseContext = LocalContext.current
    val resolvedLocale = remember(localeOption, baseContext) {
        when (localeOption) {
            AppLocaleOption.SYSTEM -> baseContext.resources.configuration.locales[0]
            AppLocaleOption.ENGLISH -> Locale.forLanguageTag("en")
            AppLocaleOption.ARABIC -> Locale.forLanguageTag("ar")
        }
    }

    val isArabic = resolvedLocale.language.equals("ar", ignoreCase = true)
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    val localizedContext: Context = remember(baseContext, resolvedLocale) {
        val config = Configuration(baseContext.resources.configuration)
        config.setLocale(resolvedLocale)
        config.setLayoutDirection(resolvedLocale)
        baseContext.createConfigurationContext(config)
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalLayoutDirection provides layoutDirection,
    ) {
        content(isArabic)
    }
}
