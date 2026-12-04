package com.scansf.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File

class MainActivity : AppCompatActivity() {

    private val currentPages = mutableListOf<File>()
    private var displayedDocs: List<File> = emptyList()
    private lateinit var tvPages: TextView
    private lateinit var listPages: ListView
    private lateinit var listDocs: ListView
    private lateinit var etPdfName: EditText
    private lateinit var etSearch: EditText
    private var pendingCapture: File? = null
    private var idMode: Boolean = false
    private var idPagesCollected: Int = 0

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCapture
        if (success && file != null && file.exists()) {
            openEditor(file)
        } else {
            idMode = false
            toast("Scan cancelled")
        }
    }

    private val importLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val file = copyToCache(uri)
        if (file != null) openEditor(file) else toast("Could not import image")
    }

    private val editLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val path = result.data?.getStringExtra(EditActivity.EXTRA_PAGE_PATH)
            if (!path.isNullOrBlank()) {
                currentPages.add(File(path))
                updatePagesUi()
                if (idMode) {
                    idPagesCollected++
                    if (idPagesCollected == 1) {
                        toast("Now scan the back side")
                        startCamera()
                    } else {
                        combineLastTwoPages()
                        idMode = false
                        toast("ID card page ready")
                    }
                } else {
                    toast("Page added")
                }
            }
        } else {
            idMode = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvPages = findViewById(R.id.tvPages)
        listPages = findViewById(R.id.listPages)
        listDocs = findViewById(R.id.listDocs)
        etPdfName = findViewById(R.id.etPdfName)
        etSearch = findViewById(R.id.etSearch)

        findViewById<Button>(R.id.btnScan).setOnClickListener {
            idMode = false
            startCamera()
        }
        findViewById<Button>(R.id.btnImport).setOnClickListener {
            idMode = false
            importLauncher.launch("image/*")
        }
        findViewById<Button>(R.id.btnIdCard).setOnClickListener {
            idMode = true
            idPagesCollected = 0
            toast("Scan the front side")
            startCamera()
        }
        findViewById<Button>(R.id.btnPdf).setOnClickListener { createPdf() }
        findViewById<Button>(R.id.btnClear).setOnClickListener {
            currentPages.forEach { it.delete() }
            currentPages.clear()
            updatePagesUi()
        }

        listPages.setOnItemLongClickListener { _, _, position, _ ->
            if (position in currentPages.indices) {
                currentPages.removeAt(position).delete()
                updatePagesUi()
                toast("Page deleted")
            }
            true
        }

        listDocs.setOnItemClickListener { _, _, position, _ ->
            if (position in displayedDocs.indices) openPdf(displayedDocs[position])
        }
        listDocs.setOnItemLongClickListener { _, _, position, _ ->
            if (position in displayedDocs.indices) showDocumentOptions(displayedDocs[position])
            true
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) = refreshDocuments()
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        })

        updatePagesUi()
        refreshDocuments()
    }

    private fun startCamera() {
        val file = File(cacheDir, "capture_${System.currentTimeMillis()}.jpg")
        pendingCapture = file
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        cameraLauncher.launch(uri)
    }

    private fun copyToCache(uri: Uri): File? {
        return try {
            val file = File(cacheDir, "import_${System.currentTimeMillis()}.jpg")
            contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output) }
            }
            file
        } catch (e: Exception) {
            null
        }
    }

    private fun openEditor(file: File) {
        val intent = Intent(this, EditActivity::class.java).apply {
            putExtra(EditActivity.EXTRA_IMAGE_PATH, file.absolutePath)
        }
        editLauncher.launch(intent)
    }

    private fun combineLastTwoPages() {
        if (currentPages.size < 2) return
        val second = currentPages.removeAt(currentPages.lastIndex)
        val first = currentPages.removeAt(currentPages.lastIndex)
        val firstBitmap = ImageUtils.loadScaled(first.absolutePath, 1400)
        val secondBitmap = ImageUtils.loadScaled(second.absolutePath, 1400)
        if (firstBitmap == null || secondBitmap == null) {
            currentPages.add(first)
            currentPages.add(second)
            updatePagesUi()
            return
        }
        val combined = ImageUtils.combineVertical(firstBitmap, secondBitmap)
        val dir = File(filesDir, "current").apply { mkdirs() }
        val output = File(dir, "idcard_${System.currentTimeMillis()}.jpg")
        ImageUtils.saveJpeg(combined, output)
        first.delete()
        second.delete()
        currentPages.add(output)
        updatePagesUi()
    }

    private fun createPdf() {
        if (currentPages.isEmpty()) {
            toast("Add at least one page first")
            return
        }
        val dir = File(filesDir, "documents").apply { mkdirs() }
        val typedName = etPdfName.text.toString().trim()
        val baseName = if (typedName.isBlank()) {
            "ScanSF_${System.currentTimeMillis()}"
        } else {
            typedName.replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifBlank { "ScanSF" }
        }
        var output = File(dir, "$baseName.pdf")
        if (output.exists()) {
            output = File(dir, "${baseName}_${System.currentTimeMillis()}.pdf")
        }
        try {
            PdfUtils.createPdf(currentPages.toList(), output)
            currentPages.forEach { it.delete() }
            currentPages.clear()
            etPdfName.text.clear()
            updatePagesUi()
            refreshDocuments()
            toast("PDF created")
        } catch (e: Exception) {
            toast("PDF failed: ${e.message}")
        }
    }

    private fun documents(): List<File> {
        val dir = File(filesDir, "documents")
        return dir.listFiles { file -> file.extension.equals("pdf", true) }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    private fun refreshDocuments() {
        val query = etSearch.text.toString().trim().lowercase()
        displayedDocs = documents().filter {
            query.isBlank() || it.name.lowercase().contains(query)
        }
        val names = displayedDocs.map { it.name }
        listDocs.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, names)
    }

    private fun showDocumentOptions(file: File) {
        val options = arrayOf("Open", "Share", "Rename", "Delete")
        AlertDialog.Builder(this)
            .setTitle(file.name)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> openPdf(file)
                    1 -> sharePdf(file)
                    2 -> renameDocument(file)
                    3 -> {
                        file.delete()
                        refreshDocuments()
                        toast("Deleted")
                    }
                }
            }
            .show()
    }

    private fun renameDocument(file: File) {
        val input = EditText(this).apply {
            setText(file.nameWithoutExtension)
            setSelection(text.length)
        }
        AlertDialog.Builder(this)
            .setTitle("Rename document")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val newName = input.text.toString().trim()
                    .replace(Regex("[^A-Za-z0-9 _-]"), "")
                    .trim()
                if (newName.isNotBlank()) {
                    val target = File(file.parentFile, "$newName.pdf")
                    if (!target.exists() && file.renameTo(target)) {
                        refreshDocuments()
                        toast("Renamed")
                    } else {
                        toast("Could not rename")
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openPdf(file: File) {
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            toast("No PDF viewer found")
        }
    }

    private fun sharePdf(file: File) {
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, "Share PDF"))
    }

    private fun updatePagesUi() {
        tvPages.text = "Pages ready: ${currentPages.size}"
        val labels = currentPages.mapIndexed { index, _ -> "Page ${index + 1}" }
        listPages.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
}
