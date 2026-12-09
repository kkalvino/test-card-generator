package com.research.testcard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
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

    private fun makeOne(brand: Brand): String {
        var body = brand.prefix
        while (body.length < brand.length - 1) {
            body += Random.nextInt(0, 10)
        }
        val number = body + luhnCheckDigit(body)
        val year = Calendar.getInstance().get(Calendar.YEAR) + Random.nextInt(0, 9)
        val month = 1 + Random.nextInt(0, 12)
        val cvv = (1..brand.cvvLen).map { Random.nextInt(0, 10) }.joinToString("")
        return "$number|%02d|%02d|$cvv".format(month, year % 100)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val brandSpinner = findViewById<Spinner>(R.id.brandSpinner)
        val qtyInput = findViewById<EditText>(R.id.qtyInput)
        val genBtn = findViewById<Button>(R.id.genBtn)
        val copyBtn = findViewById<Button>(R.id.copyBtn)
        val saveBtn = findViewById<Button>(R.id.saveBtn)
        val output = findViewById<TextView>(R.id.output)
        val status = findViewById<TextView>(R.id.status)

        brandSpinner.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, brands)
        qtyInput.setText("100")

        genBtn.setOnClickListener {
            val qty = qtyInput.text.toString().toIntOrNull()?.coerceIn(1, 100000) ?: 100
            val brand = brands[brandSpinner.selectedItemPosition]
            val lines = (1..qty).map { makeOne(brand) }
            output.text = lines.joinToString("\n")
            status.text = "$qty test cards generated — ${brand.name} — dummy data only"
        }

        copyBtn.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("cards", output.text))
            status.text = "Copied"
        }

        saveBtn.setOnClickListener {
            val file = File(getExternalFilesDir(null), "dummy-test-cards.txt")
            FileOutputStream(file).use { it.write(output.text.toString().toByteArray()) }
            status.text = "Saved to ${file.absolutePath}"
        }
    }
}
