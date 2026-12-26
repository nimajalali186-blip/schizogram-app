package com.schizogram.messenger.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.schizogram.messenger.data.ChatKind
import com.schizogram.messenger.data.ChatMessage
import com.schizogram.messenger.data.ChatSummary
import com.schizogram.messenger.data.EmojiRepository
import com.schizogram.messenger.data.IosEmojiRepository
import com.schizogram.messenger.data.LocalDb
import com.schizogram.messenger.data.MessageType
import com.schizogram.messenger.data.Reaction
import com.schizogram.messenger.data.StoryItem
import com.schizogram.messenger.data.ThemeMode
import com.schizogram.messenger.data.UserProfile
import com.schizogram.messenger.media.VoiceRecorderPlayer
import com.schizogram.messenger.net.RelayClient
import com.schizogram.messenger.ui.LocalSchizoPalette
import com.schizogram.messenger.ui.SchizoTheme
import com.schizogram.messenger.ui.components.AnimatedEmojiPicker
import com.schizogram.messenger.ui.components.AnimatedEmojiView
import com.schizogram.messenger.ui.components.TelegramAvatar
import com.schizogram.messenger.ui.formatTimeShort
import com.schizogram.messenger.ui.uriToCompressedBase64
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID

// Single built-in backend URL slot — users never have to configure anything unless you host your own endpoint
private const val DEFAULT_RELAY_URL = ""

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SchizoApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { LocalDb(context) }
    val voiceEngine = remember { VoiceRecorderPlayer(context) }

    var emojisReady by remember { mutableStateOf(false) }
    var profile by remember { mutableStateOf(db.loadProfile("")) }
    var chats by remember { mutableStateOf<List<ChatSummary>>(emptyList()) }
    var stories by remember { mutableStateOf<List<StoryItem>>(emptyList()) }
    var activeChatId by remember { mutableStateOf<String?>(null) }
    var activeMessages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var typingByChat by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var serverConnected by remember { mutableStateOf(false) }
    var serverStatusText by remember { mutableStateOf("متصل") }

    // 0=Chats, 1=Contacts, 2=Settings, 3=Profile (exact Telegram bottom bar!)
    var dockTab by remember { mutableIntStateOf(0) }
    var selectedFolder by remember { mutableIntStateOf(0) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showTopMenu by remember { mutableStateOf(false) }
    var viewingStoryIdx by remember { mutableStateOf<Int?>(null) }
    var showStoryComposer by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showStatusEmojiSheet by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf<ChatKind?>(null) }

    fun refreshLocalState() {
        chats = db.getChats().filter { it.kind != ChatKind.OFFLINE_MESH }
        stories = db.getStories()
        activeChatId?.let { activeMessages = db.getMessages(it) }
    }

    val relayClient = remember {
        RelayClient(
            scope = scope,
            onConnectedChanged = { ok, _ ->
                scope.launch {
                    serverConnected = ok
                    serverStatusText = if (ok) "متصل" else "آماده اتصال"
                }
            },
            onIncomingMessage = { msg, title, kind ->
                scope.launch {
                    db.upsertMessage(msg)
                    val existing = db.getChats().firstOrNull { it.id == msg.chatId }
                    db.upsertChat(
                        (existing ?: ChatSummary(
                            id = msg.chatId,
                            title = title.ifBlank { msg.senderName },
                            kind = kind,
                            avatarColorIndex = msg.chatId.hashCode().and(0x7fffffff) % 7,
                            customEmojiId = msg.senderEmojiId,
                            isOnline = true
                        )).copy(
                            lastMessage = when (msg.type) {
                                MessageType.IMAGE -> "عکس"
                                MessageType.VOICE -> "پیام صوتی"
                                MessageType.EMOJI_BIG -> "ایموجی"
                                else -> msg.text
                            },
                            lastTime = msg.timestamp,
                            unreadCount = if (activeChatId == msg.chatId) 0 else (existing?.unreadCount ?: 0) + 1
                        )
                    )
                    refreshLocalState()
                }
            },
            onIncomingStory = { st ->
                scope.launch {
                    db.upsertStory(st)
                    stories = db.getStories()
                }
            },
            onPresenceUpdate = { onlineIds ->
                scope.launch {
                    db.getChats().forEach { c ->
                        val uid = c.id.removePrefix("dm_")
                        if (c.kind == ChatKind.PRIVATE && onlineIds.contains(uid)) {
                            db.upsertChat(c.copy(isOnline = true, lastSeenText = "آنلاین"))
                        }
                    }
                    refreshLocalState()
                }
            },
            onTypingUpdate = { cid, sender ->
                scope.launch {
                    typingByChat = typingByChat + (cid to "$sender در حال نوشتن...")
                    delay(2600)
                    typingByChat = typingByChat - cid
                }
            },
            onServerDiscovered = { /* auto-connect disabled to keep Telegram UX clean */ }
        )
    }

    fun connectToRelay(url: String) {
        val norm = relayClient.normalizeUrl(url)
        if (norm.isBlank()) return
        val np = profile.copy(serverUrl = norm)
        profile = np
        db.saveProfile(np)
        scope.launch {
            relayClient.registerProfile(norm, np)
            relayClient.connect(norm, np)
            val remoteUsers = relayClient.fetchOnlineUsers(norm, np.userId)
            val existingIds = db.getChats().map { it.id }.toSet()
            remoteUsers.forEach { u -> if (!existingIds.contains(u.id)) db.upsertChat(u) }
            relayClient.fetchStories(norm).forEach { db.upsertStory(it) }
            refreshLocalState()
        }
    }

    LaunchedEffect(Unit) {
        EmojiRepository.ensureLoaded(context)
        IosEmojiRepository.ensureLoaded(context)
        val e1 = EmojiRepository.firstAnimatedEmojiId()
        val e2 = EmojiRepository.pickSampleEmojiId(35)
        val e3 = EmojiRepository.pickSampleEmojiId(65)
        val loadedProfile = db.loadProfile(e1)
        profile = loadedProfile
        db.seedIfEmpty(e1, e2, e3, loadedProfile.userId)
        emojisReady = true
        refreshLocalState()

        val targetUrl = loadedProfile.serverUrl.ifBlank { DEFAULT_RELAY_URL }
        if (targetUrl.isNotBlank()) connectToRelay(targetUrl)
    }

    DisposableEffect(Unit) {
        onDispose {
            voiceEngine.stopPlayback()
            relayClient.disconnect()
        }
    }

    SchizoTheme(themeMode = profile.themeMode) {
        val palette = LocalSchizoPalette.current
        val currentChat = remember(chats, activeChatId) { chats.firstOrNull { it.id == activeChatId } }
        val totalUnread = remember(chats) { chats.sumOf { it.unreadCount } }

        if (currentChat != null) {
            ChatScreen(
                chat = currentChat,
                messages = activeMessages,
                typingText = typingByChat[currentChat.id] ?: "",
                voiceEngine = voiceEngine,
                onBack = { activeChatId = null },
                onSendText = { txt, rep ->
                    val msg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        chatId = currentChat.id,
                        senderId = profile.userId,
                        senderName = profile.displayName,
                        senderEmojiId = profile.statusEmojiId,
                        type = MessageType.TEXT,
                        text = txt,
                        isOutgoing = true,
                        status = if (serverConnected) 2 else 1,
                        replyToId = rep?.id ?: "",
                        replyToSender = rep?.senderName ?: "",
                        replyToSnippet = rep?.text ?: "",
                        selfDestructSec = currentChat.secretTimerSec
                    )
                    db.upsertMessage(msg)
                    db.upsertChat(currentChat.copy(lastMessage = txt, lastTime = msg.timestamp))
                    if (currentChat.kind != ChatKind.SAVED) relayClient.sendMessage(msg, currentChat.title, currentChat.kind)
                    refreshLocalState()
                },
                onSendBigEmoji = { eid, alt, rep ->
                    val msg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        chatId = currentChat.id,
                        senderId = profile.userId,
                        senderName = profile.displayName,
                        senderEmojiId = profile.statusEmojiId,
                        type = MessageType.EMOJI_BIG,
                        text = eid,
                        isOutgoing = true,
                        status = 2,
                        replyToId = rep?.id ?: "",
                        replyToSender = rep?.senderName ?: "",
                        replyToSnippet = rep?.text ?: ""
                    )
                    db.upsertMessage(msg)
                    db.upsertChat(currentChat.copy(lastMessage = alt, lastTime = msg.timestamp))
                    if (currentChat.kind != ChatKind.SAVED) relayClient.sendMessage(msg, currentChat.title, currentChat.kind)
                    refreshLocalState()
                },
                onSendPhoto = { b64, caption, rep ->
                    val msg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        chatId = currentChat.id,
                        senderId = profile.userId,
                        senderName = profile.displayName,
                        senderEmojiId = profile.statusEmojiId,
                        type = MessageType.IMAGE,
                        text = caption,
                        mediaBase64 = b64,
                        isOutgoing = true,
                        status = 2,
                        replyToId = rep?.id ?: "",
                        replyToSender = rep?.senderName ?: "",
                        replyToSnippet = rep?.text ?: ""
                    )
                    db.upsertMessage(msg)
                    db.upsertChat(currentChat.copy(lastMessage = if (caption.isBlank()) "عکس" else caption, lastTime = msg.timestamp))
                    if (currentChat.kind != ChatKind.SAVED) relayClient.sendMessage(msg, currentChat.title, currentChat.kind)
                    refreshLocalState()
                },
                onSendVoice = { b64, sec, rep ->
                    val msg = ChatMessage(
                        id = UUID.randomUUID().toString(),
                        chatId = currentChat.id,
                        senderId = profile.userId,
                        senderName = profile.displayName,
                        senderEmojiId = profile.statusEmojiId,
                        type = MessageType.VOICE,
                        mediaBase64 = b64,
                        voiceDurationSec = sec,
                        isOutgoing = true,
                        status = 2,
                        replyToId = rep?.id ?: "",
                        replyToSender = rep?.senderName ?: "",
                        replyToSnippet = rep?.text ?: ""
                    )
                    db.upsertMessage(msg)
                    db.upsertChat(currentChat.copy(lastMessage = "پیام صوتی (0:${sec.toString().padStart(2, '0')})", lastTime = msg.timestamp))
                    if (currentChat.kind != ChatKind.SAVED) relayClient.sendMessage(msg, currentChat.title, currentChat.kind)
                    refreshLocalState()
                },
                onEditMessage = { mid, newTxt ->
                    activeMessages.firstOrNull { it.id == mid }?.let {
                        db.upsertMessage(it.copy(text = newTxt, isEdited = true))
                        refreshLocalState()
                    }
                },
                onDeleteMessage = { mid -> db.deleteMessage(mid); refreshLocalState() },
                onPinMessage = { msg ->
                    db.upsertMessage(msg.copy(isPinned = true))
                    db.upsertChat(currentChat.copy(pinnedMessageId = msg.id))
                    refreshLocalState()
                },
                onReactMessage = { mid, eid, alt ->
                    val target = activeMessages.firstOrNull { it.id == mid } ?: return@ChatScreen
                    val existing = target.reactions.firstOrNull { it.emojiId == eid && it.fallback == alt }
                    val newList = if (existing == null) {
                        target.reactions + Reaction(emojiId = eid, fallback = alt, count = 1, meReacted = true)
                    } else if (existing.meReacted && existing.count <= 1) {
                        target.reactions.filterNot { it.emojiId == eid && it.fallback == alt }
                    } else {
                        target.reactions.map {
                            if (it.emojiId == eid && it.fallback == alt) {
                                it.copy(count = if (it.meReacted) (it.count - 1).coerceAtLeast(1) else it.count + 1, meReacted = !it.meReacted)
                            } else it
                        }
                    }
                    db.upsertMessage(target.copy(reactions = newList))
                    refreshLocalState()
                },
                onTyping = { if (serverConnected) relayClient.sendTyping(currentChat.id, profile.displayName) },
                onClearChat = {
                    db.clearChatMessages(currentChat.id)
                    db.upsertChat(currentChat.copy(lastMessage = "", pinnedMessageId = ""))
                    refreshLocalState()
                },
                onToggleMute = { db.upsertChat(currentChat.copy(isMuted = !currentChat.isMuted)); refreshLocalState() },
                onSetSecretTimer = { sec -> db.upsertChat(currentChat.copy(secretTimerSec = sec)); refreshLocalState() }
            )
        } else {
            val screenBg = if (dockTab == 2 || dockTab == 3) palette.settingsBg else palette.background
            Box(modifier = Modifier.fillMaxSize().background(screenBg).statusBarsPadding()) {
                when (dockTab) {
                    // ==================== 0. CHATS (Exact Telegram 2026 Light) ====================
                    0 -> {
                        Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
                            // Top Bar: Telegram Blue Title + Animated Emoji + Overlapping Story Avatars + Search + Menu
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Title + Custom Emoji
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { showStatusEmojiSheet = true }) {
                                    Text(
                                        text = "SchizoGram",
                                        color = palette.accent,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 22.sp
                                    )
                                    if (emojisReady && profile.statusEmojiId.isNotBlank()) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        AnimatedEmojiView(emojiId = profile.statusEmojiId, size = 22.dp, fallback = "⭐", animate = true)
                                    }
                                }

                                Spacer(modifier = Modifier.weight(1f))

                                // Compact story preview circles (just like Telegram header!)
                                if (stories.isNotEmpty()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp), verticalAlignment = Alignment.CenterVertically) {
                                        stories.take(3).forEachIndexed { idx, st ->
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .border(2.dp, if (!st.viewed) palette.accent else Color.LightGray, CircleShape)
                                                    .clickable { viewingStoryIdx = idx }
                                            ) {
                                                TelegramAvatar(title = st.authorName, avatarBase64 = st.imageBase64, colorIndex = st.authorColorIndex, size = 26.dp, modifier = Modifier.align(Alignment.Center))
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                }

                                IconButton(onClick = { showSearch = !showSearch; if (!showSearch) searchQuery = "" }, modifier = Modifier.size(38.dp)) {
                                    Icon(if (showSearch) Icons.Default.Close else Icons.Default.Search, contentDescription = "جستجو", tint = palette.textPrimary)
                                }
                                Box {
                                    IconButton(onClick = { showTopMenu = true }, modifier = Modifier.size(38.dp)) {
                                        Icon(Icons.Default.MoreVert, contentDescription = "منو", tint = palette.textPrimary)
                                    }
                                    DropdownMenu(expanded = showTopMenu, onDismissRequest = { showTopMenu = false }) {
                                        DropdownMenuItem(text = { Text("گروه جدید") }, onClick = { showTopMenu = false; showCreateGroupDialog = ChatKind.GROUP })
                                        DropdownMenuItem(text = { Text("کانال جدید") }, onClick = { showTopMenu = false; showCreateGroupDialog = ChatKind.CHANNEL })
                                        DropdownMenuItem(text = { Text("استوری جدید") }, onClick = { showTopMenu = false; showStoryComposer = true })
                                        DropdownMenuItem(text = { Text("پیام‌های ذخیره‌شده") }, onClick = { showTopMenu = false; activeChatId = "saved_messages"; refreshLocalState() })
                                    }
                                }
                            }

                            if (showSearch) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("جستجو در چت‌ها...", fontSize = 13.sp) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(20.dp),
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)
                                )
                            }

                            // Single sleek pill folder bar (exact match to Telegram!)
                            val folders = listOf("همه چت‌ها", "شخصی", "گروه‌ها", "کانال‌ها")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(palette.surfaceElevated)
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                folders.forEachIndexed { idx, label ->
                                    val active = idx == selectedFolder
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .background(if (active) palette.surface else Color.Transparent)
                                            .clickable { selectedFolder = idx }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                                            Text(
                                                text = label,
                                                color = if (active) palette.accent else palette.textSecondary,
                                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 12.5.sp,
                                                maxLines = 1
                                            )
                                            if (idx == 0 && totalUnread > 0) {
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Box(
                                                    modifier = Modifier.clip(CircleShape).background(palette.accent).padding(horizontal = 5.dp, vertical = 1.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text("$totalUnread", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            val filteredChats = remember(chats, selectedFolder, searchQuery) {
                                chats.filter { c ->
                                    val folderOk = when (selectedFolder) {
                                        1 -> c.kind == ChatKind.PRIVATE || c.kind == ChatKind.SAVED
                                        2 -> c.kind == ChatKind.GROUP
                                        3 -> c.kind == ChatKind.CHANNEL
                                        else -> true
                                    }
                                    val qOk = searchQuery.isBlank() || c.title.contains(searchQuery, true) || c.lastMessage.contains(searchQuery, true)
                                    folderOk && qOk
                                }
                            }

                            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp), modifier = Modifier.fillMaxSize()) {
                                items(filteredChats, key = { it.id }) { chat ->
                                    TelegramChatRow(
                                        chat = chat,
                                        onClick = {
                                            if (chat.unreadCount > 0) db.upsertChat(chat.copy(unreadCount = 0))
                                            activeChatId = chat.id
                                            refreshLocalState()
                                        }
                                    )
                                    HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 80.dp))
                                }
                            }
                        }

                        // Telegram circular FABs
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(end = 16.dp, bottom = 86.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = palette.surface,
                                shadowElevation = 4.dp,
                                modifier = Modifier.size(44.dp).clickable { showStoryComposer = true }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = "استوری", tint = palette.textSecondary, modifier = Modifier.size(20.dp))
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = palette.accent,
                                shadowElevation = 5.dp,
                                modifier = Modifier.size(54.dp).clickable { showCreateGroupDialog = ChatKind.GROUP }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Edit, contentDescription = "گفتگوی جدید", tint = Color.White, modifier = Modifier.size(22.dp))
                                }
                            }
                        }
                    }

                    // ==================== 1. CONTACTS ====================
                    1 -> {
                        Column(modifier = Modifier.fillMaxSize().background(palette.background)) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("مخاطبین", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.weight(1f))
                                IconButton(onClick = { showCreateGroupDialog = ChatKind.GROUP }) {
                                    Icon(Icons.Default.GroupAdd, contentDescription = "گروه جدید", tint = palette.accent)
                                }
                            }
                            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp), modifier = Modifier.fillMaxSize()) {
                                item {
                                    SettingsListRow(Color(0xFF3B82F6), Icons.Default.GroupAdd, "گروه جدید", "ساخت گروه برای دوستان") {
                                        showCreateGroupDialog = ChatKind.GROUP
                                    }
                                    HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 70.dp))
                                    SettingsListRow(Color(0xFF8B5CF6), Icons.Default.Campaign, "کانال جدید", "انتشار اطلاعیه و محتوا") {
                                        showCreateGroupDialog = ChatKind.CHANNEL
                                    }
                                    HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 70.dp))
                                    SettingsListRow(Color(0xFF0EA5E9), Icons.Default.Bookmark, "پیام‌های ذخیره‌شده", "فضای ابری شخصی") {
                                        activeChatId = "saved_messages"; refreshLocalState()
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                }
                                items(chats.filter { it.kind == ChatKind.PRIVATE }, key = { it.id }) { c ->
                                    TelegramChatRow(chat = c) {
                                        activeChatId = c.id; refreshLocalState()
                                    }
                                    HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 80.dp))
                                }
                            }
                        }
                    }

                    // ==================== 2. SETTINGS (Exact Telegram 2026 Grouped White Cards!) ====================
                    2 -> {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize().background(palette.settingsBg)
                        ) {
                            // Centered Telegram Profile Header
                            item {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                                    Box(modifier = Modifier.size(96.dp).clickable { showProfileDialog = true }) {
                                        TelegramAvatar(title = profile.displayName, avatarBase64 = profile.avatarBase64, size = 94.dp)
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .align(Alignment.BottomStart)
                                                .clip(CircleShape)
                                                .background(palette.settingsBg)
                                                .padding(2.dp)
                                                .clip(CircleShape)
                                                .background(palette.accent),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(profile.displayName, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                                        if (profile.statusEmojiId.isNotBlank()) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            AnimatedEmojiView(emojiId = profile.statusEmojiId, size = 21.dp, fallback = "⭐", animate = true)
                                        }
                                    }
                                    Text("@${profile.username}  •  $serverStatusText", color = palette.textSecondary, fontSize = 13.sp)
                                }
                            }

                            // Card Group 1: Core Telegram Settings (colored rounded-square icon badges!)
                            item {
                                Surface(shape = RoundedCornerShape(20.dp), color = palette.surface, shadowElevation = 1.dp) {
                                    Column {
                                        SettingsListRow(Color(0xFF3B82F6), Icons.Default.Person, "حساب کاربری", "نام، آیدی، عکس و بیوگرافی") { showProfileDialog = true }
                                        HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 66.dp))
                                        SettingsListRow(Color(0xFFF59E0B), Icons.Default.DarkMode, "تنظیمات چت و تم", "تغییر بین تم روشن، شب و AMOLED") {
                                            val next = when (profile.themeMode) {
                                                ThemeMode.LIGHT -> ThemeMode.DARK
                                                ThemeMode.DARK -> ThemeMode.AMOLED
                                                ThemeMode.AMOLED -> ThemeMode.LIGHT
                                            }
                                            val np = profile.copy(themeMode = next)
                                            profile = np; db.saveProfile(np)
                                        }
                                        HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 66.dp))
                                        SettingsListRow(Color(0xFF22C55E), Icons.Default.Lock, "حریم خصوصی و امنیت", "رمزنگاری پیام‌ها و تایمر حذف") {
                                            showProfileDialog = true
                                        }
                                        HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 66.dp))
                                        SettingsListRow(Color(0xFFEF4444), Icons.Default.Notifications, "اعلان‌ها و صدا", "مدیریت صدا و بی‌صدا کردن چت‌ها") {}
                                        HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 66.dp))
                                        SettingsListRow(Color(0xFF4F46E5), Icons.Default.Cloud, "داده و اتصال", "تنظیم سرور پیام‌رسان") {
                                            showServerDialog = true
                                        }
                                    }
                                }
                            }

                            // Card Group 2: Emojis & Appearance
                            item {
                                Surface(shape = RoundedCornerShape(20.dp), color = palette.surface, shadowElevation = 1.dp) {
                                    Column {
                                        SettingsListRow(Color(0xFF8B5CF6), Icons.Default.EmojiEmotions, "ایموجی متحرک کنار اسم", "انتخاب از ۷۰۷ ایموجی پرمیوم تلگرام") {
                                            showStatusEmojiSheet = true
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ==================== 3. PROFILE ====================
                    3 -> {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 20.dp, bottom = 100.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.fillMaxSize().background(palette.settingsBg)
                        ) {
                            item {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                                    TelegramAvatar(title = profile.displayName, avatarBase64 = profile.avatarBase64, size = 104.dp, modifier = Modifier.clickable { showProfileDialog = true })
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(profile.displayName, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                                        if (profile.statusEmojiId.isNotBlank()) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            AnimatedEmojiView(emojiId = profile.statusEmojiId, size = 22.dp, fallback = "⭐", animate = true)
                                        }
                                    }
                                    Text("@${profile.username}", color = palette.accent, fontSize = 14.sp)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(profile.bio, color = palette.textSecondary, fontSize = 13.sp)
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = { showStoryComposer = true },
                                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                        shape = RoundedCornerShape(22.dp)
                                    ) {
                                        Icon(Icons.Default.CameraAlt, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("افزودن استوری", color = Color.White, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                            item {
                                Surface(shape = RoundedCornerShape(20.dp), color = palette.surface, shadowElevation = 1.dp) {
                                    Column {
                                        SettingsListRow(Color(0xFF0EA5E9), Icons.Default.Bookmark, "پیام‌های ذخیره‌شده", "یادداشت‌ها و فایل‌های شخصی") {
                                            activeChatId = "saved_messages"; refreshLocalState()
                                        }
                                        HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 66.dp))
                                        SettingsListRow(Color(0xFF8B5CF6), Icons.Default.EmojiEmotions, "ایموجی کنار اسم", "انتخاب ایموجی متحرک") {
                                            showStatusEmojiSheet = true
                                        }
                                        HorizontalDivider(color = palette.divider, modifier = Modifier.padding(start = 66.dp))
                                        SettingsListRow(Color(0xFF3B82F6), Icons.Default.Edit, "ویرایش پروفایل", "نام، آیدی و عکس") {
                                            showProfileDialog = true
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Exact Telegram 2026 Floating White Liquid Glass Bottom Navigation Bar (4 tabs: Chats, Contacts, Settings, Profile)
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(32.dp),
                        color = palette.glassSurface,
                        shadowElevation = 8.dp,
                        modifier = Modifier.fillMaxWidth().height(64.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TelegramNavTab(Icons.Default.ChatBubble, "چت‌ها", dockTab == 0, badge = totalUnread) { dockTab = 0 }
                            TelegramNavTab(Icons.Default.Contacts, "مخاطبین", dockTab == 1) { dockTab = 1 }
                            TelegramNavTab(Icons.Default.Settings, "تنظیمات", dockTab == 2) { dockTab = 2 }
                            // Profile tab with user's mini circular avatar
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(if (dockTab == 3) palette.accentSoft else Color.Transparent)
                                    .clickable { dockTab = 3 }
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    TelegramAvatar(title = profile.displayName, avatarBase64 = profile.avatarBase64, size = 24.dp)
                                    Text(
                                        text = "پروفایل",
                                        color = if (dockTab == 3) palette.accent else palette.textSecondary,
                                        fontSize = 10.sp,
                                        fontWeight = if (dockTab == 3) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // BottomSheet Emoji Picker (never crashes!)
        if (showStatusEmojiSheet) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(onDismissRequest = { showStatusEmojiSheet = false }, sheetState = sheetState, containerColor = palette.surface) {
                AnimatedEmojiPicker(
                    title = "انتخاب ایموجی متحرک کنار اسم",
                    onPick = { item ->
                        val updated = profile.copy(statusEmojiId = item.id)
                        profile = updated; db.saveProfile(updated)
                        if (updated.serverUrl.isNotBlank()) scope.launch { relayClient.registerProfile(updated.serverUrl, updated) }
                        showStatusEmojiSheet = false
                    },
                    onClose = { showStatusEmojiSheet = false }
                )
            }
        }

        // Story Viewer
        val vIdx = viewingStoryIdx
        if (vIdx != null) {
            StoryViewerDialog(
                stories = stories,
                initialIndex = vIdx,
                onDismiss = { viewingStoryIdx = null },
                onMarkViewed = { sid ->
                    stories.firstOrNull { it.id == sid }?.let { st ->
                        if (!st.viewed) { db.upsertStory(st.copy(viewed = true, viewCount = st.viewCount + 1)); stories = db.getStories() }
                    }
                },
                onToggleLike = { sid ->
                    stories.firstOrNull { it.id == sid }?.let { st ->
                        db.upsertStory(st.copy(liked = !st.liked)); stories = db.getStories()
                    }
                },
                onReplyToStory = { st, txt ->
                    val cid = if (st.authorId == "system") "schizo_guide" else "dm_${st.authorId}"
                    db.upsertMessage(ChatMessage(id = UUID.randomUUID().toString(), chatId = cid, senderId = profile.userId, senderName = profile.displayName, senderEmojiId = profile.statusEmojiId, text = "پاسخ به استوری: $txt", isOutgoing = true, status = 2))
                    activeChatId = cid; refreshLocalState()
                }
            )
        }

        // Story Composer
        if (showStoryComposer) {
            StoryComposerDialog(
                onDismiss = { showStoryComposer = false },
                onPublish = { imgB64, bgIdx, cap, stickId ->
                    val st = StoryItem(id = UUID.randomUUID().toString(), authorId = profile.userId, authorName = profile.displayName, authorEmojiId = profile.statusEmojiId, authorColorIndex = 0, imageBase64 = imgB64, bgGradientIndex = bgIdx, caption = cap, stickerEmojiId = stickId, timestamp = System.currentTimeMillis(), viewed = false, viewCount = 1)
                    db.upsertStory(st); relayClient.sendStory(st); stories = db.getStories(); showStoryComposer = false
                }
            )
        }

        // Profile Editor Dialog
        if (showProfileDialog) {
            ProfileEditorDialog(
                profile = profile,
                onOpenEmojiPicker = { showProfileDialog = false; showStatusEmojiSheet = true },
                onSave = { updated ->
                    profile = updated; db.saveProfile(updated)
                    if (updated.serverUrl.isNotBlank()) scope.launch { relayClient.registerProfile(updated.serverUrl, updated) }
                    showProfileDialog = false
                },
                onDismiss = { showProfileDialog = false }
            )
        }

        // Optional backend URL dialog tucked quietly inside Settings -> Data & Connection
        if (showServerDialog) {
            val scope2 = rememberCoroutineScope()
            var urlInput by remember { mutableStateOf(profile.serverUrl) }
            var testMsg by remember { mutableStateOf(serverStatusText) }
            AlertDialog(
                onDismissRequest = { showServerDialog = false },
                containerColor = palette.surface,
                title = { Text("تنظیمات اتصال سرور", fontWeight = FontWeight.Bold, color = palette.textPrimary) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = urlInput, onValueChange = { urlInput = it }, label = { Text("آدرس سرور") }, placeholder = { Text("http://IP:8765") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Text(testMsg, color = palette.accent, fontSize = 12.sp)
                        OutlinedButton(onClick = { scope2.launch { val (_, m) = relayClient.testHealth(urlInput); testMsg = m } }) { Text("تست اتصال") }
                    }
                },
                confirmButton = { Button(onClick = { connectToRelay(urlInput); showServerDialog = false }) { Text("ذخیره", color = Color.White) } },
                dismissButton = { TextButton(onClick = { showServerDialog = false }) { Text("بستن") } }
            )
        }

        // Create Group / Channel Dialog
        val createKind = showCreateGroupDialog
        if (createKind != null) {
            var newTitle by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = { showCreateGroupDialog = null },
                containerColor = palette.surface,
                title = { Text(if (createKind == ChatKind.CHANNEL) "ساخت کانال جدید" else "ساخت گروه جدید", fontWeight = FontWeight.Bold, color = palette.textPrimary) },
                text = { OutlinedTextField(value = newTitle, onValueChange = { newTitle = it }, label = { Text("نام") }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
                confirmButton = {
                    Button(onClick = {
                        if (newTitle.isNotBlank()) {
                            val cid = "grp_" + UUID.randomUUID().toString().take(8)
                            db.upsertChat(ChatSummary(id = cid, title = newTitle.trim(), kind = createKind, avatarColorIndex = cid.hashCode().and(0x7fffffff) % 7, customEmojiId = profile.statusEmojiId, lastMessage = "ایجاد شد", isOnline = true, memberCount = 1))
                            activeChatId = cid; showCreateGroupDialog = null; refreshLocalState()
                        }
                    }) { Text("ساخت", color = Color.White) }
                },
                dismissButton = { TextButton(onClick = { showCreateGroupDialog = null }) { Text("لغو") } }
            )
        }
    }
}

@Composable
private fun TelegramNavTab(icon: ImageVector, label: String, active: Boolean, badge: Int = 0, onClick: () -> Unit) {
    val palette = LocalSchizoPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(24.dp))
            .background(if (active) palette.accentSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                Icon(icon, contentDescription = label, tint = if (active) palette.accent else palette.textSecondary, modifier = Modifier.size(22.dp))
                if (badge > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(palette.accent)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$badge", color = Color.White, fontSize = 8.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Text(label, color = if (active) palette.accent else palette.textSecondary, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
        }
    }
}

@Composable
private fun SettingsListRow(badgeColor: Color, icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val palette = LocalSchizoPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(badgeColor),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(19.dp))
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = palette.textPrimary, fontWeight = FontWeight.Medium, fontSize = 15.sp)
            if (subtitle.isNotBlank()) {
                Text(subtitle, color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null, tint = palette.textSecondary.copy(alpha = 0.6f), modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun TelegramChatRow(chat: ChatSummary, onClick: () -> Unit) {
    val palette = LocalSchizoPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TelegramAvatar(title = chat.title, avatarBase64 = chat.avatarBase64, colorIndex = chat.avatarColorIndex, size = 56.dp, isSaved = chat.kind == ChatKind.SAVED, isOnline = chat.isOnline)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Text(chat.title, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (chat.customEmojiId.isNotBlank()) {
                        Spacer(modifier = Modifier.width(4.dp))
                        AnimatedEmojiView(emojiId = chat.customEmojiId, size = 18.dp, fallback = "", animate = true)
                    }
                    if (chat.isMuted) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Default.NotificationsOff, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Icon(Icons.Default.DoneAll, contentDescription = null, tint = palette.checkColor, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(3.dp))
                Text(formatTimeShort(chat.lastTime), color = palette.textSecondary, fontSize = 11.5.sp)
            }
            Spacer(modifier = Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(chat.lastMessage.ifBlank { "گفتگو را شروع کنید..." }, color = palette.textSecondary, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (chat.unreadCount > 0) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(12.dp)).background(if (chat.isMuted) palette.unreadMuted else palette.unreadBadge).padding(horizontal = 7.dp, vertical = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("${chat.unreadCount}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (chat.isPinned) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(Icons.Default.PushPin, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun ProfileEditorDialog(
    profile: UserProfile,
    onOpenEmojiPicker: () -> Unit,
    onSave: (UserProfile) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSchizoPalette.current
    val context = LocalContext.current
    var name by remember { mutableStateOf(profile.displayName) }
    var username by remember { mutableStateOf(profile.username) }
    var bio by remember { mutableStateOf(profile.bio) }
    var avatarB64 by remember { mutableStateOf(profile.avatarBase64) }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) avatarB64 = uriToCompressedBase64(context, uri, maxDim = 400, quality = 80)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        title = { Text("ویرایش پروفایل", fontWeight = FontWeight.Bold, color = palette.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                TelegramAvatar(title = name, avatarBase64 = avatarB64, size = 76.dp, modifier = Modifier.clickable { avatarPicker.launch("image/*") })
                Text("برای تغییر عکس لمس کن", color = palette.accent, fontSize = 12.sp)
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("نام نمایشی") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("آیدی (username)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("بیوگرافی") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(palette.surfaceElevated).clickable { onOpenEmojiPicker() }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedEmojiView(emojiId = profile.statusEmojiId, size = 26.dp, fallback = "⭐", animate = true)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("تغییر ایموجی متحرک کنار اسم", color = palette.textPrimary, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(profile.copy(displayName = name.trim().ifBlank { "کاربر اسکیزوگرام" }, username = username.trim().ifBlank { "schizo" }, bio = bio.trim(), avatarBase64 = avatarB64)) },
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
            ) { Text("ذخیره", color = Color.White) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}
