package com.schizogram.messenger.net

import com.schizogram.messenger.data.ChatMessage
import com.schizogram.messenger.data.ChatSummary
import com.schizogram.messenger.data.ChatKind
import com.schizogram.messenger.data.DiscoveredServer
import com.schizogram.messenger.data.MessageType
import com.schizogram.messenger.data.StoryItem
import com.schizogram.messenger.data.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.util.concurrent.TimeUnit

class RelayClient(
    private val scope: CoroutineScope,
    private val onConnectedChanged: (Boolean, String) -> Unit,
    private val onIncomingMessage: (ChatMessage, String, ChatKind) -> Unit,
    private val onIncomingStory: (StoryItem) -> Unit,
    private val onPresenceUpdate: (Set<String>) -> Unit,
    private val onTypingUpdate: (String, String) -> Unit,
    private val onServerDiscovered: (DiscoveredServer) -> Unit
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS)
        .build()

    private var ws: WebSocket? = null
    private var lanJob: Job? = null
    private var currentBaseUrl: String = ""

    fun normalizeUrl(raw: String): String {
        var u = raw.trim().removeSuffix("/")
        if (u.startsWith("schizo://connect?host=")) {
            u = u.removePrefix("schizo://connect?host=")
        }
        if (u.isNotBlank() && !u.startsWith("http://") && !u.startsWith("https://")) {
            u = "http://$u"
        }
        return u
    }

    suspend fun testHealth(rawUrl: String): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val base = normalizeUrl(rawUrl)
        if (base.isBlank()) return@withContext false to "آدرس سرور خالی است"
        val start = System.currentTimeMillis()
        try {
            val req = Request.Builder().url("$base/health").get().build()
            http.newCall(req).execute().use { resp ->
                val ms = System.currentTimeMillis() - start
                if (!resp.isSuccessful) {
                    return@withContext false to "پاسخ نامعتبر از سرور (کد ${resp.code})"
                }
                val body = resp.body?.string() ?: "{}"
                val obj = JSONObject(body)
                val name = obj.optString("name", "SchizoGram")
                val online = obj.optInt("online_users", 0)
                true to "متصل شد به $name (پینگ ${ms}ms • $online نفر آنلاین)"
            }
        } catch (e: Exception) {
            val errMsg = e.localizedMessage ?: "خطای شبکه"
            false to "عدم دسترسی به سرور: $errMsg"
        }
    }

    suspend fun registerProfile(rawUrl: String, profile: UserProfile): Boolean = withContext(Dispatchers.IO) {
        val base = normalizeUrl(rawUrl)
        if (base.isBlank()) return@withContext false
        try {
            val payload = JSONObject().apply {
                put("user_id", profile.userId)
                put("display_name", profile.displayName)
                put("username", profile.username)
                put("bio", profile.bio)
                put("avatar_b64", profile.avatarBase64)
                put("status_emoji_id", profile.statusEmojiId)
            }
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder().url("$base/api/auth").post(body).build()
            http.newCall(req).execute().use { it.isSuccessful }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun fetchOnlineUsers(rawUrl: String, myId: String): List<ChatSummary> = withContext(Dispatchers.IO) {
        val base = normalizeUrl(rawUrl)
        if (base.isBlank()) return@withContext emptyList()
        try {
            val req = Request.Builder().url("$base/api/users").get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONObject(resp.body?.string() ?: "{}").optJSONArray("users") ?: return@withContext emptyList()
                val out = mutableListOf<ChatSummary>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val uid = o.optString("user_id")
                    if (uid.isBlank() || uid == myId) continue
                    val isOn = o.optBoolean("online", false)
                    out.add(
                        ChatSummary(
                            id = "dm_$uid",
                            title = o.optString("display_name", uid),
                            kind = ChatKind.PRIVATE,
                            avatarColorIndex = uid.hashCode().and(0x7fffffff) % 7,
                            avatarBase64 = o.optString("avatar_b64", ""),
                            customEmojiId = o.optString("status_emoji_id", ""),
                            lastMessage = o.optString("bio", "کاربر آنلاین اسکیزوگرام"),
                            lastTime = o.optLong("last_seen", System.currentTimeMillis()),
                            isOnline = isOn,
                            lastSeenText = if (isOn) "آنلاین" else "آخرین بازدید اخیراً"
                        )
                    )
                }
                out
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun fetchStories(rawUrl: String): List<StoryItem> = withContext(Dispatchers.IO) {
        val base = normalizeUrl(rawUrl)
        if (base.isBlank()) return@withContext emptyList()
        try {
            val req = Request.Builder().url("$base/api/stories").get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext emptyList()
                val arr = JSONObject(resp.body?.string() ?: "{}").optJSONArray("stories") ?: return@withContext emptyList()
                val out = mutableListOf<StoryItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    out.add(
                        StoryItem(
                            id = o.optString("id"),
                            authorId = o.optString("author_id"),
                            authorName = o.optString("author_name", "کاربر"),
                            authorEmojiId = o.optString("author_emoji_id", ""),
                            authorColorIndex = o.optInt("author_color", 0),
                            imageBase64 = o.optString("image_b64", ""),
                            bgGradientIndex = o.optInt("bg_gradient", 0),
                            caption = o.optString("caption", ""),
                            stickerEmojiId = o.optString("sticker_emoji_id", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }
                out
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun connect(rawUrl: String, profile: UserProfile) {
        disconnect()
        val base = normalizeUrl(rawUrl)
        if (base.isBlank()) return
        currentBaseUrl = base
        val wsUrl = base.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") + "/ws/${profile.userId}"
        val req = Request.Builder().url(wsUrl).build()
        ws = http.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                onConnectedChanged(true, base)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val root = JSONObject(text)
                    when (root.optString("event")) {
                        "message" -> {
                            val m = root.optJSONObject("message") ?: return
                            val msg = ChatMessage(
                                id = m.optString("id"),
                                chatId = m.optString("chat_id", "schizo_guide"),
                                senderId = m.optString("sender_id"),
                                senderName = m.optString("sender_name", "کاربر"),
                                senderEmojiId = m.optString("sender_emoji_id", ""),
                                type = runCatching { MessageType.valueOf(m.optString("msg_type", "TEXT")) }.getOrDefault(MessageType.TEXT),
                                text = m.optString("text", ""),
                                mediaBase64 = m.optString("media_b64", ""),
                                voiceDurationSec = m.optInt("voice_sec", 0),
                                timestamp = m.optLong("timestamp", System.currentTimeMillis()),
                                isOutgoing = false,
                                status = 2,
                                replyToId = m.optString("reply_to_id", ""),
                                replyToSender = m.optString("reply_to_sender", ""),
                                replyToSnippet = m.optString("reply_to_snippet", "")
                            )
                            val kind = runCatching { ChatKind.valueOf(m.optString("chat_kind", "PRIVATE")) }.getOrDefault(ChatKind.PRIVATE)
                            val title = m.optString("chat_title", msg.senderName)
                            onIncomingMessage(msg, title, kind)
                        }
                        "story" -> {
                            val s = root.optJSONObject("story") ?: return
                            onIncomingStory(
                                StoryItem(
                                    id = s.optString("id"),
                                    authorId = s.optString("author_id"),
                                    authorName = s.optString("author_name", "کاربر"),
                                    authorEmojiId = s.optString("author_emoji_id", ""),
                                    authorColorIndex = s.optInt("author_color", 0),
                                    imageBase64 = s.optString("image_b64", ""),
                                    bgGradientIndex = s.optInt("bg_gradient", 0),
                                    caption = s.optString("caption", ""),
                                    stickerEmojiId = s.optString("sticker_emoji_id", ""),
                                    timestamp = s.optLong("timestamp", System.currentTimeMillis())
                                )
                            )
                        }
                        "presence" -> {
                            val arr = root.optJSONArray("online_ids") ?: return
                            val set = mutableSetOf<String>()
                            for (i in 0 until arr.length()) set.add(arr.optString(i))
                            onPresenceUpdate(set)
                        }
                        "typing" -> {
                            onTypingUpdate(root.optString("chat_id"), root.optString("sender_name"))
                        }
                    }
                } catch (_: Exception) {}
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                onConnectedChanged(false, t.localizedMessage ?: "قطع شد")
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                onConnectedChanged(false, reason)
            }
        })
    }

    fun sendMessage(msg: ChatMessage, chatTitle: String, chatKind: ChatKind) {
        val payload = JSONObject().apply {
            put("event", "message")
            put("message", JSONObject().apply {
                put("id", msg.id)
                put("chat_id", msg.chatId)
                put("chat_title", chatTitle)
                put("chat_kind", chatKind.name)
                put("sender_id", msg.senderId)
                put("sender_name", msg.senderName)
                put("sender_emoji_id", msg.senderEmojiId)
                put("msg_type", msg.type.name)
                put("text", msg.text)
                put("media_b64", msg.mediaBase64)
                put("voice_sec", msg.voiceDurationSec)
                put("reply_to_id", msg.replyToId)
                put("reply_to_sender", msg.replyToSender)
                put("reply_to_snippet", msg.replyToSnippet)
                put("timestamp", msg.timestamp)
            })
        }
        ws?.send(payload.toString())
    }

    fun sendStory(story: StoryItem) {
        val payload = JSONObject().apply {
            put("event", "story")
            put("story", JSONObject().apply {
                put("id", story.id)
                put("author_id", story.authorId)
                put("author_name", story.authorName)
                put("author_emoji_id", story.authorEmojiId)
                put("author_color", story.authorColorIndex)
                put("image_b64", story.imageBase64)
                put("bg_gradient", story.bgGradientIndex)
                put("caption", story.caption)
                put("sticker_emoji_id", story.stickerEmojiId)
                put("timestamp", story.timestamp)
            })
        }
        ws?.send(payload.toString())
    }

    fun sendTyping(chatId: String, senderName: String) {
        val payload = JSONObject().apply {
            put("event", "typing")
            put("chat_id", chatId)
            put("sender_name", senderName)
        }
        ws?.send(payload.toString())
    }

    fun startLanDiscovery() {
        lanJob?.cancel()
        lanJob = scope.launch(Dispatchers.IO) {
            var socket: DatagramSocket? = null
            try {
                socket = DatagramSocket(8766)
                socket.broadcast = true
                socket.soTimeout = 3000
                val buf = ByteArray(1024)
                while (isActive) {
                    try {
                        val pkt = DatagramPacket(buf, buf.size)
                        socket.receive(pkt)
                        val str = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                        val obj = JSONObject(str)
                        if (obj.optString("app") == "SchizoGram") {
                            val host = pkt.address.hostAddress ?: continue
                            val port = obj.optInt("port", 8765)
                            val name = obj.optString("name", "سرور محلی")
                            onServerDiscovered(DiscoveredServer(name = name, url = "http://$host:$port"))
                        }
                    } catch (_: Exception) {
                        delay(400)
                    }
                }
            } catch (_: Exception) {
            } finally {
                try { socket?.close() } catch (_: Exception) {}
            }
        }
    }

    fun disconnect() {
        try { ws?.close(1000, "bye") } catch (_: Exception) {}
        ws = null
    }
}
