package com.gymlog.app.data

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File

object ExerciseImages {
    private val extensions = listOf("webp", "png", "jpg", "jpeg")

    private val cache = object : android.util.LruCache<String, Pair<Long, android.graphics.Bitmap>>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Pair<Long, android.graphics.Bitmap>) = value.second.byteCount
    }
    private val _revision = MutableStateFlow(0)

    val revision: StateFlow<Int> = _revision

    fun notifyChanged() {
        cache.evictAll()
        _revision.value++
    }

    fun delete(context: Context, key: String) {
        extensions.forEach { File(dir(context), "$key.$it").delete() }
    }

    suspend fun importFromUri(context: Context, key: String, uri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                delete(context, key)
                context.contentResolver.openInputStream(uri)!!.use { input ->
                    File(dir(context), "$key.jpg").outputStream().use { input.copyTo(it) }
                }
            }.isSuccess.also { notifyChanged() }
        }

    fun dir(context: Context): File =
        File(context.getExternalFilesDir(null), "images").apply { mkdirs() }

    fun fileFor(context: Context, key: String): File? =
        extensions.map { File(dir(context), "$key.$it") }.firstOrNull { it.isFile }

    fun load(context: Context, key: String, targetPx: Int = 512): ImageBitmap? {
        val file = fileFor(context, key) ?: return null
        val stamp = file.lastModified()
        val target = targetPx.coerceIn(64, 1024)
        val cacheKey = "$key@$target"
        cache.get(cacheKey)?.let { (cachedStamp, bmp) -> if (cachedStamp == stamp) return bmp.asImageBitmap() }
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, opts)
        var sample = 1
        while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= target) sample *= 2
        val decoded = runCatching {
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull() ?: return null
        val longer = maxOf(decoded.width, decoded.height)
        val bmp = if (longer > target) {
            val f = target.toFloat() / longer
            android.graphics.Bitmap.createScaledBitmap(decoded, (decoded.width * f).toInt(), (decoded.height * f).toInt(), true)
                .also { if (it !== decoded) decoded.recycle() }
        } else decoded
        cache.put(cacheKey, stamp to bmp)
        return bmp.asImageBitmap()
    }
}
