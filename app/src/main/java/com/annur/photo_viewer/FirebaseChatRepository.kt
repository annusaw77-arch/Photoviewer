package com.annur.photo_viewer

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

/**
 * Firebase email/password authentication and Realtime Database chat transport.
 *
 * Configure app/google-services.json and enable Email/Password sign-in plus
 * Realtime Database in the Firebase console before using this repository.
 */
class FirebaseChatRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    fun currentUser(): FirebaseUser? = auth.currentUser

    fun signUp(
        email: String,
        password: String,
        onComplete: (Result<FirebaseUser>) -> Unit
    ) {
        auth.createUserWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                val user = result.user
                if (user != null) onComplete(Result.success(user))
                else onComplete(Result.failure(IllegalStateException("Account was created but no user was returned.")))
            }
            .addOnFailureListener { onComplete(Result.failure(it)) }
    }

    fun signIn(
        email: String,
        password: String,
        onComplete: (Result<FirebaseUser>) -> Unit
    ) {
        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnSuccessListener { result ->
                val user = result.user
                if (user != null) onComplete(Result.success(user))
                else onComplete(Result.failure(IllegalStateException("Sign-in succeeded but no user was returned.")))
            }
            .addOnFailureListener { onComplete(Result.failure(it)) }
    }

    fun signOut() = auth.signOut()

    fun sendMessage(
        roomId: String,
        text: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        val user = auth.currentUser
        val messageText = text.trim()
        if (user == null) {
            onComplete(Result.failure(IllegalStateException("Sign in before sending messages.")))
            return
        }
        if (messageText.isEmpty()) {
            onComplete(Result.failure(IllegalArgumentException("Message cannot be empty.")))
            return
        }

        val messageRef = database.reference
            .child("rooms")
            .child(roomId)
            .child("messages")
            .push()

        val message = RemoteChatMessage(
            id = messageRef.key.orEmpty(),
            senderUid = user.uid,
            senderEmail = user.email.orEmpty(),
            text = messageText,
            createdAt = System.currentTimeMillis()
        )

        messageRef.setValue(message)
            .addOnSuccessListener { onComplete(Result.success(Unit)) }
            .addOnFailureListener { onComplete(Result.failure(it)) }
    }

    /**
     * Subscribes to the latest 100 messages. Call the returned function when
     * leaving the chat screen to detach the Firebase listener.
     */
    fun observeMessages(
        roomId: String,
        onMessages: (List<RemoteChatMessage>) -> Unit,
        onError: (DatabaseError) -> Unit
    ): () -> Unit {
        val query = database.reference
            .child("rooms")
            .child(roomId)
            .child("messages")
            .orderByChild("createdAt")
            .limitToLast(100)

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val messages = snapshot.children.mapNotNull {
                    it.getValue(RemoteChatMessage::class.java)
                }.sortedBy { it.createdAt }
                onMessages(messages)
            }

            override fun onCancelled(error: DatabaseError) {
                onError(error)
            }
        }
        query.addValueEventListener(listener)
        return { query.removeEventListener(listener) }
    }
}

data class RemoteChatMessage(
    var id: String = "",
    var senderUid: String = "",
    var senderEmail: String = "",
    var text: String = "",
    var createdAt: Long = 0L
)
