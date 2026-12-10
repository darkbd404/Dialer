package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

private object RemoteBannerImageLoader {
    private const val MAX_BYTES = 5 * 1024 * 1024 // 5 MB safety limit
    private const val MAX_DIMENSION_PX = 1080

    private val cache = LruCache<String, ImageBitmap>(16)

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun getCached(url: String): ImageBitmap? = synchronized(cache) { cache.get(url) }

    suspend fun load(rawUrl: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (url.isEmpty()) return@withContext null
        val lower = url.lowercase()
        if (!lower.startsWith("https://") && !lower.startsWith("http://")) {
            return@withContext null
        }

        getCached(url)?.let { return@withContext it }

        try {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "image/webp,image/png,image/jpeg,image/*;q=0.8")
                .header("User-Agent", "SalamCaller-Android/4.2")
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                val body = resp.body ?: return@withContext null
                val declaredLen = body.contentLength()
                if (declaredLen > MAX_BYTES) return@withContext null

                val bytes = body.byteStream().use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_BYTES) return@withContext null
                        out.write(buf, 0, read)
                    }
                    out.toByteArray()
                }
                if (bytes.isEmpty()) return@withContext null

                val bitmap = decodeSampledBitmap(bytes, MAX_DIMENSION_PX) ?: return@withContext null
                val imageBitmap = bitmap.asImageBitmap()
                synchronized(cache) { cache.put(url, imageBitmap) }
                imageBitmap
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val w = bounds.outWidth
        val h = bounds.outHeight
        if (w <= 0 || h <= 0) return null

        var sampleSize = 1
        while ((w / sampleSize) > maxDim || (h / sampleSize) > maxDim) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }
}

@Composable
fun RemoteBannerImage(
    url: String,
    contentDescription: String,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 180.dp,
    cornerRadius: Dp = 14.dp
) {
    val cleanUrl = url.trim()
    if (cleanUrl.isEmpty()) return
    val lower = cleanUrl.lowercase()
    if (!lower.startsWith("https://") && !lower.startsWith("http://")) return

    var bitmap by remember(cleanUrl) { mutableStateOf(RemoteBannerImageLoader.getCached(cleanUrl)) }
    var isLoading by remember(cleanUrl) { mutableStateOf(bitmap == null) }
    var failed by remember(cleanUrl) { mutableStateOf(false) }

    LaunchedEffect(cleanUrl) {
        if (bitmap != null) {
            isLoading = false
            failed = false
            return@LaunchedEffect
        }
        isLoading = true
        failed = false
        val loaded = RemoteBannerImageLoader.load(cleanUrl)
        bitmap = loaded
        isLoading = false
        failed = loaded == null
    }

    if (failed) return

    val shape = RoundedCornerShape(cornerRadius)
    if (bitmap != null) {
        Image(
            bitmap = bitmap!!,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp, max = maxHeight)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
    } else if (isLoading) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp, max = 112.dp)
                .clip(shape)
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}
