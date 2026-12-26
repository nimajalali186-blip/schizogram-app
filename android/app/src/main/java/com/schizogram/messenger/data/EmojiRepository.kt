package com.schizogram.messenger.data

import android.content.Context
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream

object EmojiRepository {
    @Volatile
    private var loaded: Boolean = false

    @Volatile
    var packs: List<EmojiPack> = emptyList()
        private set

    @Volatile
    var byId: Map<String, EmojiItem> = emptyMap()
        private set

    private val tgsCache = LruCache<String, String>(90)

    suspend fun ensureLoaded(context: Context) {
        if (loaded) return
        withContext(Dispatchers.IO) {
            if (loaded) return@withContext
            try {
                val raw = context.assets.open("emojis/manifest.json").bufferedReader().use { it.readText() }
                val root = JSONObject(raw)
                val pArr = root.optJSONArray("packs")
                val list = mutableListOf<EmojiPack>()
                val map = HashMap<String, EmojiItem>(800)
                if (pArr != null) {
                    for (i in 0 until pArr.length()) {
                        val po = pArr.getJSONObject(i)
                        val eArr = po.optJSONArray("emojis")
                        val items = mutableListOf<EmojiItem>()
                        if (eArr != null) {
                            for (j in 0 until eArr.length()) {
                                val eo = eArr.getJSONObject(j)
                                val item = EmojiItem(
                                    id = eo.optString("id"),
                                    alt = eo.optString("alt", "⭐"),
                                    kind = eo.optString("kind", "webp"),
                                    file = eo.optString("file")
                                )
                                if (item.id.isNotEmpty() && item.file.isNotEmpty()) {
                                    items.add(item)
                                    map[item.id] = item
                                }
                            }
                        }
                        if (items.isNotEmpty()) {
                            list.add(
                                EmojiPack(
                                    id = po.optString("id"),
                                    title = po.optString("title", "Pack"),
                                    shortName = po.optString("short_name", ""),
                                    emojis = items
                                )
                            )
                        }
                    }
                }
                packs = list
                byId = map
                loaded = true
            } catch (_: Exception) {
                loaded = true
            }
        }
    }

    fun getById(id: String?): EmojiItem? {
        if (id.isNullOrBlank()) return null
        return byId[id]
    }

    fun firstAnimatedEmojiId(): String {
        for (p in packs) {
            for (e in p.emojis) {
                if (e.kind == "tgs" || e.kind == "animated_webp") return e.id
            }
        }
        return packs.firstOrNull()?.emojis?.firstOrNull()?.id ?: ""
    }

    fun pickSampleEmojiId(index: Int): String {
        val all = packs.flatMap { it.emojis }
        if (all.isEmpty()) return ""
        return all[index.mod(all.size)].id
    }

    suspend fun loadTgsJson(context: Context, assetRelPath: String): String? {
        tgsCache.get(assetRelPath)?.let { return it }
        return withContext(Dispatchers.IO) {
            try {
                context.assets.open("emojis/$assetRelPath").use { input ->
                    GZIPInputStream(input).use { gzip ->
                        val out = ByteArrayOutputStream()
                        val buf = ByteArray(4096)
                        var total = 0
                        while (true) {
                            val r = gzip.read(buf)
                            if (r <= 0) break
                            total += r
                            if (total > 450_000) return@withContext null
                            out.write(buf, 0, r)
                        }
                        val jsonStr = out.toString("UTF-8")
                        if (!jsonStr.trimStart().startsWith("{")) return@withContext null
                        tgsCache.put(assetRelPath, jsonStr)
                        jsonStr
                    }
                }
            } catch (_: Throwable) {
                null
            }
        }
    }
}
