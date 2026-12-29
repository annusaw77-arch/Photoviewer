package com.annur.photo_viewer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val OrbitBlue = Color(0xFF4169E1)
private val OrbitNavy = Color(0xFF17243A)
private val OrbitCanvas = Color(0xFFF4F6FA)
private val OrbitMuted = Color(0xFF7E8A9E)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(244, 246, 250)
        window.navigationBarColor = android.graphics.Color.rgb(244, 246, 250)
        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContent { OrbitChatApp() }
    }
}

@Composable
private fun OrbitChatApp() {
    val repository = remember { SupabaseChatRepository() }
    var userId by remember { mutableStateOf<String?>(null) }
    var selectedChat by remember { mutableStateOf<InboxConversation?>(null) }
    var conversations by remember { mutableStateOf<List<InboxConversation>>(emptyList()) }
    var people by remember { mutableStateOf<List<ProfileRecord>>(emptyList()) }
    var messages by remember { mutableStateOf<List<ChatMessageRecord>>(emptyList()) }
    var tab by remember { mutableStateOf("Chats") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun loadInbox() {
        scope.launch {
            busy = true
            runCatching { repository.inbox() }
                .onSuccess { conversations = it }
                .onFailure { error = it.message ?: "Could not load chats." }
            busy = false
        }
    }

    LaunchedEffect(Unit) {
        userId = repository.currentUserId()
        if (userId != null) {
            conversations = runCatching { repository.inbox() }.getOrDefault(emptyList())
        }
    }

    LaunchedEffect(selectedChat?.id) {
        val chat = selectedChat ?: return@LaunchedEffect
        messages = runCatching { repository.messages(chat.id) }.getOrDefault(emptyList())
        runCatching {
            repository.observeMessages(chat.id).collect {
                messages = repository.messages(chat.id)
                conversations = repository.inbox()
            }
        }.onFailure { error = it.message ?: "Realtime connection failed." }
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = OrbitBlue,
            onPrimary = Color.White,
            background = OrbitCanvas,
            surface = Color.White,
            onSurface = OrbitNavy
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = OrbitCanvas) {
            when {
                userId == null -> AuthScreen(
                    busy = busy,
                    error = error,
                    onClearError = { error = null },
                    onAuth = { email, password, name, createAccount ->
                        scope.launch {
                            busy = true
                            error = null
                            runCatching {
                                if (createAccount) repository.signUp(email, password, name)
                                else repository.signIn(email, password)
                            }.onSuccess {
                                userId = repository.currentUserId()
                                if (userId == null && createAccount) {
                                    error = "Account created. Check your email to confirm it, then sign in."
                                } else {
                                    conversations = repository.inbox()
                                }
                            }.onFailure { error = it.message ?: "Authentication failed." }
                            busy = false
                        }
                    }
                )
                selectedChat != null -> ChatRoom(
                    chat = selectedChat!!,
                    messages = messages,
                    myUserId = userId.orEmpty(),
                    onBack = { selectedChat = null },
                    onSend = { body ->
                        scope.launch {
                            runCatching { repository.sendMessage(selectedChat!!.id, body) }
                                .onSuccess { messages = repository.messages(selectedChat!!.id) }
                                .onFailure { error = it.message ?: "Message could not be sent." }
                        }
                    }
                )
                else -> HomeScreen(
                    tab = tab,
                    conversations = conversations,
                    people = people,
                    busy = busy,
                    error = error,
                    onTab = { next ->
                        tab = next
                        if (next == "People") {
                            scope.launch {
                                busy = true
                                runCatching { repository.people() }
                                    .onSuccess { people = it }
                                    .onFailure { error = it.message ?: "Could not load people." }
                                busy = false
                            }
                        }
                    },
                    onRefresh = { loadInbox() },
                    onOpenChat = { selectedChat = it },
                    onNewChat = { person ->
                        scope.launch {
                            busy = true
                            runCatching {
                                val id = repository.startConversation(person.id)
                                val chat = InboxConversation(id, person.display_name.ifBlank { "Orbit user" }, "Start a conversation", person.id)
                                conversations = repository.inbox()
                                selectedChat = chat
                                tab = "Chats"
                            }.onFailure { error = it.message ?: "Could not start conversation." }
                            busy = false
                        }
                    },
                    onSignOut = {
                        scope.launch {
                            repository.signOut()
                            userId = null
                            conversations = emptyList()
                            selectedChat = null
                        }
                    },
                    onClearError = { error = null }
                )
            }
        }
    }
}

@Composable
private fun AuthScreen(
    busy: Boolean,
    error: String?,
    onClearError: () -> Unit,
    onAuth: (String, String, String, Boolean) -> Unit
) {
    var createAccount by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 26.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(62.dp).clip(RoundedCornerShape(20.dp)).background(OrbitBlue), contentAlignment = Alignment.Center) {
            Text("O", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(24.dp))
        Text("Orbit Chat", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = OrbitNavy)
        Text(if (createAccount) "Create your account to get started." else "Sign in to continue your conversations.", color = OrbitMuted)
        Spacer(Modifier.height(28.dp))
        if (createAccount) {
            OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Display name") }, singleLine = true)
            Spacer(Modifier.height(10.dp))
        }
        OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            password, { password = it }, Modifier.fillMaxWidth(),
            label = { Text("Password (at least 8 characters)") },
            visualTransformation = PasswordVisualTransformation(), singleLine = true
        )
        if (!error.isNullOrBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(error, color = Color(0xFFB3261E), fontSize = 13.sp, modifier = Modifier.clickable(onClick = onClearError))
        }
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { onAuth(email, password, name, createAccount) },
            enabled = !busy && email.isNotBlank() && password.length >= 8 && (!createAccount || name.isNotBlank()),
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(15.dp)
        ) {
            Text(if (busy) "Please wait…" else if (createAccount) "Create account" else "Sign in")
        }
        TextButton(onClick = { createAccount = !createAccount; onClearError() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
            Text(if (createAccount) "Already have an account? Sign in" else "New to Orbit Chat? Create account")
        }
        Text("Free email and password sign-in", color = OrbitMuted, fontSize = 12.sp, modifier = Modifier.align(Alignment.CenterHorizontally))
    }
}

@Composable
private fun HomeScreen(
    tab: String,
    conversations: List<InboxConversation>,
    people: List<ProfileRecord>,
    busy: Boolean,
    error: String?,
    onTab: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenChat: (InboxConversation) -> Unit,
    onNewChat: (ProfileRecord) -> Unit,
    onSignOut: () -> Unit,
    onClearError: () -> Unit
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 22.dp, end = 14.dp, top = 24.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("ORBIT CHAT", color = OrbitMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text(if (tab == "Chats") "Messages" else if (tab == "People") "Find people" else "Your account", color = OrbitNavy, fontSize = 29.sp, fontWeight = FontWeight.Bold)
            }
            if (tab == "Chats") {
                IconButton(onClick = { onTab("People") }) {
                    Icon(Icons.Default.Edit, contentDescription = "New chat", tint = OrbitBlue)
                }
            } else {
                IconButton(onClick = onSignOut) { Icon(Icons.Default.Logout, contentDescription = "Sign out", tint = OrbitNavy) }
            }
        }

        if (!error.isNullOrBlank()) {
            Text(error, color = Color(0xFFB3261E), modifier = Modifier.clickable(onClick = onClearError).padding(horizontal = 20.dp, vertical = 8.dp))
        }

        when (tab) {
            "Chats" -> {
                if (conversations.isEmpty() && !busy) {
                    EmptyState("No conversations yet", "Tap the pencil to find someone and start chatting.")
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 18.dp)) {
                        items(conversations, key = { it.id }) { chat ->
                            Row(
                                Modifier.fillMaxWidth().clickable { onOpenChat(chat) }.padding(horizontal = 20.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AvatarCircle(chat.title)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(chat.title, color = OrbitNavy, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                                    Spacer(Modifier.height(5.dp))
                                    Text(chat.lastMessage, color = OrbitMuted, fontSize = 13.sp, maxLines = 1)
                                }
                            }
                            HorizontalDivider(color = Color(0xFFE8ECF2), modifier = Modifier.padding(start = 88.dp, end = 20.dp))
                        }
                    }
                }
            }
            "People" -> {
                if (people.isEmpty() && !busy) EmptyState("No other users yet", "When someone creates an Orbit Chat account, they will appear here.")
                LazyColumn(contentPadding = PaddingValues(bottom = 20.dp)) {
                    items(people, key = { it.id }) { person ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onNewChat(person) }.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarCircle(person.display_name)
                            Spacer(Modifier.width(14.dp))
                            Text(person.display_name.ifBlank { "Orbit user" }, Modifier.weight(1f), color = OrbitNavy, fontWeight = FontWeight.SemiBold)
                            Text("Message", color = OrbitBlue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                        HorizontalDivider(color = Color(0xFFE8ECF2), modifier = Modifier.padding(start = 88.dp, end = 20.dp))
                    }
                }
            }
            else -> EmptyState("Orbit Chat account", "Your account is connected to Supabase. Use the sign-out icon to switch accounts.")
        }

        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth().background(Color.White).padding(vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf("Chats", "People", "Profile").forEach { label ->
                Text(
                    label,
                    color = if (tab == label) OrbitBlue else OrbitMuted,
                    fontWeight = if (tab == label) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onTab(label) }.padding(horizontal = 20.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatRoom(
    chat: InboxConversation,
    messages: List<ChatMessageRecord>,
    myUserId: String,
    onBack: () -> Unit,
    onSend: (String) -> Unit
) {
    var draft by remember(chat.id) { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(OrbitCanvas)) {
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = OrbitNavy) }
            AvatarCircle(chat.title)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(chat.title, color = OrbitNavy, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Orbit Chat", color = OrbitMuted, fontSize = 11.sp)
            }
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 15.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { message ->
                val mine = message.sender_id == myUserId
                Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                    Text(
                        message.body,
                        color = if (mine) Color.White else OrbitNavy,
                        modifier = Modifier.widthIn(max = 290.dp)
                            .clip(RoundedCornerShape(17.dp))
                            .background(if (mine) OrbitNavy else Color.White)
                            .padding(horizontal = 15.dp, vertical = 11.dp)
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = draft, onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Write a message…") },
                shape = RoundedCornerShape(24.dp),
                maxLines = 4
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = { val value = draft.trim(); if (value.isNotEmpty()) { onSend(value); draft = "" } },
                modifier = Modifier.size(48.dp).clip(CircleShape).background(OrbitBlue)
            ) { Icon(Icons.Default.Send, contentDescription = "Send", tint = Color.White) }
        }
    }
}

@Composable
private fun AvatarCircle(name: String) {
    val initials = name.split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }.ifBlank { "O" }
    Box(Modifier.size(52.dp).clip(CircleShape).background(Color(0xFFDCE5FB)), contentAlignment = Alignment.Center) {
        Text(initials, color = OrbitNavy, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EmptyState(title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(Modifier.height(65.dp))
        Text(title, color = OrbitNavy, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = OrbitMuted, fontSize = 13.sp)
    }
}
