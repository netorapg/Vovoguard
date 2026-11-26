package com.example.vovoguard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.*
import androidx.core.content.edit
import com.example.vovoguard.ui.screen.BlockedListScreen
import com.example.vovoguard.ui.screen.HomeScreen
import com.example.vovoguard.ui.screen.OnboardingScreen
import com.example.vovoguard.ui.theme.VovoguardTheme
import com.example.vovoguard.ui.viewmodel.HomeViewModel
import com.example.vovoguard.worker.SuspectAnalysisWorker

private enum class Screen { ONBOARDING, HOME, BLOCKED_LIST }

class MainActivity : ComponentActivity() {

    private val viewModel: HomeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        SuspectAnalysisWorker.schedule(this)

        val prefs = getSharedPreferences("vovoguard", MODE_PRIVATE)

        enableEdgeToEdge()
        setContent {
            VovoguardTheme {
                val onboardingDone = prefs.getBoolean("onboarding_complete", false)
                var currentScreen by remember {
                    mutableStateOf(if (onboardingDone) Screen.HOME else Screen.ONBOARDING)
                }

                when (currentScreen) {
                    Screen.ONBOARDING -> OnboardingScreen(
                        onComplete = {
                            prefs.edit { putBoolean("onboarding_complete", true) }
                            currentScreen = Screen.HOME
                        }
                    )
                    Screen.HOME -> HomeScreen(
                        viewModel = viewModel,
                        onNavigateToBlockedList = { currentScreen = Screen.BLOCKED_LIST }
                    )
                    Screen.BLOCKED_LIST -> BlockedListScreen(
                        viewModel = viewModel,
                        onBack = { currentScreen = Screen.HOME }
                    )
                }
            }
        }
    }
}
