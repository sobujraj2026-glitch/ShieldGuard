package com.scansf.app

import android.graphics.BitmapFactory
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import java.io.File
import java.io.FileOutputStream

object PdfUtils {

    fun createPdf(pageFiles: List<File>, output: File) {
        output.parentFile?.mkdirs()
        val document = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 24f

        pageFiles.forEachIndexed { index, file ->
            val bitmap = BitmapFactory.decodeFile(file.absolutePath) ?: return@forEachIndexed
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, index + 1).create()
            val page = document.startPage(pageInfo)
            val canvas = page.canvas

            val availableWidth = pageWidth - margin * 2
            val availableHeight = pageHeight - margin * 2
            val scale = minOf(
                availableWidth / bitmap.width.toFloat(),
                availableHeight / bitmap.height.toFloat()
            )
            val drawWidth = bitmap.width * scale
            val drawHeight = bitmap.height * scale
            val left = (pageWidth - drawWidth) / 2f
            val top = (pageHeight - drawHeight) / 2f
            val rect = RectF(left, top, left + drawWidth, top + drawHeight)
            canvas.drawBitmap(bitmap, null, rect, null)
            document.finishPage(page)
            bitmap.recycle()
        }

        FileOutputStream(output).use { out -> document.writeTo(out) }
        document.close()
    }
}
