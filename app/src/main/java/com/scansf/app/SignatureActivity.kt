package com.scansf.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream

class SignatureActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SIGNATURE_PATH = "signature_path"
    }

    private lateinit var signatureView: SignatureView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }
        val title = TextView(this).apply {
            text = "Draw your signature"
            textSize = 20f
        }
        signatureView = SignatureView(this)
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val clearButton = Button(this).apply {
            text = "Clear"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val saveButton = Button(this).apply {
            text = "Save signature"
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        clearButton.setOnClickListener { signatureView.clear() }
        saveButton.setOnClickListener { saveSignature() }

        buttons.addView(clearButton)
        buttons.addView(saveButton)
        root.addView(title)
        root.addView(
            signatureView,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )
        root.addView(buttons)
        setContentView(root)
    }

    private fun saveSignature() {
        if (!signatureView.hasDrawing) {
            Toast.makeText(this, "Draw a signature first", Toast.LENGTH_SHORT).show()
            return
        }
        val bitmap = signatureView.toBitmap()
        val file = File(cacheDir, "signature_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        setResult(RESULT_OK, Intent().apply { putExtra(EXTRA_SIGNATURE_PATH, file.absolutePath) })
        finish()
    }

    class SignatureView(context: Context) : View(context) {
        private val path = Path()
        private val paint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 7f
            style = Paint.Style.STROKE
            strokeJoin = Paint.Join.ROUND
            strokeCap = Paint.Cap.ROUND
            isAntiAlias = true
        }
        var hasDrawing: Boolean = false
            private set

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawPath(path, paint)
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    path.moveTo(event.x, event.y)
                    hasDrawing = true
                }
                MotionEvent.ACTION_MOVE -> path.lineTo(event.x, event.y)
                else -> return super.onTouchEvent(event)
            }
            invalidate()
            return true
        }

        fun clear() {
            path.reset()
            hasDrawing = false
            invalidate()
        }

        fun toBitmap(): Bitmap {
            val bitmap = Bitmap.createBitmap(
                width.coerceAtLeast(1),
                height.coerceAtLeast(1),
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bitmap)
            draw(canvas)
            return bitmap
        }
    }
}
