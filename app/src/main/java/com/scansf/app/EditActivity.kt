package com.scansf.app

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.io.File

class EditActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_IMAGE_PATH = "image_path"
        const val EXTRA_PAGE_PATH = "page_path"
    }

    private lateinit var imageView: ImageView
    private lateinit var sbBrightness: SeekBar
    private lateinit var sbContrast: SeekBar
    private var original: Bitmap? = null
    private var modeBitmap: Bitmap? = null
    private var displayBitmap: Bitmap? = null

    private val signLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val path = result.data?.getStringExtra(SignatureActivity.EXTRA_SIGNATURE_PATH)
            val signature = path?.let { BitmapFactory.decodeFile(it) }
            val page = modeBitmap
            if (signature != null && page != null) {
                modeBitmap = ImageUtils.overlaySignature(page, signature)
                refreshDisplay()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit)

        imageView = findViewById(R.id.imgPreview)
        sbBrightness = findViewById(R.id.sbBrightness)
        sbContrast = findViewById(R.id.sbContrast)

        val path = intent.getStringExtra(EXTRA_IMAGE_PATH)
        val bitmap = path?.let { ImageUtils.loadScaled(it) }
        if (bitmap == null) {
            Toast.makeText(this, "Could not load image", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        original = bitmap
        modeBitmap = bitmap
        refreshDisplay()

        val seekListener = object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                refreshDisplay()
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        }
        sbBrightness.setOnSeekBarChangeListener(seekListener)
        sbContrast.setOnSeekBarChangeListener(seekListener)

        findViewById<Button>(R.id.btnRotate).setOnClickListener {
            modeBitmap?.let {
                modeBitmap = ImageUtils.rotate(it, 90f)
                refreshDisplay()
            }
        }
        findViewById<Button>(R.id.btnOriginal).setOnClickListener {
            original?.let {
                modeBitmap = it
                sbBrightness.progress = 100
                sbContrast.progress = 100
                refreshDisplay()
            }
        }
        findViewById<Button>(R.id.btnGray).setOnClickListener {
            modeBitmap?.let {
                modeBitmap = ImageUtils.grayscale(it)
                refreshDisplay()
            }
        }
        findViewById<Button>(R.id.btnBW).setOnClickListener {
            modeBitmap?.let {
                modeBitmap = ImageUtils.blackWhite(it)
                refreshDisplay()
            }
        }
        findViewById<Button>(R.id.btnColor).setOnClickListener {
            modeBitmap?.let {
                modeBitmap = ImageUtils.enhanceColor(it)
                refreshDisplay()
            }
        }
        findViewById<Button>(R.id.btnSign).setOnClickListener {
            signLauncher.launch(Intent(this, SignatureActivity::class.java))
        }
        findViewById<Button>(R.id.btnOcr).setOnClickListener { runOcr() }
        findViewById<Button>(R.id.btnSavePage).setOnClickListener { savePage() }
    }

    private fun refreshDisplay() {
        val base = modeBitmap ?: return
        val brightness = sbBrightness.progress - 100f
        val contrast = sbContrast.progress / 100f
        displayBitmap = ImageUtils.adjust(base, brightness, contrast)
        imageView.setImageBitmap(displayBitmap)
    }

    private fun runOcr() {
        val bitmap = displayBitmap ?: return
        val image = InputImage.fromBitmap(bitmap, 0)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { result ->
                val intent = Intent(this, OcrActivity::class.java).apply {
                    putExtra(OcrActivity.EXTRA_TEXT, result.text)
                }
                startActivity(intent)
            }
            .addOnFailureListener { error ->
                Toast.makeText(this, "OCR failed: ${error.message}", Toast.LENGTH_SHORT).show()
            }
    }

    private fun savePage() {
        val bitmap = displayBitmap ?: return
        val dir = File(filesDir, "current").apply { mkdirs() }
        val file = File(dir, "page_${System.currentTimeMillis()}.jpg")
        ImageUtils.saveJpeg(bitmap, file)
        setResult(RESULT_OK, Intent().apply { putExtra(EXTRA_PAGE_PATH, file.absolutePath) })
        finish()
    }
}
