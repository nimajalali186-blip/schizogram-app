package com.schizogram.messenger.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.schizogram.messenger.data.StoryItem
import com.schizogram.messenger.data.UserProfile
import com.schizogram.messenger.ui.LocalSchizoPalette
import com.schizogram.messenger.ui.StoryBgGradients
import com.schizogram.messenger.ui.components.AnimatedEmojiPicker
import com.schizogram.messenger.ui.components.AnimatedEmojiView
import com.schizogram.messenger.ui.components.TelegramAvatar
import com.schizogram.messenger.ui.decodeBase64Bitmap
import com.schizogram.messenger.ui.formatTimeShort
import com.schizogram.messenger.ui.uriToCompressedBase64
import kotlinx.coroutines.delay

@Composable
fun StoriesStrip(
    profile: UserProfile,
    stories: List<StoryItem>,
    onAddStoryClick: () -> Unit,
    onStoryClick: (Int) -> Unit
) {
    val palette = LocalSchizoPalette.current
    val neonRing = Brush.sweepGradient(
        listOf(Color(0xFF22D3EE), Color(0xFF6366F1), Color(0xFFA855F7), Color(0xFF22D3EE))
    )

    LazyRow(
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
    ) {
        item {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clickable { onAddStoryClick() }
            ) {
                Box(modifier = Modifier.size(64.dp)) {
                    TelegramAvatar(
                        title = profile.displayName,
                        avatarBase64 = profile.avatarBase64,
                        colorIndex = 0,
                        size = 58.dp,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .align(Alignment.BottomStart)
                            .clip(CircleShape)
                            .background(palette.background)
                            .padding(2.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(palette.accent, palette.accentSecondary))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "استوری جدید", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = "استوری من",
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        itemsIndexed(stories) { index, story ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(68.dp)
                    .clickable { onStoryClick(index) }
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .border(
                            width = 2.4.dp,
                            brush = if (!story.viewed) neonRing else Brush.linearGradient(listOf(palette.unreadMuted, palette.unreadMuted)),
                            shape = CircleShape
                        )
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    TelegramAvatar(
                        title = story.authorName,
                        avatarBase64 = story.imageBase64,
                        colorIndex = story.authorColorIndex,
                        size = 52.dp
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                    Text(
                        text = story.authorName,
                        color = palette.textPrimary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (story.authorEmojiId.isNotBlank()) {
                        Spacer(modifier = Modifier.width(2.dp))
                        AnimatedEmojiView(emojiId = story.authorEmojiId, size = 13.dp, fallback = "", animate = false)
                    }
                }
            }
        }
    }
}

@Composable
fun StoryViewerDialog(
    stories: List<StoryItem>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    onMarkViewed: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onReplyToStory: (StoryItem, String) -> Unit
) {
    if (stories.isEmpty()) {
        onDismiss()
        return
    }
    var currentIdx by remember { mutableIntStateOf(initialIndex.coerceIn(0, stories.lastIndex)) }
    val story = stories[currentIdx]
    var replyText by remember { mutableStateOf("") }
    var progressTrigger by remember(currentIdx) { mutableStateOf(false) }

    LaunchedEffect(currentIdx) {
        onMarkViewed(story.id)
        progressTrigger = false
        delay(50)
        progressTrigger = true
        delay(6500)
        if (replyText.isBlank()) {
            if (currentIdx < stories.lastIndex) {
                currentIdx++
            } else {
                onDismiss()
            }
        }
    }

    val progress by animateFloatAsState(
        targetValue = if (progressTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = 6500, easing = LinearEasing),
        label = "storyProgress"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val grad = StoryBgGradients[story.bgGradientIndex.mod(StoryBgGradients.size)]
        val bmp = remember(story.imageBase64) { decodeBase64Bitmap(story.imageBase64) }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(grad))
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = "استوری",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0x88000000), Color.Transparent, Color.Transparent, Color(0xBB000000))
                            )
                        )
                )
            }

            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().clickable {
                        if (currentIdx < stories.lastIndex) currentIdx++ else onDismiss()
                    }
                )
                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight().clickable {
                        if (currentIdx > 0) currentIdx--
                    }
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(top = 14.dp, start = 12.dp, end = 12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    stories.forEachIndexed { idx, _ ->
                        val frac = when {
                            idx < currentIdx -> 1f
                            idx == currentIdx -> progress
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.28f))
                        ) {
                            Box(modifier = Modifier.fillMaxHeight().fillMaxWidth(frac).background(Color.White))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    TelegramAvatar(title = story.authorName, colorIndex = story.authorColorIndex, size = 38.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(story.authorName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            if (story.authorEmojiId.isNotBlank()) {
                                Spacer(modifier = Modifier.width(4.dp))
                                AnimatedEmojiView(emojiId = story.authorEmojiId, size = 18.dp, fallback = "", animate = true)
                            }
                        }
                        Text(formatTimeShort(story.timestamp), color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "بستن", tint = Color.White)
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
            ) {
                if (story.stickerEmojiId.isNotBlank()) {
                    AnimatedEmojiView(emojiId = story.stickerEmojiId, size = 96.dp, fallback = "🔥", animate = true)
                    Spacer(modifier = Modifier.height(14.dp))
                }
                if (story.caption.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.Black.copy(alpha = if (bmp != null) 0.56f else 0.24f))
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = story.caption,
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            lineHeight = 28.sp
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.45f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("${story.viewCount}", color = Color.White, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    placeholder = { Text("پاسخ به استوری...", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Black.copy(alpha = 0.45f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.45f),
                        focusedBorderColor = Color.White.copy(alpha = 0.6f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.weight(1f).height(48.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                if (replyText.isNotBlank()) {
                    IconButton(onClick = {
                        onReplyToStory(story, replyText.trim())
                        replyText = ""
                        onDismiss()
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "ارسال", tint = Color(0xFF22D3EE))
                    }
                } else {
                    IconButton(onClick = { onToggleLike(story.id) }) {
                        Icon(
                            imageVector = if (story.liked) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = "لایک",
                            tint = if (story.liked) Color(0xFFFF4D6D) else Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun StoryComposerDialog(
    onDismiss: () -> Unit,
    onPublish: (imageBase64: String, bgGradientIndex: Int, caption: String, stickerEmojiId: String) -> Unit
) {
    val context = LocalContext.current
    var imageB64 by remember { mutableStateOf("") }
    var bgIdx by remember { mutableIntStateOf(0) }
    var caption by remember { mutableStateOf("") }
    var stickerEmojiId by remember { mutableStateOf("") }
    var showEmojiPicker by remember { mutableStateOf(false) }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            imageB64 = uriToCompressedBase64(context, uri, maxDim = 1080, quality = 80)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val grad = StoryBgGradients[bgIdx.mod(StoryBgGradients.size)]
        val bmp = remember(imageB64) { decodeBase64Bitmap(imageB64) }

        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(grad))) {
            if (bmp != null) {
                Image(bitmap = bmp, contentDescription = "پیش‌نمایش", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = "بستن", tint = Color.White) }
                Text("ساخت استوری جدید", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                IconButton(onClick = { galleryLauncher.launch("image/*") }) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = "انتخاب عکس", tint = Color.White)
                }
                IconButton(onClick = { showEmojiPicker = !showEmojiPicker }) {
                    Icon(Icons.Default.EmojiEmotions, contentDescription = "استیکر", tint = Color(0xFFFBBF24))
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
            ) {
                if (stickerEmojiId.isNotBlank()) {
                    AnimatedEmojiView(emojiId = stickerEmojiId, size = 88.dp, fallback = "✨", animate = true)
                    Spacer(modifier = Modifier.height(10.dp))
                }
                if (bmp == null) {
                    Button(
                        onClick = { galleryLauncher.launch("image/*") },
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Black.copy(alpha = 0.45f)),
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("انتخاب عکس از گالری", color = Color.White)
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it },
                    placeholder = { Text("کپشن استوری بنویس...", color = Color.White.copy(alpha = 0.75f)) },
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Black.copy(alpha = 0.4f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.35f),
                        focusedBorderColor = Color.White.copy(alpha = 0.7f),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Column(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter)) {
                if (showEmojiPicker) {
                    AnimatedEmojiPicker(
                        title = "انتخاب ایموجی متحرک برای استوری",
                        onPick = {
                            stickerEmojiId = it.id
                            showEmojiPicker = false
                        },
                        onClose = { showEmojiPicker = false }
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.48f))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                            StoryBgGradients.forEachIndexed { idx, colors ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(colors))
                                        .border(if (bgIdx == idx && bmp == null) 2.5.dp else 1.dp, Color.White, CircleShape)
                                        .clickable {
                                            imageB64 = ""
                                            bgIdx = idx
                                        }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (imageB64.isNotBlank() || caption.isNotBlank() || stickerEmojiId.isNotBlank()) {
                                    onPublish(imageB64, bgIdx, caption.trim(), stickerEmojiId)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
                            shape = RoundedCornerShape(22.dp)
                        ) {
                            Text("انتشار استوری", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
