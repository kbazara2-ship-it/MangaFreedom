package com.mangafreedom.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.runtime.CompositionLocalProvider
import coil.compose.AsyncImage
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.Text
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

private data class BubbleTranslation(val source: String, val arabic: String, val bounds: android.graphics.Rect)

@Composable
fun PageTranslationCard(pageUrl: String, arabic: Boolean) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var translated by remember(pageUrl) { mutableStateOf<List<String>?>(null) }
    var overlayBitmap by remember(pageUrl) { mutableStateOf<Bitmap?>(null) }
    var showOverlay by remember(pageUrl) { mutableStateOf(true) }
    var loading by remember(pageUrl) { mutableStateOf(false) }
    var error by remember(pageUrl) { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        if (showOverlay && overlayBitmap != null) {
            Image(
                bitmap = overlayBitmap!!.asImageBitmap(),
                contentDescription = "صفحة مانجا مترجمة إلى العربية",
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.FillWidth
            )
        } else {
            AsyncImage(
                model = pageUrl,
                contentDescription = if (arabic) "صفحة المانجا" else "Manga page",
                modifier = Modifier.fillMaxWidth(),
                contentScale = ContentScale.FillWidth
            )
        }
        Button(
            onClick = {
                scope.launch {
                    loading = true
                    error = null
                    try {
                        val result = translatePageWithOverlay(pageUrl)
                        translated = result.first
                        overlayBitmap = result.second
                        showOverlay = true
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
                    loading -> if (arabic) "جارٍ استخراج النص وترجمة الفقاعات..." else "Recognizing and translating bubbles..."
                    overlayBitmap != null -> if (arabic) "إعادة ترجمة الفقاعات" else "Translate bubbles again"
                    else -> if (arabic) "ترجمة الفقاعات داخل الصفحة" else "Translate dialogue bubbles"
                }
            )
        }
        if (overlayBitmap != null) {
            OutlinedButton(onClick = { showOverlay = !showOverlay }, modifier = Modifier.fillMaxWidth()) {
                Text(if (showOverlay) "عرض الصورة الأصلية" else "عرض الترجمة داخل الفقاعات")
            }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        translated?.let { lines ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("النصوص المترجمة", style = MaterialTheme.typography.titleSmall)
                        lines.forEach { line -> Text(line, style = MaterialTheme.typography.bodyLarge) }
                    }
                }
            }
        }
    }
}

private suspend fun translatePageWithOverlay(pageUrl: String): Pair<List<String>, Bitmap> = withContext(Dispatchers.IO) {
    val request = Request.Builder()
        .url(pageUrl)
        .header("User-Agent", "ERROR404/1.0 (Android)")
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
        val lines = recognized.textBlocks.flatMap { it.lines }
            .filter { it.text.isNotBlank() && it.boundingBox != null }
        if (lines.isEmpty()) return@withContext Pair(emptyList(), bitmap.copy(Bitmap.Config.ARGB_8888, true))

        translator.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
        val entries = lines.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            val english = line.text.trim()
            if (english.isBlank()) return@mapNotNull null
            val arabic = translator.translate(english).await().trim()
            if (arabic.isBlank()) null else BubbleTranslation(english, arabic, android.graphics.Rect(box))
        }
        val output = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = AndroidCanvas(output)
        entries.forEach { entry -> drawArabicReplacement(canvas, entry) }
        Pair(entries.map { it.arabic }, output)
    } finally {
        bitmap.recycle()
        recognizer.close()
        translator.close()
    }
}

private fun drawArabicReplacement(canvas: AndroidCanvas, entry: BubbleTranslation) {
    val bounds = entry.bounds
    val width = bounds.width().coerceAtLeast(24)
    val height = bounds.height().coerceAtLeast(18)
    val background = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
    val rect = RectF(bounds.left.toFloat(), bounds.top.toFloat(), bounds.right.toFloat(), bounds.bottom.toFloat())
    canvas.drawRoundRect(rect, 5f, 5f, background)

    var textSize = (height * 0.78f).coerceIn(10f, 42f)
    var layout: StaticLayout
    val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.BLACK
        textAlign = Paint.Align.CENTER
    }
    do {
        textPaint.textSize = textSize
        layout = StaticLayout.Builder.obtain(entry.arabic, 0, entry.arabic.length, textPaint, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .build()
        textSize -= 1f
    } while (layout.height > height && textSize > 8f)

    canvas.save()
    canvas.translate(bounds.left.toFloat(), bounds.top + (height - layout.height) / 2f)
    layout.draw(canvas)
    canvas.restore()
}
