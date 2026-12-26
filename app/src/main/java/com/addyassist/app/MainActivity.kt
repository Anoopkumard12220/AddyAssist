package com.addyassist.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.addyassist.app.core.designsystem.AddyAssistTheme
import com.addyassist.app.core.navigation.AddyAssistNavHost
import com.addyassist.app.feature.splash.MainAppViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val mainViewModel: MainAppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        splashScreen.setKeepOnScreenCondition {
            !mainViewModel.uiState.value.isReady
        }

        setContent {
            val state by mainViewModel.uiState.collectAsStateWithLifecycle()
            AddyAssistTheme(themeMode = state.themeMode) {
                if (state.isReady) {
                    AddyAssistNavHost(startInOnboarding = !state.onboardingCompleted)
                }
            }
        }
    }
}
