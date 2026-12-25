package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class SavedSpriteResult(
    val filePath: String,
    val width: Int,
    val height: Int,
    val hasAlpha: Boolean,
)

class SpriteStorage(private val context: Context) {
    private val spritesDir: File
        get() = File(context.filesDir, "sprites").apply { if (!exists()) mkdirs() }

    private val shareDir: File
        get() = File(context.cacheDir, "shared_sprites").apply { if (!exists()) mkdirs() }

    suspend fun saveGeneratedBytes(bytes: ByteArray, fallbackSize: Int): SavedSpriteResult =
        withContext(Dispatchers.IO) {
            val file = File(spritesDir, "sprite_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bitmap != null) {
                FileOutputStream(file).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                val hasAlpha = detectTransparency(bitmap)
                val res = SavedSpriteResult(
                    filePath = file.absolutePath,
                    width = bitmap.width,
                    height = bitmap.height,
                    hasAlpha = hasAlpha,
                )
                bitmap.recycle()
                res
            } else {
                FileOutputStream(file).use { it.write(bytes) }
                SavedSpriteResult(
                    filePath = file.absolutePath,
                    width = fallbackSize,
                    height = fallbackSize,
                    hasAlpha = false,
                )
            }
        }

    suspend fun saveReferenceUri(uri: Uri): Pair<String, ByteArray>? = withContext(Dispatchers.IO) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
            val raw = input.use { it.readBytes() }
            val file = File(spritesDir, "ref_${System.currentTimeMillis()}.png")
            val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return@withContext null
            val scaled = if (bmp.width > 512 || bmp.height > 512) {
                val maxDim = maxOf(bmp.width, bmp.height).toFloat()
                val nw = (bmp.width * 512f / maxDim).toInt().coerceAtLeast(1)
                val nh = (bmp.height * 512f / maxDim).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(bmp, nw, nh, false)
            } else {
                bmp
            }
            val outBytes = ByteArrayOutputStream().use { bos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, bos)
                bos.toByteArray()
            }
            FileOutputStream(file).use { it.write(outBytes) }
            if (scaled !== bmp) scaled.recycle()
            bmp.recycle()
            file.absolutePath to outBytes
        }.getOrNull()
    }

    suspend fun exportToGallery(filePath: String, upscaleFactor: Int, label: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = BitmapFactory.decodeFile(filePath)
                    ?: error("Файл спрайта не найден")
                val safeFactor = upscaleFactor.coerceIn(1, 16)
                val targetW = (src.width * safeFactor).coerceAtMost(2048)
                val targetH = (src.height * safeFactor).coerceAtMost(2048)
                val outBmp = if (safeFactor > 1) {
                    Bitmap.createScaledBitmap(src, targetW, targetH, false)
                } else {
                    src
                }

                val safeName = label.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .take(24)
                    .ifEmpty { "sprite" }
                val fileName = "spritechat_${safeName}_${targetW}x${targetH}_${System.currentTimeMillis() % 100000}.png"

                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SpriteChat")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }

                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Не удалось создать запись в Галерее")
                resolver.openOutputStream(uri)?.use { out ->
                    outBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: error("Не удалось записать PNG")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }

                if (outBmp !== src) outBmp.recycle()
                src.recycle()
                fileName
            }
        }

    suspend fun createShareIntent(filePath: String, upscaleFactor: Int, prompt: String): Result<Intent> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = BitmapFactory.decodeFile(filePath)
                    ?: error("Файл спрайта не найден")
                val safeFactor = upscaleFactor.coerceIn(1, 16)
                val targetW = (src.width * safeFactor).coerceAtMost(2048)
                val targetH = (src.height * safeFactor).coerceAtMost(2048)
                val outBmp = if (safeFactor > 1) {
                    Bitmap.createScaledBitmap(src, targetW, targetH, false)
                } else {
                    src
                }

                val outFile = File(shareDir, "share_${System.currentTimeMillis()}.png")
                FileOutputStream(outFile).use { out ->
                    outBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                if (outBmp !== src) outBmp.recycle()
                src.recycle()

                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    outFile,
                )

                Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_TEXT, prompt)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        }

    suspend fun extractPalette(filePath: String, maxColors: Int = 12): List<Int> =
        withContext(Dispatchers.IO) {
            val bmp = BitmapFactory.decodeFile(filePath) ?: return@withContext emptyList()
            val counts = HashMap<Int, Int>()
            val stepX = (bmp.width / 64).coerceAtLeast(1)
            val stepY = (bmp.height / 64).coerceAtLeast(1)
            for (y in 0 until bmp.height step stepY) {
                for (x in 0 until bmp.width step stepX) {
                    val px = bmp.getPixel(x, y)
                    if (Color.alpha(px) > 128) {
                        val opaque = Color.rgb(Color.red(px), Color.green(px), Color.blue(px))
                        counts[opaque] = (counts[opaque] ?: 0) + 1
                    }
                }
            }
            bmp.recycle()
            counts.entries
                .sortedByDescending { it.value }
                .take(maxColors)
                .map { it.key }
        }

    suspend fun saveBitmapAsSprite(bitmap: Bitmap): SavedSpriteResult = withContext(Dispatchers.IO) {
        val file = File(spritesDir, "edit_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        SavedSpriteResult(
            filePath = file.absolutePath,
            width = bitmap.width,
            height = bitmap.height,
            hasAlpha = detectTransparency(bitmap),
        )
    }

    suspend fun saveInpaintMaskBytes(maskBytes: ByteArray): String = withContext(Dispatchers.IO) {
        val file = File(spritesDir, "mask_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { it.write(maskBytes) }
        file.absolutePath
    }

    suspend fun readFileBytes(filePath: String): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val f = File(filePath)
            if (f.exists()) f.readBytes() else null
        }.getOrNull()
    }

    suspend fun removeCornerBackground(filePath: String, tolerance: Int = 28): SavedSpriteResult? =
        withContext(Dispatchers.IO) {
            val src = BitmapFactory.decodeFile(filePath) ?: return@withContext null
            val bmp = src.copy(Bitmap.Config.ARGB_8888, true)
            if (src !== bmp) src.recycle()

            val w = bmp.width
            val h = bmp.height
            val visited = BooleanArray(w * h)
            val queue = ArrayDeque<Int>()
            val seeds = listOf(0, w - 1, (h - 1) * w, (h - 1) * w + (w - 1))
            val refColor = bmp.getPixel(0, 0)
            val refA = Color.alpha(refColor)
            val refR = Color.red(refColor)
            val refG = Color.green(refColor)
            val refB = Color.blue(refColor)

            fun matches(px: Int): Boolean {
                val a = Color.alpha(px)
                if (a < 20) return true
                if (refA < 20) return false
                val dr = kotlin.math.abs(Color.red(px) - refR)
                val dg = kotlin.math.abs(Color.green(px) - refG)
                val db = kotlin.math.abs(Color.blue(px) - refB)
                return dr + dg + db <= tolerance * 3
            }

            seeds.forEach { idx ->
                val x = idx % w
                val y = idx / w
                if (!visited[idx] && matches(bmp.getPixel(x, y))) {
                    visited[idx] = true
                    queue.add(idx)
                }
            }

            while (queue.isNotEmpty()) {
                val idx = queue.removeFirst()
                val x = idx % w
                val y = idx / w
                bmp.setPixel(x, y, Color.TRANSPARENT)

                if (x > 0) {
                    val n = idx - 1
                    if (!visited[n] && matches(bmp.getPixel(x - 1, y))) {
                        visited[n] = true; queue.add(n)
                    }
                }
                if (x + 1 < w) {
                    val n = idx + 1
                    if (!visited[n] && matches(bmp.getPixel(x + 1, y))) {
                        visited[n] = true; queue.add(n)
                    }
                }
                if (y > 0) {
                    val n = idx - w
                    if (!visited[n] && matches(bmp.getPixel(x, y - 1))) {
                        visited[n] = true; queue.add(n)
                    }
                }
                if (y + 1 < h) {
                    val n = idx + w
                    if (!visited[n] && matches(bmp.getPixel(x, y + 1))) {
                        visited[n] = true; queue.add(n)
                    }
                }
            }

            val saved = saveBitmapAsSprite(bmp)
            bmp.recycle()
            saved
        }

    suspend fun addPixelOutline(filePath: String, outlineColor: Int = Color.rgb(18, 22, 31)): SavedSpriteResult? =
        withContext(Dispatchers.IO) {
            val src = BitmapFactory.decodeFile(filePath) ?: return@withContext null
            val w = src.width
            val h = src.height
            val out = src.copy(Bitmap.Config.ARGB_8888, true)

            for (y in 0 until h) {
                for (x in 0 until w) {
                    if (Color.alpha(src.getPixel(x, y)) < 32) {
                        val hasOpaqueNeighbor =
                            (x > 0 && Color.alpha(src.getPixel(x - 1, y)) > 160) ||
                            (x + 1 < w && Color.alpha(src.getPixel(x + 1, y)) > 160) ||
                            (y > 0 && Color.alpha(src.getPixel(x, y - 1)) > 160) ||
                            (y + 1 < h && Color.alpha(src.getPixel(x, y + 1)) > 160)
                        if (hasOpaqueNeighbor) {
                            out.setPixel(x, y, outlineColor)
                        }
                    }
                }
            }
            src.recycle()
            val saved = saveBitmapAsSprite(out)
            out.recycle()
            saved
        }

    suspend fun flipHorizontal(filePath: String): SavedSpriteResult? = withContext(Dispatchers.IO) {
        val src = BitmapFactory.decodeFile(filePath) ?: return@withContext null
        val matrix = android.graphics.Matrix().apply { postScale(-1f, 1f, src.width / 2f, src.height / 2f) }
        val flipped = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, false)
        src.recycle()
        val saved = saveBitmapAsSprite(flipped)
        flipped.recycle()
        saved
    }

    suspend fun exportSpriteSheetToGallery(
        filePaths: List<String>,
        upscaleFactor: Int,
        label: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmaps = filePaths.mapNotNull { BitmapFactory.decodeFile(it) }
            if (bitmaps.isEmpty()) error("Нет кадров для спрайтшита")
            val frameW = bitmaps.maxOf { it.width }
            val frameH = bitmaps.maxOf { it.height }
            val safeFactor = upscaleFactor.coerceIn(1, 8)
            val totalW = frameW * bitmaps.size * safeFactor
            val totalH = frameH * safeFactor

            val sheet = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(sheet)
            val paint = android.graphics.Paint().apply {
                isFilterBitmap = false
                isAntiAlias = false
            }

            bitmaps.forEachIndexed { idx, bmp ->
                val dst = android.graphics.Rect(
                    idx * frameW * safeFactor,
                    0,
                    (idx + 1) * frameW * safeFactor,
                    frameH * safeFactor,
                )
                canvas.drawBitmap(bmp, null, dst, paint)
                bmp.recycle()
            }

            val safeName = label.lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .take(20)
                .ifEmpty { "sheet" }
            val fileName = "spritesheet_${safeName}_${bitmaps.size}f_${totalW}x${totalH}.png"

            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SpriteChat")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Не удалось сохранить спрайтшит")
            resolver.openOutputStream(uri)?.use { out ->
                sheet.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            sheet.recycle()
            fileName
        }
    }

    fun deleteFileQuietly(path: String) {
        runCatching {
            val f = File(path)
            if (f.exists()) f.delete()
        }
    }

    private fun detectTransparency(bmp: Bitmap): Boolean {
        if (!bmp.hasAlpha()) return false
        val stepX = (bmp.width / 32).coerceAtLeast(1)
        val stepY = (bmp.height / 32).coerceAtLeast(1)
        for (y in 0 until bmp.height step stepY) {
            for (x in 0 until bmp.width step stepX) {
                if (Color.alpha(bmp.getPixel(x, y)) < 250) return true
            }
        }
        return false
    }
}
