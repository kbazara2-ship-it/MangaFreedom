package com.mangafreedom.app

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder

data class Manga(val id: String, val title: String, val description: String, val status: String, val coverUrl: String)

object MangaDex {
    private val client = OkHttpClient()
    suspend fun search(query: String): List<Manga> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val encoded = URLEncoder.encode(query, "UTF-8")
        val url = "https://api.mangadex.org/manga?title=$encoded&limit=30&includes[]=cover_art&contentRating[]=safe&contentRating[]=suggestive"
        val request = Request.Builder().url(url).header("User-Agent", "MangaFreedom/0.1.0").build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) error("MangaDex returned HTTP ${response.code}")
            val root = JSONObject(response.body?.string() ?: "{}")
            val data = root.getJSONArray("data")
            buildList {
                for (i in 0 until data.length()) {
                    val item = data.getJSONObject(i)
                    val attrs = item.getJSONObject("attributes")
                    val titles = attrs.getJSONObject("title")
                    val title = titles.optString("en").ifBlank { titles.keys().asSequence().map { titles.optString(it) }.firstOrNull().orEmpty() }
                    val descs = attrs.optJSONObject("description") ?: JSONObject()
                    val description = descs.optString("en", "No English description available.")
                    var fileName = ""
                    val relationships = item.getJSONArray("relationships")
                    for (j in 0 until relationships.length()) {
                        val rel = relationships.getJSONObject(j)
                        if (rel.optString("type") == "cover_art") { fileName = rel.optJSONObject("attributes")?.optString("fileName").orEmpty(); break }
                    }
                    val cover = if (fileName.isNotBlank()) "https://uploads.mangadex.org/covers/${item.getString("id")}/$fileName.256.jpg" else ""
                    add(Manga(item.getString("id"), title.ifBlank { "Untitled" }, description, attrs.optString("status", "Unknown"), cover))
                }
            }
        }
    }
}
