package com.annur.photo_viewer

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

private val AppBg = Color(0xFF101114)
private val AppCard = Color(0xFF1B1E24)
private val AppRaised = Color(0xFF272B33)
private val AppLime = Color(0xFFB8F36B)
private val AppMuted = Color(0xFF9BA2AE)

private data class Post(
    val id: String, val ownerId: String, val username: String, val caption: String,
    val path: String, val type: String, val likes: Int, val comments: Int
) {
    val imageUrl get() = "${BuildConfig.SUPABASE_URL}/storage/v1/object/public/post-media/$path"
}
private data class ProfileResult(val id: String, val username: String, val fullName: String)

class MainActivity : ComponentActivity() {
    private val base = BuildConfig.SUPABASE_URL
    private val apiKey = BuildConfig.SUPABASE_KEY
    private var token by mutableStateOf("")
    private var uid by mutableStateOf("")
    private var email by mutableStateOf("")
    private var username by mutableStateOf("")
    private var notice by mutableStateOf<String?>(null)
    private var loading by mutableStateOf(false)
    private val feed = mutableStateListOf<Post>()
    private val searchResults = mutableStateListOf<ProfileResult>()
    private val notifications = mutableStateListOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = getSharedPreferences("social", 0)
        token = p.getString("token", "") ?: ""
        uid = p.getString("uid", "") ?: ""
        email = p.getString("email", "") ?: ""
        username = p.getString("username", "") ?: ""
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = AppLime, onPrimary = AppBg, background = AppBg, onBackground = Color.White,
                surface = AppCard, onSurface = Color.White, secondary = AppLime,
                surfaceVariant = AppRaised, onSurfaceVariant = AppMuted
            )) {
                Surface(Modifier.fillMaxSize(), color = AppBg) {
                    if (token.isBlank()) AuthPage() else MainPage()
                }
            }
        }
    }

    private suspend fun api(method: String, path: String, body: JSONObject? = null, auth: String? = token): String =
        withContext(Dispatchers.IO) {
            val c = URL(base + path).openConnection() as HttpURLConnection
            c.requestMethod = method
            c.connectTimeout = 20000
            c.readTimeout = 20000
            c.setRequestProperty("apikey", apiKey)
            c.setRequestProperty("Authorization", "Bearer " + (auth?.takeIf { it.isNotBlank() } ?: apiKey))
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Prefer", "return=representation")
            if (body != null) {
                c.doOutput = true
                c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val result = stream?.bufferedReader()?.use { it.readText() } ?: ""
            c.disconnect()
            if (code !in 200..299) throw Exception(errorText(result))
            result
        }

    private fun errorText(raw: String): String = try {
        val j = JSONObject(raw); j.optString("message", j.optString("msg", raw))
    } catch (_: Exception) { raw.ifBlank { "Request failed" } }

    private fun authenticate(create: Boolean, name: String, mail: String, password: String) {
        if (mail.isBlank() || password.length < 6 || (create && name.trim().length < 3)) {
            notice = "Enter a valid email, password and username (3+ characters)."; return
        }
        loading = true; notice = null
        lifecycleScope.launch {
            try {
                val body = JSONObject().put("email", mail.trim()).put("password", password)
                if (create) body.put("data", JSONObject().put("username", name.trim()).put("full_name", name.trim()))
                val result = JSONObject(api("POST", if (create) "/auth/v1/signup" else "/auth/v1/token?grant_type=password", body, ""))
                val user = result.optJSONObject("user")
                val access = result.optString("access_token")
                if (user == null || access.isBlank()) notice = "Account created. Confirm your email, then sign in."
                else {
                    token = access; uid = user.optString("id"); email = mail.trim()
                    username = user.optJSONObject("user_metadata")?.optString("username", name) ?: name
                    getSharedPreferences("social", 0).edit().putString("token", token)
                        .putString("uid", uid).putString("email", email).putString("username", username).apply()
                }
            } catch (e: Exception) { notice = e.message ?: "Authentication failed" }
            loading = false
        }
    }

    private suspend fun loadFeed(own: Boolean = false) {
        try {
            val suffix = if (own) "&user_id=eq.$uid" else ""
            val arr = JSONArray(api("GET", "/rest/v1/posts?select=*,profiles(username),likes(count),comments(count)&order=created_at.desc&limit=60$suffix"))
            val next = ArrayList<Post>()
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                val profile = p.optJSONObject("profiles")
                next += Post(p.optString("id"), p.optString("user_id"),
                    profile?.optString("username", "user") ?: "user", p.optString("caption"),
                    p.optString("media_path"), p.optString("media_type"),
                    p.optJSONArray("likes")?.optJSONObject(0)?.optInt("count", 0) ?: 0,
                    p.optJSONArray("comments")?.optJSONObject(0)?.optInt("count", 0) ?: 0)
            }
            feed.clear(); feed.addAll(next)
        } catch (e: Exception) { notice = e.message }
    }

    private suspend fun searchUsers(q: String) {
        try {
            val encoded = URLEncoder.encode(q.trim(), "UTF-8")
            val arr = JSONArray(api("GET", "/rest/v1/profiles?select=id,username,full_name&username=ilike.*$encoded*&limit=40"))
            searchResults.clear()
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                searchResults += ProfileResult(p.optString("id"), p.optString("username"), p.optString("full_name"))
            }
        } catch (e: Exception) { notice = e.message }
    }

    private suspend fun loadNotifications() {
        try {
            val arr = JSONArray(api("GET", "/rest/v1/notifications?select=*&order=created_at.desc&limit=50"))
            notifications.clear()
            for (i in 0 until arr.length()) {
                val n = arr.getJSONObject(i)
                notifications += "${n.optString("kind")} · ${n.optString("created_at").take(16).replace("T", " ")}"
            }
        } catch (e: Exception) { notice = e.message }
    }

    private suspend fun toggleLike(post: Post) {
        try {
            val existing = JSONArray(api("GET", "/rest/v1/likes?select=post_id&post_id=eq.${post.id}&user_id=eq.$uid"))
            if (existing.length() > 0) api("DELETE", "/rest/v1/likes?post_id=eq.${post.id}&user_id=eq.$uid")
            else api("POST", "/rest/v1/likes", JSONObject().put("post_id", post.id).put("user_id", uid))
            loadFeed()
        } catch (e: Exception) { notice = e.message }
    }

    private suspend fun postComment(post: Post, text: String) {
        if (text.isBlank()) return
        try {
            api("POST", "/rest/v1/comments", JSONObject().put("post_id", post.id).put("user_id", uid).put("body", text.trim()))
            notice = "Comment posted"
        } catch (e: Exception) { notice = e.message }
    }

    private suspend fun followUser(id: String) {
        try {
            api("POST", "/rest/v1/follows", JSONObject().put("follower_id", uid).put("following_id", id))
            notice = "Followed"
        } catch (e: Exception) { notice = e.message }
    }

    private suspend fun removePost(post: Post) {
        try { api("DELETE", "/rest/v1/posts?id=eq.${post.id}"); loadFeed(); notice = "Post deleted" }
        catch (e: Exception) { notice = e.message }
    }

    private suspend fun saveProfile(full: String, bio: String) {
        try {
            api("PATCH", "/rest/v1/profiles?id=eq.$uid", JSONObject().put("full_name", full).put("bio", bio))
            notice = "Profile updated"
        } catch (e: Exception) { notice = e.message }
    }

    private fun signOut() {
        getSharedPreferences("social", 0).edit().clear().apply()
        token = ""; uid = ""; email = ""; username = ""; feed.clear()
    }

    private suspend fun uploadMedia(uri: Uri) {
        try {
            loading = true
            val mime = contentResolver.getType(uri) ?: "image/jpeg"
            require(mime.startsWith("image/") || mime.startsWith("video/")) { "Select an image or video." }
            val video = mime.startsWith("video/")
            val bytes = withContext(Dispatchers.IO) {
                contentResolver.openInputStream(uri)!!.use { input ->
                    val output = ByteArrayOutputStream(); input.copyTo(output); output.toByteArray()
                }
            }
            require(bytes.size <= (if (video) 50 else 10) * 1024 * 1024) { "Media file is too large." }
            val path = "$uid/${UUID.randomUUID()}.${if (video) "mp4" else "jpg"}"
            withContext(Dispatchers.IO) {
                val c = URL("$base/storage/v1/object/post-media/$path").openConnection() as HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 30000
                c.setRequestProperty("apikey", apiKey); c.setRequestProperty("Authorization", "Bearer $token")
                c.setRequestProperty("Content-Type", mime)
                c.outputStream.use { it.write(bytes) }
                val code = c.responseCode
                val result = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
                c.disconnect()
                if (code !in 200..299) throw Exception(errorText(result))
            }
            api("POST", "/rest/v1/posts", JSONObject().put("user_id", uid).put("caption", "")
                .put("media_path", path).put("media_type", if (video) "video" else "image"))
            loadFeed(); notice = "Post uploaded"
        } catch (e: Exception) { notice = e.message }
        finally { loading = false }
    }

    @Composable private fun AuthPage() {
        var create by remember { mutableStateOf(false) }
        var name by remember { mutableStateOf("") }
        var mail by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        Column(Modifier.fillMaxSize().padding(horizontal = 26.dp), verticalArrangement = Arrangement.Center) {
            Text("PhotoSocial", fontSize = 35.sp, fontWeight = FontWeight.Black)
            Text("Share moments. Find your people.", color = AppMuted, modifier = Modifier.padding(top = 8.dp, bottom = 32.dp))
            Text(if (create) "Create account" else "Welcome back", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (create) OutlinedTextField(name, { name = it }, label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(mail, { mail = it }, label = { Text("Email address") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            OutlinedTextField(password, { password = it }, label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
            Button(onClick = { authenticate(create, name, mail, password) }, enabled = !loading,
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp).height(54.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppLime, contentColor = AppBg)) {
                if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = AppBg)
                else Text(if (create) "Create account" else "Sign in", fontWeight = FontWeight.Bold)
            }
            TextButton(onClick = { create = !create }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(if (create) "Already registered? Sign in" else "New here? Create an account", color = AppLime)
            }
            notice?.let { Text(it, color = AppLime, modifier = Modifier.padding(top = 12.dp)) }
        }
    }

    @Composable private fun MainPage() {
        var selected by remember { mutableStateOf("Home") }
        var reload by remember { mutableIntStateOf(0) }
        val scope = rememberCoroutineScope()
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) scope.launch { uploadMedia(uri); selected = "Home"; reload++ }
        }
        LaunchedEffect(selected, reload) {
            when (selected) {
                "Home" -> loadFeed()
                "Me" -> loadFeed(true)
                "Alerts" -> loadNotifications()
            }
        }
        Scaffold(
            containerColor = AppBg,
            topBar = {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("PhotoSocial", fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                    Spacer(Modifier.weight(1f))
                    Box(Modifier.size(9.dp).clip(CircleShape).background(AppLime))
                }
            },
            bottomBar = {
                NavigationBar(containerColor = AppCard) {
                    val tabs = listOf(
                        "Home" to Icons.Default.Home, "Search" to Icons.Default.Search,
                        "Upload" to Icons.Default.AddCircle, "Alerts" to Icons.Default.FavoriteBorder,
                        "Me" to Icons.Default.Person
                    )
                    tabs.forEach { (label, icon) ->
                        NavigationBarItem(selected == label, onClick = {
                            if (label == "Upload") picker.launch(arrayOf("image/*", "video/mp4", "video/quicktime"))
                            else selected = label
                        }, icon = { Icon(icon, null) }, label = { Text(label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AppLime, selectedTextColor = AppLime,
                                indicatorColor = AppRaised, unselectedIconColor = AppMuted,
                                unselectedTextColor = AppMuted
                            ))
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when (selected) {
                    "Home" -> FeedPage(feed, ::toggleLike, ::postComment, ::followUser, ::removePost)
                    "Search" -> SearchPage(searchResults, ::searchUsers, ::followUser)
                    "Alerts" -> AlertsPage(notifications)
                    "Me" -> ProfilePage(username, email, feed, ::saveProfile, ::signOut)
                }
                notice?.let { text ->
                    Snackbar(Modifier.align(Alignment.BottomCenter).padding(12.dp),
                        action = { TextButton(onClick = { notice = null }) { Text("Dismiss") } }) { Text(text) }
                }
            }
        }
    }

    @Composable private fun FeedPage(posts: List<Post>, like: suspend (Post) -> Unit,
        comment: suspend (Post, String) -> Unit, follow: suspend (String) -> Unit,
        delete: suspend (Post) -> Unit) {
        val scope = rememberCoroutineScope()
        if (posts.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.PhotoLibrary, null, tint = AppLime, modifier = Modifier.size(54.dp))
                    Text("Your feed is quiet", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("Share a photo to get things started.", color = AppMuted)
                }
            }
        } else LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(posts, key = { it.id }) { post ->
                var commentOpen by remember { mutableStateOf(false) }
                var draft by remember { mutableStateOf("") }
                Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = AppCard)) {
                    Column {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).clip(CircleShape).background(AppRaised), contentAlignment = Alignment.Center) {
                                Text(post.username.take(1).uppercase(), color = AppLime, fontWeight = FontWeight.Bold)
                            }
                            Column(Modifier.weight(1f).padding(start = 11.dp)) {
                                Text("@${post.username}", fontWeight = FontWeight.Bold)
                                Text("Community post", color = AppMuted, fontSize = 12.sp)
                            }
                            if (post.ownerId == uid) IconButton(onClick = { scope.launch { delete(post) } }) {
                                Icon(Icons.Default.DeleteOutline, null, tint = AppMuted)
                            } else TextButton(onClick = { scope.launch { follow(post.ownerId) } }) { Text("Follow", color = AppLime) }
                        }
                        if (post.type == "image") AsyncImage(post.imageUrl, null,
                            Modifier.fillMaxWidth().heightIn(min = 220.dp, max = 480.dp), contentScale = ContentScale.Crop)
                        else VideoPost(post.imageUrl)
                        if (post.caption.isNotBlank()) Text(post.caption, Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
                        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { scope.launch { like(post) } }) {
                                Icon(Icons.Default.FavoriteBorder, null, tint = AppLime)
                                Text("  ${post.likes}", color = Color.White)
                            }
                            TextButton(onClick = { commentOpen = true }) {
                                Icon(Icons.Default.ChatBubbleOutline, null, tint = AppMuted)
                                Text("  ${post.comments}", color = Color.White)
                            }
                        }
                    }
                }
                if (commentOpen) AlertDialog(
                    onDismissRequest = { commentOpen = false },
                    title = { Text("Add a comment") },
                    text = { OutlinedTextField(draft, { draft = it }, label = { Text("Write something") }) },
                    confirmButton = { TextButton(onClick = {
                        scope.launch { comment(post, draft); commentOpen = false; draft = "" }
                    }) { Text("Post", color = AppLime) } },
                    dismissButton = { TextButton(onClick = { commentOpen = false }) { Text("Cancel") } }
                )
            }
        }
    }

    @Composable private fun VideoPost(url: String) {
        val context = LocalContext.current
        Box(Modifier.fillMaxWidth().height(260.dp).background(AppRaised).clickable {
            try { context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url), "video/*")) } catch (_: Exception) { }
        }, contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.PlayCircle, null, tint = AppLime, modifier = Modifier.size(54.dp))
                Text("Tap to play video")
            }
        }
    }

    @Composable private fun SearchPage(results: List<ProfileResult>,
        search: suspend (String) -> Unit, follow: suspend (String) -> Unit) {
        var query by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        Column(Modifier.fillMaxSize().padding(18.dp)) {
            Text("Discover people", fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(query, { query = it }, label = { Text("Search username") },
                    modifier = Modifier.weight(1f), singleLine = true)
                IconButton(onClick = { scope.launch { search(query) } }) { Icon(Icons.Default.Search, null, tint = AppLime) }
            }
            LazyColumn {
                items(results, key = { it.id }) { person ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(42.dp).clip(CircleShape).background(AppRaised), contentAlignment = Alignment.Center) {
                            Text(person.username.take(1).uppercase(), color = AppLime)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("@${person.username}", fontWeight = FontWeight.Bold)
                            Text(person.fullName, color = AppMuted, fontSize = 13.sp)
                        }
                        if (person.id != uid) TextButton(onClick = { scope.launch { follow(person.id) } }) { Text("Follow", color = AppLime) }
                    }
                }
            }
        }
    }

    @Composable private fun AlertsPage(items: List<String>) {
        Column(Modifier.fillMaxSize().padding(18.dp)) {
            Text("Notifications", fontSize = 25.sp, fontWeight = FontWeight.Bold)
            if (items.isEmpty()) Text("No notifications yet.", color = AppMuted, modifier = Modifier.padding(top = 24.dp))
            LazyColumn {
                items(items) { item ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Notifications, null, tint = AppLime)
                        Text(item, Modifier.padding(start = 12.dp), fontSize = 14.sp)
                    }
                    HorizontalDivider(color = AppRaised)
                }
            }
        }
    }

    @Composable private fun ProfilePage(name: String, mail: String, ownPosts: List<Post>,
        save: suspend (String, String) -> Unit, logout: () -> Unit) {
        var fullName by remember { mutableStateOf("") }
        var bio by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(88.dp).clip(CircleShape).background(AppRaised), contentAlignment = Alignment.Center) {
                    Text(name.take(1).uppercase(), color = AppLime, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                }
                Text("@$name", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 9.dp))
                Text(mail, color = AppMuted, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    ProfileStat(ownPosts.size.toString(), "Posts")
                    ProfileStat("—", "Followers")
                    ProfileStat("—", "Following")
                }
                OutlinedTextField(fullName, { fullName = it }, label = { Text("Display name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(bio, { bio = it }, label = { Text("Bio") }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                Button(onClick = { scope.launch { save(fullName, bio) } }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AppLime, contentColor = AppBg)) { Text("Save profile") }
                TextButton(onClick = logout) { Text("Sign out", color = AppMuted) }
            }
            Text("Your posts", fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
            LazyVerticalGrid(columns = GridCells.Fixed(3), contentPadding = PaddingValues(2.dp)) {
                gridItems(ownPosts, key = { it.id }) { post ->
                    AsyncImage(post.imageUrl, null, Modifier.padding(2.dp).aspectRatio(1f).clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop)
                }
            }
        }
    }

    @Composable private fun ProfileStat(value: String, label: String) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(label, color = AppMuted, fontSize = 12.sp)
        }
    }
}
