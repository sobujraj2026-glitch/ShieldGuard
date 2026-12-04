package com.scansf.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class OcrActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_TEXT = "ocr_text"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ocr)

        val text = intent.getStringExtra(EXTRA_TEXT).orEmpty()
        val textView = findViewById<TextView>(R.id.tvOcrText)
        textView.text = if (text.isBlank()) "No text found" else text

        findViewById<Button>(R.id.btnCopy).setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("ScanSF OCR", text))
            Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show()
        }
    }
}
