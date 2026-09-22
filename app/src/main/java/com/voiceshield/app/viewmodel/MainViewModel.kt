package com.voiceshield.app.viewmodel

import android.app.Activity
import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.voiceshield.app.model.CallHistoryEntry
import com.voiceshield.app.model.Contact
import com.voiceshield.app.repository.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.random.Random
import com.google.firebase.auth.FirebaseAuth

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PreferencesRepository(application)
    private val authRepository = Repositories.authRepository
    private val contactRepository = Repositories.contactRepository

    val isSetupCompleted = repository.isSetupCompleted
    val userName = repository.userName
    val phoneNumber = repository.phoneNumber
    val voiceShieldId = repository.voiceShieldId
    val isPhoneVerified = repository.isPhoneVerified
    val storedFirebaseUid = repository.firebaseUid

    private val _generatedId = MutableStateFlow("")
    val generatedId: StateFlow<String> = _generatedId.asStateFlow()

    // Auth States
    val authUiState = authRepository.authUiState

    // Settings States
    val isAiAnalysisEnabled = repository.isAiAnalysisEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val isNotificationsEnabled = repository.isNotificationsEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val isPrivacyDataEnabled = repository.isPrivacyDataEnabled.stateIn(viewModelScope, SharingStarted.Eagerly, true)

    // Call History Flow (Scoped to UID)
    val callHistory = storedFirebaseUid.flatMapLatest { uid ->
        if (uid.isEmpty()) flowOf(emptyList<CallHistoryEntry>())
        else repository.getCallHistory(uid)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // UI state for contact discovery
    val contactListState: StateFlow<ContactListState> = combine(
        contactRepository.contactState,
        voiceShieldId
    ) { state, currentId ->
        when (state) {
            is ContactListState.Success -> {
                ContactListState.Success(state.contacts.filter { it.voiceShieldId != currentId })
            }
            else -> state
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ContactListState.Loading)

    init {
        reconcileAuthSession()
    }

    private fun reconcileAuthSession() {
        viewModelScope.launch {
            val currentUser = FirebaseAuth.getInstance().currentUser
            val storedUid = storedFirebaseUid.first()
            val setupDone = isSetupCompleted.first()

            if (currentUser == null) {
                Log.d("MainVM", "AUTH_SESSION: SIGNED_OUT")
                if (setupDone || storedUid.isNotEmpty()) {
                    Log.d("MainVM", "PROFILE_SESSION: STALE_LOCAL_STATE_CLEARED")
                    clearLocalSession()
                }
            } else {
                Log.d("MainVM", "AUTH_SESSION: SIGNED_IN uid=${currentUser.uid}")
                if (setupDone && storedUid == currentUser.uid) {
                    Log.d("MainVM", "PROFILE_SESSION: VALID uid=${currentUser.uid} vsId=${voiceShieldId.first()}")
                    startActiveSession(currentUser.uid)
                } else if (setupDone && storedUid != currentUser.uid) {
                    Log.d("MainVM", "PROFILE_SESSION: MISMATCH storedUid=$storedUid currentUid=${currentUser.uid}")
                    clearLocalSession()
                } else {
                    Log.d("MainVM", "PROFILE_SESSION: AUTH_OK_PROFILE_PENDING")
                    if (_generatedId.value.isEmpty()) {
                        generateNewVoiceShieldId()
                    }
                }
            }
        }
    }

    private fun startActiveSession(uid: String) {
        Log.d("MainVM", "STARTING_ACTIVE_SESSION for uid=$uid")
        contactRepository.startObservingUsers()
        
        viewModelScope.launch {
            combine(
                voiceShieldId, 
                isSetupCompleted, 
                userName, 
                phoneNumber
            ) { vsId, completed, name, phone ->
                if (vsId.isNotEmpty() && completed && name.isNotEmpty()) {
                    Triple(vsId, name, phone)
                } else null
            }.distinctUntilChanged().collectLatest { data ->
                data?.let { (vsId, name, phone) ->
                    Log.d("MainVM", "User Session Sync: vsId=$vsId name=$name")
                    val callRepo = Repositories.getCallRepository(getApplication()) as? WebRtcCallRepository
                    callRepo?.initialize(vsId, uid, name)
                    
                    contactRepository.setUserAvailability(vsId, true)
                    publishCurrentUser(vsId, name, phone)
                }
            }
        }
    }

    private suspend fun clearLocalSession() {
        val vsId = voiceShieldId.first()
        if (vsId.isNotEmpty()) {
            contactRepository.setUserAvailability(vsId, false)
        }
        repository.clearUserSession()
        Repositories.resetRepositories()
    }

    private suspend fun publishCurrentUser(vsId: String, name: String, phone: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (uid != null) {
            val contact = Contact(vsId, name, phone, vsId, uid, true)
            val success = contactRepository.publishUser(contact, uid)
            if (success) {
                Log.d("MainVM", "DIRECTORY: PUBLISHED vsId=$vsId")
            }
        }
    }

    override fun onCleared() {
        contactRepository.stopObservingUsers()
    }

    fun refreshDirectory() {
        contactRepository.stopObservingUsers()
        contactRepository.startObservingUsers()
    }

    fun generateNewVoiceShieldId() {
        val randomNum = Random.nextInt(100000, 999999)
        _generatedId.value = "VS$randomNum"
    }

    // Phone Auth
    fun sendVerificationCode(activity: Activity, phone: String) {
        authRepository.sendPhoneVerification(activity, phone)
    }

    fun verifyOtp(code: String) {
        authRepository.verifyOtp(code)
    }

    fun resendOtp(activity: Activity) {
        authRepository.resendOtp(activity)
    }

    fun completeSetup(name: String, phone: String, vsId: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val uid = FirebaseAuth.getInstance().currentUser?.uid
            if (uid == null) {
                onResult(false)
                return@launch
            }

            val contact = Contact(vsId, name, phone, vsId, uid, true)
            val success = contactRepository.publishUser(contact, uid)
            
            if (success) {
                repository.saveProfile(name, phone, vsId, true, uid)
                repository.setSetupCompleted(true)
                startActiveSession(uid)
                onResult(true)
            } else {
                onResult(false)
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            clearLocalSession()
            authRepository.signOut()
            Log.d("MainVM", "LOGOUT_COMPLETED")
        }
    }

    fun resetLocalDevelopmentSession() {
        // BuildConfig not easily accessible here without R class or similar
        // but user asked for it in debug builds.
        viewModelScope.launch {
            clearLocalSession()
            authRepository.signOut()
            Log.d("MainVM", "DEVELOPMENT_RESET: Signed out and local state cleared.")
        }
    }

    fun logCallHistory(entry: CallHistoryEntry) {
        viewModelScope.launch {
            val uid = storedFirebaseUid.first()
            if (uid.isNotEmpty()) {
                repository.addCallHistoryEntry(uid, entry)
            }
        }
    }

    fun toggleAiAnalysis(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(enabled, isNotificationsEnabled.value, isPrivacyDataEnabled.value)
        }
    }

    fun toggleNotifications(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(isAiAnalysisEnabled.value, enabled, isPrivacyDataEnabled.value)
        }
    }

    fun togglePrivacyData(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSettings(isAiAnalysisEnabled.value, isNotificationsEnabled.value, enabled)
        }
    }
}
