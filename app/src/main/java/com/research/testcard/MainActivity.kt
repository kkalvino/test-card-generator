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
    private var pendingSaveText: String? = null

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001) {
            val status = findViewById<TextView>(R.id.status)
            val text = pendingSaveText
            pendingSaveText = null
            if (grantResults.isNotEmpty() && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED && !text.isNullOrBlank()) {
                val saved = saveTextToDownloads(text)
                status.text = "Saved: $saved"
                Toast.makeText(this, "Saved: $saved", Toast.LENGTH_LONG).show()
            } else {
                status.text = "Storage permission denied — cannot save to Downloads on this Android version"
                Toast.makeText(this, "Storage permission denied", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun saveTextToDownloads(text: String): String {
        val fileName = "dummy-test-cards-" + java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date()) + ".txt"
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
        Brand("RuPay", "60", 16, 3),
        Brand("Maestro", "6759", 16, 3)
    )

    // Detect brand from BIN as soon as the user types it.
    private fun detectBrand(bin: String): Brand {
        val b = bin.filter { it.isDigit() }
        val first2 = b.take(2).toIntOrNull() ?: -1
        val first3 = b.take(3).toIntOrNull() ?: -1
        val first4 = b.take(4).toIntOrNull() ?: -1
        val first6 = b.take(6).toIntOrNull() ?: -1
        return when {
            b.startsWith("4") -> Brand("Visa", b, 16, 3)
            first2 in 51..55 || first4 in 2221..2720 -> Brand("Mastercard", b, 16, 3)
            b.startsWith("34") || b.startsWith("37") -> Brand("Amex", b, 15, 4)
            b.startsWith("6011") || b.startsWith("65") || first3 in 644..649 -> Brand("Discover", b, 16, 3)
            first4 in 3528..3589 -> Brand("JCB", b, 16, 3)
            first3 in 300..305 || b.startsWith("3095") || b.startsWith("36") || b.startsWith("38") || b.startsWith("39") -> Brand("Diners", b, 14, 3)
            b.startsWith("5018") || b.startsWith("5020") || b.startsWith("5038") || b.startsWith("5893") || b.startsWith("6304") || b.startsWith("6759") || b.startsWith("6761") || b.startsWith("6762") || b.startsWith("6763") -> Brand("Maestro", b, 16, 3)
            b.startsWith("62") -> Brand("UnionPay", b, 16, 3)
            b.startsWith("60") || b.startsWith("81") || b.startsWith("82") || b.startsWith("508") -> Brand("RuPay", b, 16, 3)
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

    private fun fullYearStart(): Int {
        val now = Calendar.getInstance()
        return if (now.get(Calendar.MONTH) == 0) now.get(Calendar.YEAR) else now.get(Calendar.YEAR) + 1
    }

    private fun pickExpiry(
        mode: String,
        fromDay: Int, fromMonth: Int, fromYear: Int,
        toDay: Int, toMonth: Int, toYear: Int,
        distribution: String = "Uniform time"
    ): Pair<Int, Int> {
        if (mode != "Range") {
            // Random: full years only, equal weight per year and per month.
            // The partial current year is excluded and this is stated in status.
            val startYear = fullYearStart()
            val year = startYear + Random.nextInt(0, 9)
            val month = 1 + Random.nextInt(0, 12)
            return month to year
        }
        if (distribution == "Uniform years") {
            // Only full years fully inside [from, to], and not in the past.
            val startYear = fullYearStart()
            val years = (fromYear..toYear).filter { y ->
                y >= startYear &&
                (y > fromYear || (fromMonth == 1 && fromDay == 1)) &&
                (y < toYear || (toMonth == 12 && toDay == 31))
            }
            require(years.isNotEmpty()) { "No full year inside this range for Uniform years — widen the range or use Uniform time" }
            val year = years[Random.nextInt(0, years.size)]
            val month = 1 + Random.nextInt(0, 12)
            return month to year
        }
        // Random date inside the day/month/year range, then use its month/year.
        // Strict calendar: 31 Feb is an error, not silently rolled into March.
        fun strictCal(y: Int, m: Int, d: Int, endOfDay: Boolean): Calendar {
            require(m in 1..12) { "Invalid month: $m" }
            val leap = (y % 4 == 0 && y % 100 != 0) || y % 400 == 0
            val daysInMonth = when (m) {
                2 -> if (leap) 29 else 28
                4, 6, 9, 11 -> 30
                else -> 31
            }
            require(d in 1..daysInMonth) { "Invalid date: $y-$m-$d does not exist" }
            val cal = Calendar.getInstance()
            cal.isLenient = false
            cal.clear()
            if (endOfDay) cal.set(y, m - 1, d, 23, 59, 59) else cal.set(y, m - 1, d, 0, 0, 0)
            cal.timeInMillis // throws on invalid date
            return cal
        }
        val from = strictCal(fromYear, fromMonth, fromDay, false)
        val to = strictCal(toYear, toMonth, toDay, true)
        require(from.timeInMillis <= to.timeInMillis) { "From date must be before To date" }
        // Never generate an expired card: start no earlier than the current month.
        val now = Calendar.getInstance()
        val thisMonth = strictCal(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, 1, false)
        val startMs = maxOf(from.timeInMillis, thisMonth.timeInMillis)
        require(startMs <= to.timeInMillis) { "Date range is in the past" }
        val span = to.timeInMillis - startMs + 1
        val picked = startMs + Random.nextLong(span)
        val cal = Calendar.getInstance().apply { timeInMillis = picked }
        return (cal.get(Calendar.MONTH) + 1) to cal.get(Calendar.YEAR)
    }

    private fun randomPrefix(brandName: String, fallback: String): String = when (brandName) {
        "Visa" -> "4"
        "Mastercard" -> if (Random.nextBoolean()) (51 + Random.nextInt(0, 5)).toString() else (2221 + Random.nextInt(0, 500)).toString()
        "Amex" -> if (Random.nextBoolean()) "34" else "37"
        "Discover" -> listOf("6011", "65", (644 + Random.nextInt(0, 6)).toString()).random()
        "JCB" -> (3528 + Random.nextInt(0, 62)).toString()
        "Diners" -> listOf((300 + Random.nextInt(0, 6)).toString(), "3095", "36", "38", "39").random()
        "UnionPay" -> "62"
        "RuPay" -> listOf("60", "81", "82", "508").random()
        "Maestro" -> listOf("5018", "5020", "5038", "5893", "6304", "6759", "6761", "6762", "6763").random()
        else -> fallback
    }

    private fun makeOne(brand: Brand, dateMode: String, fromD: Int, fromM: Int, fromY: Int, toD: Int, toM: Int, toY: Int, randomizePrefix: Boolean = false, distribution: String = "Uniform time"): String {
        var body = if (randomizePrefix) randomPrefix(brand.name, brand.prefix) else brand.prefix
        while (body.length < brand.length - 1) {
            body += Random.nextInt(0, 10)
        }
        val number = body + luhnCheckDigit(body)
        val (month, year) = pickExpiry(dateMode, fromD, fromM, fromY, toD, toM, toY, distribution)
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
        val distSpinner = findViewById<Spinner>(R.id.distSpinner)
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
        distSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, listOf("Uniform time", "Uniform years"))
        qtyInput.setText("100")
        fromDay.setText("1"); fromMonth.setText("1"); fromYear.setText("2026")
        toDay.setText("31"); toMonth.setText("12"); toYear.setText("2034")

        // Live BIN detection: as soon as a BIN is typed, show which card it is.
        binInput.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val bin = s.toString().filter { it.isDigit() }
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
            val qtyRaw = qtyInput.text.toString().toIntOrNull()
            if (qtyRaw == null || qtyRaw < 1 || qtyRaw > 100000) {
                status.text = "Quantity must be 1 to 100000"
                Toast.makeText(this, "Quantity must be 1 to 100000", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val qty = qtyRaw
            val bin = binInput.text.toString().filter { it.isDigit() }
            // BIN wins over the spinner: if a BIN is typed, build from that BIN.
            // From the spinner, pick a random valid prefix for the brand (not always 51 etc).
            val brand = if (bin.isNotEmpty()) detectBrand(bin) else brands[brandSpinner.selectedItemPosition]
            val randomizePrefix = bin.isEmpty()
            if (bin.isNotEmpty() && bin.length >= brand.length) {
                status.text = "BIN is too long: ${brand.name} is ${brand.length} digits, BIN must be shorter"
                Toast.makeText(this, "BIN is too long for ${brand.name} (${brand.length} digits)", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            // N1: with a long BIN only few unique numbers exist. Say so, do not silently deliver less.
            val freeDigits = brand.length - 1 - brand.prefix.length
            var maxPossible = 1L
            repeat(freeDigits) { maxPossible *= 10L }
            if (qty.toLong() > maxPossible) {
                status.text = "Only $maxPossible unique cards possible with BIN ${brand.prefix} — reduce quantity or shorten BIN"
                Toast.makeText(this, "Only $maxPossible unique cards possible with this BIN", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val dateMode = dateModeSpinner.selectedItem.toString()
            val distribution = distSpinner.selectedItem.toString()
            val fd = fromDay.text.toString().toIntOrNull()?.coerceIn(1, 31) ?: 1
            val fm = fromMonth.text.toString().toIntOrNull()?.coerceIn(1, 12) ?: 1
            val fy = fromYear.text.toString().toIntOrNull() ?: 2026
            val td = toDay.text.toString().toIntOrNull()?.coerceIn(1, 31) ?: 31
            val tm = toMonth.text.toString().toIntOrNull()?.coerceIn(1, 12) ?: 12
            val ty = toYear.text.toString().toIntOrNull() ?: 2034

            val dateNote = when {
                dateMode != "Range" -> "Date: Random full years ${fullYearStart()}–${fullYearStart() + 8} (partial current year excluded)"
                distribution == "Uniform years" -> {
                    val startYear = fullYearStart()
                    val years = (fy..ty).filter { y -> y >= startYear && (y > fy || (fm == 1 && fd == 1)) && (y < ty || (tm == 12 && td == 31)) }
                    if (years.isEmpty()) "Date: Uniform years — no full year in range"
                    else "Date: years-uniform over ${years.first()}–${years.last()}" + if (years.first() > fy || years.last() < ty) " (partial years in range excluded)" else ""
                }
                else -> "Date: time-uniform over range"
            }
            // Generate on a background thread so 5000-100000 does not freeze the UI.
            genBtn.isEnabled = false
            status.text = "Generating $qty cards..."
            Thread {
                try {
                    val seen = HashSet<String>(qty * 2)
                    val lines = ArrayList<String>(qty)
                    var guard = 0
                    while (lines.size < qty && guard < qty * 20 + 1000) {
                        guard++
                        val line = makeOne(brand, dateMode, fd, fm, fy, td, tm, ty, randomizePrefix, distribution)
                        val number = line.substringBefore("|")
                        if (seen.add(number)) lines.add(line)
                    }
                    val fullText = lines.joinToString("\n")
                    runOnUiThread {
                        lastFullText = fullText
                        genBtn.isEnabled = true
                        if (qty >= 5000) {
                            // Do NOT render 5000+ lines in the UI — it freezes and kicks the user out.
                            output.text = lines.take(100).joinToString("\n") + "\n\n... preview only (first 100 of $qty) — full $qty cards saved as TXT in Downloads"
                            val saved = saveTextToDownloads(lastFullText)
                            status.text = "${lines.size} unique test cards — ${brand.name} (BIN typed/prefix: ${brand.prefix}) — preview only, full file: $saved — $dateNote"
                            Toast.makeText(this, "Full $qty cards saved as TXT in Downloads", Toast.LENGTH_LONG).show()
                        } else {
                            output.text = lastFullText
                            status.text = "${lines.size} unique test cards generated — ${brand.name} (BIN typed/prefix: ${brand.prefix}) — $dateNote — dummy data only"
                        }
                        outputScroll.post { outputScroll.scrollTo(0, 0) }
                        mainScroll.post { mainScroll.scrollTo(0, outputScroll.top) }
                    }
                } catch (e: Exception) {
                    runOnUiThread {
                        genBtn.isEnabled = true
                        status.text = "Generation failed: ${e.message}"
                        Toast.makeText(this, "Generation failed: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }.start()
        }

        clearBtn.setOnClickListener {
            output.text = ""
            lastFullText = ""
            status.text = "Cleared — ready for new cards"
        }

        copyBtn.setOnClickListener {
            val text = if (lastFullText.isNotEmpty()) lastFullText else output.text.toString()
            if (text.isBlank()) {
                status.text = "Nothing to copy — generate cards first"
                return@setOnClickListener
            }
            if (text.length > 500000) {
                status.text = "Too large to copy (${text.length} chars) — use Save as TXT instead"
                Toast.makeText(this, "Too large to copy — use Save as TXT", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("cards", text))
            status.text = "Copied"
        }

        saveBtn.setOnClickListener {
            val text = if (lastFullText.isNotEmpty()) lastFullText else output.text.toString()
            if (text.isBlank()) {
                status.text = "Nothing to save — generate cards first"
                Toast.makeText(this, "Nothing to save — generate cards first", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                pendingSaveText = text
                requestPermissions(arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE), 1001)
                status.text = "Storage permission needed to save to Downloads"
                return@setOnClickListener
            }
            val saved = saveTextToDownloads(text)
            status.text = "Saved: $saved"
            Toast.makeText(this, "Saved: $saved", Toast.LENGTH_LONG).show()
        }
    }
}
