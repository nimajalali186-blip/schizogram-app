package com.schizogram.messenger.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.schizogram.messenger.data.ChatKind
import com.schizogram.messenger.data.ChatMessage
import com.schizogram.messenger.data.ChatSummary
import com.schizogram.messenger.data.EmojiRepository
import com.schizogram.messenger.data.IosEmojiRepository
import com.schizogram.messenger.data.MessageType
import com.schizogram.messenger.media.VoiceRecorderPlayer
import com.schizogram.messenger.ui.LocalSchizoPalette
import com.schizogram.messenger.ui.components.AnimatedEmojiPicker
import com.schizogram.messenger.ui.components.AnimatedEmojiView
import com.schizogram.messenger.ui.components.IosEmojiView
import com.schizogram.messenger.ui.components.RichEmojiText
import com.schizogram.messenger.ui.components.TelegramAvatar
import com.schizogram.messenger.ui.decodeBase64Bitmap
import com.schizogram.messenger.ui.formatTimeShort
import com.schizogram.messenger.ui.uriToCompressedBase64
import kotlinx.coroutines.delay

@Composable
fun ChatScreen(
    chat: ChatSummary,
    messages: List<ChatMessage>,
    typingText: String,
    voiceEngine: VoiceRecorderPlayer,
    onBack: () -> Unit,
    onSendText: (text: String, replyTo: ChatMessage?) -> Unit,
    onSendBigEmoji: (emojiId: String, alt: String, replyTo: ChatMessage?) -> Unit,
    onSendPhoto: (imageBase64: String, caption: String, replyTo: ChatMessage?) -> Unit,
    onSendVoice: (audioBase64: String, durationSec: Int, replyTo: ChatMessage?) -> Unit,
    onEditMessage: (msgId: String, newText: String) -> Unit,
    onDeleteMessage: (msgId: String) -> Unit,
    onPinMessage: (msg: ChatMessage) -> Unit,
    onReactMessage: (msgId: String, emojiId: String, fallback: String) -> Unit,
    onTyping: () -> Unit,
    onClearChat: () -> Unit,
    onToggleMute: () -> Unit,
    onSetSecretTimer: (Int) -> Unit
) {
    val palette = LocalSchizoPalette.current
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var showEmojiPicker by remember { mutableStateOf(false) }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var editTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var actionMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var fullScreenImageB64 by remember { mutableStateOf<String?>(null) }
    var showTopMenu by remember { mutableStateOf(false) }
    var playingMsgId by remember { mutableStateOf<String?>(null) }
    var isRecording by remember { mutableStateOf(false) }
    var recordSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordSeconds = 0
            while (isRecording) {
                delay(1000)
                recordSeconds++
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val b64 = uriToCompressedBase64(context, uri, maxDim = 960, quality = 78)
            if (b64.isNotBlank()) {
                onSendPhoto(b64, inputText.trim(), replyTarget)
                inputText = ""
                replyTarget = null
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && voiceEngine.startRecording()) isRecording = true
    }

    val pinnedMsg = remember(messages, chat.pinnedMessageId) {
        messages.firstOrNull { it.id == chat.pinnedMessageId || it.isPinned }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.chatWallpaper)
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Soft Telegram Doodle-style wallpaper dots
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 52.dp.toPx()
            val dot = palette.chatPatternDot
            var y = step / 2f
            var row = 0
            while (y < size.height) {
                var x = if (row % 2 == 0) step / 2f else step
                while (x < size.width) {
                    drawCircle(color = dot, radius = 2.dp.toPx(), center = Offset(x, y))
                    x += step
                }
                y += step
                row++
            }
        }

        Column(modifier = Modifier.fillMaxSize()) {
            // Messages List behind floating header
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(top = if (pinnedMsg != null) 128.dp else 78.dp, bottom = 10.dp, start = 10.dp, end = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(messages, key = { it.id }) { msg ->
                        Telegram2026Bubble(
                            msg = msg,
                            showSender = chat.kind == ChatKind.GROUP && !msg.isOutgoing,
                            isPlayingVoice = playingMsgId == msg.id,
                            onBubbleClick = { actionMessage = msg },
                            onImageClick = { fullScreenImageB64 = msg.mediaBase64 },
                            onToggleVoice = {
                                val started = voiceEngine.togglePlay(msg.id, msg.mediaBase64) { playingMsgId = null }
                                playingMsgId = if (started) msg.id else null
                            },
                            onReactionClick = { r -> onReactMessage(msg.id, r.emojiId, r.fallback) }
                        )
                    }
                }

                // Real Telegram 2026 Floating Pill Header + Pinned Message Card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Circular Back button
                        Surface(
                            shape = CircleShape,
                            color = palette.glassSurface,
                            shadowElevation = 3.dp,
                            modifier = Modifier.size(44.dp)
                        ) {
                            IconButton(onClick = { voiceEngine.stopPlayback(); onBack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "بازگشت", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                            }
                        }

                        // Center floating pill with avatar + name + status
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = palette.glassSurface,
                            shadowElevation = 3.dp,
                            modifier = Modifier.weight(1f).height(46.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TelegramAvatar(
                                    title = chat.title,
                                    avatarBase64 = chat.avatarBase64,
                                    colorIndex = chat.avatarColorIndex,
                                    size = 34.dp,
                                    isSaved = chat.kind == ChatKind.SAVED,
                                    isOnline = chat.isOnline
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = chat.title,
                                            color = palette.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (chat.customEmojiId.isNotBlank()) {
                                            Spacer(modifier = Modifier.width(4.dp))
                                            AnimatedEmojiView(emojiId = chat.customEmojiId, size = 16.dp, fallback = "", animate = true)
                                        }
                                    }
                                    val sub = when {
                                        typingText.isNotBlank() -> typingText
                                        chat.kind == ChatKind.GROUP -> "${chat.memberCount} عضو"
                                        chat.kind == ChatKind.CHANNEL -> "${chat.memberCount} مشترک"
                                        chat.isOnline -> "آنلاین"
                                        else -> chat.lastSeenText.ifBlank { "آخرین بازدید اخیراً" }
                                    }
                                    Text(
                                        text = sub,
                                        color = if (typingText.isNotBlank() || chat.isOnline) palette.accent else palette.textSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Circular 3-dot Menu button
                        Box {
                            Surface(
                                shape = CircleShape,
                                color = palette.glassSurface,
                                shadowElevation = 3.dp,
                                modifier = Modifier.size(44.dp)
                            ) {
                                IconButton(onClick = { showTopMenu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "منو", tint = palette.textPrimary, modifier = Modifier.size(22.dp))
                                }
                            }
                            DropdownMenu(expanded = showTopMenu, onDismissRequest = { showTopMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(if (chat.isMuted) "وصل کردن صدا" else "بی‌صدا کردن") },
                                    onClick = { showTopMenu = false; onToggleMute() }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (chat.secretTimerSec == 0) "تایمر حذف خودکار (۳۰ ثانیه)" else "خاموش کردن تایمر") },
                                    onClick = { showTopMenu = false; onSetSecretTimer(if (chat.secretTimerSec == 0) 30 else 0) }
                                )
                                DropdownMenuItem(
                                    text = { Text("پاک کردن تاریخچه چت", color = palette.danger) },
                                    onClick = { showTopMenu = false; onClearChat() }
                                )
                            }
                        }
                    }

                    // Floating Pinned Message Pill Card
                    if (pinnedMsg != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = palette.glassSurface,
                            shadowElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.width(3.dp).height(26.dp).clip(RoundedCornerShape(2.dp)).background(palette.accent))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("پیام سنجاق‌شده", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                    Text(
                                        text = pinnedMsg.text.ifBlank { "رسانه / ویس" },
                                        color = palette.textSecondary,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Default.PushPin, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }

            // Reply / Edit Strip
            val activeReply = replyTarget
            val activeEdit = editTarget
            if (activeReply != null || activeEdit != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = palette.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (activeEdit != null) Icons.Default.Edit else Icons.AutoMirrored.Filled.Reply,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (activeEdit != null) "ویرایش پیام" else "پاسخ به ${activeReply?.senderName}", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text((activeEdit?.text ?: activeReply?.text ?: "رسانه").take(60), color = palette.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        IconButton(onClick = { replyTarget = null; editTarget = null; inputText = "" }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, contentDescription = "لغو", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            // Floating White Pill Composer (exact Telegram 2026 look!)
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = palette.glassSurface,
                    shadowElevation = 3.dp,
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { showEmojiPicker = !showEmojiPicker }) {
                            Icon(Icons.Default.EmojiEmotions, contentDescription = "ایموجی", tint = if (showEmojiPicker) palette.accent else palette.textSecondary)
                        }
                        if (isRecording) {
                            Row(modifier = Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(palette.danger))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("در حال ضبط... 0:${recordSeconds.toString().padStart(2, '0')}", color = palette.danger, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                Text("لغو", color = palette.textSecondary, fontSize = 12.sp, modifier = Modifier.clickable { voiceEngine.stopRecording(cancel = true); isRecording = false })
                            }
                        } else {
                            TextField(
                                value = inputText,
                                onValueChange = { inputText = it; if (it.isNotEmpty()) onTyping() },
                                placeholder = { Text("پیام", color = palette.textSecondary, fontSize = 15.sp) },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent,
                                    focusedTextColor = palette.textPrimary,
                                    unfocusedTextColor = palette.textPrimary
                                ),
                                maxLines = 4,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (!isRecording) {
                            IconButton(onClick = { photoPicker.launch("image/*") }) {
                                Icon(Icons.Default.AttachFile, contentDescription = "عکس", tint = palette.textSecondary)
                            }
                        }
                    }
                }

                // Circular Telegram Blue Send / Mic Button
                Surface(
                    shape = CircleShape,
                    color = if (isRecording) palette.danger else palette.accent,
                    shadowElevation = 3.dp,
                    modifier = Modifier.size(48.dp).clickable {
                        if (inputText.isNotBlank() && !isRecording) {
                            val txt = inputText.trim()
                            val ed = editTarget
                            if (ed != null) { onEditMessage(ed.id, txt); editTarget = null }
                            else { onSendText(txt, replyTarget); replyTarget = null }
                            inputText = ""
                        } else if (isRecording) {
                            val rec = voiceEngine.stopRecording(cancel = false)
                            isRecording = false
                            if (rec != null) { onSendVoice(rec.first, rec.second, replyTarget); replyTarget = null }
                        } else {
                            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (ok) { if (voiceEngine.startRecording()) isRecording = true }
                            else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when {
                                isRecording -> Icons.Default.Stop
                                inputText.isNotBlank() -> Icons.AutoMirrored.Filled.Send
                                else -> Icons.Default.Mic
                            },
                            contentDescription = "ارسال",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            if (showEmojiPicker) {
                AnimatedEmojiPicker(
                    onPick = { item ->
                        if (inputText.isBlank() && editTarget == null) {
                            onSendBigEmoji(item.id, item.alt, replyTarget)
                            replyTarget = null
                        } else {
                            inputText += "[e:${item.id}]"
                        }
                    },
                    onPickIos = { ch -> inputText += ch },
                    onClose = { showEmojiPicker = false }
                )
            }
        }
    }

    // Message Action + iPhone Reactions Dialog
    val sel = actionMessage
    if (sel != null) {
        val quickIos = listOf("❤️", "👍", "🔥", "😂", "😍", "🙏")
        AlertDialog(
            onDismissRequest = { actionMessage = null },
            containerColor = palette.surface,
            title = {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(quickIos) { ch ->
                        val ios = IosEmojiRepository.byChar[ch]
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.surfaceElevated)
                                .clickable {
                                    onReactMessage(sel.id, "", ch)
                                    actionMessage = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (ios != null) IosEmojiView(iosEmoji = ios, size = 26.dp)
                            else Text(text = ch, fontSize = 20.sp)
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ActionRow(Icons.AutoMirrored.Filled.Reply, "پاسخ (Reply)", palette.textPrimary) { replyTarget = sel; editTarget = null; actionMessage = null }
                    if (sel.text.isNotBlank()) {
                        ActionRow(Icons.Default.ContentCopy, "کپی متن", palette.textPrimary) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("SchizoGram", sel.text))
                            actionMessage = null
                        }
                    }
                    if (sel.isOutgoing && sel.type == MessageType.TEXT) {
                        ActionRow(Icons.Default.Edit, "ویرایش پیام", palette.textPrimary) { editTarget = sel; replyTarget = null; inputText = sel.text; actionMessage = null }
                    }
                    ActionRow(Icons.Default.PushPin, "سنجاق کردن (Pin)", palette.textPrimary) { onPinMessage(sel); actionMessage = null }
                    ActionRow(Icons.Default.Delete, "حذف پیام", palette.danger) { onDeleteMessage(sel.id); actionMessage = null }
                }
            },
            confirmButton = { TextButton(onClick = { actionMessage = null }) { Text("بستن") } }
        )
    }

    val imgB64 = fullScreenImageB64
    if (imgB64 != null) {
        val bmp = remember(imgB64) { decodeBase64Bitmap(imgB64) }
        Dialog(onDismissRequest = { fullScreenImageB64 = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black).clickable { fullScreenImageB64 = null }, contentAlignment = Alignment.Center) {
                if (bmp != null) Image(bitmap = bmp, contentDescription = "عکس", contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                IconButton(onClick = { fullScreenImageB64 = null }, modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "بستن", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, color = color, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun Telegram2026Bubble(
    msg: ChatMessage,
    showSender: Boolean,
    isPlayingVoice: Boolean,
    onBubbleClick: () -> Unit,
    onImageClick: () -> Unit,
    onToggleVoice: () -> Unit,
    onReactionClick: (com.schizogram.messenger.data.Reaction) -> Unit
) {
    val palette = LocalSchizoPalette.current
    val shape = if (msg.isOutgoing) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp)
    } else {
        RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp)
    }
    val align = if (msg.isOutgoing) Alignment.End else Alignment.Start
    val textColor = if (msg.isOutgoing) palette.outgoingText else palette.textPrimary
    val metaColor = if (msg.isOutgoing) palette.outgoingMeta else palette.textSecondary

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
        if (msg.type == MessageType.EMOJI_BIG) {
            Column(horizontalAlignment = align, modifier = Modifier.clickable(onClick = onBubbleClick).padding(horizontal = 4.dp, vertical = 2.dp)) {
                AnimatedEmojiView(emojiId = msg.text, size = 96.dp, fallback = "✨", animate = true, roundedCorners = 16.dp)
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.38f)).padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(formatTimeShort(msg.timestamp), color = Color.White, fontSize = 10.sp)
                    if (msg.isOutgoing) {
                        Spacer(modifier = Modifier.width(3.dp))
                        Icon(if (msg.status >= 2) Icons.Default.DoneAll else Icons.Default.Done, contentDescription = null, tint = Color.White, modifier = Modifier.size(13.dp))
                    }
                }
            }
        } else {
            Surface(
                shape = shape,
                color = if (msg.isOutgoing) palette.outgoingBubble else palette.incomingBubble,
                shadowElevation = 1.dp,
                modifier = Modifier.widthIn(min = 96.dp, max = 300.dp).clickable(onClick = onBubbleClick)
            ) {
                Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)) {
                    if (showSender) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(msg.senderName, color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            if (msg.senderEmojiId.isNotBlank()) {
                                Spacer(modifier = Modifier.width(4.dp))
                                AnimatedEmojiView(emojiId = msg.senderEmojiId, size = 16.dp, fallback = "", animate = true)
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    if (msg.replyToSnippet.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(palette.accent.copy(alpha = 0.12f)).padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.width(3.dp).height(24.dp).clip(RoundedCornerShape(2.dp)).background(palette.accent))
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(msg.replyToSender, color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text(msg.replyToSnippet, color = palette.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                    }

                    when (msg.type) {
                        MessageType.IMAGE -> {
                            val bmp = remember(msg.mediaBase64) { decodeBase64Bitmap(msg.mediaBase64) }
                            if (bmp != null) {
                                Image(bitmap = bmp, contentDescription = "عکس", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onImageClick))
                            }
                            if (msg.text.isNotBlank()) {
                                Spacer(modifier = Modifier.height(5.dp))
                                RichEmojiText(text = msg.text, color = textColor, fontSize = 14.5.sp)
                            }
                        }
                        MessageType.VOICE -> {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                                Box(
                                    modifier = Modifier.size(40.dp).clip(CircleShape).background(palette.accent).clickable(onClick = onToggleVoice),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(if (isPlayingVoice) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = "ویس", tint = Color.White)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.5.dp), verticalAlignment = Alignment.CenterVertically) {
                                        val bars = listOf(8, 16, 12, 22, 16, 24, 14, 20, 10, 18, 14, 10)
                                        bars.forEachIndexed { idx, h ->
                                            val c = if (idx < 5 || isPlayingVoice) palette.accent else palette.accent.copy(alpha = 0.35f)
                                            Box(modifier = Modifier.width(2.6.dp).height(h.dp).clip(RoundedCornerShape(2.dp)).background(c))
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text("0:${msg.voiceDurationSec.toString().padStart(2, '0')}", color = metaColor, fontSize = 11.sp)
                                }
                            }
                        }
                        else -> RichEmojiText(text = msg.text, color = textColor, fontSize = 15.sp, lineHeight = 22.sp)
                    }

                    Spacer(modifier = Modifier.height(2.dp))
                    Row(modifier = Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                        if (msg.isEdited) Text("ویرایش‌شده ", color = metaColor, fontSize = 10.sp)
                        Text(formatTimeShort(msg.timestamp), color = metaColor, fontSize = 10.5.sp)
                        if (msg.isOutgoing) {
                            Spacer(modifier = Modifier.width(3.dp))
                            Icon(if (msg.status >= 2) Icons.Default.DoneAll else Icons.Default.Done, contentDescription = null, tint = palette.checkColor, modifier = Modifier.size(14.dp))
                        }
                    }
                }
            }
        }

        if (msg.reactions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(3.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                msg.reactions.forEach { r ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (r.meReacted) palette.accent.copy(alpha = 0.2f) else palette.surface)
                            .border(0.6.dp, if (r.meReacted) palette.accent else palette.divider, RoundedCornerShape(12.dp))
                            .clickable { onReactionClick(r) }
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        AnimatedEmojiView(emojiId = r.emojiId, size = 16.dp, fallback = r.fallback, animate = true)
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("${r.count}", color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
