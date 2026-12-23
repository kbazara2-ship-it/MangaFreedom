package com.mangafreedom.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class Manga(val id: String, val title: String, val description: String, val status: String, val coverUrl: String)
data class Chapter(val id: String, val title: String, val chapter: String, val volume: String, val pages: Int, val language: String)

object MangaDex {
    private val client = OkHttpClient.Builder()
        .callTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun get(url: String): JSONObject {
        val request = Request.Builder().url(url).header("User-Agent", "MangaFreedom/1.0 (Android)").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("HTTP ${response.code}: MangaDex request failed")
            return JSONObject(response.body?.string() ?: "{}")
        }
    }

    suspend fun search(query: String): List<Manga> = withContext(Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val root = get("https://api.mangadex.org/manga?title=$encoded&limit=30&includes[]=cover_art&contentRating[]=safe&contentRating[]=suggestive")
        val data = root.optJSONArray("data") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until data.length()) {
                val item = data.getJSONObject(i)
                val attrs = item.getJSONObject("attributes")
                val titles = attrs.optJSONObject("title") ?: JSONObject()
                val title = titles.optString("en").ifBlank { titles.keys().asSequence().map { titles.optString(it) }.firstOrNull().orEmpty() }
                val descs = attrs.optJSONObject("description") ?: JSONObject()
                val description = descs.optString("en", "No English description available.")
                var fileName = ""
                val relationships = item.optJSONArray("relationships")
                if (relationships != null) for (j in 0 until relationships.length()) {
                    val rel = relationships.getJSONObject(j)
                    if (rel.optString("type") == "cover_art") {
                        fileName = rel.optJSONObject("attributes")?.optString("fileName").orEmpty()
                        break
                    }
                }
                val id = item.getString("id")
                val cover = if (fileName.isNotBlank()) "https://uploads.mangadex.org/covers/$id/$fileName.256.jpg" else ""
                add(Manga(id, title.ifBlank { "Untitled" }, description, attrs.optString("status", "Unknown"), cover))
            }
        }
    }

    suspend fun chapters(mangaId: String): List<Chapter> = withContext(Dispatchers.IO) {
        val url = "https://api.mangadex.org/manga/$mangaId/feed?limit=100&translatedLanguage[]=en&order[chapter]=asc&includes[]=scanlation_group"
        val data = get(url).optJSONArray("data") ?: return@withContext emptyList()
        buildList {
            for (i in 0 until data.length()) {
                val item = data.getJSONObject(i)
                val a = item.getJSONObject("attributes")
                val number = a.optString("chapter").ifBlank { "?" }
                val title = a.optString("title")
                add(Chapter(item.getString("id"), title, number, a.optString("volume"), a.optInt("pages"), a.optString("translatedLanguage", "en")))
            }
        }
    }

    suspend fun pageUrls(chapterId: String): List<String> = withContext(Dispatchers.IO) {
        val root = get("https://api.mangadex.org/at-home/server/$chapterId")
        val chapter = root.getJSONObject("chapter")
        val base = root.getString("baseUrl")
        val hash = chapter.getString("hash")
        val files = chapter.optJSONArray("data") ?: return@withContext emptyList()
        buildList { for (i in 0 until files.length()) add("$base/data/$hash/${files.getString(i)}") }
    }
}
