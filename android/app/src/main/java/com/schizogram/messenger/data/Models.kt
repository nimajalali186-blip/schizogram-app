package com.schizogram.messenger.data

enum class ChatKind {
    PRIVATE, GROUP, CHANNEL, SAVED, OFFLINE_MESH
}

enum class MessageType {
    TEXT, IMAGE, VOICE, EMOJI_BIG
}

enum class ConnectionMode {
    ONLINE_RELAY, LAN_SERVER, OFFLINE_MESH, DISCONNECTED
}

enum class ThemeMode {
    LIGHT, DARK, AMOLED
}

data class EmojiItem(
    val id: String,
    val alt: String,
    val kind: String, // "tgs", "animated_webp", "webp"
    val file: String  // "files/123.tgs"
)

data class EmojiPack(
    val id: String,
    val title: String,
    val shortName: String,
    val emojis: List<EmojiItem>
)

data class Reaction(
    val emojiId: String,
    val fallback: String,
    val count: Int = 1,
    val meReacted: Boolean = false
)

data class ChatMessage(
    val id: String,
    val chatId: String,
    val senderId: String,
    val senderName: String,
    val senderEmojiId: String = "",
    val type: MessageType = MessageType.TEXT,
    val text: String = "",
    val mediaBase64: String = "",
    val voiceDurationSec: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val isOutgoing: Boolean = true,
    val status: Int = 1, // 0=sending, 1=sent, 2=read
    val replyToId: String = "",
    val replyToSender: String = "",
    val replyToSnippet: String = "",
    val reactions: List<Reaction> = emptyList(),
    val isEdited: Boolean = false,
    val isPinned: Boolean = false,
    val selfDestructSec: Int = 0
)

data class ChatSummary(
    val id: String,
    val title: String,
    val kind: ChatKind = ChatKind.PRIVATE,
    val avatarColorIndex: Int = 0,
    val avatarBase64: String = "",
    val customEmojiId: String = "",
    val lastMessage: String = "",
    val lastTime: Long = System.currentTimeMillis(),
    val unreadCount: Int = 0,
    val isOnline: Boolean = false,
    val lastSeenText: String = "آخرین بازدید اخیراً",
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val peerAddress: String = "",
    val memberCount: Int = 2,
    val pinnedMessageId: String = "",
    val secretTimerSec: Int = 0
)

data class StoryItem(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorEmojiId: String = "",
    val authorColorIndex: Int = 0,
    val imageBase64: String = "",
    val bgGradientIndex: Int = 0,
    val caption: String = "",
    val stickerEmojiId: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val viewed: Boolean = false,
    val viewCount: Int = 1,
    val liked: Boolean = false
)

data class UserProfile(
    val userId: String,
    val displayName: String,
    val username: String,
    val bio: String = "آنلاین در SchizoGram",
    val avatarBase64: String = "",
    val statusEmojiId: String = "",
    val serverUrl: String = "",
    val themeMode: ThemeMode = ThemeMode.DARK
)

data class DiscoveredServer(
    val name: String,
    val url: String,
    val lastSeen: Long = System.currentTimeMillis()
)

data class MeshPeer(
    val peerId: String,
    val displayName: String,
    val emojiId: String,
    val address: String,
    val lastSeen: Long = System.currentTimeMillis()
)
