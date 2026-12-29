package com.annur.photo_viewer

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.gotrue.Auth
import io.github.jan.supabase.gotrue.auth
import io.github.jan.supabase.gotrue.providers.builtin.Email
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.channel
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
        install(Auth)
        install(io.github.jan.supabase.postgrest.Postgrest)
        install(Realtime)
    }
}

@Serializable data class NewChatMessage(val conversation_id: String, val sender_id: String, val body: String)
@Serializable data class ChatMessageRecord(
    val id: String, val conversation_id: String, val sender_id: String,
    val body: String, val created_at: String
)
@Serializable data class ProfileRecord(val id: String, val display_name: String = "")
@Serializable data class ConversationRecord(val id: String, val title: String? = null, val is_group: Boolean = false)
@Serializable data class NewConversation(val created_by: String, val is_group: Boolean = false)
@Serializable data class MemberRecord(val conversation_id: String, val user_id: String)
@Serializable data class NewMember(val conversation_id: String, val user_id: String)

data class InboxConversation(
    val id: String,
    val title: String,
    val lastMessage: String,
    val otherUserId: String
)

class SupabaseChatRepository {
    private val client = OrbitSupabase.client

    fun currentUserId(): String? = client.auth.currentSessionOrNull()?.user?.id

    suspend fun signUp(email: String, password: String, displayName: String) {
        require(email.contains("@")) { "Enter a valid email address." }
        require(password.length >= 8) { "Password must contain at least 8 characters." }
        client.gotrue.signUpWith(Email) {
            this.email = email.trim()
            this.password = password
            data = buildJsonObject { put("display_name", displayName.trim()) }
        }
    }

    suspend fun signIn(email: String, password: String) {
        client.gotrue.signInWith(Email) {
            this.email = email.trim()
            this.password = password
        }
    }

    suspend fun signOut() = client.gotrue.signOut()

    suspend fun people(): List<ProfileRecord> {
        val uid = currentUserId() ?: error("Sign in first.")
        return client.from("profiles").select {
            filter { neq("id", uid) }
            order(column = "display_name", order = Order.ASCENDING)
            limit(100)
        }.decodeList()
    }

    suspend fun startConversation(otherUserId: String): String {
        val uid = currentUserId() ?: error("Sign in first.")
        require(uid != otherUserId) { "You cannot message yourself." }

        val conversation = client.from("conversations")
            .insert(NewConversation(created_by = uid))
            .decodeSingle<ConversationRecord>()

        client.from("conversation_members").insert(
            listOf(
                NewMember(conversation.id, uid),
                NewMember(conversation.id, otherUserId)
            )
        )
        return conversation.id
    }

    suspend fun inbox(): List<InboxConversation> {
        val uid = currentUserId() ?: error("Sign in first.")
        val memberships = client.from("conversation_members").select {
            filter { eq("user_id", uid) }
        }.decodeList<MemberRecord>()

        return memberships.mapNotNull { membership ->
            val conversation = client.from("conversations").select {
                filter { eq("id", membership.conversation_id) }
                limit(1)
            }.decodeList<ConversationRecord>().firstOrNull() ?: return@mapNotNull null

            val members = client.from("conversation_members").select {
                filter { eq("conversation_id", conversation.id) }
            }.decodeList<MemberRecord>()
            val otherId = members.firstOrNull { it.user_id != uid }?.user_id ?: return@mapNotNull null
            val profile = client.from("profiles").select {
                filter { eq("id", otherId) }
                limit(1)
            }.decodeList<ProfileRecord>().firstOrNull()
            val latest = client.from("messages").select {
                filter { eq("conversation_id", conversation.id) }
                order(column = "created_at", order = Order.DESCENDING)
                limit(1)
            }.decodeList<ChatMessageRecord>().firstOrNull()

            InboxConversation(
                id = conversation.id,
                title = profile?.display_name?.ifBlank { "Orbit user" } ?: "Orbit user",
                lastMessage = latest?.body ?: "Start a conversation",
                otherUserId = otherId
            )
        }
    }

    suspend fun messages(conversationId: String): List<ChatMessageRecord> {
        return client.from("messages").select {
            filter { eq("conversation_id", conversationId) }
            order(column = "created_at", order = Order.ASCENDING)
            limit(200)
        }.decodeList()
    }

    suspend fun sendMessage(conversationId: String, body: String) {
        val uid = currentUserId() ?: error("Sign in first.")
        val text = body.trim()
        require(text.isNotEmpty()) { "Message cannot be empty." }
        require(text.length <= 4000) { "Message is too long." }
        client.from("messages").insert(
            NewChatMessage(conversation_id = conversationId, sender_id = uid, body = text)
        )
    }

    suspend fun observeMessages(conversationId: String): Flow<PostgresAction.Insert> {
        val channel = client.realtime.channel("orbit-chat-$conversationId")
        val changes = channel.postgresChangeFlow<PostgresAction.Insert>(schema = "public") {
            table = "messages"
            filter = "conversation_id=eq.$conversationId"
        }
        channel.subscribe()
        return changes
    }
}
