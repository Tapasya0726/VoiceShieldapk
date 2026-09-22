package com.voiceshield.app.repository

import android.content.Context
import com.google.firebase.database.FirebaseDatabase

object Repositories {
    private const val DATABASE_URL = "https://voiceshield-3c19e-default-rtdb.firebaseio.com"
    
    val firebaseDatabase: FirebaseDatabase by lazy {
        FirebaseDatabase.getInstance(DATABASE_URL)
    }

    private var callRepositoryInstance: CallRepository? = null
    val analysisRepository: AnalysisRepository = MockAnalysisRepository()
    val authRepository: AuthRepository = FirebaseAuthRepository()
    val signalingRepository: SignalingRepository = FirebaseSignalingRepository(firebaseDatabase)
    val contactRepository: ContactRepository = FirebaseContactRepository(firebaseDatabase)

    fun getCallRepository(context: Context): CallRepository {
        if (callRepositoryInstance == null) {
            callRepositoryInstance = WebRtcCallRepository(context, signalingRepository)
        }
        return callRepositoryInstance!!
    }

    fun resetRepositories() {
        (callRepositoryInstance as? WebRtcCallRepository)?.cleanup()
        callRepositoryInstance = null
    }
}
