package com.mangafreedom.app

import android.graphics.BitmapFactory
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import coil.compose.AsyncImage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.common.model.DownloadConditions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private val pageImageClient = OkHttpClient.Builder()
    .callTimeout(45, TimeUnit.SECONDS)
    .build()

@Composable
fun PageTranslationCard(pageUrl: String, arabic: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var translated by remember(pageUrl) { mutableStateOf<List<String>?>(null) }
    var loading by remember(pageUrl) { mutableStateOf(false) }
    var error by remember(pageUrl) { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        AsyncImage(
            model = pageUrl,
            contentDescription = if (arabic) "صفحة المانجا" else "Manga page",
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                scope.launch {
                    loading = true
                    error = null
                    try {
                        translated = translateEnglishPage(pageUrl)
                        if (translated.isNullOrEmpty()) {
                            error = if (arabic) "لم يتم العثور على نص إنجليزي واضح في هذه الصفحة." else "No readable English text was found on this page."
                        }
                    } catch (e: Exception) {
                        error = e.localizedMessage ?: if (arabic) "تعذرت ترجمة الصفحة." else "Could not translate this page."
                    } finally {
                        loading = false
                    }
                }
            },
            enabled = !loading,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                when {
                    loading -> if (arabic) "جارٍ استخراج النص وترجمته..." else "Reading and translating..."
                    translated != null -> if (arabic) "إعادة الترجمة" else "Translate again"
                    else -> if (arabic) "ترجمة الصفحة إلى العربية" else "Translate page to Arabic"
                }
            )
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        translated?.let { blocks ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("الترجمة العربية", style = MaterialTheme.typography.titleSmall)
                        blocks.forEach { block ->
                            Text(block, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}

private suspend fun translateEnglishPage(pageUrl: String): List<String> = withContext(Dispatchers.IO) {
    val request = Request.Builder()
        .url(pageUrl)
        .header("User-Agent", "MangaFreedom/1.0 (Android)")
        .build()
    val bitmap = pageImageClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) error("تعذر تحميل صورة الصفحة (${response.code}).")
        val stream = response.body?.byteStream() ?: error("صورة الصفحة فارغة.")
        stream.use { BitmapFactory.decodeStream(it) } ?: error("صيغة صورة الصفحة غير مدعومة.")
    }

    val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    val translator = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.ARABIC)
            .build()
    )
    try {
        val recognized = recognizer.process(InputImage.fromBitmap(bitmap, 0)).await()
        val textBlocks = recognized.textBlocks.map { it.text.trim() }.filter { it.isNotBlank() }
        if (textBlocks.isEmpty()) return@withContext emptyList()

        translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        textBlocks.map { block -> translator.translate(block).await() }
    } finally {
        bitmap.recycle()
        recognizer.close()
        translator.close()
    }
}
