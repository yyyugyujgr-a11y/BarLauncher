package com.barlauncher

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory

class WifiScanActivity : Activity() {
    private lateinit var scanner: DecoratedBarcodeView
    private lateinit var result: TextView
    private var password = ""
    private var started = false

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun parse(raw: String): Triple<String, String, String>? {
        if (!raw.startsWith("WIFI:")) return null
        val body = raw.substring(5)
        val map = HashMap<String, String>()
        val key = StringBuilder()
        val value = StringBuilder()
        var inValue = false
        var i = 0
        while (i < body.length) {
            val ch = body[i]
            if (ch == '\\' && i + 1 < body.length) {
                (if (inValue) value else key).append(body[i + 1])
                i += 2
                continue
            }
            if (!inValue && ch == ':') {
                inValue = true
            } else if (inValue && ch == ';') {
                map[key.toString()] = value.toString()
                key.clear()
                value.clear()
                inValue = false
            } else if (!inValue && ch == ';') {
                key.clear()
            } else {
                (if (inValue) value else key).append(ch)
            }
            i++
        }
        val name = map["S"] ?: return null
        return Triple(name, map["P"] ?: "", map["T"] ?: "")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(12), dp(12), dp(12), dp(12))
        root.setBackgroundColor(Color.parseColor("#1A1A1A"))

        scanner = DecoratedBarcodeView(this)
        scanner.barcodeView.decoderFactory = DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE))
        scanner.setStatusText("وجّه الكاميرا إلى رمز QR الخاص بالواي فاي")
        root.addView(scanner, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(340)))

        result = TextView(this)
        result.textSize = 16f
        result.setTextColor(Color.WHITE)
        result.gravity = Gravity.CENTER
        result.setPadding(0, dp(12), 0, dp(8))
        result.text = "بانتظار الرمز..."
        result.setOnClickListener {
            if (password.isNotEmpty()) {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("wifi", password))
                Toast.makeText(this, "تم نسخ كلمة السر", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(result, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        val close = TextView(this)
        close.text = "إغلاق"
        close.textSize = 15f
        close.setTextColor(Color.BLACK)
        close.setBackgroundColor(Color.WHITE)
        close.gravity = Gravity.CENTER
        close.setOnClickListener { finish() }
        root.addView(close, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)))

        setContentView(root)
        window.setLayout(
            (resources.displayMetrics.widthPixels * 0.94).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )

        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startScan()
        } else {
            requestPermissions(arrayOf(Manifest.permission.CAMERA), 77)
        }
    }

    private fun startScan() {
        started = true
        scanner.decodeContinuous(BarcodeCallback { res ->
            val text = res.text ?: return@BarcodeCallback
            val p = parse(text)
            if (p != null) {
                password = p.second
                val pass = if (p.second.isEmpty()) "(بدون كلمة سر)" else p.second
                result.text = "الشبكة: " + p.first + "\nكلمة السر: " + pass + "\n\n(اضغط هنا لنسخ الكلمة)"
            }
        })
        scanner.resume()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        if (code == 77 && res.isNotEmpty() && res[0] == PackageManager.PERMISSION_GRANTED) {
            startScan()
        } else {
            result.text = "لم تُمنح صلاحية الكاميرا"
        }
    }

    override fun onResume() {
        super.onResume()
        if (started) scanner.resume()
    }

    override fun onPause() {
        super.onPause()
        if (started) scanner.pause()
    }
}
