package com.scansf.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import java.io.File
import java.io.FileOutputStream

object ImageUtils {

    fun loadScaled(path: String, maxSize: Int = 1800): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxSize || bounds.outHeight / sample > maxSize) {
            sample *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(path, options)
    }

    fun rotate(bitmap: Bitmap, degrees: Float): Bitmap {
        val matrix = Matrix().apply { postRotate(degrees) }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    fun grayscale(bitmap: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint().apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })
        }
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return result
    }

    fun blackWhite(bitmap: Bitmap): Bitmap {
        val gray = grayscale(bitmap)
        val width = gray.width
        val height = gray.height
        val pixels = IntArray(width * height)
        gray.getPixels(pixels, 0, width, 0, 0, width, height)
        for (i in pixels.indices) {
            val value = Color.red(pixels[i])
            pixels[i] = if (value > 160) Color.WHITE else Color.BLACK
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        result.setPixels(pixels, 0, width, 0, 0, width, height)
        return result
    }

    fun enhanceColor(bitmap: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val matrix = ColorMatrix().apply { setSaturation(1.25f) }
        val contrast = ColorMatrix(
            floatArrayOf(
                1.12f, 0f, 0f, 0f, -12f,
                0f, 1.12f, 0f, 0f, -12f,
                0f, 0f, 1.12f, 0f, -12f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        matrix.postConcat(contrast)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return result
    }

    fun adjust(bitmap: Bitmap, brightness: Float, contrast: Float): Bitmap {
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val matrix = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, brightness,
                0f, contrast, 0f, 0f, brightness,
                0f, 0f, contrast, 0f, brightness,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return result
    }

    fun overlaySignature(page: Bitmap, signature: Bitmap): Bitmap {
        val result = page.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        val targetWidth = (page.width * 0.35f).toInt().coerceAtLeast(1)
        val scale = targetWidth.toFloat() / signature.width.toFloat()
        val targetHeight = (signature.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(signature, targetWidth, targetHeight, true)
        val margin = page.width * 0.05f
        val left = page.width - targetWidth - margin
        val top = page.height - targetHeight - margin
        canvas.drawBitmap(scaled, left, top, null)
        return result
    }

    fun combineVertical(first: Bitmap, second: Bitmap): Bitmap {
        val width = maxOf(first.width, second.width)
        val margin = 24
        val height = first.height + second.height + margin
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        canvas.drawColor(Color.WHITE)
        canvas.drawBitmap(first, (width - first.width) / 2f, 0f, null)
        canvas.drawBitmap(second, (width - second.width) / 2f, (first.height + margin).toFloat(), null)
        return result
    }

    fun saveJpeg(bitmap: Bitmap, file: File) {
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        }
    }
}
