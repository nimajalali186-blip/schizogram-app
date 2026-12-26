package com.schizogram.messenger.ui.components

import android.content.Context
import android.os.Build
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.airbnb.lottie.RenderMode
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.rememberLottieComposition
import com.schizogram.messenger.data.EmojiItem
import com.schizogram.messenger.data.EmojiRepository
import com.schizogram.messenger.data.IosEmoji
import com.schizogram.messenger.data.IosEmojiRepository
import com.schizogram.messenger.ui.LocalSchizoPalette
import com.schizogram.messenger.ui.TelegramAvatarGradients
import com.schizogram.messenger.ui.decodeBase64Bitmap

object SchizoCoil {
    @Volatile
    private var loader: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        loader?.let { return it }
        val built = ImageLoader.Builder(context.applicationContext)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .crossfade(false)
            .build()
        loader = built
        return built
    }
}

@Composable
fun IosEmojiView(
    iosEmoji: IosEmoji,
    size: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val imageLoader = remember(context) { SchizoCoil.get(context) }
    AsyncImage(
        model = ImageRequest.Builder(context)
            .data("file:///android_asset/ios_emojis/${iosEmoji.file}")
            .build(),
        imageLoader = imageLoader,
        contentDescription = iosEmoji.ch,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}

@Composable
fun AnimatedEmojiView(
    emojiId: String?,
    size: Dp = 24.dp,
    fallback: String = "⭐",
    animate: Boolean = true,
    roundedCorners: Dp = 0.dp,
    modifier: Modifier = Modifier
) {
    val item = remember(emojiId) { EmojiRepository.getById(emojiId) }
    val context = LocalContext.current
    val clipMod = if (roundedCorners > 0.dp) modifier.size(size).clip(RoundedCornerShape(roundedCorners)) else modifier.size(size)

    if (item == null) {
        if (fallback.isNotEmpty()) {
            val iosMatch = IosEmojiRepository.byChar[fallback]
            if (iosMatch != null) {
                IosEmojiView(iosEmoji = iosMatch, size = size, modifier = modifier)
            } else {
                Box(modifier = clipMod, contentAlignment = Alignment.Center) {
                    Text(text = fallback, fontSize = (size.value * 0.72f).sp)
                }
            }
        }
        return
    }

    if (item.kind == "tgs") {
        if (!animate) {
            val iosMatch = IosEmojiRepository.byChar[item.alt]
            if (iosMatch != null) {
                IosEmojiView(iosEmoji = iosMatch, size = size, modifier = modifier)
            } else {
                Box(modifier = clipMod, contentAlignment = Alignment.Center) {
                    Text(text = item.alt, fontSize = (size.value * 0.68f).sp)
                }
            }
            return
        }
        var jsonStr by remember(item.file) { mutableStateOf<String?>(null) }
        LaunchedEffect(item.file) {
            jsonStr = EmojiRepository.loadTgsJson(context, item.file)
        }
        val raw = jsonStr
        if (raw != null) {
            val compResult = rememberLottieComposition(
                spec = LottieCompositionSpec.JsonString(raw),
                onRetry = { _, _ -> false }
            )
            val comp = compResult.value
            if (comp != null) {
                LottieAnimation(
                    composition = comp,
                    iterations = LottieConstants.IterateForever,
                    renderMode = RenderMode.AUTOMATIC,
                    modifier = clipMod
                )
            } else {
                Box(modifier = clipMod, contentAlignment = Alignment.Center) {
                    Text(text = item.alt, fontSize = (size.value * 0.70f).sp)
                }
            }
        } else {
            Box(modifier = clipMod, contentAlignment = Alignment.Center) {
                Text(text = item.alt, fontSize = (size.value * 0.70f).sp)
            }
        }
    } else {
        val imageLoader = remember(context) { SchizoCoil.get(context) }
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data("file:///android_asset/emojis/${item.file}")
                .build(),
            imageLoader = imageLoader,
            contentDescription = item.alt,
            contentScale = ContentScale.Fit,
            modifier = clipMod
        )
    }
}

private val EMOJI_TOKEN_REGEX = Regex("""\[e:([0-9]+)\]""")

@Composable
fun RichEmojiText(
    text: String,
    color: Color,
    fontSize: TextUnit = 15.sp,
    lineHeight: TextUnit = 22.sp,
    maxLines: Int = Int.MAX_VALUE,
    modifier: Modifier = Modifier
) {
    val iosMap = IosEmojiRepository.byChar
    val hasCustom = remember(text) { EMOJI_TOKEN_REGEX.containsMatchIn(text) }
    val hasIos = remember(text, iosMap) { iosMap.isNotEmpty() && iosMap.keys.any { text.contains(it) } }

    if (!hasCustom && !hasIos) {
        Text(
            text = text,
            color = color,
            fontSize = fontSize,
            lineHeight = lineHeight,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
        return
    }

    val iconSp = (fontSize.value * 1.32f).sp
    val iconDp = (fontSize.value * 1.32f).dp
    val inlineContent = remember(text, fontSize, iosMap) {
        val map = mutableMapOf<String, InlineTextContent>()
        for (m in EMOJI_TOKEN_REGEX.findAll(text)) {
            val id = m.groupValues[1]
            val key = "em_$id"
            if (!map.containsKey(key)) {
                map[key] = InlineTextContent(
                    placeholder = Placeholder(iconSp, iconSp, PlaceholderVerticalAlign.TextCenter)
                ) {
                    AnimatedEmojiView(emojiId = id, size = iconDp, fallback = "✨", animate = true, roundedCorners = 4.dp)
                }
            }
        }
        for ((ch, ios) in iosMap) {
            if (text.contains(ch)) {
                val key = "ios_${ios.code}"
                if (!map.containsKey(key)) {
                    map[key] = InlineTextContent(
                        placeholder = Placeholder(iconSp, iconSp, PlaceholderVerticalAlign.TextCenter)
                    ) {
                        IosEmojiView(iosEmoji = ios, size = iconDp)
                    }
                }
            }
        }
        map
    }

    val annotated = remember(text, iosMap) {
        buildAnnotatedString {
            var i = 0
            while (i < text.length) {
                if (text.startsWith("[e:", i)) {
                    val m = EMOJI_TOKEN_REGEX.find(text, i)
                    if (m != null && m.range.first == i) {
                        appendInlineContent("em_${m.groupValues[1]}", "✨")
                        i = m.range.last + 1
                        continue
                    }
                }
                var matchedIos: IosEmoji? = null
                var matchLen = 0
                if (i + 2 <= text.length) {
                    val two = text.substring(i, i + 2)
                    val hit = iosMap[two]
                    if (hit != null) {
                        matchedIos = hit
                        matchLen = 2
                    }
                }
                if (matchedIos == null) {
                    val one = text.substring(i, i + 1)
                    val hit = iosMap[one]
                    if (hit != null) {
                        matchedIos = hit
                        matchLen = 1
                    }
                }
                if (matchedIos != null) {
                    appendInlineContent("ios_${matchedIos.code}", matchedIos.ch)
                    i += matchLen
                } else {
                    append(text[i])
                    i++
                }
            }
        }
    }

    Text(
        text = annotated,
        inlineContent = inlineContent,
        color = color,
        fontSize = fontSize,
        lineHeight = lineHeight,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier
    )
}

@Composable
fun AnimatedEmojiPicker(
    title: String = "ایموجی‌ها",
    onPick: (EmojiItem) -> Unit,
    onPickIos: ((String) -> Unit)? = null,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalSchizoPalette.current
    val packs = EmojiRepository.packs
    val iosList = IosEmojiRepository.list
    // Tab -1 = iPhone Emojis (default when available!), Tab 0..N = Premium Telegram Packs
    var selectedTab by remember { mutableIntStateOf(if (iosList.isNotEmpty() && onPickIos != null) -1 else 0) }
    var search by remember { mutableStateOf("") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(340.dp)
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(palette.surface)
    ) {
        Box(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            Box(modifier = Modifier.width(38.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(palette.divider))
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (selectedTab == -1) "ایموجی‌های اصلی آیفون" else packs.getOrNull(selectedTab)?.title ?: title,
                color = palette.textPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onClose, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Default.Close, contentDescription = "بستن", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }
        }

        // Pack strip: first pill = Apple iPhone emojis, then 25 Telegram Premium packs
        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (onPickIos != null && iosList.isNotEmpty()) {
                item {
                    val active = selectedTab == -1 && search.isBlank()
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) palette.accentSoft else palette.surfaceElevated)
                            .border(if (active) 1.5.dp else 0.dp, if (active) palette.accent else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable { search = ""; selectedTab = -1 },
                        contentAlignment = Alignment.Center
                    ) {
                        IosEmojiView(iosEmoji = iosList.first(), size = 26.dp)
                    }
                }
            }
            itemsIndexed(packs) { index, pack ->
                val active = index == selectedTab && search.isBlank()
                val first = pack.emojis.firstOrNull()
                val badge = first?.alt?.takeIf { it.isNotBlank() } ?: "⭐"
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) palette.accentSoft else palette.surfaceElevated)
                        .border(if (active) 1.5.dp else 0.dp, if (active) palette.accent else Color.Transparent, RoundedCornerShape(12.dp))
                        .clickable { search = ""; selectedTab = index },
                    contentAlignment = Alignment.Center
                ) {
                    if (first != null && first.kind != "tgs") {
                        AnimatedEmojiView(emojiId = first.id, size = 26.dp, fallback = badge, animate = false, roundedCorners = 6.dp)
                    } else {
                        val iosMatch = IosEmojiRepository.byChar[badge]
                        if (iosMatch != null) IosEmojiView(iosEmoji = iosMatch, size = 24.dp)
                        else Text(text = badge, fontSize = 18.sp)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("جستجو در ایموجی‌ها...", fontSize = 12.sp, color = palette.textSecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = palette.textSecondary, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = palette.surfaceElevated,
                unfocusedContainerColor = palette.surfaceElevated,
                focusedBorderColor = palette.accent,
                unfocusedBorderColor = Color.Transparent,
                focusedTextColor = palette.textPrimary,
                unfocusedTextColor = palette.textPrimary
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).height(46.dp)
        )

        Spacer(modifier = Modifier.height(6.dp))

        if (selectedTab == -1 && search.isBlank() && onPickIos != null) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                contentPadding = PaddingValues(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(iosList, key = { it.code }) { ios ->
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onPickIos(ios.ch) },
                        contentAlignment = Alignment.Center
                    ) {
                        IosEmojiView(iosEmoji = ios, size = 32.dp)
                    }
                }
            }
        } else {
            val displayed = remember(packs, selectedTab, search) {
                if (search.isNotBlank()) {
                    val q = search.trim().lowercase()
                    packs.flatMap { p ->
                        if (p.title.lowercase().contains(q) || p.shortName.lowercase().contains(q)) p.emojis
                        else p.emojis.filter { it.alt.contains(q) }
                    }.take(90)
                } else {
                    packs.getOrNull(selectedTab)?.emojis ?: emptyList()
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                contentPadding = PaddingValues(10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayed, key = { it.id }) { item ->
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.surfaceElevated)
                            .clickable { onPick(item) },
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedEmojiView(emojiId = item.id, size = 34.dp, fallback = item.alt, animate = false, roundedCorners = 8.dp)
                    }
                }
            }
        }
    }
}

@Composable
fun TelegramAvatar(
    title: String,
    avatarBase64: String = "",
    colorIndex: Int = 0,
    size: Dp = 54.dp,
    isSaved: Boolean = false,
    isOnline: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalSchizoPalette.current
    val bmp = remember(avatarBase64) { decodeBase64Bitmap(avatarBase64) }
    val grad = TelegramAvatarGradients[colorIndex.mod(TelegramAvatarGradients.size)]

    Box(modifier = modifier.size(size)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .background(Brush.linearGradient(grad)),
            contentAlignment = Alignment.Center
        ) {
            if (isSaved) {
                Icon(Icons.Default.Bookmark, contentDescription = "ذخیره‌شده", tint = Color.White, modifier = Modifier.size(size * 0.48f))
            } else if (bmp != null) {
                Image(bitmap = bmp, contentDescription = title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                val letter = title.trim().firstOrNull()?.uppercase() ?: "S"
                Text(text = letter, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.38f).sp)
            }
        }
        if (isOnline && !isSaved) {
            Box(
                modifier = Modifier
                    .size(size * 0.27f)
                    .align(Alignment.BottomStart)
                    .clip(CircleShape)
                    .background(palette.background)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(palette.onlineDot)
            )
        }
    }
}
