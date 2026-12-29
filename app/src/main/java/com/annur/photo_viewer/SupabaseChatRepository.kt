package com.annur.photo_viewer

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.gotrue.gotrue
import io.github.jan.supabase.gotrue.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.createChannel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object OrbitSupabase {
    val client = createSupabaseClient(
        supabaseUrl = BuildConfig.SUPABASE_URL,
        supabaseKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY
    ) {
        install(io.github.jan.supabase.gotrue.GoTrue)
        install(io.github.jan.supabase.postgrest.Postgrest)
        install(Realtime)
    }
}

@Serializable
data class NewChatMessage(
    val conversation_id: String,
    val sender_id: String,
    val body: String
)

@Serializable
data class ChatMessageRecord(
    val id: String,
    val conversation_id: String,
    val sender_id: String,
    val body: String,
    val created_at: String,
    val edited_at: String? = null,
    val deleted_at: String? = null
)

/**
 * Authenticated chat operations. Database access is always performed with
 * the current user's session and is restricted by PostgreSQL RLS policies.
 */
class SupabaseChatRepository {
    private val client = OrbitSupabase.client

    suspend fun signUp(email: String, password: String, displayName: String) {
        require(password.length >= 8) { "Password must contain at least 8 characters." }
        client.gotrue.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject { put("display_name", displayName.trim()) }
        }
    }

    suspend fun signIn(email: String, password: String) {
        client.gotrue.loginWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun signOut() {
        client.gotrue.logout()
    }

    suspend fun sendMessage(conversationId: String, senderId: String, body: String) {
        val message = body.trim()
        require(message.isNotEmpty()) { "Message cannot be empty." }
        require(message.length <= 4000) { "Message is too long." }
        client.from("messages").insert(
            NewChatMessage(
                conversation_id = conversationId,
                sender_id = senderId,
                body = message
            )
        )
    }

    suspend fun loadMessages(conversationId: String): List<ChatMessageRecord> =
        client.from("messages").select {
            filter { eq("conversation_id", conversationId) }
            order("created_at", Order.ASCENDING)
            limit(100)
        }.decodeList()

    /**
     * Subscribe to inserts for one conversation. Collect this Flow in a
     * lifecycle-aware coroutine scope while the chat screen is visible.
     */
    suspend fun observeNewMessages(conversationId: String): Flow<PostgresAction.Insert> {
        val channel = client.realtime.createChannel("orbit-chat-$conversationId")
        val changes = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "messages"
            filter = "conversation_id=eq.$conversationId"
        }
        client.realtime.connect()
        channel.join()
        return changes
    }
}
