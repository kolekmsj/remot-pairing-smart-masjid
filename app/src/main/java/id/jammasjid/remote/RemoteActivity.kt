package id.jammasjid.remote

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class RemoteActivity : Activity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isDestroyedFlag = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            val scroll = ScrollView(this).apply {
                setBackgroundColor(Color.parseColor("#0B192C"))
            }

            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(36, 36, 36, 36)
            }

            val tvTitle = TextView(this).apply {
                text = "Remote Pairing Smart Masjid"
                setTextColor(Color.WHITE)
                textSize = 22f
            }

            val etUrl = EditText(this).apply {
                hint = "http://192.168.127.13:8081/remot"
                setText("http://192.168.127.13:8081/remot")
                setTextColor(Color.WHITE)
                setHintTextColor(Color.LTGRAY)
                setBackgroundColor(Color.parseColor("#13294B"))
                setPadding(24, 20, 24, 20)
            }

            val etPin = EditText(this).apply {
                hint = "PIN Pairing (1234)"
                setText("1234")
                setTextColor(Color.WHITE)
                setHintTextColor(Color.LTGRAY)
                setBackgroundColor(Color.parseColor("#13294B"))
                setPadding(24, 20, 24, 20)
            }

            val btnPair = Button(this).apply {
                text = "Hubungkan & Pairing"
                setBackgroundColor(Color.parseColor("#FACC15"))
                setTextColor(Color.parseColor("#0F172A"))
            }

            val tvStatus = TextView(this).apply {
                text = "Belum terhubung. Masukkan IP TV dan PIN, lalu tekan Hubungkan & Pairing."
                setTextColor(Color.parseColor("#E2E8F0"))
                textSize = 15f
                setPadding(16, 24, 16, 16)
            }

            root.addView(tvTitle)
            addSpacer(root, 20)
            root.addView(etUrl)
            addSpacer(root, 14)
            root.addView(etPin)
            addSpacer(root, 18)
            root.addView(btnPair)
            addSpacer(root, 18)
            root.addView(tvStatus)

            scroll.addView(root)
            setContentView(scroll)

            btnPair.setOnClickListener {
                val rawUrl = etUrl.text?.toString()?.trim().orEmpty()
                val pin = etPin.text?.toString()?.trim().orEmpty()
                if (rawUrl.isEmpty()) {
                    tvStatus.text = "Alamat IP / URL TV belum diisi."
                    return@setOnClickListener
                }

                val baseUrl = normalizeBaseUrl(rawUrl)
                tvStatus.text = "Menghubungkan ke $baseUrl/remot ..."

                executor.execute {
                    val result = try {
                        connectAndPair(baseUrl, pin)
                    } catch (e: Throwable) {
                        "Gagal menghubungkan: ${e.localizedMessage ?: e.javaClass.simpleName}"
                    }
                    postUi {
                        tvStatus.text = result
                    }
                }
            }
        } catch (e: Throwable) {
            val fallback = TextView(this).apply {
                text = "Terjadi kendala saat membuka layar: ${e.localizedMessage ?: e.javaClass.simpleName}"
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#0B192C"))
                setPadding(32, 32, 32, 32)
            }
            setContentView(fallback)
        }
    }

    private fun postUi(block: () -> Unit) {
        if (!isDestroyedFlag && !isFinishing) {
            mainHandler.post {
                if (!isDestroyedFlag && !isFinishing) {
                    block()
                }
            }
        }
    }

    private fun addSpacer(parent: LinearLayout, heightDp: Int) {
        val density = resources.displayMetrics.density
        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (heightDp * density).toInt()
            )
        }
        parent.addView(spacer)
    }

    private fun normalizeBaseUrl(input: String): String {
        var url = if (input.startsWith("http://") || input.startsWith("https://")) input else "http://$input"
        url = url.trimEnd('/')
        val suffixes = listOf("/remot", "/remote", "/api/pair", "/pair")
        for (suffix in suffixes) {
            if (url.endsWith(suffix)) {
                url = url.removeSuffix(suffix)
                break
            }
        }
        return url
    }

    private fun connectAndPair(baseUrl: String, pin: String): String {
        return try {
            val remotConn = (URL("$baseUrl/remot").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
            }
            val remotCode = remotConn.responseCode
            remotConn.disconnect()

            if (remotCode !in 200..299) {
                return "Endpoint /remot merespons HTTP $remotCode. Pastikan Jam Masjid Digital aktif di $baseUrl"
            }

            val encodedPin = URLEncoder.encode(pin, "UTF-8")
            val pairConn = (URL("$baseUrl/api/pair?pin=$encodedPin").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
            }
            val code = pairConn.responseCode
            val stream = if (code in 200..299) pairConn.inputStream else pairConn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty().trim()
            pairConn.disconnect()

            if (body.startsWith("{")) {
                val json = JSONObject(body)
                val ok = json.optBoolean("ok", false)
                val msg = json.optString("message", body)
                if (ok) {
                    "Terhubung & Paired ($baseUrl/remot): $msg"
                } else {
                    "Gagal Pairing: $msg"
                }
            } else {
                if (code in 200..299) {
                    "Terhubung ke $baseUrl/remot (HTTP $code)"
                } else {
                    "Respons server tidak terduga (HTTP $code): $body"
                }
            }
        } catch (e: Exception) {
            "Belum terhubung ke $baseUrl/remot: ${e.localizedMessage ?: e.javaClass.simpleName}"
        }
    }

    override fun onDestroy() {
        isDestroyedFlag = true
        mainHandler.removeCallbacksAndMessages(null)
        try {
            executor.shutdownNow()
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }
}
