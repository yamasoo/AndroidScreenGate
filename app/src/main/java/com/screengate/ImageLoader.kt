package com.screengate

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import java.io.File

/** 依顯示大小降採樣讀圖，避免大圖吃光記憶體。支援 PNG / JPG / WebP / GIF / 動態 WebP / HEIF。 */
object ImageLoader {

    private fun sampleFor(w: Int, h: Int, maxW: Int, maxH: Int): Int {
        var s = 1
        while (w / (s * 2) >= maxW && h / (s * 2) >= maxH) s *= 2
        return s
    }

    /** staticOnly = true 時只取第一格（逐格動畫用，比較省記憶體） */
    fun load(file: File, maxW: Int, maxH: Int, staticOnly: Boolean = false): Drawable? = try {
        val src = ImageDecoder.createSource(file)
        if (staticOnly) {
            val bmp = ImageDecoder.decodeBitmap(src) { dec, info, _ ->
                val s = sampleFor(info.size.width, info.size.height, maxW.coerceAtLeast(1), maxH.coerceAtLeast(1))
                if (s > 1) dec.setTargetSampleSize(s)
            }
            BitmapDrawable(null, bmp)
        } else {
            ImageDecoder.decodeDrawable(src) { dec, info, _ ->
                val s = sampleFor(info.size.width, info.size.height, maxW.coerceAtLeast(1), maxH.coerceAtLeast(1))
                if (s > 1) dec.setTargetSampleSize(s)
            }
        }
    } catch (e: Exception) {
        null
    }

    fun thumb(file: File, size: Int): Bitmap? = try {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { dec, info, _ ->
            val s = sampleFor(info.size.width, info.size.height, size, size)
            if (s > 1) dec.setTargetSampleSize(s)
        }
    } catch (e: Exception) {
        null
    }
}
