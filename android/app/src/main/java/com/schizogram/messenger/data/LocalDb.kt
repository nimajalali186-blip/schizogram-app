package com.schizogram.messenger.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class LocalDb(context: Context) : SQLiteOpenHelper(context, "schizogram_v2.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE kv (
                k TEXT PRIMARY KEY,
                v TEXT NOT NULL
            )
        """)
        db.execSQL("""
            CREATE TABLE chats (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                kind TEXT NOT NULL,
                avatar_color INTEGER DEFAULT 0,
                avatar_b64 TEXT DEFAULT '',
                custom_emoji_id TEXT DEFAULT '',
                last_msg TEXT DEFAULT '',
                last_time INTEGER DEFAULT 0,
                unread INTEGER DEFAULT 0,
                is_online INTEGER DEFAULT 0,
                last_seen_text TEXT DEFAULT '',
                is_pinned INTEGER DEFAULT 0,
                is_muted INTEGER DEFAULT 0,
                peer_addr TEXT DEFAULT '',
                member_count INTEGER DEFAULT 2,
                pinned_msg_id TEXT DEFAULT '',
                secret_timer INTEGER DEFAULT 0
            )
        """)
        db.execSQL("""
            CREATE TABLE messages (
                id TEXT PRIMARY KEY,
                chat_id TEXT NOT NULL,
                sender_id TEXT NOT NULL,
                sender_name TEXT NOT NULL,
                sender_emoji_id TEXT DEFAULT '',
                msg_type TEXT DEFAULT 'TEXT',
                text TEXT DEFAULT '',
                media_b64 TEXT DEFAULT '',
                voice_sec INTEGER DEFAULT 0,
                timestamp INTEGER NOT NULL,
                is_outgoing INTEGER DEFAULT 1,
                status INTEGER DEFAULT 1,
                reply_to_id TEXT DEFAULT '',
                reply_to_sender TEXT DEFAULT '',
                reply_to_snippet TEXT DEFAULT '',
                reactions_json TEXT DEFAULT '[]',
                is_edited INTEGER DEFAULT 0,
                is_pinned INTEGER DEFAULT 0,
                self_destruct_sec INTEGER DEFAULT 0
            )
        """)
        db.execSQL("""
            CREATE TABLE stories (
                id TEXT PRIMARY KEY,
                author_id TEXT NOT NULL,
                author_name TEXT NOT NULL,
                author_emoji_id TEXT DEFAULT '',
                author_color INTEGER DEFAULT 0,
                image_b64 TEXT DEFAULT '',
                bg_gradient INTEGER DEFAULT 0,
                caption TEXT DEFAULT '',
                sticker_emoji_id TEXT DEFAULT '',
                timestamp INTEGER NOT NULL,
                viewed INTEGER DEFAULT 0,
                view_count INTEGER DEFAULT 1,
                liked INTEGER DEFAULT 0
            )
        """)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun getKv(key: String, default: String = ""): String {
        readableDatabase.rawQuery("SELECT v FROM kv WHERE k = ?", arrayOf(key)).use { c ->
            return if (c.moveToFirst()) c.getString(0) else default
        }
    }

    fun setKv(key: String, value: String) {
        val cv = ContentValues().apply {
            put("k", key)
            put("v", value)
        }
        writableDatabase.insertWithOnConflict("kv", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun loadProfile(defaultEmojiId: String): UserProfile {
        val existingId = getKv("user_id")
        val uid = if (existingId.isNotBlank()) existingId else {
            val gen = "u_" + UUID.randomUUID().toString().take(8)
            setKv("user_id", gen)
            gen
        }
        val themeStr = getKv("theme_mode", ThemeMode.LIGHT.name)
        val theme = runCatching { ThemeMode.valueOf(themeStr) }.getOrDefault(ThemeMode.LIGHT)
        val savedEmoji = getKv("status_emoji_id", defaultEmojiId)
        return UserProfile(
            userId = uid,
            displayName = getKv("display_name", "کاربر اسکیزوگرام"),
            username = getKv("username", "schizo_${uid.takeLast(4)}"),
            bio = getKv("bio", "آنلاین در SchizoGram"),
            avatarBase64 = getKv("avatar_b64", ""),
            statusEmojiId = savedEmoji.ifBlank { defaultEmojiId },
            serverUrl = getKv("server_url", ""),
            themeMode = theme
        )
    }

    fun saveProfile(p: UserProfile) {
        setKv("user_id", p.userId)
        setKv("display_name", p.displayName)
        setKv("username", p.username)
        setKv("bio", p.bio)
        setKv("avatar_b64", p.avatarBase64)
        setKv("status_emoji_id", p.statusEmojiId)
        setKv("server_url", p.serverUrl)
        setKv("theme_mode", p.themeMode.name)
    }

    fun seedIfEmpty(defaultEmoji1: String, defaultEmoji2: String, defaultEmoji3: String, myId: String) {
        if (getKv("seeded_v2") == "1") return
        val now = System.currentTimeMillis()
        upsertChat(
            ChatSummary(
                id = "saved_messages",
                title = "پیام‌های ذخیره‌شده",
                kind = ChatKind.SAVED,
                avatarColorIndex = 0,
                customEmojiId = defaultEmoji1,
                lastMessage = "یادداشت‌ها، عکس‌ها و ویس‌های شخصی رمزنگاری‌شده",
                lastTime = now - 60_000L,
                isOnline = true,
                lastSeenText = "فضای ابری شخصی",
                isPinned = true
            )
        )
        upsertChat(
            ChatSummary(
                id = "schizo_guide",
                title = "گپ اصلی اسکیزوگرام",
                kind = ChatKind.GROUP,
                avatarColorIndex = 4,
                customEmojiId = defaultEmoji2,
                lastMessage = "سلام! به گپ اصلی خوش اومدی",
                lastTime = now - 30_000L,
                unreadCount = 1,
                isOnline = true,
                lastSeenText = "آنلاین",
                isPinned = true,
                memberCount = 30
            )
        )
        upsertMessage(
            ChatMessage(
                id = "welcome_1",
                chatId = "schizo_guide",
                senderId = "system",
                senderName = "اسکیزوگرام",
                senderEmojiId = defaultEmoji2,
                type = MessageType.TEXT,
                text = "سلام! به SchizoGram خوش اومدی [e:$defaultEmoji2]\nهم ایموجی‌های اصلی آیفون و هم ۷۰۷ ایموجی پرمیوم تلگرام داخل کیبورد ایموجی فعاله.",
                timestamp = now - 30_000L,
                isOutgoing = false,
                status = 2
            )
        )
        upsertStory(
            StoryItem(
                id = "story_welcome",
                authorId = "system",
                authorName = "اسکیزوگرام",
                authorEmojiId = defaultEmoji3,
                authorColorIndex = 2,
                bgGradientIndex = 1,
                caption = "استوری‌های جدید اسکیزوگرام با عکس گالری و ایموجی‌های متحرک پرمیوم!",
                stickerEmojiId = defaultEmoji3,
                timestamp = now - 120_000L,
                viewed = false,
                viewCount = 12
            )
        )
        setKv("seeded_v2", "1")
    }

    fun getChats(): List<ChatSummary> {
        val out = mutableListOf<ChatSummary>()
        readableDatabase.rawQuery("SELECT * FROM chats ORDER BY is_pinned DESC, last_time DESC", null).use { c ->
            while (c.moveToNext()) {
                out.add(
                    ChatSummary(
                        id = c.getString(0),
                        title = c.getString(1),
                        kind = runCatching { ChatKind.valueOf(c.getString(2)) }.getOrDefault(ChatKind.PRIVATE),
                        avatarColorIndex = c.getInt(3),
                        avatarBase64 = c.getString(4) ?: "",
                        customEmojiId = c.getString(5) ?: "",
                        lastMessage = c.getString(6) ?: "",
                        lastTime = c.getLong(7),
                        unreadCount = c.getInt(8),
                        isOnline = c.getInt(9) == 1,
                        lastSeenText = c.getString(10) ?: "",
                        isPinned = c.getInt(11) == 1,
                        isMuted = c.getInt(12) == 1,
                        peerAddress = c.getString(13) ?: "",
                        memberCount = c.getInt(14),
                        pinnedMessageId = c.getString(15) ?: "",
                        secretTimerSec = c.getInt(16)
                    )
                )
            }
        }
        return out
    }

    fun upsertChat(chat: ChatSummary) {
        val cv = ContentValues().apply {
            put("id", chat.id)
            put("title", chat.title)
            put("kind", chat.kind.name)
            put("avatar_color", chat.avatarColorIndex)
            put("avatar_b64", chat.avatarBase64)
            put("custom_emoji_id", chat.customEmojiId)
            put("last_msg", chat.lastMessage)
            put("last_time", chat.lastTime)
            put("unread", chat.unreadCount)
            put("is_online", if (chat.isOnline) 1 else 0)
            put("last_seen_text", chat.lastSeenText)
            put("is_pinned", if (chat.isPinned) 1 else 0)
            put("is_muted", if (chat.isMuted) 1 else 0)
            put("peer_addr", chat.peerAddress)
            put("member_count", chat.memberCount)
            put("pinned_msg_id", chat.pinnedMessageId)
            put("secret_timer", chat.secretTimerSec)
        }
        writableDatabase.insertWithOnConflict("chats", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun getMessages(chatId: String): List<ChatMessage> {
        val out = mutableListOf<ChatMessage>()
        readableDatabase.rawQuery(
            "SELECT * FROM messages WHERE chat_id = ? ORDER BY timestamp ASC",
            arrayOf(chatId)
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    ChatMessage(
                        id = c.getString(0),
                        chatId = c.getString(1),
                        senderId = c.getString(2),
                        senderName = c.getString(3),
                        senderEmojiId = c.getString(4) ?: "",
                        type = runCatching { MessageType.valueOf(c.getString(5)) }.getOrDefault(MessageType.TEXT),
                        text = c.getString(6) ?: "",
                        mediaBase64 = c.getString(7) ?: "",
                        voiceDurationSec = c.getInt(8),
                        timestamp = c.getLong(9),
                        isOutgoing = c.getInt(10) == 1,
                        status = c.getInt(11),
                        replyToId = c.getString(12) ?: "",
                        replyToSender = c.getString(13) ?: "",
                        replyToSnippet = c.getString(14) ?: "",
                        reactions = parseReactions(c.getString(15) ?: "[]"),
                        isEdited = c.getInt(16) == 1,
                        isPinned = c.getInt(17) == 1,
                        selfDestructSec = c.getInt(18)
                    )
                )
            }
        }
        return out
    }

    fun upsertMessage(msg: ChatMessage) {
        val cv = ContentValues().apply {
            put("id", msg.id)
            put("chat_id", msg.chatId)
            put("sender_id", msg.senderId)
            put("sender_name", msg.senderName)
            put("sender_emoji_id", msg.senderEmojiId)
            put("msg_type", msg.type.name)
            put("text", msg.text)
            put("media_b64", msg.mediaBase64)
            put("voice_sec", msg.voiceDurationSec)
            put("timestamp", msg.timestamp)
            put("is_outgoing", if (msg.isOutgoing) 1 else 0)
            put("status", msg.status)
            put("reply_to_id", msg.replyToId)
            put("reply_to_sender", msg.replyToSender)
            put("reply_to_snippet", msg.replyToSnippet)
            put("reactions_json", serializeReactions(msg.reactions))
            put("is_edited", if (msg.isEdited) 1 else 0)
            put("is_pinned", if (msg.isPinned) 1 else 0)
            put("self_destruct_sec", msg.selfDestructSec)
        }
        writableDatabase.insertWithOnConflict("messages", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteMessage(msgId: String) {
        writableDatabase.delete("messages", "id = ?", arrayOf(msgId))
    }

    fun clearChatMessages(chatId: String) {
        writableDatabase.delete("messages", "chat_id = ?", arrayOf(chatId))
    }

    fun getStories(): List<StoryItem> {
        val cutoff = System.currentTimeMillis() - 24L * 3600L * 1000L
        val out = mutableListOf<StoryItem>()
        readableDatabase.rawQuery(
            "SELECT * FROM stories WHERE timestamp > ? ORDER BY timestamp DESC",
            arrayOf(cutoff.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    StoryItem(
                        id = c.getString(0),
                        authorId = c.getString(1),
                        authorName = c.getString(2),
                        authorEmojiId = c.getString(3) ?: "",
                        authorColorIndex = c.getInt(4),
                        imageBase64 = c.getString(5) ?: "",
                        bgGradientIndex = c.getInt(6),
                        caption = c.getString(7) ?: "",
                        stickerEmojiId = c.getString(8) ?: "",
                        timestamp = c.getLong(9),
                        viewed = c.getInt(10) == 1,
                        viewCount = c.getInt(11),
                        liked = c.getInt(12) == 1
                    )
                )
            }
        }
        return out
    }

    fun upsertStory(s: StoryItem) {
        val cv = ContentValues().apply {
            put("id", s.id)
            put("author_id", s.authorId)
            put("author_name", s.authorName)
            put("author_emoji_id", s.authorEmojiId)
            put("author_color", s.authorColorIndex)
            put("image_b64", s.imageBase64)
            put("bg_gradient", s.bgGradientIndex)
            put("caption", s.caption)
            put("sticker_emoji_id", s.stickerEmojiId)
            put("timestamp", s.timestamp)
            put("viewed", if (s.viewed) 1 else 0)
            put("view_count", s.viewCount)
            put("liked", if (s.liked) 1 else 0)
        }
        writableDatabase.insertWithOnConflict("stories", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun serializeReactions(list: List<Reaction>): String {
        val arr = JSONArray()
        for (r in list) {
            arr.put(JSONObject().apply {
                put("emojiId", r.emojiId)
                put("fallback", r.fallback)
                put("count", r.count)
                put("me", r.meReacted)
            })
        }
        return arr.toString()
    }

    private fun parseReactions(raw: String): List<Reaction> {
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<Reaction>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    Reaction(
                        emojiId = o.optString("emojiId"),
                        fallback = o.optString("fallback", "❤️"),
                        count = o.optInt("count", 1),
                        meReacted = o.optBoolean("me", false)
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }
}
