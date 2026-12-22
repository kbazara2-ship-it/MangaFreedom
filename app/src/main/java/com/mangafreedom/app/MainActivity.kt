package com.mangafreedom.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MangaFreedomApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MangaFreedomApp() {
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<Manga>>(emptyList()) }
    var saved by remember { mutableStateOf<List<Manga>>(emptyList()) }
    var selected by remember { mutableStateOf<Manga?>(null) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableIntStateOf(0) }

    MaterialTheme(colorScheme = darkColorScheme()) {
        Scaffold(
            topBar = { TopAppBar(title = { Text("Manga Freedom", fontWeight = FontWeight.Bold) }) },
            bottomBar = {
                NavigationBar {
                    NavigationBarItem(selected = tab == 0, onClick = { tab = 0; selected = null }, icon = { Icon(Icons.Default.Search, null) }, label = { Text("Discover") })
                    NavigationBarItem(selected = tab == 1, onClick = { tab = 1; selected = null }, icon = { Icon(Icons.Default.Bookmark, null) }, label = { Text("Library") })
                }
            }
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
                if (selected != null) {
                    TextButton(onClick = { selected = null }) { Text("← Back") }
                    AsyncImage(model = selected!!.coverUrl, contentDescription = selected!!.title, modifier = Modifier.size(150.dp).align(Alignment.CenterHorizontally))
                    Text(selected!!.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(selected!!.description, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = {
                        saved = if (saved.any { it.id == selected!!.id }) saved.filterNot { it.id == selected!!.id } else saved + selected!!
                    }) { Text(if (saved.any { it.id == selected!!.id }) "Remove from library" else "Add to library") }
                    Text("Source: MangaDex", style = MaterialTheme.typography.labelSmall)
                } else if (tab == 0) {
                    OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Search manga") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = {
                        scope.launch {
                            loading = true; error = null
                            try { results = MangaDex.search(query) } catch (e: Exception) { error = e.message ?: "Search failed" }
                            loading = false
                        }
                    }, enabled = query.isNotBlank() && !loading, modifier = Modifier.fillMaxWidth()) {
                        Text(if (loading) "Searching…" else "Search MangaDex")
                    }
                    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    MangaList(results) { selected = it }
                } else {
                    if (saved.isEmpty()) Text("Your library is empty. Search and save manga from Discover.")
                    MangaList(saved) { selected = it }
                }
            }
        }
    }
}

@Composable
private fun MangaList(items: List<Manga>, onClick: (Manga) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(items, key = { it.id }) { manga ->
            Row(Modifier.fillMaxWidth().clickable { onClick(manga) }.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(model = manga.coverUrl, contentDescription = null, modifier = Modifier.size(width = 64.dp, height = 88.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(manga.title, fontWeight = FontWeight.SemiBold)
                    Text(manga.status, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
