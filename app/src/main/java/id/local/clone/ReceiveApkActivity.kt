package id.local.clone

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast

/**
 * Menerima APK dari share sheet (ACTION_SEND / ACTION_VIEW). Dipakai saat APK dikirim
 * dari profil pribadi ke work profile, yang tidak punya pengelola file atau pemasang.
 */
class ReceiveApkActivity : Activity() {

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val uri: Uri? = intent.getParcelableExtra(Intent.EXTRA_STREAM) ?: intent.data
        if (uri == null) {
            Toast.makeText(this, "Tidak ada file APK", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        Thread {
            val msg = try {
                ApkInstaller.install(this, uri)
            } catch (e: Exception) {
                "Gagal menyiapkan pemasangan: ${e.message}"
            }
            runOnUiThread {
                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                finish()
            }
        }.start()
    }
}
