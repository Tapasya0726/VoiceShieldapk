package com.voiceshield.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.voiceshield.app.model.CallConnectionState
import com.voiceshield.app.model.CallDirection
import com.voiceshield.app.ui.screens.*
import com.voiceshield.app.ui.theme.VoiceShieldTheme
import com.voiceshield.app.viewmodel.CallViewModel
import com.voiceshield.app.viewmodel.MainViewModel
import com.voiceshield.app.viewmodel.AudioAnalysisViewModel
import com.voiceshield.app.model.AudioAnalysisUiState

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private val callViewModel: CallViewModel by viewModels()
    private val audioAnalysisViewModel: AudioAnalysisViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            VoiceShieldTheme {
                val navController = rememberNavController()
                val sessionState by callViewModel.sessionState.collectAsState()
                val audioAnalysisState by audioAnalysisViewModel.uiState.collectAsState()
                val isSetupCompleted by viewModel.isSetupCompleted.collectAsState(initial = true)

                // Navigation Observer for Call States
                LaunchedEffect(sessionState.connectionState) {
                    when (sessionState.connectionState) {
                        CallConnectionState.CONNECTING -> {
                            if (sessionState.direction == CallDirection.OUTGOING) {
                                navController.navigate("outgoing_call")
                            }
                        }
                        CallConnectionState.RINGING -> {
                            navController.navigate("incoming_call")
                        }
                        CallConnectionState.ACTIVE -> {
                            navController.navigate("active_call") {
                                popUpTo("home") { inclusive = false }
                            }
                        }
                        CallConnectionState.ENDED -> {
                            navController.navigate("end_call") {
                                popUpTo("home") { inclusive = false }
                            }
                        }
                        CallConnectionState.FAILED -> {
                            navController.popBackStack("home", inclusive = false)
                        }
                        else -> {}
                    }
                }

                LaunchedEffect(audioAnalysisState) {
                    if (audioAnalysisState is AudioAnalysisUiState.Success && navController.currentDestination?.route == "audio_analysis") {
                        navController.navigate("audio_result")
                    }
                }

                // Global Logout Observer
                LaunchedEffect(isSetupCompleted) {
                    if (isSetupCompleted == false) {
                        navController.navigate("splash") {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                }

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "splash",
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable("splash") {
                            SplashScreen(
                                viewModel = viewModel,
                                onNavigateToWelcome = {
                                    navController.navigate("welcome") {
                                        popUpTo("splash") { inclusive = true }
                                    }
                                },
                                onNavigateToHome = {
                                    navController.navigate("home") {
                                        popUpTo("splash") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("welcome") {
                            WelcomeScreen(
                                onNavigateToPermissions = {
                                    navController.navigate("permissions")
                                }
                            )
                        }
                        composable("permissions") {
                            PermissionsScreen(
                                onNavigateToProfile = {
                                    navController.navigate("profile_setup") {
                                        popUpTo("welcome") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("profile_setup") {
                            ProfileSetupScreen(
                                viewModel = viewModel,
                                onNavigateToHome = {
                                    navController.navigate("home") {
                                        popUpTo("profile_setup") { inclusive = true }
                                    }
                                }
                            )
                        }
                        composable("home") {
                            HomeScreen(
                                viewModel = viewModel,
                                callViewModel = callViewModel,
                                onNavigateToMakeCall = {
                                    navController.navigate("contact_selection")
                                },
                                onNavigateToAudioAnalysis = {
                                    audioAnalysisViewModel.retryFileSelection()
                                    navController.navigate("audio_analysis")
                                },
                                onNavigateToHistory = {
                                    navController.navigate("history")
                                },
                                onNavigateToSettings = {
                                    navController.navigate("settings")
                                }
                            )
                        }
                        composable("audio_analysis") {
                            AudioAnalysisScreen(
                                viewModel = audioAnalysisViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("audio_result") {
                            val result = (audioAnalysisState as? AudioAnalysisUiState.Success)?.result
                            if (result != null) {
                                AudioAnalysisResultScreen(
                                    result = result,
                                    onUploadAnother = {
                                        audioAnalysisViewModel.retryFileSelection()
                                        navController.popBackStack("audio_analysis", false)
                                    },
                                    onBackToHome = {
                                        audioAnalysisViewModel.retryFileSelection()
                                        navController.navigate("home") {
                                            popUpTo("home") { inclusive = false }
                                            launchSingleTop = true
                                        }
                                    }
                                )
                            }
                        }
                        composable("contact_selection") {
                            ContactSelectionScreen(
                                viewModel = viewModel,
                                onNavigateToOutgoing = { contact ->
                                    callViewModel.startOutgoingCall(contact)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("outgoing_call") {
                            OutgoingCallScreen(
                                viewModel = callViewModel,
                                onCancel = { callViewModel.declineIncomingCall() }
                            )
                        }
                        composable("incoming_call") {
                            IncomingCallScreen(
                                viewModel = callViewModel,
                                onAnswer = { callViewModel.answerIncomingCall() },
                                onDecline = { callViewModel.declineIncomingCall() }
                            )
                        }
                        composable("active_call") {
                            ActiveCallScreen(
                                viewModel = callViewModel,
                                onEndCall = { callViewModel.endCall() }
                            )
                        }
                        composable("end_call") {
                            EndCallScreen(
                                viewModel = callViewModel,
                                onBackToHome = {
                                    val result = callViewModel.getFinalCallResult()
                                    if (result != null) {
                                        viewModel.logCallHistory(result)
                                        callViewModel.clearFinalCallResult()
                                    }
                                    navController.navigate("home") {
                                        popUpTo("home") { inclusive = true }
                                    }
                                },
                                onViewHistory = {
                                    val result = callViewModel.getFinalCallResult()
                                    if (result != null) {
                                        viewModel.logCallHistory(result)
                                        callViewModel.clearFinalCallResult()
                                    }
                                    navController.navigate("history") {
                                        popUpTo("home") { inclusive = false }
                                    }
                                }
                            )
                        }
                        composable("history") {
                            CallHistoryScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("settings") {
                            SettingsScreen(
                                viewModel = viewModel,
                                onNavigateToAbout = {
                                    navController.navigate("about")
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                        composable("about") {
                            AboutVoiceShieldScreen(
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
