package com.schizogram.messenger.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.schizogram.messenger.R
import com.schizogram.messenger.data.ThemeMode
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SchizoPalette(
    val isDark: Boolean,
    val topBar: Color,
    val topBarContent: Color,
    val background: Color,
    val settingsBg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val chatWallpaper: Color,
    val chatPatternDot: Color,
    val outgoingBubble: Color,
    val outgoingBubbleEnd: Color,
    val outgoingText: Color,
    val outgoingMeta: Color,
    val incomingBubble: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accent: Color,
    val accentSecondary: Color,
    val accentSoft: Color,
    val divider: Color,
    val unreadBadge: Color,
    val unreadMuted: Color,
    val checkColor: Color,
    val onlineDot: Color,
    val danger: Color
)

// Pixel-faithful to real Telegram 2026 Light (user's own screenshots)
val Telegram2026LightPalette = SchizoPalette(
    isDark = false,
    topBar = Color(0xFFFFFFFF),
    topBarContent = Color(0xFF1A1D21),
    background = Color(0xFFFFFFFF),
    settingsBg = Color(0xFFF1F2F6),
    surface = Color(0xFFFFFFFF),
    surfaceElevated = Color(0xFFF1F3F6),
    glassSurface = Color(0xF0FFFFFF),
    glassBorder = Color(0x18000000),
    chatWallpaper = Color(0xFFD5E3D0),
    chatPatternDot = Color(0x1A517DA2),
    outgoingBubble = Color(0xFFEFFDDE),
    outgoingBubbleEnd = Color(0xFFEFFDDE),
    outgoingText = Color(0xFF111827),
    outgoingMeta = Color(0xFF5D9959),
    incomingBubble = Color(0xFFFFFFFF),
    textPrimary = Color(0xFF111418),
    textSecondary = Color(0xFF7B8591),
    accent = Color(0xFF2AABEE),
    accentSecondary = Color(0xFF229ED9),
    accentSoft = Color(0x1F2AABEE),
    divider = Color(0xFFE9ECEF),
    unreadBadge = Color(0xFF2AABEE),
    unreadMuted = Color(0xFFC5CCD3),
    checkColor = Color(0xFF4FAE4E),
    onlineDot = Color(0xFF39C65B),
    danger = Color(0xFFE53935)
)

val Telegram2026DarkPalette = SchizoPalette(
    isDark = true,
    topBar = Color(0xFF17212B),
    topBarContent = Color(0xFFF5F8FC),
    background = Color(0xFF17212B),
    settingsBg = Color(0xFF0E1621),
    surface = Color(0xFF17212B),
    surfaceElevated = Color(0xFF202B36),
    glassSurface = Color(0xEB1B2632),
    glassBorder = Color(0x20FFFFFF),
    chatWallpaper = Color(0xFF0E1621),
    chatPatternDot = Color(0x2238BDF8),
    outgoingBubble = Color(0xFF2B5278),
    outgoingBubbleEnd = Color(0xFF2B5278),
    outgoingText = Color(0xFFF5F8FC),
    outgoingMeta = Color(0xFF8FB8E0),
    incomingBubble = Color(0xFF182533),
    textPrimary = Color(0xFFF5F8FC),
    textSecondary = Color(0xFF7F91A4),
    accent = Color(0xFF52A8E8),
    accentSecondary = Color(0xFF3B82F6),
    accentSoft = Color(0x2652A8E8),
    divider = Color(0xFF101923),
    unreadBadge = Color(0xFF52A8E8),
    unreadMuted = Color(0xFF3E5062),
    checkColor = Color(0xFF6AB3F3),
    onlineDot = Color(0xFF4ADE80),
    danger = Color(0xFFEF5350)
)

val Telegram2026AmoledPalette = SchizoPalette(
    isDark = true,
    topBar = Color(0xFF000000),
    topBarContent = Color(0xFFFFFFFF),
    background = Color(0xFF000000),
    settingsBg = Color(0xFF000000),
    surface = Color(0xFF0F141B),
    surfaceElevated = Color(0xFF181F29),
    glassSurface = Color(0xEB11161E),
    glassBorder = Color(0x22FFFFFF),
    chatWallpaper = Color(0xFF000000),
    chatPatternDot = Color(0x1E38BDF8),
    outgoingBubble = Color(0xFF1E3A5F),
    outgoingBubbleEnd = Color(0xFF1E3A5F),
    outgoingText = Color(0xFFFFFFFF),
    outgoingMeta = Color(0xFF93C5FD),
    incomingBubble = Color(0xFF141B24),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF8B98A8),
    accent = Color(0xFF38BDF8),
    accentSecondary = Color(0xFF0EA5E9),
    accentSoft = Color(0x2638BDF8),
    divider = Color(0xFF1A222C),
    unreadBadge = Color(0xFF38BDF8),
    unreadMuted = Color(0xFF334155),
    checkColor = Color(0xFF38BDF8),
    onlineDot = Color(0xFF22C55E),
    danger = Color(0xFFF87171)
)

val LocalSchizoPalette = staticCompositionLocalOf { Telegram2026LightPalette }

val VazirFontFamily = FontFamily(
    Font(R.font.vazir_regular, FontWeight.Normal),
    Font(R.font.vazir_regular, FontWeight.Medium),
    Font(R.font.vazir_bold, FontWeight.SemiBold),
    Font(R.font.vazir_bold, FontWeight.Bold)
)

val TelegramAvatarGradients: List<List<Color>> = listOf(
    listOf(Color(0xFF4CA5E8), Color(0xFF2A8AD6)),
    listOf(Color(0xFFF16F6F), Color(0xFFE14E4E)),
    listOf(Color(0xFF65C466), Color(0xFF3BA64C)),
    listOf(Color(0xFFA076F9), Color(0xFF7B4FE0)),
    listOf(Color(0xFFF5B041), Color(0xFFE68A00)),
    listOf(Color(0xFF40C4B4), Color(0xFF1E9E90)),
    listOf(Color(0xFFEC70A8), Color(0xFFD64585))
)

val StoryBgGradients: List<List<Color>> = listOf(
    listOf(Color(0xFF0F172A), Color(0xFF1D4ED8), Color(0xFF38BDF8)),
    listOf(Color(0xFF4C1D95), Color(0xFF9333EA), Color(0xFFEC4899)),
    listOf(Color(0xFF064E3B), Color(0xFF059669), Color(0xFF34D399)),
    listOf(Color(0xFF7C2D12), Color(0xFFEA580C), Color(0xFFFBBF24)),
    listOf(Color(0xFF111827), Color(0xFF374151), Color(0xFF6B7280)),
    listOf(Color(0xFF881337), Color(0xFFE11D48), Color(0xFFFB7185))
)

@Composable
fun SchizoTheme(themeMode: ThemeMode, content: @Composable () -> Unit) {
    val palette = when (themeMode) {
        ThemeMode.LIGHT -> Telegram2026LightPalette
        ThemeMode.DARK -> Telegram2026DarkPalette
        ThemeMode.AMOLED -> Telegram2026AmoledPalette
    }
    val colorScheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            background = palette.background,
            surface = palette.surface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            background = palette.background,
            surface = palette.surface,
            onPrimary = Color.White,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary
        )
    }
    val typography = Typography(
        titleLarge = TextStyle(fontFamily = VazirFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp),
        titleMedium = TextStyle(fontFamily = VazirFontFamily, fontWeight = FontWeight.Bold, fontSize = 16.sp),
        bodyLarge = TextStyle(fontFamily = VazirFontFamily, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = VazirFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = VazirFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
        labelMedium = TextStyle(fontFamily = VazirFontFamily, fontWeight = FontWeight.Medium, fontSize = 12.sp),
        labelSmall = TextStyle(fontFamily = VazirFontFamily, fontWeight = FontWeight.Normal, fontSize = 11.sp)
    )

    CompositionLocalProvider(
        LocalSchizoPalette provides palette,
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}

fun formatTimeShort(ts: Long): String {
    return try {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(ts))
    } catch (_: Exception) {
        ""
    }
}

fun decodeBase64Bitmap(b64: String): ImageBitmap? {
    if (b64.isBlank()) return null
    return try {
        val clean = if (b64.contains(",")) b64.substringAfter(",") else b64
        val bytes = Base64.decode(clean, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (_: Exception) {
        null
    }
}

fun uriToCompressedBase64(context: Context, uri: Uri, maxDim: Int = 900, quality: Int = 78): String {
    return try {
        val rawBmp = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return ""
        val w = rawBmp.width
        val h = rawBmp.height
        val scale = minOf(1f, maxDim.toFloat() / maxOf(w, h).toFloat())
        val scaled = if (scale < 1f) {
            Bitmap.createScaledBitmap(rawBmp, (w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1), true)
        } else {
            rawBmp
        }
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (_: Exception) {
        ""
    }
}
