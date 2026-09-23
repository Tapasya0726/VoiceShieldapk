package com.voiceshield.app.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.widget.Toast
import com.voiceshield.app.BuildConfig
import com.voiceshield.app.R
import com.voiceshield.app.model.*
import com.voiceshield.app.repository.ContactListState
import com.voiceshield.app.repository.PhoneAuthUiState
import com.voiceshield.app.ui.theme.*
import com.voiceshield.app.viewmodel.CallViewModel
import com.voiceshield.app.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

// --- REUSABLE COMPONENTS ---

@Composable
fun VoiceShieldLogo(
    modifier: Modifier = Modifier,
    showGlow: Boolean = true
) {
    Box(contentAlignment = Alignment.Center, modifier = modifier) {
        if (showGlow) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .shadow(
                        elevation = 20.dp,
                        shape = CircleShape,
                        ambientColor = CyberMint,
                        spotColor = CyberMint
                    )
                    .background(CyberMint.copy(alpha = 0.05f), CircleShape)
            )
        }
        Image(
            painter = painterResource(id = R.drawable.ic_voiceshield_logo),
            contentDescription = "VoiceShield Logo",
            modifier = Modifier.size(96.dp)
        )
    }
}

@Composable
fun CyberTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    readOnly: Boolean = false,
    trailingIcon: @Composable (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        readOnly = readOnly,
        trailingIcon = trailingIcon,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = CyberMint,
            unfocusedBorderColor = CyberSurfaceVariant,
            focusedTextColor = TextNearWhite,
            unfocusedTextColor = TextNearWhite,
            focusedLabelColor = CyberMint,
            unfocusedLabelColor = TextCoolGrayGreen,
            cursorColor = CyberMint,
            disabledBorderColor = CyberSurfaceVariant,
            disabledTextColor = TextCoolGrayGreen
        )
    )
}

@Composable
fun LiveWaveform(modifier: Modifier = Modifier, color: Color = CyberMint) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform")
    val heights = List(16) { index ->
        infiniteTransition.animateFloat(
            initialValue = 0.2f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 300 + (index * 40), easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar_$index"
        )
    }

    Row(
        modifier = modifier.height(64.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        heights.forEach { heightScale ->
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(heightScale.value)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
        }
    }
}

// --- SCREENS ---

@Composable
fun SplashScreen(
    viewModel: MainViewModel,
    onNavigateToWelcome: () -> Unit,
    onNavigateToHome: () -> Unit
) {
    val isSetupCompleted by viewModel.isSetupCompleted.collectAsState(initial = null)
    var startAnimation by remember { mutableStateOf(false) }

    val alphaAnim by animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0f,
        animationSpec = tween(durationMillis = 1200), label = ""
    )

    val scaleAnim by animateFloatAsState(
        targetValue = if (startAnimation) 1f else 0.85f,
        animationSpec = tween(durationMillis = 1200, easing = { x ->
            val t = x - 1.0f
            t * t * ((2.0f + 1.0f) * t + 2.0f) + 1.0f
        }), label = ""
    )

    LaunchedEffect(key1 = true) {
        startAnimation = true
        delay(2600)
        if (isSetupCompleted == true) {
            onNavigateToHome()
        } else if (isSetupCompleted == false) {
            onNavigateToWelcome()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberBackground),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .alpha(alphaAnim)
                .scale(scaleAnim)
        ) {
            VoiceShieldLogo(modifier = Modifier.size(140.dp))
            Spacer(modifier = Modifier.height(32.dp))
            Text(
                text = "VOICE SHIELD",
                style = MaterialTheme.typography.displayLarge,
                color = CyberMint,
                fontWeight = FontWeight.Black
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Your voice. Protected.",
                style = MaterialTheme.typography.titleLarge,
                color = TextCoolGrayGreen,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun WelcomeScreen(onNavigateToPermissions: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberBackground)
            .padding(28.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = R.drawable.ic_voiceshield_logo),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "VoiceShield",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextNearWhite,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            Text(
                text = "Safer\nConversations",
                style = MaterialTheme.typography.headlineLarge,
                fontSize = 42.sp,
                lineHeight = 48.sp,
                color = TextNearWhite,
                fontWeight = FontWeight.Black
            )
            Text(
                text = "Start Here",
                style = MaterialTheme.typography.headlineLarge,
                fontSize = 42.sp,
                color = CyberMint,
                fontWeight = FontWeight.Black
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Detect. Prevent. Stay Secure.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextCoolGrayGreen
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(
                            modifier = Modifier
                                .size(240.dp)
                                .shadow(
                                    elevation = 40.dp,
                                    shape = CircleShape,
                                    ambientColor = CyberMint,
                                    spotColor = CyberMint
                                )
                                .background(CyberMint.copy(alpha = 0.03f), CircleShape)
                        )
                        VoiceShieldLogo(modifier = Modifier.size(180.dp), showGlow = false)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OnboardingFeature(icon = Icons.Default.VerifiedUser, title = "Detect", sub = "Voice Threats")
                OnboardingFeature(icon = Icons.Default.Lock, title = "Real-time", sub = "Protection")
                OnboardingFeature(icon = Icons.Default.PersonOutline, title = "Your Voice", sub = "Your Safety")
            }

            Spacer(modifier = Modifier.height(40.dp))

            Button(
                onClick = onNavigateToPermissions,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyberMint),
                shape = RoundedCornerShape(32.dp)
            ) {
                Text(
                    text = "Get Started →",
                    style = MaterialTheme.typography.titleLarge,
                    color = CyberBackground,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun OnboardingFeature(icon: ImageVector, title: String, sub: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(imageVector = icon, contentDescription = null, tint = CyberMint, modifier = Modifier.size(28.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = title, fontSize = 12.sp, color = TextNearWhite, fontWeight = FontWeight.Bold)
        Text(text = sub, fontSize = 10.sp, color = TextCoolGrayGreen)
    }
}

@Composable
fun PermissionsScreen(onNavigateToProfile: () -> Unit) {

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { result ->

            val microphoneGranted =
                result[Manifest.permission.RECORD_AUDIO] == true

            val contactsGranted =
                result[Manifest.permission.READ_CONTACTS] == true

            val notificationsGranted =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    result[Manifest.permission.POST_NOTIFICATIONS] == true
                } else {
                    true
                }

            if (microphoneGranted && contactsGranted && notificationsGranted) {
                onNavigateToProfile()
            }
        }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberBackground)
            .padding(28.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Protect Your Voice",
                style = MaterialTheme.typography.headlineLarge,
                color = TextNearWhite
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "VoiceShield needs a few permissions to provide protected calling.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextCoolGrayGreen
            )
            Spacer(modifier = Modifier.height(40.dp))

            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                CyberPermissionCard(
                    icon = Icons.Default.Mic,
                    title = "Microphone",
                    desc = "Used for VoiceShield protected calls",
                    isGranted = false
                )
                CyberPermissionCard(
                    icon = Icons.Default.Contacts,
                    title = "Contacts",
                    desc = "Find people you know on VoiceShield",
                    isGranted = false
                )
                CyberPermissionCard(
                    icon = Icons.Default.Notifications,
                    title = "Notifications",
                    desc = "Incoming call notifications",
                    isGranted = false
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Button(
                onClick = {
                    val permissions = mutableListOf(
                        Manifest.permission.RECORD_AUDIO,
                        Manifest.permission.READ_CONTACTS
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        permissions.add(Manifest.permission.POST_NOTIFICATIONS)
                    }

                    permissionLauncher.launch(permissions.toTypedArray())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyberMint),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = "Allow Permissions",
                    style = MaterialTheme.typography.labelLarge,
                    color = CyberBackground
                )
            }
        }
    }
}

@Composable
fun CyberPermissionCard(icon: ImageVector, title: String, desc: String, isGranted: Boolean) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, if (isGranted) CyberMint.copy(alpha = 0.2f) else CyberMint.copy(alpha = 0.1f), RoundedCornerShape(20.dp)),
        colors = CardDefaults.cardColors(containerColor = CyberSurface),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(CyberMint.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = if (isGranted) CyberMint else TextCoolGrayGreen)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleLarge, color = TextNearWhite)
                Text(text = desc, style = MaterialTheme.typography.bodySmall, color = TextCoolGrayGreen)
            }
            Text(
                text = if (isGranted) "Allowed" else "Allow",
                style = MaterialTheme.typography.labelLarge,
                color = if (isGranted) CyberMint else CyberTeal,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ProfileSetupScreen(viewModel: MainViewModel, onNavigateToHome: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    val vsId by viewModel.generatedId.collectAsState()
    val authState by viewModel.authUiState.collectAsState()
    
    val context = LocalContext.current
    val activity = context as Activity

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberBackground)
            .padding(28.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Set up your VoiceShield profile",
                style = MaterialTheme.typography.headlineMedium,
                color = TextNearWhite
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Your profile helps people recognize you when you make protected calls.",
                style = MaterialTheme.typography.bodyLarge,
                color = TextCoolGrayGreen
            )
            Spacer(modifier = Modifier.height(40.dp))

            CyberTextField(
                value = name,
                onValueChange = { name = it },
                label = "Name",
                placeholder = "Rahul Sharma",
                readOnly = authState is PhoneAuthUiState.Verified
            )
            Spacer(modifier = Modifier.height(20.dp))
            CyberTextField(
                value = phone,
                onValueChange = { phone = it },
                label = "Phone number",
                placeholder = "+91 98765 43210",
                readOnly = authState is PhoneAuthUiState.Verified,
                trailingIcon = if (authState is PhoneAuthUiState.Verified) {
                    { Icon(Icons.Default.CheckCircle, contentDescription = "Verified", tint = StatusSafeGreen) }
                } else null
            )
            
            Spacer(modifier = Modifier.height(24.dp))

            // OTP Section - Visible when code is sent or verifying
            if (authState is PhoneAuthUiState.CodeSent || authState is PhoneAuthUiState.Verifying || authState is PhoneAuthUiState.Error) {
                if (authState !is PhoneAuthUiState.Verified) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp)
                            .border(1.dp, CyberMint.copy(alpha = 0.2f), RoundedCornerShape(20.dp)),
                        colors = CardDefaults.cardColors(containerColor = CyberSurfaceVariant),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Text(text = "Verify Your Phone", style = MaterialTheme.typography.titleLarge, color = TextNearWhite)
                            Text(text = "Code sent to $phone", style = MaterialTheme.typography.bodySmall, color = TextCoolGrayGreen)
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            CyberTextField(value = otpCode, onValueChange = { if (it.length <= 6) otpCode = it }, label = "6-digit OTP", placeholder = "123456")
                            
                            if (authState is PhoneAuthUiState.Error) {
                                Text(text = (authState as PhoneAuthUiState.Error).message, color = StatusFakeRed, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                            }
                            
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { viewModel.resendOtp(activity) }) {
                                    Text("Resend code", color = CyberTeal)
                                }
                                Button(
                                    onClick = { viewModel.verifyOtp(otpCode) },
                                    enabled = otpCode.length == 6,
                                    colors = ButtonDefaults.buttonColors(containerColor = CyberMint),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    if (authState is PhoneAuthUiState.Verifying) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = CyberBackground, strokeWidth = 2.dp)
                                    } else {
                                        Text("Verify OTP", color = CyberBackground)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, CyberTeal.copy(alpha = 0.2f), RoundedCornerShape(24.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberSurfaceVariant),
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(
                    modifier = Modifier.padding(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(text = "VoiceShield ID", fontSize = 12.sp, color = TextCoolGrayGreen, fontWeight = FontWeight.Bold)
                        Text(text = vsId, style = MaterialTheme.typography.headlineMedium, color = CyberTeal, fontWeight = FontWeight.Black)
                    }
                    IconButton(
                        onClick = { viewModel.generateNewVoiceShieldId() },
                        modifier = Modifier.background(CyberTeal.copy(alpha = 0.1f), CircleShape)
                    ) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = CyberTeal)
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))

            if (authState !is PhoneAuthUiState.Verified) {
                Button(
                    onClick = { viewModel.sendVerificationCode(activity, phone) },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberTeal),
                    shape = RoundedCornerShape(16.dp),
                    enabled = phone.isNotBlank() && authState !is PhoneAuthUiState.SendingCode
                ) {
                    if (authState is PhoneAuthUiState.SendingCode) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = CyberBackground, strokeWidth = 2.dp)
                    } else {
                        Text(text = "Verify Phone Number", style = MaterialTheme.typography.labelLarge, color = CyberBackground)
                    }
                }
                Text(text = "Phone verification required", color = TextCoolGrayGreen, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            } else {
                var isPublishing by remember { mutableStateOf(false) }
                Button(
                    onClick = {
                        if (name.isNotBlank() && !isPublishing) {
                            isPublishing = true
                            viewModel.completeSetup(name, phone, vsId) { success ->
                                isPublishing = false
                                if (success) {
                                    onNavigateToHome()
                                } else {
                                    Toast.makeText(context, "Failed to publish profile. Check connection.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(60.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CyberMint),
                    shape = RoundedCornerShape(16.dp),
                    enabled = name.isNotBlank() && !isPublishing
                ) {
                    if (isPublishing) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = CyberBackground, strokeWidth = 2.dp)
                    } else {
                        Text(text = "Complete Profile", style = MaterialTheme.typography.labelLarge, color = CyberBackground)
                    }
                }
                Text(text = "✓ Phone Verified", color = StatusSafeGreen, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            }
            
            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}

// --- HOME SCREEN ---

@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    callViewModel: CallViewModel,
    onNavigateToMakeCall: () -> Unit,
    onNavigateToAudioAnalysis: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onNavigateToSettings: () -> Unit
) {
    val userName by viewModel.userName.collectAsState(initial = "")
    val history by viewModel.callHistory.collectAsState()
    val contactListState by viewModel.contactListState.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberBackground)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(16.dp))
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(52.dp).clip(CircleShape).background(CyberSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Person, contentDescription = null, tint = CyberMint, modifier = Modifier.size(32.dp))
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(text = "Hi, $userName", style = MaterialTheme.typography.titleLarge, color = TextNearWhite, fontWeight = FontWeight.Bold)
                        Text(text = "Stay Aware, Stay Safe", style = MaterialTheme.typography.bodySmall, color = TextCoolGrayGreen)
                    }
                }
                IconButton(
                    onClick = { },
                    modifier = Modifier.background(CyberSurface, CircleShape)
                ) {
                    Icon(imageVector = Icons.Default.NotificationsNone, contentDescription = "Notifications", tint = CyberMint)
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            
            // Protection Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(StatusSafeGreen.copy(alpha = 0.08f))
                    .border(1.dp, StatusSafeGreen.copy(alpha = 0.2f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = StatusSafeGreen, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Protection Active", style = MaterialTheme.typography.labelMedium, color = StatusSafeGreen, fontWeight = FontWeight.Bold)
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Primary MAKE A CALL Action
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .clickable { onNavigateToMakeCall() }
                    .border(1.dp, CyberMint.copy(alpha = 0.15f), RoundedCornerShape(28.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberSurface),
                shape = RoundedCornerShape(28.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier.size(64.dp).clip(CircleShape).background(CyberMint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(imageVector = Icons.Default.Call, contentDescription = null, tint = CyberBackground, modifier = Modifier.size(32.dp))
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                    Text(text = "MAKE A CALL", style = MaterialTheme.typography.headlineSmall, color = TextNearWhite, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                    Text(text = "Start a protected VoiceShield call", style = MaterialTheme.typography.bodyMedium, color = TextCoolGrayGreen)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).clickable { onNavigateToAudioAnalysis() }
                    .border(1.dp, CyberTeal.copy(alpha = 0.2f), RoundedCornerShape(22.dp)),
                colors = CardDefaults.cardColors(containerColor = CyberSurface),
                shape = RoundedCornerShape(22.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(CyberTeal.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.GraphicEq, contentDescription = null, tint = CyberTeal, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("ANALYZE AUDIO", style = MaterialTheme.typography.titleMedium, color = TextNearWhite, fontWeight = FontWeight.Black, letterSpacing = .5.sp)
                        Text("Choose a file for audio analysis", style = MaterialTheme.typography.bodySmall, color = TextCoolGrayGreen)
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Recent Activity
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = "RECENT ACTIVITY", style = MaterialTheme.typography.labelLarge, color = TextNearWhite, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                TextButton(onClick = onNavigateToHistory) {
                    Text(text = "See all", color = CyberMint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (history.isEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(Icons.Default.History, contentDescription = null, tint = CyberSurfaceVariant, modifier = Modifier.size(48.dp))
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(text = "No recent activity", color = TextNearWhite, fontWeight = FontWeight.Bold)
                            Text(text = "Your protected calls will appear here.", color = TextCoolGrayGreen, fontSize = 12.sp)
                        }
                    }
                } else {
                    items(history.take(5)) { entry ->
                        RecentActivityRow(entry)
                    }
                }
            }

            // Bottom Nav
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = CyberSurface,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BottomNavItem(icon = Icons.Default.Home, label = "Home", isSelected = true, onClick = { })
                    BottomNavItem(icon = Icons.Default.History, label = "History", isSelected = false, onClick = onNavigateToHistory)
                    BottomNavItem(icon = Icons.Default.Settings, label = "Settings", isSelected = false, onClick = onNavigateToSettings)
                }
            }
        }
        
        // Demo hidden trigger for incoming call in debug
        Box(modifier = Modifier.size(40.dp).align(Alignment.TopEnd).clickable { 
            val contacts = (contactListState as? ContactListState.Success)?.contacts.orEmpty()
            val rahul = contacts.find { it.name == "Rahul" }
            if (rahul != null) callViewModel.triggerDemoIncomingCall(rahul)
        })
    }
}

@Composable
fun RecentActivityRow(entry: CallHistoryEntry) {
    val statusColor = when(entry.finalState) {
        CallRiskState.SAFE -> StatusSafeGreen
        CallRiskState.SUSPICIOUS -> StatusSuspiciousAmber
        CallRiskState.FAKE -> StatusFakeRed
        CallRiskState.CRITICAL -> StatusCriticalCrimson
    }

    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CyberSurface).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(42.dp).background(CyberMint.copy(alpha = 0.05f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = Icons.Default.Person, contentDescription = null, tint = CyberMint, modifier = Modifier.size(22.dp))
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = entry.contactName, style = MaterialTheme.typography.titleMedium, color = TextNearWhite, fontWeight = FontWeight.Bold)
            Text(
                text = entry.finalState.name, 
                color = statusColor, 
                style = MaterialTheme.typography.labelSmall, 
                fontWeight = FontWeight.Black
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(text = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(entry.timestamp)), style = MaterialTheme.typography.labelSmall, color = TextCoolGrayGreen)
            val minutes = entry.durationSeconds / 60
            val seconds = entry.durationSeconds % 60
            Text(text = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds), style = MaterialTheme.typography.labelSmall, color = TextSubduedGray)
        }
    }
}

@Composable
fun BottomNavItem(icon: ImageVector, label: String, isSelected: Boolean, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable { onClick() }.padding(8.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = if (isSelected) CyberMint else TextCoolGrayGreen, modifier = Modifier.size(24.dp))
        Text(text = label, fontSize = 11.sp, color = if (isSelected) CyberMint else TextCoolGrayGreen, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
    }
}

// --- CONTACT SELECTION ---

@Composable
fun ContactSelectionScreen(
    viewModel: MainViewModel,
    onNavigateToOutgoing: (Contact) -> Unit,
    onBack: () -> Unit
) {
    val contactState by viewModel.contactListState.collectAsState()
    var searchQuery by remember { mutableStateOf("") }
    
    Box(modifier = Modifier.fillMaxSize().background(CyberBackground).padding(horizontal = 24.dp)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.background(CyberSurface, CircleShape)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextNearWhite)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(text = "MAKE A CALL", style = MaterialTheme.typography.titleLarge, color = TextNearWhite, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            Text(text = "Search Contacts", style = MaterialTheme.typography.headlineSmall, color = TextNearWhite, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(16.dp))
            
            CyberTextField(value = searchQuery, onValueChange = { searchQuery = it }, label = "Search contacts...", placeholder = "Name or number")
            
            Spacer(modifier = Modifier.height(24.dp))
            
            when (val state = contactState) {
                is ContactListState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = CyberMint)
                    }
                }
                is ContactListState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(text = "Failed to load directory", color = StatusFakeRed)
                            Text(text = state.message, color = TextCoolGrayGreen, fontSize = 12.sp)
                            Button(onClick = { viewModel.refreshDirectory() }, colors = ButtonDefaults.buttonColors(containerColor = CyberSurfaceVariant)) {
                                Text("Retry")
                            }
                        }
                    }
                }
                is ContactListState.Success -> {
                    val filteredContacts = if (searchQuery.isEmpty()) state.contacts else state.contacts.filter { 
                        it.name.contains(searchQuery, ignoreCase = true) || (it.phoneNumber?.contains(searchQuery) ?: false) || it.voiceShieldId.contains(searchQuery, ignoreCase = true)
                    }

                    if (filteredContacts.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(text = if (searchQuery.isEmpty()) "No other users found" else "No matches found", color = TextCoolGrayGreen)
                        }
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            items(filteredContacts) { contact ->
                                ContactRow(contact = contact, onClick = { if (contact.isAvailable) onNavigateToOutgoing(contact) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ContactRow(contact: Contact, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CyberSurface)
            .clickable { onClick() }
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(CyberMint.copy(alpha = 0.05f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Person, contentDescription = null, tint = CyberMint)
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = contact.name, color = TextNearWhite, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(if (contact.isAvailable) CyberMint else TextSubduedGray))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (contact.isAvailable) "VoiceShield • Available" else "VoiceShield • Offline", 
                    color = if (contact.isAvailable) CyberMint else TextCoolGrayGreen, 
                    fontSize = 12.sp
                )
            }
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, tint = CyberSurfaceVariant, modifier = Modifier.size(14.dp))
    }
}

// --- CALL SCREENS ---

@Composable
fun OutgoingCallScreen(
    viewModel: CallViewModel,
    onCancel: () -> Unit
) {
    val state by viewModel.sessionState.collectAsState()
    
    Box(modifier = Modifier.fillMaxSize().background(CyberBackground), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "VoiceShield", style = MaterialTheme.typography.titleLarge, color = CyberMint, fontWeight = FontWeight.Black)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = StatusSafeGreen, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Protection Active", color = StatusSafeGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            
            Spacer(modifier = Modifier.height(80.dp))
            
            Box(
                modifier = Modifier.size(140.dp).clip(CircleShape).background(CyberSurface).border(2.dp, CyberMint.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = CyberMint, modifier = Modifier.size(72.dp))
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Text(text = state.contact?.name ?: "Unknown", style = MaterialTheme.typography.headlineMedium, color = TextNearWhite, fontWeight = FontWeight.Bold)
            Text(text = "Calling...", color = TextCoolGrayGreen, style = MaterialTheme.typography.titleLarge)
            
            Spacer(modifier = Modifier.height(48.dp))
            
            LiveWaveform(color = CyberMint.copy(alpha = 0.4f))
            
            Spacer(modifier = Modifier.height(100.dp))
            
            IconButton(
                onClick = onCancel,
                modifier = Modifier.size(72.dp).clip(CircleShape).background(Color.Red.copy(alpha = 0.2f)).border(1.dp, Color.Red, CircleShape)
            ) {
                Icon(Icons.Default.CallEnd, contentDescription = "Cancel", tint = Color.Red, modifier = Modifier.size(32.dp))
            }
        }
    }
}

@Composable
fun IncomingCallScreen(
    viewModel: CallViewModel,
    onAnswer: () -> Unit,
    onDecline: () -> Unit
) {
    val state by viewModel.sessionState.collectAsState()
    val isConnecting = state.connectionState == CallConnectionState.CONNECTING
    val contact = if (isConnecting) state.contact else state.incomingContact

    Box(modifier = Modifier.fillMaxSize().background(CyberBackground), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (isConnecting) "ESTABLISHING SECURE CONNECTION" else "INCOMING VOICESHIELD CALL", 
                style = MaterialTheme.typography.labelLarge, 
                color = if (isConnecting) CyberTeal else CyberMint, 
                letterSpacing = 2.sp, 
                fontWeight = FontWeight.Black
            )
            Spacer(modifier = Modifier.height(80.dp))
            
            Box(
                modifier = Modifier.size(140.dp).clip(CircleShape).background(CyberSurface).border(2.dp, CyberMint.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = CyberMint, modifier = Modifier.size(72.dp))
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Text(text = contact?.name ?: "Unknown", style = MaterialTheme.typography.headlineMedium, color = TextNearWhite, fontWeight = FontWeight.Bold)
            Text(text = if (isConnecting) "Connecting..." else "VoiceShield Identity: ${contact?.voiceShieldId}", color = TextCoolGrayGreen, style = MaterialTheme.typography.titleSmall)
            
            Spacer(modifier = Modifier.height(20.dp))
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = StatusSafeGreen, modifier = Modifier.size(14.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = "Protection Active", color = StatusSafeGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            
            Spacer(modifier = Modifier.height(100.dp))
            
            if (isConnecting) {
                CircularProgressIndicator(color = CyberMint, modifier = Modifier.size(48.dp))
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = onDecline,
                            modifier = Modifier.size(80.dp).clip(CircleShape).background(Color.Red.copy(alpha = 0.2f)).border(1.dp, Color.Red, CircleShape)
                        ) {
                            Icon(Icons.Default.CallEnd, contentDescription = "Decline", tint = Color.Red, modifier = Modifier.size(36.dp))
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = "Decline", color = TextNearWhite, fontWeight = FontWeight.Bold)
                    }
                    
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        IconButton(
                            onClick = onAnswer,
                            modifier = Modifier.size(80.dp).clip(CircleShape).background(StatusSafeGreen.copy(alpha = 0.2f)).border(1.dp, StatusSafeGreen, CircleShape)
                        ) {
                            Icon(Icons.Default.Call, contentDescription = "Answer", tint = StatusSafeGreen, modifier = Modifier.size(36.dp))
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = "Answer", color = TextNearWhite, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveCallScreen(
    viewModel: CallViewModel,
    onEndCall: () -> Unit
) {
    val state by viewModel.sessionState.collectAsState()
    val analysis by viewModel.callAnalysisState.collectAsState()
    var showKeypad by remember { mutableStateOf(false) }
    
    val statusColor = when(analysis.state) {
        CallRiskState.SAFE -> StatusSafeGreen
        CallRiskState.SUSPICIOUS -> StatusSuspiciousAmber
        CallRiskState.FAKE -> StatusFakeRed
        CallRiskState.CRITICAL -> StatusCriticalCrimson
    }

    val context = LocalContext.current
    
    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(CyberBackground)) {
        Column(modifier = Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // Header
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(text = "VoiceShield", style = MaterialTheme.typography.titleLarge, color = CyberMint, fontWeight = FontWeight.Black)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(StatusSafeGreen.copy(alpha = 0.12f)).border(1.dp, StatusSafeGreen.copy(alpha = 0.3f), RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = StatusSafeGreen, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = "Protection Active", color = StatusSafeGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            Text(text = state.contact?.name ?: "Unknown", style = MaterialTheme.typography.headlineMedium, color = TextNearWhite, fontWeight = FontWeight.Bold)
            
            val minutes = state.durationSeconds / 60
            val seconds = state.durationSeconds % 60
            Text(
                text = if (state.connectionState == CallConnectionState.ON_HOLD) "ON HOLD" else String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds), 
                color = if (state.connectionState == CallConnectionState.ON_HOLD) StatusSuspiciousAmber else TextCoolGrayGreen, 
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(32.dp))
            
            LiveWaveform(modifier = Modifier.fillMaxWidth(), color = if (state.connectionState == CallConnectionState.ON_HOLD) TextSubduedGray else statusColor)
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Risk State Display
            Text(text = "CURRENT STATE", style = MaterialTheme.typography.labelLarge, color = TextCoolGrayGreen, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Text(text = if (state.connectionState == CallConnectionState.ON_HOLD) "PAUSED" else analysis.state.name, style = MaterialTheme.typography.displaySmall, color = if (state.connectionState == CallConnectionState.ON_HOLD) TextCoolGrayGreen else statusColor, fontWeight = FontWeight.Black)
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Risk Score Circular Display
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { analysis.riskScore / 100f },
                    modifier = Modifier.size(200.dp),
                    color = statusColor,
                    strokeWidth = 14.dp,
                    trackColor = statusColor.copy(alpha = 0.1f),
                    strokeCap = StrokeCap.Round,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "RISK SCORE", style = MaterialTheme.typography.labelMedium, color = TextCoolGrayGreen, fontWeight = FontWeight.Bold)
                    Text(text = "${analysis.riskScore}%", style = MaterialTheme.typography.displayMedium, color = TextNearWhite, fontWeight = FontWeight.Black)
                }
            }
            
            Text(text = "Live Analysis (Multi-Evidence)", style = MaterialTheme.typography.bodySmall, color = TextCoolGrayGreen, modifier = Modifier.padding(top = 16.dp))

            Spacer(modifier = Modifier.weight(1f))
            
            // Call Controls - Exactly 5
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                CallControlButton(
                    icon = if (state.isMuted) Icons.Default.MicOff else Icons.Default.Mic, 
                    label = if (state.isMuted) "Unmute" else "Mute",
                    isSelected = state.isMuted,
                    onClick = { viewModel.toggleMute() }
                )
                CallControlButton(
                    icon = Icons.Default.Dialpad, 
                    label = "Keypad",
                    onClick = { showKeypad = true }
                )
                CallControlButton(
                    icon = Icons.Default.CallEnd, 
                    label = "End", 
                    isDestructive = true,
                    onClick = onEndCall
                )
                CallControlButton(
                    icon = if (state.isSpeakerEnabled) Icons.Default.VolumeUp else Icons.AutoMirrored.Filled.VolumeDown, 
                    label = "Speaker",
                    isSelected = state.isSpeakerEnabled,
                    onClick = { viewModel.toggleSpeaker() }
                )
                CallControlButton(
                    icon = if (state.connectionState == CallConnectionState.ON_HOLD) Icons.Default.PlayArrow else Icons.Default.Pause, 
                    label = if (state.connectionState == CallConnectionState.ON_HOLD) "Resume" else "Hold",
                    isSelected = state.connectionState == CallConnectionState.ON_HOLD,
                    onClick = { viewModel.toggleHold() }
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
        }

        // Keypad Overlay
        if (showKeypad) {
            KeypadOverlay(
                digits = state.keypadDigits,
                onDigit = { viewModel.sendDtmf(it) },
                onClose = { showKeypad = false }
            )
        }
    }
}

@Composable
fun CallControlButton(
    icon: ImageVector, 
    label: String, 
    isDestructive: Boolean = false, 
    isSelected: Boolean = false,
    onClick: () -> Unit = {}
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isDestructive -> Color.Red.copy(alpha = 0.2f)
                        isSelected -> CyberMint.copy(alpha = 0.2f)
                        else -> CyberSurface
                    }
                )
                .border(
                    1.dp, 
                    when {
                        isDestructive -> Color.Red
                        isSelected -> CyberMint
                        else -> CyberSurfaceVariant
                    }, 
                    CircleShape
                )
        ) {
            Icon(
                icon, 
                contentDescription = label, 
                tint = when {
                    isDestructive -> Color.Red
                    isSelected -> CyberMint
                    else -> TextNearWhite
                }
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = label, fontSize = 10.sp, color = if (isSelected) CyberMint else TextCoolGrayGreen, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun KeypadOverlay(digits: String, onDigit: (Char) -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    Box(
        modifier = Modifier.fillMaxSize().background(CyberBackground.copy(alpha = 0.95f)).clickable(enabled = false) {},
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Default.Close, contentDescription = "Close Keypad", tint = TextNearWhite)
                }
            }
            
            Text(text = digits.ifEmpty { " " }, style = MaterialTheme.typography.displaySmall, color = TextNearWhite, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 32.dp))
            
            val rows = listOf(
                listOf('1', '2', '3'),
                listOf('4', '5', '6'),
                listOf('7', '8', '9'),
                listOf('*', '0', '#')
            )
            
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        row.forEach { char ->
                            KeypadButton(digit = char, onClick = { onDigit(char) })
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(48.dp))
            
            Button(onClick = onClose, colors = ButtonDefaults.buttonColors(containerColor = CyberSurfaceVariant), shape = RoundedCornerShape(12.dp)) {
                Text(text = "Hide Keypad", color = TextNearWhite)
            }
        }
    }
}

@Composable
fun KeypadButton(digit: Char, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.size(72.dp).clip(CircleShape).clickable { onClick() },
        color = CyberSurface,
        shape = CircleShape,
        border = BorderStroke(1.dp, CyberSurfaceVariant)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(text = digit.toString(), fontSize = 28.sp, color = TextNearWhite, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun EndCallScreen(
    viewModel: CallViewModel,
    onBackToHome: () -> Unit,
    onViewHistory: () -> Unit
) {
    val result = viewModel.getFinalCallResult()
    if (result == null) {
        onBackToHome()
        return
    }
    
    val statusColor = when(result.finalState) {
        CallRiskState.SAFE -> StatusSafeGreen
        CallRiskState.SUSPICIOUS -> StatusSuspiciousAmber
        CallRiskState.FAKE -> StatusFakeRed
        CallRiskState.CRITICAL -> StatusCriticalCrimson
    }

    Box(modifier = Modifier.fillMaxSize().background(CyberBackground).padding(24.dp)) {
        Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = "VoiceShield", style = MaterialTheme.typography.titleLarge, color = CyberMint, fontWeight = FontWeight.Black)
            Text(text = "Protected Call Analysis Completed", style = MaterialTheme.typography.bodySmall, color = StatusSafeGreen, fontWeight = FontWeight.Bold)
            
            Spacer(modifier = Modifier.height(48.dp))
            
            Text(text = result.contactName, style = MaterialTheme.typography.headlineMedium, color = TextNearWhite, fontWeight = FontWeight.Bold)
            Text(text = "Call Ended", color = Color.Red, fontWeight = FontWeight.Bold)
            Text(text = SimpleDateFormat("MMM dd, yyyy • h:mm a", Locale.getDefault()).format(Date(result.timestamp)), color = TextCoolGrayGreen, fontSize = 12.sp)
            
            Spacer(modifier = Modifier.height(40.dp))
            
            Text(text = "FINAL CALL STATUS", style = MaterialTheme.typography.labelLarge, color = TextCoolGrayGreen, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Text(text = result.finalState.name, style = MaterialTheme.typography.displaySmall, color = statusColor, fontWeight = FontWeight.Black)
            
            Spacer(modifier = Modifier.height(16.dp))
            val minutes = result.durationSeconds / 60
            val seconds = result.durationSeconds % 60
            Text(text = "Duration: ${String.format("%02d:%02d", minutes, seconds)}", color = TextNearWhite, style = MaterialTheme.typography.titleMedium)
            
            Spacer(modifier = Modifier.height(40.dp))
            
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    progress = { result.finalRiskScore / 100f },
                    modifier = Modifier.size(180.dp),
                    color = statusColor,
                    strokeWidth = 14.dp,
                    trackColor = statusColor.copy(alpha = 0.1f),
                    strokeCap = StrokeCap.Round,
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text = "RISK SCORE", style = MaterialTheme.typography.labelMedium, color = TextCoolGrayGreen, fontWeight = FontWeight.Bold)
                    Text(text = "${result.finalRiskScore}%", style = MaterialTheme.typography.displayMedium, color = TextNearWhite, fontWeight = FontWeight.Black)
                }
            }
            
            Spacer(modifier = Modifier.weight(1f))
            
            Button(
                onClick = onBackToHome,
                modifier = Modifier.fillMaxWidth().height(60.dp),
                colors = ButtonDefaults.buttonColors(containerColor = CyberMint),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(text = "Back to Home", color = CyberBackground, fontWeight = FontWeight.ExtraBold)
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            OutlinedButton(
                onClick = onViewHistory,
                modifier = Modifier.fillMaxWidth().height(60.dp),
                border = BorderStroke(1.dp, CyberTeal),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(text = "View in History", color = CyberTeal, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

// --- HISTORY ---

@Composable
fun CallHistoryScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val history by viewModel.callHistory.collectAsState()

    Box(modifier = Modifier.fillMaxSize().background(CyberBackground).padding(horizontal = 24.dp)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.background(CyberSurface, CircleShape)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextNearWhite)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(text = "CALL HISTORY", style = MaterialTheme.typography.titleLarge, color = TextNearWhite, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            if (history.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Default.History, contentDescription = null, tint = CyberSurfaceVariant, modifier = Modifier.size(64.dp))
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(text = "No recent calls", color = TextNearWhite, fontWeight = FontWeight.Bold)
                        Text(text = "Your call records will appear here.", color = TextCoolGrayGreen, fontSize = 12.sp)
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(history) { entry ->
                        HistoryItem(entry)
                    }
                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
fun HistoryItem(entry: CallHistoryEntry) {
    val statusColor = when(entry.finalState) {
        CallRiskState.SAFE -> StatusSafeGreen
        CallRiskState.SUSPICIOUS -> StatusSuspiciousAmber
        CallRiskState.FAKE -> StatusFakeRed
        CallRiskState.CRITICAL -> StatusCriticalCrimson
    }

    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(CyberSurface).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp).clip(CircleShape).background(statusColor.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Call, contentDescription = null, tint = statusColor, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = entry.contactName, style = MaterialTheme.typography.titleMedium, color = TextNearWhite, fontWeight = FontWeight.Bold)
            Text(text = SimpleDateFormat("MMM dd, h:mm a", Locale.getDefault()).format(Date(entry.timestamp)), color = TextCoolGrayGreen, fontSize = 12.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(text = entry.finalState.name, color = statusColor, fontWeight = FontWeight.Black, fontSize = 12.sp)
            val minutes = entry.durationSeconds / 60
            val seconds = entry.durationSeconds % 60
            Text(text = String.format("%02d:%02d", minutes, seconds), color = TextSubduedGray, fontSize = 11.sp)
        }
    }
}

// --- SETTINGS ---

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onNavigateToAbout: () -> Unit,
    onBack: () -> Unit
) {
    val userName by viewModel.userName.collectAsState(initial = "")
    val phone by viewModel.phoneNumber.collectAsState(initial = "")
    val vsId by viewModel.voiceShieldId.collectAsState(initial = "")
    
    val aiEnabled by viewModel.isAiAnalysisEnabled.collectAsState()
    val notificationsEnabled by viewModel.isNotificationsEnabled.collectAsState()
    val privacyEnabled by viewModel.isPrivacyDataEnabled.collectAsState()
    
    var showLogoutDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(CyberBackground).padding(horizontal = 24.dp)) {
        Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.background(CyberSurface, CircleShape)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextNearWhite)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(text = "SETTINGS", style = MaterialTheme.typography.titleLarge, color = TextNearWhite, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // PROFILE SECTION
            SettingsSectionHeader("PROFILE")
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = CyberSurface), shape = RoundedCornerShape(24.dp)) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(56.dp).clip(CircleShape).background(CyberMint.copy(alpha = 0.1f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = CyberMint, modifier = Modifier.size(32.dp))
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column {
                            Text(text = userName, color = TextNearWhite, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                            Text(text = phone, color = TextCoolGrayGreen, fontSize = 14.sp)
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 20.dp), color = CyberSurfaceVariant)
                    Text(text = "VoiceShield ID", color = TextCoolGrayGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(text = vsId, color = CyberTeal, fontWeight = FontWeight.Black, fontSize = 22.sp, letterSpacing = 1.sp)
                }
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // PROTECTION SECTION
            SettingsSectionHeader("PROTECTION")
            SettingsToggleItem(title = "AI Analysis", desc = "Real-time threat detection", icon = Icons.Default.Psychology, checked = aiEnabled, onCheckedChange = { viewModel.toggleAiAnalysis(it) })
            SettingsToggleItem(title = "Notifications", desc = "Security alerts & call status", icon = Icons.Default.Notifications, checked = notificationsEnabled, onCheckedChange = { viewModel.toggleNotifications(it) })
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // PRIVACY SECTION
            SettingsSectionHeader("PRIVACY")
            SettingsToggleItem(title = "Audio & Data", desc = "Local processing only", icon = Icons.Default.PrivacyTip, checked = privacyEnabled, onCheckedChange = { viewModel.togglePrivacyData(it) })
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // ABOUT SECTION
            SettingsSectionHeader("ABOUT")
            SettingsInfoItem(title = "About VoiceShield", icon = Icons.Default.Info, onClick = onNavigateToAbout)
            SettingsInfoItem(title = "Version", desc = "1.1.1 Prototype", icon = Icons.Default.Code)
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // ACCOUNT SECTION
            SettingsSectionHeader("ACCOUNT")
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CyberSurface).clickable { showLogoutDialog = true }.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = Color.Red, modifier = Modifier.size(24.dp))
                Spacer(modifier = Modifier.width(16.dp))
                Text(text = "Logout", color = Color.Red, fontWeight = FontWeight.Bold)
            }

            if (BuildConfig.DEBUG) {
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CyberSurface).clickable { viewModel.resetLocalDevelopmentSession() }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, tint = Color.Red, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(16.dp))
                    Column {
                        Text(text = "DEBUG: Reset App State", color = Color.Red, fontWeight = FontWeight.Bold)
                        Text(text = "Clear local session & Sign out", color = TextCoolGrayGreen, fontSize = 12.sp)
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(60.dp))
        }
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = CyberSurface,
            title = { Text("Log out of VoiceShield?", color = TextNearWhite) },
            text = { Text("You will need to verify your phone again to use this device.", color = TextCoolGrayGreen) },
            confirmButton = {
                TextButton(onClick = { 
                    showLogoutDialog = false
                    viewModel.logout() 
                }) {
                    Text("Log Out", color = Color.Red, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel", color = TextNearWhite)
                }
            }
        )
    }
}

@Composable
fun SettingsSectionHeader(text: String) {
    Text(
        text = text,
        color = CyberMint,
        style = MaterialTheme.typography.labelLarge,
        letterSpacing = 2.sp,
        fontWeight = FontWeight.Black,
        modifier = Modifier.padding(bottom = 12.dp, start = 4.dp)
    )
}

@Composable
fun SettingsToggleItem(title: String, desc: String, icon: ImageVector, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(CyberSurface).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = CyberMint, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = TextNearWhite, fontWeight = FontWeight.Bold)
            Text(text = desc, color = TextCoolGrayGreen, fontSize = 11.sp)
        }
        Switch(
            checked = checked, 
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = CyberBackground, 
                checkedTrackColor = CyberMint,
                uncheckedThumbColor = TextCoolGrayGreen,
                uncheckedTrackColor = CyberSurfaceVariant
            )
        )
    }
}

@Composable
fun SettingsInfoItem(title: String, desc: String = "", icon: ImageVector, onClick: () -> Unit = {}) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(CyberSurface).clickable { onClick() }.padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = TextCoolGrayGreen, modifier = Modifier.size(24.dp))
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = TextNearWhite, fontWeight = FontWeight.Bold)
            if (desc.isNotEmpty()) Text(text = desc, color = TextCoolGrayGreen, fontSize = 11.sp)
        }
        Icon(Icons.AutoMirrored.Filled.ArrowForwardIos, contentDescription = null, tint = CyberSurfaceVariant, modifier = Modifier.size(14.dp))
    }
}

@Composable
fun AboutVoiceShieldScreen(onBack: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().background(CyberBackground).padding(24.dp)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, modifier = Modifier.background(CyberSurface, CircleShape)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextNearWhite)
                }
                Spacer(modifier = Modifier.width(16.dp))
                Text(text = "ABOUT", style = MaterialTheme.typography.titleLarge, color = TextNearWhite, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
            
            Spacer(modifier = Modifier.height(48.dp))
            
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                VoiceShieldLogo(modifier = Modifier.size(120.dp))
                Spacer(modifier = Modifier.height(24.dp))
                Text(text = "VoiceShield", style = MaterialTheme.typography.headlineLarge, color = CyberMint, fontWeight = FontWeight.Black)
                Text(text = "Your voice. Protected.", style = MaterialTheme.typography.titleMedium, color = TextCoolGrayGreen)
            }
            
            Spacer(modifier = Modifier.height(48.dp))
            
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = CyberSurface), shape = RoundedCornerShape(24.dp)) {
                Column(modifier = Modifier.padding(24.dp)) {
                    Text(
                        text = "VoiceShield is an AI-powered protected calling application designed to help detect and reduce the risk of voice cloning, impersonation, replay, and other suspicious voice activity during protected conversations.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = TextNearWhite,
                        lineHeight = 24.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Version 1.1.1 Prototype",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberTeal,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            
            Spacer(modifier = Modifier.weight(1f))
            Text(text = "© 2026 VoiceShield • SIH Prototype", color = TextSubduedGray, fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
