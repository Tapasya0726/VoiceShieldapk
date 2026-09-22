package com.voiceshield.app.repository

import android.app.Activity
import android.util.Log
import com.google.firebase.FirebaseException
import com.google.firebase.auth.*
import com.voiceshield.app.BuildConfig
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import java.util.concurrent.TimeUnit

sealed interface PhoneAuthUiState {
    data object Idle : PhoneAuthUiState
    data object SendingCode : PhoneAuthUiState
    data object CodeSent : PhoneAuthUiState
    data object Verifying : PhoneAuthUiState
    data object Verified : PhoneAuthUiState
    data class Error(val message: String) : PhoneAuthUiState
}

interface AuthRepository {
    val authUiState: StateFlow<PhoneAuthUiState>
    val currentUserUid: Flow<String?>
    fun sendPhoneVerification(activity: Activity, phoneNumber: String)
    fun verifyOtp(code: String)
    fun resendOtp(activity: Activity)
    fun signOut()
    fun isSignedIn(): Boolean
    fun getCurrentUserPhone(): String?
    fun getCurrentUserUid(): String?
}

class FirebaseAuthRepository : AuthRepository {
    companion object {
        private const val TAG = "VoiceShieldAuth"
    }

    private val auth = FirebaseAuth.getInstance()
    private var verificationId: String? = null
    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null
    private var lastPhoneNumber: String? = null

    private val _authUiState = MutableStateFlow<PhoneAuthUiState>(PhoneAuthUiState.Idle)
    override val authUiState = _authUiState.asStateFlow()

    override val currentUserUid: Flow<String?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.uid)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    private val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            Log.d(TAG, "onVerificationCompleted: Auto-verification or instant sign-in")
            signInWithPhoneAuthCredential(credential)
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e(TAG, "onVerificationFailed: ${e.javaClass.simpleName}", e)
            val errorMessage = if (e is FirebaseAuthException) {
                Log.e(TAG, "FirebaseAuthException ErrorCode: ${e.errorCode}")
                when (e.errorCode) {
                    "ERROR_INVALID_PHONE_NUMBER" -> "Invalid phone number format."
                    "ERROR_SESSION_EXPIRED" -> "Session expired. Please try again."
                    "ERROR_TOO_MANY_REQUESTS" -> "Too many attempts. Try later."
                    "ERROR_QUOTA_EXCEEDED" -> "SMS quota exceeded."
                    "ERROR_OPERATION_NOT_ALLOWED" -> "Phone Auth not enabled in Console."
                    else -> "Auth Error [${e.errorCode}]: ${e.localizedMessage}"
                }
            } else {
                e.localizedMessage ?: "Verification failed"
            }
            _authUiState.value = PhoneAuthUiState.Error(errorMessage)
        }

        override fun onCodeSent(id: String, token: PhoneAuthProvider.ForceResendingToken) {
            Log.d(TAG, "onCodeSent: verificationId = $id")
            verificationId = id
            resendToken = token
            _authUiState.value = PhoneAuthUiState.CodeSent
        }

        override fun onCodeAutoRetrievalTimeOut(id: String) {
            Log.d(TAG, "onCodeAutoRetrievalTimeOut: $id")
        }
    }

    override fun sendPhoneVerification(activity: Activity, phoneNumber: String) {
        val normalizedPhone = phoneNumber.replace("\\s".toRegex(), "")
        lastPhoneNumber = normalizedPhone
        Log.d(TAG, "Starting phone verification for: $normalizedPhone")

        // Configure test mode app verification for debug builds
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "Debug build: Disabling app verification for testing (test numbers support)")
            auth.firebaseAuthSettings.setAppVerificationDisabledForTesting(true)
        }

        _authUiState.value = PhoneAuthUiState.SendingCode
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(normalizedPhone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .build()
        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    override fun resendOtp(activity: Activity) {
        val phone = lastPhoneNumber ?: return
        val token = resendToken ?: return
        Log.d(TAG, "Resending OTP to: $phone")

        _authUiState.value = PhoneAuthUiState.SendingCode
        val options = PhoneAuthOptions.newBuilder(auth)
            .setPhoneNumber(phone)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)
            .setForceResendingToken(token)
            .build()
        PhoneAuthProvider.verifyPhoneNumber(options)
    }

    override fun verifyOtp(code: String) {
        val id = verificationId ?: run {
            Log.e(TAG, "verifyOtp: verificationId is null")
            return
        }
        Log.d(TAG, "Verifying OTP: $code for verificationId: $id")
        _authUiState.value = PhoneAuthUiState.Verifying
        val credential = PhoneAuthProvider.getCredential(id, code)
        signInWithPhoneAuthCredential(credential)
    }

    private fun signInWithPhoneAuthCredential(credential: PhoneAuthCredential) {
        Log.d(TAG, "Signing in with credential...")
        auth.signInWithCredential(credential)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    Log.d(TAG, "signInWithCredential: SUCCESS")
                    _authUiState.value = PhoneAuthUiState.Verified
                } else {
                    val exception = task.exception
                    Log.e(TAG, "signInWithCredential: FAILURE", exception)
                    val message = if (exception is FirebaseAuthException) {
                        Log.e(TAG, "Sign-in ErrorCode: ${exception.errorCode}")
                        "Sign in failed [${exception.errorCode}]"
                    } else {
                        exception?.localizedMessage ?: "Sign in failed"
                    }
                    _authUiState.value = PhoneAuthUiState.Error(message)
                }
            }
    }

    override fun signOut() {
        auth.signOut()
        _authUiState.value = PhoneAuthUiState.Idle
    }

    override fun isSignedIn(): Boolean = auth.currentUser != null
    
    override fun getCurrentUserPhone(): String? = auth.currentUser?.phoneNumber
    
    override fun getCurrentUserUid(): String? = auth.currentUser?.uid
}
