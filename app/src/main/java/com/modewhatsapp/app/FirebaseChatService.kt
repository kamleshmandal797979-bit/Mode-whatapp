package com.modewhatsapp.app

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions

/**
 * Firebase-backed account and one-to-one message foundation.
 * Configure with values from a Firebase project before using these methods.
 */
object FirebaseChatService {
    private var app: FirebaseApp? = null

    fun configure(context: Context, apiKey: String, applicationId: String, projectId: String) {
        require(apiKey.isNotBlank() && applicationId.isNotBlank() && projectId.isNotBlank()) {
            "Firebase project settings are required"
        }
        val options = FirebaseOptions.Builder()
            .setApiKey(apiKey)
            .setApplicationId(applicationId)
            .setProjectId(projectId)
            .build()
        val existing = FirebaseApp.getApps(context).firstOrNull { it.name == "ModeWhatsAppFirebase" }
        app = existing ?: FirebaseApp.initializeApp(context, options, "ModeWhatsAppFirebase")
    }

    private fun auth(): FirebaseAuth = FirebaseAuth.getInstance(
        app ?: error("Call FirebaseChatService.configure() first")
    )

    private fun database(): FirebaseFirestore = FirebaseFirestore.getInstance(
        app ?: error("Call FirebaseChatService.configure() first")
    )

    fun register(email: String, password: String, displayName: String, onResult: (String?) -> Unit) {
        if (email.isBlank() || password.length < 6 || displayName.isBlank()) {
            onResult("Enter a name, valid email, and password of at least 6 characters.")
            return
        }
        auth().createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                val profile = UserProfileChangeRequest.Builder()
                    .setDisplayName(displayName.trim())
                    .build()
                result.user?.updateProfile(profile)?.addOnCompleteListener {
                    onResult(null)
                } ?: onResult("Account was created, but profile could not be updated.")
            }
            .addOnFailureListener { onResult(it.localizedMessage ?: "Registration failed.") }
    }

    fun signIn(email: String, password: String, onResult: (String?) -> Unit) {
        auth().signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(it.localizedMessage ?: "Sign-in failed.") }
    }

    fun signOut() = auth().signOut()

    fun currentUserId(): String? = auth().currentUser?.uid

    fun roomId(otherUserId: String): String {
        val me = currentUserId() ?: error("Sign in first")
        require(otherUserId.isNotBlank() && otherUserId != me) { "Choose another registered user" }
        return listOf(me, otherUserId).sorted().joinToString("_")
    }

    fun sendMessage(otherUserId: String, text: String, onResult: (String?) -> Unit) {
        val user = auth().currentUser
        if (user == null) {
            onResult("Sign in before sending messages.")
            return
        }
        val message = text.trim()
        if (message.isEmpty()) {
            onResult("Message cannot be empty.")
            return
        }
        val data = hashMapOf(
            "senderId" to user.uid,
            "senderName" to (user.displayName ?: user.email ?: "User"),
            "text" to message,
            "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
        )
        database().collection("rooms").document(roomId(otherUserId))
            .collection("messages").add(data)
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult(it.localizedMessage ?: "Message could not be sent.") }
    }

    fun listenToMessages(otherUserId: String, onMessages: (List<Map<String, Any>>) -> Unit,
                         onError: (String) -> Unit): ListenerRegistration {
        return database().collection("rooms").document(roomId(otherUserId))
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error.localizedMessage ?: "Could not load messages.")
                } else {
                    onMessages(snapshot?.documents?.mapNotNull { it.data } ?: emptyList())
                }
            }
    }
}
