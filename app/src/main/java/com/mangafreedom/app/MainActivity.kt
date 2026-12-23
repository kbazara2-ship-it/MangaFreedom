package com.mangafreedom.app

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MangaFreedomApp() }
    }
}

private enum class Screen { HOME, DETAIL, CHAPTERS, READER }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MangaFreedomApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Manga>>(emptyList()) }
    var saved by remember { mutableStateOf(loadLibrary(context)) }
    var selected by remember { mutableStateOf<Manga?>(null) }
    var chapters by remember { mutableStateOf<List<Chapter>>(emptyList()) }
    var pages by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    var screen by remember { mutableStateOf(Screen.HOME) }
    var arabic by remember { mutableStateOf(true) }
    var selectedChapter by remember { mutableStateOf<Chapter?>(null) }

    val discover = if (arabic) "اكتشف" else "Discover"
    val library = if (arabic) "مكتبتي" else "Library"
    val searchLabel = if (arabic) "ابحث عن مانجا أو مانهوا" else "Search manga or manhwa"
    val isSaved = selected?.let { m -> saved.any { it.id == m.id } } == true

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Manga Freedom", fontWeight = FontWeight.Bold) },
                    navigationIcon = {
                        if (screen != Screen.HOME) IconButton(onClick = {
                            screen = if (screen == Screen.READER) Screen.CHAPTERS else if (screen == Screen.CHAPTERS) Screen.DETAIL else Screen.HOME
                        }) { Icon(Icons.Default.ArrowBack, if (arabic) "رجوع" else "Back") }
                    },
                    actions = {
                        IconButton(onClick = { arabic = !arabic }) {
                            Icon(Icons.Default.Language, if (arabic) "English" else "العربية")
                        }
                    }
                )
            },
            bottomBar = {
                if (screen == Screen.HOME) NavigationBar {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0 }, icon = { Icon(Icons.Default.Search, null) }, label = { Text(discover) })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1 }, icon = { Icon(Icons.Default.Bookmark, null) }, label = { Text(library) })
                }
            }
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = 14.dp)) {
                when (screen) {
                    Screen.HOME -> {
                        if (tab == 0) {
                            OutlinedTextField(
                                value = query, onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text(searchLabel) }, singleLine = true
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = {
                                scope.launch {
                                    loading = true; error = null
                                    try { results = MangaDex.search(query) }
                                    catch (e: Exception) { error = e.message ?: "Search failed" }
                                    loading = false
                                }
                            }, enabled = query.isNotBlank() && !loading, modifier = Modifier.fillMaxWidth()) {
                                Text(if (loading) (if (arabic) "جارٍ البحث..." else "Searching...") else (if (arabic) "بحث" else "Search"))
                            }
                            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                            MangaList(results, arabic) { selected = it; screen = Screen.DETAIL }
                        } else {
                            if (saved.isEmpty()) Text(if (arabic) "مكتبتك فارغة. ابحث وأضف العناوين." else "Your library is empty. Search and save titles.")
                            MangaList(saved, arabic) { selected = it; screen = Screen.DETAIL }
                        }
                    }
                    Screen.DETAIL -> {
                        selected?.let { manga ->
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                item {
                                    AsyncImage(model = manga.coverUrl, contentDescription = manga.title, modifier = Modifier.size(170.dp).align(Alignment.CenterHorizontally))
                                    Text(manga.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                    Text(manga.status, style = MaterialTheme.typography.labelMedium)
                                    Text(manga.description, style = MaterialTheme.typography.bodyMedium)
                                    Button(onClick = {
                                        saved = if (isSaved) saved.filterNot { it.id == manga.id } else saved + manga
                                        saveLibrary(context, saved)
                                    }, modifier = Modifier.fillMaxWidth()) {
                                        Text(if (isSaved) (if (arabic) "إزالة من المكتبة" else "Remove from library") else (if (arabic) "أضف إلى المكتبة" else "Add to library"))
                                    }
                                    Button(onClick = {
                                        scope.launch {
                                            loading = true; error = null
                                            try { chapters = MangaDex.chapters(manga.id); screen = Screen.CHAPTERS }
                                            catch (e: Exception) { error = e.message ?: "Could not load chapters" }
                                            loading = false
                                        }
                                    }, modifier = Modifier.fillMaxWidth(), enabled = !loading) {
                                        Text(if (arabic) "عرض الفصول" else "Browse chapters")
                                    }
                                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                                    Text(if (arabic) "المصدر: MangaDex" else "Source: MangaDex", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    Screen.CHAPTERS -> {
                        Text(if (arabic) "الفصول (الإنجليزية)" else "Chapters (English)", style = MaterialTheme.typography.titleLarge)
                        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (chapters.isEmpty() && !loading) Text(if (arabic) "لا توجد فصول متاحة باللغة الإنجليزية." else "No English chapters available.")
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(chapters, key = { it.id }) { chapter ->
                                ListItem(
                                    headlineContent = { Text("Chapter ${chapter.chapter}" + if (chapter.title.isNotBlank()) " — ${chapter.title}" else "") },
                                    supportingContent = { Text(if (chapter.volume.isBlank()) "MangaDex" else "Volume ${chapter.volume}") },
                                    modifier = Modifier.clickable {
                                        selectedChapter = chapter
                                        scope.launch {
                                            loading = true; error = null
                                            try { pages = MangaDex.pageUrls(chapter.id); screen = Screen.READER }
                                            catch (e: Exception) { error = e.message ?: "Could not load chapter" }
                                            loading = false
                                        }
                                    }
                                )
                                HorizontalDivider()
                            }
                        }
                        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    }
                    Screen.READER -> {
                        Text(selectedChapter?.let { "Chapter ${it.chapter}" } ?: "Reader", style = MaterialTheme.typography.titleMedium)
                        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (pages.isEmpty() && !loading) Text(if (arabic) "تعذر تحميل صفحات هذا الفصل." else "No pages available.")
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            items(pages) { page ->
                                AsyncImage(model = page, contentDescription = null, modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MangaList(items: List<Manga>, arabic: Boolean, onClick: (Manga) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(items, key = { it.id }) { manga ->
            Row(Modifier.fillMaxWidth().clickable { onClick(manga) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(model = manga.coverUrl, contentDescription = manga.title, modifier = Modifier.size(width = 64.dp, height = 88.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(manga.title, fontWeight = FontWeight.SemiBold)
                    Text(manga.status, style = MaterialTheme.typography.bodySmall)
                }
            }
            HorizontalDivider()
        }
    }
}

private fun loadLibrary(context: Context): List<Manga> {
    val raw = context.getSharedPreferences("manga_freedom", Context.MODE_PRIVATE).getString("library", "[]") ?: "[]"
    return try {
        val array = JSONArray(raw)
        buildList {
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                add(Manga(o.getString("id"), o.getString("title"), o.optString("description"), o.optString("status"), o.optString("coverUrl")))
            }
        }
    } catch (_: Exception) { emptyList() }
}

private fun saveLibrary(context: Context, library: List<Manga>) {
    val array = JSONArray()
    library.forEach { m ->
        array.put(JSONObject().put("id", m.id).put("title", m.title).put("description", m.description).put("status", m.status).put("coverUrl", m.coverUrl))
    }
    context.getSharedPreferences("manga_freedom", Context.MODE_PRIVATE).edit().putString("library", array.toString()).apply()
}
