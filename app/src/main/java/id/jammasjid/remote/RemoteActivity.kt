package id.jammasjid.remote

import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class RemoteActivity : AppCompatActivity() {

    private val executor = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_remote)

        val etUrl = findViewById<EditText>(R.id.etTvUrl)
        val etPin = findViewById<EditText>(R.id.etPin)
        val btnPair = findViewById<Button>(R.id.btnPair)
        val tvStatus = findViewById<TextView>(R.id.tvStatus)

        etUrl.setText("http://192.168.127.13:8081/remot")
        etPin.setText("1234")

        btnPair.setOnClickListener {
            val rawUrl = etUrl.text.toString().trim()
            val pin = etPin.text.toString().trim()
            val baseUrl = normalizeBaseUrl(rawUrl)

            tvStatus.text = "Menghubungkan ke $baseUrl/remot ..."

            executor.execute {
                val result = connectAndPair(baseUrl, pin)
                runOnUiThread {
                    tvStatus.text = result
                }
            }
        }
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
            // Cek endpoint /remot terlebih dahulu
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

            // Kirim PIN pairing ke /api/pair
            val encodedPin = URLEncoder.encode(pin, "UTF-8")
            val pairConn = (URL("$baseUrl/api/pair?pin=$encodedPin").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 4000
            }
            val code = pairConn.responseCode
            val stream = if (code in 200..299) pairConn.inputStream else pairConn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            pairConn.disconnect()

            val json = JSONObject(body)
            val ok = json.optBoolean("ok", false)
            val msg = json.optString("message", body)
            if (ok) {
                "Terhubung & Paired ($baseUrl/remot): $msg"
            } else {
                "Gagal Pairing: $msg"
            }
        } catch (e: Exception) {
            "Belum terhubung ke $baseUrl/remot: ${e.localizedMessage ?: e.javaClass.simpleName}"
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        executor.shutdown()
    }
}
