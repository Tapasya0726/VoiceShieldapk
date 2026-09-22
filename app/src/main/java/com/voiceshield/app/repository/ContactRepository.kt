package com.voiceshield.app.repository

import com.google.firebase.database.*
import com.voiceshield.app.model.Contact
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import android.util.Log
import kotlinx.coroutines.tasks.await

sealed interface ContactListState {
    data object Loading : ContactListState
    data class Success(val contacts: List<Contact>) : ContactListState
    data class Error(val message: String) : ContactListState
}

interface ContactRepository {
    val contactState: StateFlow<ContactListState>
    fun startObservingUsers()
    fun stopObservingUsers()
    suspend fun publishUser(contact: Contact, uid: String): Boolean
    suspend fun setUserAvailability(voiceShieldId: String, available: Boolean)
}

class FirebaseContactRepository(firebaseDatabase: FirebaseDatabase) : ContactRepository {
    private val database = firebaseDatabase.reference.child("users")
    
    private val _contactState = MutableStateFlow<ContactListState>(ContactListState.Loading)
    override val contactState = _contactState.asStateFlow()

    private var listener: ValueEventListener? = null

    override fun startObservingUsers() {
        if (listener != null) return
        
        _contactState.value = ContactListState.Loading
        listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val users = mutableListOf<Contact>()
                snapshot.children.forEach { child ->
                    val vsId = child.key ?: return@forEach
                    val name = child.child("name").getValue(String::class.java) ?: "Unknown"
                    val available = child.child("available").getValue(Boolean::class.java) ?: false
                    val phone = child.child("phone").getValue(String::class.java)
                    val uid = child.child("uid").getValue(String::class.java)
                    
                    users.add(Contact(vsId, name, phone, vsId, uid, available))
                }
                _contactState.value = ContactListState.Success(users)
                Log.d("ContactRepo", "Loaded ${users.size} users from Firebase")
            }

            override fun onCancelled(error: DatabaseError) {
                val msg = "Firebase Error: ${error.message} (${error.code})"
                _contactState.value = ContactListState.Error(msg)
                Log.e("ContactRepo", msg)
                if (error.code == DatabaseError.PERMISSION_DENIED) {
                    Log.e("ContactRepo", "CRITICAL: Check your Firebase Realtime Database Security Rules!")
                }
            }
        }
        database.addValueEventListener(listener!!)
    }

    override fun stopObservingUsers() {
        listener?.let { database.removeEventListener(it) }
        listener = null
    }

    override suspend fun publishUser(contact: Contact, uid: String): Boolean {
        Log.d("ContactRepo", "USER_DIRECTORY_PUBLISH_START: path=/users/${contact.voiceShieldId}, uid=$uid")
        val data = mapOf(
            "voiceShieldId" to contact.voiceShieldId,
            "name" to contact.name,
            "uid" to uid,
            "available" to true,
            "phone" to contact.phoneNumber,
            "phoneVerified" to true
        )
        return try {
            database.child(contact.voiceShieldId).setValue(data).await()
            Log.d("ContactRepo", "USER_DIRECTORY_PUBLISH_SUCCESS")
            true
        } catch (e: Exception) {
            val msg = "USER_DIRECTORY_PUBLISH_FAILURE: message=${e.message}"
            Log.e("ContactRepo", msg, e)
            if (e.message?.contains("permission", ignoreCase = true) == true) {
                Log.e("ContactRepo", "CRITICAL: Database write permission denied. Verify Security Rules.")
            }
            false
        }
    }

    override suspend fun setUserAvailability(voiceShieldId: String, available: Boolean) {
        if (voiceShieldId.isEmpty()) return
        database.child(voiceShieldId).child("available").setValue(available)
    }
}
