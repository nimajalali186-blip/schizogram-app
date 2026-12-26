package com.schizogram.messenger.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

data class IosEmoji(
    val ch: String,
    val code: String,
    val file: String
)

object IosEmojiRepository {
    @Volatile
    private var loaded: Boolean = false

    @Volatile
    var list: List<IosEmoji> = emptyList()
        private set

    @Volatile
    var byChar: Map<String, IosEmoji> = emptyMap()
        private set

    suspend fun ensureLoaded(context: Context) {
        if (loaded) return
        withContext(Dispatchers.IO) {
            if (loaded) return@withContext
            try {
                val raw = context.assets.open("ios_emojis/manifest.json").bufferedReader().use { it.readText() }
                val arr = JSONArray(raw)
                val out = mutableListOf<IosEmoji>()
                val map = HashMap<String, IosEmoji>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val item = IosEmoji(
                        ch = o.optString("ch"),
                        code = o.optString("code"),
                        file = o.optString("file")
                    )
                    if (item.ch.isNotEmpty() && item.file.isNotEmpty()) {
                        out.add(item)
                        map[item.ch] = item
                    }
                }
                list = out
                byChar = map
                loaded = true
            } catch (_: Exception) {
                loaded = true
            }
        }
    }
}
