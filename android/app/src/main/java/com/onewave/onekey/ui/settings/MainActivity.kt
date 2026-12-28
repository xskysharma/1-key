package com.onewave.onekey.ui.settings

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.onewave.onekey.OneKeyApp
import com.onewave.onekey.bridge.OneKeyRepository
import com.onewave.onekey.ui.components.LiquidGlassFloatingNavbar
import com.onewave.onekey.ui.components.SettingsTab
import com.onewave.onekey.ui.theme.LocalLiquidGlass
import com.onewave.onekey.ui.theme.OneKeyLiquidGlassTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val zeroNetVerified = OneKeyApp.verifyZeroNetworkPermission(application)

        setContent {
            val config by OneKeyRepository.config.collectAsState()
            val layout by OneKeyRepository.layout.collectAsState()
            val stats by OneKeyRepository.stats.collectAsState()
            val privacy by OneKeyRepository.privacy.collectAsState()

            OneKeyLiquidGlassTheme(
                themeName = config.theme,
                clearGlass = config.clear_glass,
                focusMode = config.focus_mode,
            ) {
                OneKeySettingsRoot(
                    zeroNetVerified = zeroNetVerified,
                    onOpenImeSettings = {
                        startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                    },
                    onShowImePicker = {
                        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                        imm?.showInputMethodPicker()
                    },
                    config = config,
                    postureName = layout.posture,
                    activeModeName = layout.mode,
                    stats = stats,
                    privacy = privacy,
                )
            }
        }
    }
}

@Composable
private fun OneKeySettingsRoot(
    zeroNetVerified: Boolean,
    onOpenImeSettings: () -> Unit,
    onShowImePicker: () -> Unit,
    config: com.onewave.onekey.bridge.EngineConfigDto,
    postureName: String,
    activeModeName: String,
    stats: com.onewave.onekey.bridge.LocalStatsDto,
    privacy: com.onewave.onekey.bridge.PrivacyStatusDto,
) {
    val glass = LocalLiquidGlass.current
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !glass.isDark
            isAppearanceLightNavigationBars = !glass.isDark
        }
    }
    var selectedTab by rememberSaveable { mutableStateOf(SettingsTab.Studio) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(glass.canvasBg)
    ) {
        // Atmospheric Liquid Glass ambient light orbs (softened so Clear Glass stays ultra-readable!)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val orbAlpha = when {
                glass.focusModeEnabled -> 0.04f
                !glass.isDark -> if (glass.clearGlassEnabled) 0.14f else 0.08f
                glass.canvasBg == Color(0xFF000000) -> if (glass.clearGlassEnabled) 0.12f else 0.0f
                glass.clearGlassEnabled -> 0.20f
                else -> 0.15f
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.accent.copy(alpha = orbAlpha), Color.Transparent),
                    center = Offset(size.width * 0.18f, size.height * 0.12f),
                    radius = size.width * 0.72f,
                ),
                center = Offset(size.width * 0.18f, size.height * 0.12f),
                radius = size.width * 0.72f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(glass.privacyGreen.copy(alpha = orbAlpha * 0.75f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.78f),
                    radius = size.width * 0.65f,
                ),
                center = Offset(size.width * 0.88f, size.height * 0.78f),
                radius = size.width * 0.65f,
            )
        }

        // Main screen content
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "settingsTabTransition",
            ) { tab ->
                when (tab) {
                    SettingsTab.Studio -> StudioScreen(
                        config = config,
                        postureName = postureName,
                        activeModeName = activeModeName,
                        stats = stats,
                        zeroNetVerified = zeroNetVerified,
                        onUpdateConfig = { OneKeyRepository.updateConfig(it) },
                        onOpenImeSettings = onOpenImeSettings,
                        onShowImePicker = onShowImePicker,
                    )

                    SettingsTab.Layouts -> LayoutsScreen(
                        config = config,
                        postureName = postureName,
                        activeModeName = activeModeName,
                        onUpdateConfig = { OneKeyRepository.updateConfig(it) },
                    )

                    SettingsTab.Intelligence -> IntelligenceScreen(
                        config = config,
                        stats = stats,
                        onUpdateConfig = { OneKeyRepository.updateConfig(it) },
                    )

                    SettingsTab.Privacy -> PrivacyScreen(
                        config = config,
                        privacy = privacy,
                        zeroNetVerified = zeroNetVerified,
                        onUpdateConfig = { OneKeyRepository.updateConfig(it) },
                    )
                }
            }
        }

        // Floating Apple iOS-26 Liquid Glass Pill Bottom Navigation Bar
        LiquidGlassFloatingNavbar(
            selectedTab = selectedTab,
            onSelectTab = { selectedTab = it },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
