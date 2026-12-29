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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF17243A)
private val Navy = Color(0xFF233B63)
private val Blue = Color(0xFF4169E1)
private val Canvas = Color(0xFFF5F7FB)
private val Muted = Color(0xFF8792A5)
private val Line = Color(0xFFE9EDF3)
private val Green = Color(0xFF22B573)

data class ChatMessage(val id: Long, val text: String, val time: String, val mine: Boolean)
data class ChatThread(
    val id: Long,
    val name: String,
    val initials: String,
    val color: Color,
    val preview: String,
    val time: String,
    val unread: Int,
    val online: Boolean,
    val messages: List<ChatMessage>
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(245, 247, 251)
        window.navigationBarColor = android.graphics.Color.rgb(245, 247, 251)
        window.decorView.systemUiVisibility = android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContent { OrbitChatApp() }
    }
}

@Composable
private fun OrbitChatApp() {
    val threads = remember {
        mutableStateListOf(
            ChatThread(1, "Ayesha Khan", "AK", Color(0xFFE8B5A5), "That sounds like a plan!", "9:42 AM", 2, true,
                listOf(ChatMessage(11, "Hey! Are we still meeting this weekend?", "9:36 AM", false),
                    ChatMessage(12, "Absolutely. Saturday afternoon works for me.", "9:39 AM", true),
                    ChatMessage(13, "That sounds like a plan!", "9:42 AM", false))),
            ChatThread(2, "Design Team", "DT", Color(0xFFB8C8F2), "Omar: Shared the new mockups", "9:18 AM", 4, false,
                listOf(ChatMessage(21, "Morning team, the latest screens are ready.", "9:10 AM", false),
                    ChatMessage(22, "Omar: Shared the new mockups", "9:18 AM", false))),
            ChatThread(3, "Hamza Ali", "HA", Color(0xFFAADCCB), "Voice message", "Yesterday", 0, true,
                listOf(ChatMessage(31, "Did you get a chance to check the files?", "8:12 PM", false),
                    ChatMessage(32, "Yes, I will send feedback tonight.", "8:20 PM", true))),
            ChatThread(4, "Sara Ahmed", "SA", Color(0xFFE9D19D), "See you soon", "Yesterday", 0, false,
                listOf(ChatMessage(41, "Coffee next week?", "6:04 PM", false),
                    ChatMessage(42, "See you soon", "6:11 PM", true))),
            ChatThread(5, "Usman Raza", "UR", Color(0xFFCAB8E8), "Photo", "Mon", 0, false,
                listOf(ChatMessage(51, "Check out this photo!", "Monday", false)))
        )
    }
    var selected by remember { mutableStateOf<Long?>(null) }
    var tab by remember { mutableStateOf("Chats") }
    var query by remember { mutableStateOf("") }
    val current = threads.firstOrNull { it.id == selected }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Blue,
            onPrimary = Color.White,
            background = Canvas,
            surface = Color.White,
            onSurface = Ink,
            secondary = Green
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = Canvas) {
            if (current != null) {
                ChatScreen(
                    thread = current,
                    onBack = { selected = null },
                    onSend = { value ->
                        val index = threads.indexOfFirst { it.id == current.id }
                        if (index >= 0) {
                            val updated = current.copy(
                                preview = value,
                                time = nowTime(),
                                unread = 0,
                                messages = current.messages + ChatMessage(
                                    System.currentTimeMillis(), value, nowTime(), true
                                )
                            )
                            threads[index] = updated
                        }
                    }
                )
            } else {
                Column(Modifier.fillMaxSize()) {
                    when (tab) {
                        "Chats" -> {
                            InboxHeader(onNewChat = {
                                val id = (threads.maxOfOrNull { it.id } ?: 0L) + 1L
                                val fresh = ChatThread(id, "New conversation", "NC", Color(0xFFB8C8F2),
                                    "Start a conversation", nowTime(), 0, true, emptyList())
                                threads.add(0, fresh)
                                selected = id
                            })
                            SearchBox(query, onQuery = { query = it })
                            if (query.isBlank()) {
                                SectionLabel("PINNED")
                                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                                    listOf("Ayesha Khan" to "AK", "Hamza Ali" to "HA", "Sara Ahmed" to "SA", "Usman Raza" to "UR").forEachIndexed { i, pair ->
                                        val c = listOf(Color(0xFFE8B5A5), Color(0xFFAADCCB), Color(0xFFE9D19D), Color(0xFFCAB8E8))[i]
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable {
                                            threads.firstOrNull { it.name == pair.first }?.let { selected = it.id }
                                        }) {
                                            Avatar(pair.second, c, 54, i < 2)
                                            Spacer(Modifier.height(7.dp))
                                            Text(pair.first.substringBefore(" "), fontSize = 12.sp, color = Ink)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(22.dp))
                                SectionLabel("ALL MESSAGES")
                            }
                            val visible = threads.filter { it.name.contains(query, true) || it.preview.contains(query, true) }
                            LazyColumn(contentPadding = PaddingValues(bottom = 18.dp)) {
                                items(visible, key = { it.id }) { thread ->
                                    ThreadRow(thread) { selected = thread.id }
                                }
                            }
                        }
                        "Calls" -> EmptyTab("Your calls", "Voice and video calls will appear here.")
                        "Contacts" -> EmptyTab("Your contacts", "Find people and start a conversation.")
                        else -> EmptyTab("Your profile", "Your account and app settings.")
                    }
                    BottomNavigation(tab) { tab = it }
                }
            }
        }
    }
}

@Composable
private fun InboxHeader(onNewChat: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 22.dp, end = 18.dp, top = 24.dp, bottom = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Good morning", color = Muted, fontSize = 13.sp)
            Text("Messages", color = Ink, fontSize = 29.sp, fontWeight = FontWeight.Bold)
        }
        IconButton(onClick = onNewChat, modifier = Modifier.size(48.dp).clip(CircleShape).background(Navy)) {
            Icon(Icons.Default.Edit, contentDescription = "New chat", tint = Color.White)
        }
    }
}

@Composable
private fun SearchBox(value: String, onQuery: (String) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).clip(RoundedCornerShape(16.dp))
            .background(Color.White).padding(horizontal = 15.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = null, tint = Muted)
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            value = value, onValueChange = onQuery, singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                if (value.isEmpty()) Text("Search messages or people", color = Muted, fontSize = 14.sp)
                inner()
            }
        )
    }
    Spacer(Modifier.height(22.dp))
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, modifier = Modifier.padding(start = 22.dp, bottom = 12.dp),
        color = Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
}

@Composable
private fun Avatar(initials: String, color: Color, size: Int = 52, online: Boolean = false) {
    Box(Modifier.size(size.dp)) {
        Box(Modifier.fillMaxSize().clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
            Text(initials, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = (size / 3.2f).sp)
        }
        if (online) {
            Box(Modifier.size(13.dp).align(Alignment.BottomEnd).clip(CircleShape)
                .background(Green).padding(2.dp).clip(CircleShape).background(Color.White))
        }
    }
}

@Composable
private fun ThreadRow(thread: ChatThread, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(thread.initials, thread.color, 54, thread.online)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(thread.name, color = Ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Spacer(Modifier.height(5.dp))
            Text(thread.preview, color = Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(thread.time, color = Muted, fontSize = 10.sp)
            Spacer(Modifier.height(8.dp))
            if (thread.unread > 0) {
                Box(Modifier.clip(CircleShape).background(Blue).padding(horizontal = 7.dp, vertical = 3.dp)) {
                    Text(thread.unread.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            } else {
                Icon(Icons.Default.Check, contentDescription = "Read", tint = Color(0xFF9BA7B8), modifier = Modifier.size(15.dp))
            }
        }
    }
    HorizontalDivider(color = Line, thickness = 0.7.dp, modifier = Modifier.padding(start = 88.dp, end = 20.dp))
}

@Composable
private fun ChatScreen(thread: ChatThread, onBack: () -> Unit, onSend: (String) -> Unit) {
    var draft by remember(thread.id) { mutableStateOf("") }
    Column(Modifier.fillMaxSize().background(Canvas)) {
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Ink) }
            Avatar(thread.initials, thread.color, 42, thread.online)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(thread.name, fontSize = 15.sp, color = Ink, fontWeight = FontWeight.Bold)
                Text(if (thread.online) "Active now" else "Last seen recently", fontSize = 11.sp, color = if (thread.online) Green else Muted)
            }
            IconButton(onClick = {}) { Icon(Icons.Default.Call, contentDescription = "Voice call", tint = Navy) }
            IconButton(onClick = {}) { Icon(Icons.Default.VideoCall, contentDescription = "Video call", tint = Navy) }
            IconButton(onClick = {}) { Icon(Icons.Default.MoreVert, contentDescription = "More", tint = Ink) }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item { Text("TODAY", color = Muted, fontSize = 10.sp, letterSpacing = 1.4.sp,
                    modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                items(thread.messages, key = { it.id }) { message -> MessageBubble(message) }
            }
        }
        Row(
            Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {}) { Icon(Icons.Default.AttachFile, contentDescription = "Attach", tint = Muted) }
            Box(Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).background(Canvas).padding(horizontal = 15.dp, vertical = 12.dp)) {
                BasicTextField(
                    value = draft, onValueChange = { draft = it }, modifier = Modifier.fillMaxWidth(),
                    textStyle = androidx.compose.ui.text.TextStyle(color = Ink, fontSize = 14.sp),
                    decorationBox = { inner ->
                        if (draft.isEmpty()) Text("Write a message…", color = Muted, fontSize = 14.sp)
                        inner()
                    }
                )
            }
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = {
                    val message = draft.trim()
                    if (message.isNotEmpty()) { onSend(message); draft = "" }
                },
                modifier = Modifier.size(46.dp).clip(CircleShape).background(Blue)
            ) { Icon(Icons.Default.Send, contentDescription = "Send message", tint = Color.White) }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (message.mine) Arrangement.End else Arrangement.Start) {
        Column(
            Modifier.widthIn(max = 285.dp).clip(
                RoundedCornerShape(
                    topStart = 18.dp, topEnd = 18.dp,
                    bottomStart = if (message.mine) 18.dp else 5.dp,
                    bottomEnd = if (message.mine) 5.dp else 18.dp
                )
            ).background(if (message.mine) Navy else Color.White).padding(horizontal = 15.dp, vertical = 11.dp)
        ) {
            Text(message.text, color = if (message.mine) Color.White else Ink, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(5.dp))
            Text(message.time, color = if (message.mine) Color(0xFFCAD5E8) else Muted, fontSize = 10.sp,
                modifier = Modifier.align(Alignment.End))
        }
    }
}

@Composable
private fun BottomNavigation(selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(Color.White).padding(top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround) {
        listOf("Chats", "Calls", "Contacts", "Profile").forEach { label ->
            val active = selected == label
            Column(Modifier.clickable { onSelect(label) }.padding(horizontal = 13.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                when (label) {
                    "Chats" -> Icon(Icons.Default.ChatBubbleOutline, contentDescription = label, tint = if (active) Blue else Muted)
                    "Calls" -> Icon(Icons.Default.Call, contentDescription = label, tint = if (active) Blue else Muted)
                    "Contacts" -> Icon(Icons.Default.GroupAdd, contentDescription = label, tint = if (active) Blue else Muted)
                    else -> Icon(Icons.Default.Person, contentDescription = label, tint = if (active) Blue else Muted)
                }
                Spacer(Modifier.height(4.dp))
                Text(label, fontSize = 10.sp, color = if (active) Blue else Muted,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun EmptyTab(title: String, subtitle: String) {
    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center) {
        Icon(Icons.Default.Settings, contentDescription = null, tint = Blue, modifier = Modifier.size(42.dp))
        Spacer(Modifier.height(14.dp))
        Text(title, color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(7.dp))
        Text(subtitle, color = Muted, fontSize = 14.sp)
    }
}

private fun nowTime(): String = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
