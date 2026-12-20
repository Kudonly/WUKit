package com.wyutools.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * 「我的」页面自定义头像：存在应用私有目录，不随登录状态或账号切换清除。
 * 图片由裁切对话框选出方形区域，再压到 512px 内，避免每次进入页面解码大图。
 */
object WyuAvatar {
    private const val FileName = "custom_avatar.jpg"
    private const val MaxSide = 512

    private val _avatar = MutableStateFlow<ImageBitmap?>(null)
    val avatar: StateFlow<ImageBitmap?> = _avatar.asStateFlow()

    private var loaded = false

    fun ensureLoaded(context: Context) {
        if (loaded) return
        loaded = true
        val file = avatarFile(context)
        if (!file.isFile || file.length() <= 0L) return
        val bitmap = runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        if (bitmap != null) _avatar.value = bitmap.asImageBitmap()
    }

    suspend fun setAvatar(context: Context, source: Bitmap, crop: Rect): Boolean {
        ensureLoaded(context)
        val appContext = context.applicationContext
        val bitmap = withContext(Dispatchers.IO) {
            runCatching { cropSquare(source, crop) }.getOrNull()
        } ?: return false
        val saved = withContext(Dispatchers.IO) {
            runCatching { save(appContext, bitmap) }.getOrDefault(false)
        }
        if (!saved) return false
        _avatar.value = bitmap.asImageBitmap()
        return true
    }

    suspend fun clear(context: Context) {
        ensureLoaded(context)
        withContext(Dispatchers.IO) { runCatching { avatarFile(context).delete() } }
        _avatar.value = null
    }

    private fun avatarFile(context: Context): File =
        File(context.applicationContext.filesDir, FileName)

    private fun save(context: Context, bitmap: Bitmap): Boolean {
        val target = avatarFile(context)
        val temp = File(target.parentFile, "${target.name}.tmp")
        FileOutputStream(temp).use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)) return false
            out.fd.sync()
        }
        if (temp.renameTo(target)) return true
        return runCatching {
            temp.copyTo(target, overwrite = true)
            temp.delete()
            true
        }.getOrDefault(false)
    }

    /** 按裁切框取方形区域；框由方形视口给出，这里再兜底取最小边并缩放。 */
    private fun cropSquare(source: Bitmap, crop: Rect): Bitmap {
        val left = crop.left.coerceIn(0, (source.width - 1).coerceAtLeast(0))
        val top = crop.top.coerceIn(0, (source.height - 1).coerceAtLeast(0))
        val side = min(crop.width(), crop.height())
            .coerceAtLeast(1)
            .coerceAtMost(min(source.width - left, source.height - top).coerceAtLeast(1))
        val square = Bitmap.createBitmap(source, left, top, side, side)
        if (side <= MaxSide) return square
        val scaled = Bitmap.createScaledBitmap(square, MaxSide, MaxSide, true)
        if (scaled !== square) square.recycle()
        return scaled
    }
}
