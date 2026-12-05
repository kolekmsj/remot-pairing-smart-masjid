package id.jammasjid.remote

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class RemoteActivity : Activity() {

    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    private var isDestroyedFlag = false

    private var selectedUri: Uri? = null
    private var selectedFileName: String = "background_tv.jpg"
    private var tvStatusView: TextView? = null
    private var tvFileNameView: TextView? = null
    private var etUrlView: EditText? = null
    private var etPinView: EditText? = null

    companion object {
        private const val REQ_PICK_IMAGE = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            val scroll = ScrollView(this).apply {
                setBackgroundColor(Color.parseColor("#0B192C"))
            }

            val root = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(32, 32, 32, 48)
            }

            val tvTitle = TextView(this).apply {
                text = "Remote Pairing Smart Masjid"
                setTextColor(Color.WHITE)
                textSize = 22f
            }

            val tvStatus = TextView(this).apply {
                text = "Status: Belum terhubung"
                setTextColor(Color.parseColor("#FACC15"))
                textSize = 15f
                setPadding(16, 16, 16, 16)
                setBackgroundColor(Color.parseColor("#13294B"))
            }
            tvStatusView = tvStatus

            val etUrl = EditText(this).apply {
                hint = "http://192.168.127.13:8081/remot"
                setText("http://192.168.127.13:8081/remot")
                setTextColor(Color.WHITE)
                setHintTextColor(Color.LTGRAY)
                setBackgroundColor(Color.parseColor("#13294B"))
                setPadding(24, 18, 24, 18)
            }
            etUrlView = etUrl

            val etPin = EditText(this).apply {
                hint = "PIN Pairing"
                setText("5660")
                setTextColor(Color.WHITE)
                setHintTextColor(Color.LTGRAY)
                setBackgroundColor(Color.parseColor("#13294B"))
                setPadding(24, 18, 24, 18)
            }
            etPinView = etPin

            val btnPair = Button(this).apply {
                text = "Hubungkan & Pairing"
                setBackgroundColor(Color.parseColor("#FACC15"))
                setTextColor(Color.parseColor("#0F172A"))
            }

            val tvMenuHeader = TextView(this).apply {
                text = "Menu Kontrol TV Masjid"
                setTextColor(Color.WHITE)
                textSize = 18f
            }

            val btnModeJam = Button(this).apply {
                text = "Mode Jam & Jadwal Salat"
                setBackgroundColor(Color.parseColor("#1E3A8A"))
                setTextColor(Color.WHITE)
            }

            val btnModeSlideshow = Button(this).apply {
                text = "Mode Slideshow Foto"
                setBackgroundColor(Color.parseColor("#1E3A8A"))
                setTextColor(Color.WHITE)
            }

            val etRunningText = EditText(this).apply {
                hint = "Teks berjalan masjid..."
                setTextColor(Color.WHITE)
                setHintTextColor(Color.LTGRAY)
                setBackgroundColor(Color.parseColor("#13294B"))
                setPadding(24, 18, 24, 18)
            }

            val btnSendText = Button(this).apply {
                text = "Kirim Teks Berjalan"
                setBackgroundColor(Color.parseColor("#2563EB"))
                setTextColor(Color.WHITE)
            }

            val tvUploadHeader = TextView(this).apply {
                text = "Upload Foto Background TV"
                setTextColor(Color.WHITE)
                textSize = 18f
            }

            val tvFileName = TextView(this).apply {
                text = "File belum dipilih"
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 14f
                setPadding(16, 12, 16, 12)
                setBackgroundColor(Color.parseColor("#13294B"))
            }
            tvFileNameView = tvFileName

            val btnPickFile = Button(this).apply {
                text = "Pilih File Foto"
                setBackgroundColor(Color.parseColor("#334155"))
                setTextColor(Color.WHITE)
            }

            val btnUploadPhoto = Button(this).apply {
                text = "Upload Foto ke TV Masjid"
                setBackgroundColor(Color.parseColor("#16A34A"))
                setTextColor(Color.WHITE)
            }

            root.addView(tvTitle)
            addSpacer(root, 12)
            root.addView(tvStatus)
            addSpacer(root, 14)
            root.addView(etUrl)
            addSpacer(root, 10)
            root.addView(etPin)
            addSpacer(root, 12)
            root.addView(btnPair)
            addSpacer(root, 20)
            root.addView(tvMenuHeader)
            addSpacer(root, 10)
            root.addView(btnModeJam)
            addSpacer(root, 8)
            root.addView(btnModeSlideshow)
            addSpacer(root, 10)
            root.addView(etRunningText)
            addSpacer(root, 8)
            root.addView(btnSendText)
            addSpacer(root, 20)
            root.addView(tvUploadHeader)
            addSpacer(root, 10)
            root.addView(tvFileName)
            addSpacer(root, 8)
            root.addView(btnPickFile)
            addSpacer(root, 8)
            root.addView(btnUploadPhoto)

            scroll.addView(root)
            setContentView(scroll)

            btnPair.setOnClickListener {
                val baseUrl = normalizeBaseUrl(etUrl.text?.toString()?.trim().orEmpty())
                val pin = etPin.text?.toString()?.trim().orEmpty()
                if (baseUrl.isEmpty()) {
                    tvStatus.text = "Status: Alamat IP / URL TV kosong"
                    return@setOnClickListener
                }
                tvStatus.text = "Status: Menghubungkan ke $baseUrl/remot ..."
                executor.execute {
                    val res = connectAndPair(baseUrl, pin)
                    postUi { tvStatus.text = res }
                }
            }

            btnModeJam.setOnClickListener {
                sendCommand("mode", "jam")
            }

            btnModeSlideshow.setOnClickListener {
                sendCommand("mode", "slideshow")
            }

            btnSendText.setOnClickListener {
                val txt = etRunningText.text?.toString()?.trim().orEmpty()
                if (txt.isEmpty()) {
                    tvStatus.text = "Status: Teks berjalan masih kosong"
                    return@setOnClickListener
                }
                sendCommand("running_text", txt)
            }

            btnPickFile.setOnClickListener {
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                    type = "image/*"
                    addCategory(Intent.CATEGORY_OPENABLE)
                }
                startActivityForResult(Intent.createChooser(intent, "Pilih Foto Background"), REQ_PICK_IMAGE)
            }

            btnUploadPhoto.setOnClickListener {
                val uri = selectedUri
                if (uri == null) {
                    tvStatus.text = "Status: Pilih file foto terlebih dahulu"
                    return@setOnClickListener
                }
                val baseUrl = normalizeBaseUrl(etUrlView?.text?.toString()?.trim().orEmpty())
                val pin = etPinView?.text?.toString()?.trim().orEmpty()
                if (baseUrl.isEmpty()) {
                    tvStatus.text = "Status: Alamat IP / URL TV kosong"
                    return@setOnClickListener
                }
                tvStatus.text = "Status: Mengupload $selectedFileName ..."
                executor.execute {
                    val res = uploadImageToTv(baseUrl, pin, uri, selectedFileName)
                    postUi { tvStatus.text = res }
                }
            }
        } catch (e: Throwable) {
            val fallback = TextView(this).apply {
                text = "Error layar: ${e.localizedMessage ?: e.javaClass.simpleName}"
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#0B192C"))
                setPadding(24, 24, 24, 24)
            }
            setContentView(fallback)
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_IMAGE && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            selectedUri = uri
            selectedFileName = queryDisplayName(uri) ?: "background_${System.currentTimeMillis()}.jpg"
            tvFileNameView?.text = "File dipilih: $selectedFileName"
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    cursor.getString(nameIndex)
                } else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    private fun sendCommand(action: String, value: String) {
        val status = tvStatusView ?: return
        val baseUrl = normalizeBaseUrl(etUrlView?.text?.toString()?.trim().orEmpty())
        val pin = etPinView?.text?.toString()?.trim().orEmpty()
        if (baseUrl.isEmpty()) {
            status.text = "Status: Alamat IP / URL TV kosong"
            return
        }
        status.text = "Status: Mengirim perintah $action ..."
        executor.execute {
            val result = try {
                val ePin = URLEncoder.encode(pin, "UTF-8")
                val eAct = URLEncoder.encode(action, "UTF-8")
                val eVal = URLEncoder.encode(value, "UTF-8")
                val conn = (URL("$baseUrl/api/command?pin=$ePin&action=$eAct&value=$eVal").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty().trim()
                conn.disconnect()
                if (code in 200..299) "Status: Perintah $action terkirim ($body)" else "Status: Gagal ($code) $body"
            } catch (e: Exception) {
                "Status: Gagal kirim perintah: ${e.localizedMessage ?: e.javaClass.simpleName}"
            }
            postUi { status.text = result }
        }
    }

    private fun uploadImageToTv(baseUrl: String, pin: String, uri: Uri, fileName: String): String {
        return try {
            val rawBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
            if (rawBytes.isEmpty()) return "Status: Gagal membaca file gambar"

            val compressedBytes = compressImageIfPossible(rawBytes)
            val ePin = URLEncoder.encode(pin, "UTF-8")
            val eName = URLEncoder.encode(fileName, "UTF-8")
            val conn = (URL("$baseUrl/api/upload-photo?pin=$ePin&filename=$eName").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("Content-Type", "image/jpeg")
                setRequestProperty("X-Pairing-Pin", pin)
                setRequestProperty("X-Filename", fileName)
                setFixedLengthStreamingMode(compressedBytes.size)
            }
            conn.outputStream.use { os ->
                os.write(compressedBytes)
                os.flush()
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty().trim()
            conn.disconnect()

            if (code in 200..299) {
                val msg = if (body.startsWith("{")) JSONObject(body).optString("message", body) else body
                "Status: Upload sukses ($fileName) - $msg"
            } else {
                "Status: Upload gagal (HTTP $code) - $body"
            }
        } catch (e: Exception) {
            "Status: Upload error - ${e.localizedMessage ?: e.javaClass.simpleName}"
        }
    }

    private fun compressImageIfPossible(inputBytes: ByteArray): ByteArray {
        return try {
            val bmp = BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size) ?: return inputBytes
            val maxDim = 1280
            val scale = minOf(1f, maxDim.toFloat() / maxOf(bmp.width, bmp.height).toFloat())
            val targetBmp = if (scale < 1f) {
                Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true)
            } else bmp
            val out = ByteArrayOutputStream()
            targetBmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
            out.toByteArray()
        } catch (_: Throwable) {
            inputBytes
        }
    }

    private fun postUi(block: () -> Unit) {
        if (!isDestroyedFlag && !isFinishing) {
            mainHandler.post {
                if (!isDestroyedFlag && !isFinishing) block()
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
        if (input.isEmpty()) return ""
        var url = if (input.startsWith("http://") || input.startsWith("https://")) input else "http://$input"
        url = url.trimEnd('/')
        val suffixes = listOf("/remot", "/remote", "/api/pair", "/pair", "/api/upload-photo")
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
                return "Status: Endpoint /remot merespons HTTP $remotCode di $baseUrl"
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
                if (ok) "Status: Terhubung & Paired - $msg" else "Status: Gagal Pairing - $msg"
            } else {
                if (code in 200..299) "Status: Terhubung ke $baseUrl/remot (HTTP $code)" else "Status: Gagal (HTTP $code)"
            }
        } catch (e: Exception) {
            "Status: Belum terhubung ke $baseUrl/remot (${e.localizedMessage ?: e.javaClass.simpleName})"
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
