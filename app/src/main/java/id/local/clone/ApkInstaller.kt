package id.local.clone

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build

/**
 * Memasang APK yang dipilih pengguna lewat PackageInstaller API (sesi instalasi).
 * Sistem tetap menampilkan dialog konfirmasi. Izin REQUEST_INSTALL_PACKAGES harus ada di manifest.
 */
object ApkInstaller {

    const val ACTION_RESULT = "id.local.clone.INSTALL_RESULT"

    /** Menyalin isi APK ke sesi lalu meng-commit sesi. Mengembalikan pesan status. */
    fun install(context: Context, uri: Uri): String {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        val sessionId = installer.createSession(params)
        try {
            installer.openSession(sessionId).use { session ->
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("File tidak bisa dibaca")
                input.use { src ->
                    session.openWrite("base.apk", 0, -1).use { out ->
                        src.copyTo(out)
                        session.fsync(out)
                    }
                }
                val result = Intent(ACTION_RESULT).setPackage(context.packageName)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                val pi = PendingIntent.getBroadcast(context, sessionId, result, flags)
                session.commit(pi.intentSender)
            }
            return "Dialog instalasi dibuka. Konfirmasi di layar."
        } catch (e: Exception) {
            installer.abandonSession(sessionId)
            throw e
        }
    }
}
