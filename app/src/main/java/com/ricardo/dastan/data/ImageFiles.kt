package com.ricardo.dastan.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import java.io.File

object ImageFiles {
    fun decode(file: File, maxWidth: Int, maxHeight: Int): Bitmap? = runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
        var sample = 1
        while (bounds.outWidth / sample > maxWidth || bounds.outHeight / sample > maxHeight) sample *= 2
        BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        })
    }.getOrNull()

    fun copy(context: Context, uri: Uri, destination: File): Boolean = runCatching {
        destination.parentFile?.mkdirs()
        val atomic = AtomicFile(destination)
        val out = atomic.startWrite()
        try {
            val input = context.contentResolver.openInputStream(uri) ?: error("无法读取图片")
            input.use {
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val count = it.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= 24L * 1024 * 1024) { "图片过大" }
                    out.write(buffer, 0, count)
                }
                require(total > 0) { "图片为空" }
            }
            atomic.finishWrite(out)
        } catch (e: Exception) {
            atomic.failWrite(out)
            throw e
        }
        true
    }.getOrDefault(false)
}
