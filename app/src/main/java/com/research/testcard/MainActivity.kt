package com.research.testcard

import android.content.ContentValues
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.text.method.ScrollingMovementMethod
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import kotlin.random.Random

// Dummy / test card generator for university research only.
// Numbers are Luhn-valid format only. No real bank account behind them.
// Do NOT use for real transactions.

data class Brand(val name: String, val prefix: String, val length: Int, val cvvLen: Int) {
    override fun toString(): String = "$name — $prefix — $length digits"
}

class MainActivity : AppCompatActivity() {

    private var lastFullText: String = ""

    private fun saveTextToDownloads(text: String): String {
        val fileName = "dummy-test-cards.txt"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return "save failed"
                contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                "Downloads/$fileName"
            } else {
                val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val file = File(downloads, fileName)
                FileOutputStream(file).use { it.write(text.toByteArray()) }
                file.absolutePath
            }
        } catch (e: Exception) {
            "save failed: ${e.message}"
        }
    }

    private val brands = listOf(
        Brand("Visa", "4", 16, 3),
        Brand("Mastercard", "51", 16, 3),
        Brand("Amex", "34", 15, 4),
        Brand("Discover", "6011", 16, 3),
        Brand("JCB", "3528", 16, 3),
        Brand("Diners", "36", 14, 3),
        Brand("UnionPay", "62", 16, 3),
        Brand("RuPay", "60", 16, 3)
    )

    // Detect brand from BIN as soon as the user types it.
    private fun detectBrand(bin: String): Brand {
        val b = bin.trim()
        return when {
            b.startsWith("4") -> Brand("Visa", b, 16, 3)
            b.startsWith("51") || b.startsWith("52") || b.startsWith("53") || b.startsWith("54") || b.startsWith("55") -> Brand("Mastercard", b, 16, 3)
            b.startsWith("34") || b.startsWith("37") -> Brand("Amex", b, 15, 4)
            b.startsWith("6011") || b.startsWith("65") -> Brand("Discover", b, 16, 3)
            b.startsWith("35") -> Brand("JCB", b, 16, 3)
            b.startsWith("36") || b.startsWith("38") -> Brand("Diners", b, 14, 3)
            b.startsWith("62") -> Brand("UnionPay", b, 16, 3)
            b.startsWith("60") -> Brand("RuPay", b, 16, 3)
            else -> Brand("Unknown BIN", b, 16, 3)
        }
    }

    private fun luhnCheckDigit(body: String): Int {
        var sum = 0
        var dbl = true
        for (i in body.length - 1 downTo 0) {
            var d = body[i] - '0'
            if (dbl) {
                d *= 2
                if (d > 9) d -= 9
            }
            sum += d
            dbl = !dbl
        }
        return (10 - (sum % 10)) % 10
    }

    private fun pickExpiry(
        mode: String,
        fromDay: Int, fromMonth: Int, fromYear: Int,
        toDay: Int, toMonth: Int, toYear: Int
    ): Pair<Int, Int> {
        if (mode != "Range") {
            val year = Calendar.getInstance().get(Calendar.YEAR) + Random.nextInt(0, 9)
            val month = 1 + Random.nextInt(0, 12)
            return month to year
        }
        // Random date inside the day/month/year range, then use its month/year.
        val from = Calendar.getInstance().apply { set(fromYear, fromMonth - 1, fromDay, 0, 0, 0) }
        val to = Calendar.getInstance().apply { set(toYear, toMonth - 1, toDay, 23, 59, 59) }
        val startMs = minOf(from.timeInMillis, to.timeInMillis)
        val endMs = maxOf(from.timeInMillis, to.timeInMillis)
        val picked = startMs + (Random.nextLong(endMs - startMs + 1))
        val cal = Calendar.getInstance().apply { timeInMillis = picked }
        return (cal.get(Calendar.MONTH) + 1) to cal.get(Calendar.YEAR)
    }

    private fun makeOne(brand: Brand, dateMode: String, fromD: Int, fromM: Int, fromY: Int, toD: Int, toM: Int, toY: Int): String {
        var body = brand.prefix
        while (body.length < brand.length - 1) {
            body += Random.nextInt(0, 10)
        }
        val number = body + luhnCheckDigit(body)
        val (month, year) = pickExpiry(dateMode, fromD, fromM, fromY, toD, toM, toY)
        val cvv = (1..brand.cvvLen).map { Random.nextInt(0, 10) }.joinToString("")
        return "$number|%02d|%02d|$cvv".format(month, year % 100)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val brandSpinner = findViewById<Spinner>(R.id.brandSpinner)
        val binInput = findViewById<EditText>(R.id.binInput)
        val detectedText = findViewById<TextView>(R.id.detectedText)
        val qtyInput = findViewById<EditText>(R.id.qtyInput)
        val dateModeSpinner = findViewById<Spinner>(R.id.dateModeSpinner)
        val fromDay = findViewById<EditText>(R.id.fromDay)
        val fromMonth = findViewById<EditText>(R.id.fromMonth)
        val fromYear = findViewById<EditText>(R.id.fromYear)
        val toDay = findViewById<EditText>(R.id.toDay)
        val toMonth = findViewById<EditText>(R.id.toMonth)
        val toYear = findViewById<EditText>(R.id.toYear)
        val genBtn = findViewById<Button>(R.id.genBtn)
        val copyBtn = findViewById<Button>(R.id.copyBtn)
        val saveBtn = findViewById<Button>(R.id.saveBtn)
        val clearBtn = findViewById<Button>(R.id.clearBtn)
        val output = findViewById<TextView>(R.id.output)
        val outputScroll = findViewById<ScrollView>(R.id.outputScroll)
        val mainScroll = findViewById<ScrollView>(R.id.mainScroll)
        val status = findViewById<TextView>(R.id.status)
        output.movementMethod = ScrollingMovementMethod()

        brandSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, brands)
        dateModeSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("Random", "Range"))
        qtyInput.setText("100")
        fromDay.setText("1"); fromMonth.setText("1"); fromYear.setText("2026")
        toDay.setText("31"); toMonth.setText("12"); toYear.setText("2034")

        // Live BIN detection: as soon as a BIN is typed, show which card it is.
        binInput.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val bin = s.toString().trim()
                if (bin.isEmpty()) {
                    detectedText.text = "No BIN typed — using brand above"
                } else {
                    val detected = detectBrand(bin)
                    detectedText.text = "Detected: ${detected.name} — ${detected.length} digits, CVV ${detected.cvvLen} digits"
                }
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

        genBtn.setOnClickListener {
            val qty = qtyInput.text.toString().toIntOrNull()?.coerceIn(1, 100000) ?: 100
            val bin = binInput.text.toString().trim()
            // BIN wins over the spinner: if a BIN is typed, build from that BIN.
            val brand = if (bin.isNotEmpty()) detectBrand(bin) else brands[brandSpinner.selectedItemPosition]
            val dateMode = dateModeSpinner.selectedItem.toString()
            val fd = fromDay.text.toString().toIntOrNull()?.coerceIn(1, 31) ?: 1
            val fm = fromMonth.text.toString().toIntOrNull()?.coerceIn(1, 12) ?: 1
            val fy = fromYear.text.toString().toIntOrNull() ?: 2026
            val td = toDay.text.toString().toIntOrNull()?.coerceIn(1, 31) ?: 31
            val tm = toMonth.text.toString().toIntOrNull()?.coerceIn(1, 12) ?: 12
            val ty = toYear.text.toString().toIntOrNull() ?: 2034
            val lines = (1..qty).map { makeOne(brand, dateMode, fd, fm, fy, td, tm, ty) }
            lastFullText = lines.joinToString("\n")
            if (qty >= 5000) {
                // Do NOT render 5000+ lines in the UI — it freezes and kicks the user out.
                // Show a 100-line preview only, and save the full amount as a TXT file in Downloads.
                output.text = lines.take(100).joinToString("\n") + "\n\n... preview only (first 100 of $qty) — full $qty cards saved as TXT in Downloads"
                val saved = saveTextToDownloads(lastFullText)
                status.text = "$qty test cards — ${brand.name} (BIN ${brand.prefix}) — preview only, full file: $saved"
                Toast.makeText(this, "Full $qty cards saved as TXT in Downloads", Toast.LENGTH_LONG).show()
            } else {
                output.text = lastFullText
                status.text = "$qty test cards generated — ${brand.name} (BIN ${brand.prefix}) — $dateMode date — dummy data only"
            }
            // Scroll the whole screen down to the results, and the results box to the top.
            outputScroll.post { outputScroll.scrollTo(0, 0) }
            mainScroll.post { mainScroll.scrollTo(0, outputScroll.top) }
        }

        clearBtn.setOnClickListener {
            output.text = ""
            lastFullText = ""
            status.text = "Cleared — ready for new cards"
        }

        copyBtn.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("cards", if (lastFullText.isNotEmpty()) lastFullText else output.text))
            status.text = "Copied"
        }

        saveBtn.setOnClickListener {
            val text = if (lastFullText.isNotEmpty()) lastFullText else output.text.toString()
            if (text.isBlank()) {
                status.text = "Nothing to save — generate cards first"
                Toast.makeText(this, "Nothing to save — generate cards first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            try {
                // Save to Downloads via MediaStore (visible in Files/Downloads).
                // The old getExternalFilesDir() path was hidden from the user.
                val fileName = "dummy-test-cards.txt"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                        put(MediaStore.MediaColumns.MIME_TYPE, "text/plain")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    }
                    val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri == null) throw IllegalStateException("Could not create file in Downloads")
                    contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                    status.text = "Saved to Downloads/$fileName"
                    Toast.makeText(this, "Saved to Downloads/$fileName", Toast.LENGTH_LONG).show()
                } else {
                    val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                    val file = File(downloads, fileName)
                    FileOutputStream(file).use { it.write(text.toByteArray()) }
                    status.text = "Saved to ${file.absolutePath}"
                    Toast.makeText(this, "Saved to ${file.absolutePath}", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                status.text = "Save failed: ${e.message}"
                Toast.makeText(this, "Save failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
