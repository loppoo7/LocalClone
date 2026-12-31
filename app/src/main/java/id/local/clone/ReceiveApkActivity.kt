package id.local.clone

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView

/**
 * Menerima APK, XAPK, atau APKS dari share sheet. Layar ini menampilkan proses dan
 * pesan error yang sebenarnya, supaya penyebab gagal bisa dilihat langsung.
 */
class ReceiveApkActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var progress: ProgressBar

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_receive)
        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)
        findViewById<Button>(R.id.btnClose).setOnClickListener { finish() }

        val uri: Uri? = intent.getParcelableExtra(Intent.EXTRA_STREAM) ?: intent.data
        if (uri == null) {
            status.text = "Tidak ada file APK yang diterima."
            return
        }
        busy(true, "Memproses file...")
        Thread {
            val msg = try {
                ApkInstaller.install(this, uri)
            } catch (e: SecurityException) {
                "Izin membaca file ditolak sistem (${e.message}). Coba impor dari dalam work profile."
            } catch (e: Exception) {
                "Gagal: ${e.message}"
            }
            runOnUiThread { busy(false, msg) }
        }.start()
    }

    private fun busy(on: Boolean, text: String) {
        progress.visibility = if (on) View.VISIBLE else View.GONE
        status.text = text
    }
}
