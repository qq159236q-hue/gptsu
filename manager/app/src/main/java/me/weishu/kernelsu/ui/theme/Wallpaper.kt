package me.weishu.kernelsu.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private const val TAG = "WallpaperHelper"
private const val WALLPAPER_FILE_NAME = "custom_wallpaper.jpg"
private const val MAX_WALLPAPER_DIM = 1920

@Immutable
data class WallpaperConfig(
    val enabled: Boolean = false,
    val path: String = "",
    val version: Long = 0L,
    val opacity: Float = 0.85f,
    val scrimAlpha: Float = 0.35f,
) {
    val hasFile: Boolean
        get() = path.isNotBlank()
}

val LocalWallpaperConfig = staticCompositionLocalOf { WallpaperConfig() }

val LocalWallpaperActive = staticCompositionLocalOf { false }

object WallpaperStorage {
    private fun wallpaperFile(context: Context): File = File(context.filesDir, WALLPAPER_FILE_NAME)

    fun saveWallpaperFromUri(context: Context, uri: Uri): String? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return null
            }

            var sampleSize = 1
            while (
                bounds.outWidth / sampleSize > MAX_WALLPAPER_DIM * 2 ||
                bounds.outHeight / sampleSize > MAX_WALLPAPER_DIM * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return null

            val rotation = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    when (ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                        else -> 0f
                    }
                } ?: 0f
            }.getOrDefault(0f)

            val oriented = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it !== decoded) decoded.recycle()
                }
            } else {
                decoded
            }

            val maxSide = maxOf(oriented.width, oriented.height)
            val finalBitmap = if (maxSide > MAX_WALLPAPER_DIM) {
                val scale = MAX_WALLPAPER_DIM.toFloat() / maxSide.toFloat()
                val targetW = (oriented.width * scale).toInt().coerceAtLeast(1)
                val targetH = (oriented.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(oriented, targetW, targetH, true).also {
                    if (it !== oriented) oriented.recycle()
                }
            } else {
                oriented
            }

            val targetFile = wallpaperFile(context)
            FileOutputStream(targetFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            finalBitmap.recycle()
            targetFile.absolutePath
        }.onFailure {
            Log.e(TAG, "Failed to save custom wallpaper", it)
        }.getOrNull()
    }

    fun clearWallpaper(context: Context) {
        runCatching {
            val file = wallpaperFile(context)
            if (file.exists()) file.delete()
        }.onFailure {
            Log.e(TAG, "Failed to clear custom wallpaper", it)
        }
    }

    suspend fun loadImageBitmap(path: String, maxDim: Int = MAX_WALLPAPER_DIM): ImageBitmap? {
        if (path.isBlank()) return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val file = File(path)
                if (!file.exists() || !file.canRead()) return@withContext null

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

                var sampleSize = 1
                while (
                    bounds.outWidth / sampleSize > maxDim * 2 ||
                    bounds.outHeight / sampleSize > maxDim * 2
                ) {
                    sampleSize *= 2
                }
                BitmapFactory.decodeFile(
                    file.absolutePath,
                    BitmapFactory.Options().apply { inSampleSize = sampleSize }
                )?.asImageBitmap()
            }.onFailure {
                Log.e(TAG, "Failed to decode custom wallpaper", it)
            }.getOrNull()
        }
    }
}

@Composable
fun rememberHasWallpaper(config: WallpaperConfig): Boolean {
    return remember(config.enabled, config.path, config.version) {
        config.enabled && config.path.isNotBlank() && File(config.path).exists()
    }
}

@Composable
fun WallpaperBackground(
    config: WallpaperConfig,
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState<ImageBitmap?>(
        initialValue = null,
        key1 = config.enabled,
        key2 = config.path,
        key3 = config.version,
    ) {
        value = if (config.enabled && config.path.isNotBlank()) {
            WallpaperStorage.loadImageBitmap(config.path)
        } else {
            null
        }
    }

    val baseColor = if (darkTheme) Color.Black else Color.White
    val image = bitmap
    if (image != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(baseColor)
        ) {
            Image(
                bitmap = image,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = config.opacity.coerceIn(0.1f, 1f),
                modifier = Modifier.fillMaxSize(),
            )
            if (config.scrimAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(baseColor.copy(alpha = config.scrimAlpha.coerceIn(0f, 0.85f)))
                )
            }
        }
    }
}
