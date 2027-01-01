package id.local.clone

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Memasang APK, XAPK, dan APKS lewat satu sesi PackageInstaller.
 *
 * - .apk: langsung ditulis ke sesi.
 * - .xapk / .apks / .zip: arsip dibaca sebagai aliran, setiap entri .apk ditulis langsung
 *   ke sesi. Tidak ada salinan sementara, jadi cepat dan hemat ruang.
 * Semua APK dalam satu sesi dipasang sekaligus (termasuk split), dengan satu dialog konfirmasi.
 */
object ApkInstaller {

    const val ACTION_RESULT = "id.local.clone.INSTALL_RESULT"
    private const val BUFFER = 1 shl 20 // 1 MB, mengurangi jumlah panggilan baca/tulis

    fun install(context: Context, uri: Uri): String {
        // Di work profile, pastikan blokir pemasangan sudah dilepas sebelum membuat sesi.
        if (ProfileSetup.isProfileOwner(context)) ProfileSetup.ensure(context)
        val name = displayName(context, uri).lowercase()
        val installer = context.packageManager.packageInstaller
        val sessionId = installer.createSession(
            PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        )
        var skippedObb = false
        try {
            var count = 0
            installer.openSession(sessionId).use { session ->
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IllegalStateException("File tidak bisa dibaca")
                input.use { src ->
                    if (name.endsWith(".apk")) {
                        writeEntry(session, "base.apk", src)
                        count = 1
                    } else {
                        ZipInputStream(src).use { zip ->
                            var entry = zip.nextEntry
                            while (entry != null) {
                                val entryName = entry.name.substringAfterLast('/')
                                if (!entry.isDirectory && entryName.endsWith(".apk", ignoreCase = true)) {
                                    // Awalan nomor menjaga nama tetap unik jika ada nama yang sama.
                                    writeEntry(session, "${count}_$entryName", zip)
                                    count++
                                } else if (entryName.endsWith(".obb", ignoreCase = true)) {
                                    skippedObb = true
                                }
                                zip.closeEntry()
                                entry = zip.nextEntry
                            }
                        }
                    }
                }
                if (count == 0) throw IllegalStateException("Tidak ada file APK di dalam arsip")

                val result = Intent(ACTION_RESULT).setPackage(context.packageName)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                val pi = PendingIntent.getBroadcast(context, sessionId, result, flags)
                session.commit(pi.intentSender)
            }
            val obbNote = if (skippedObb) " OBB dilewati, perlu dipindah manual." else ""
            return "$count APK dikirim ke sistem. Menunggu konfirmasi.$obbNote"
        } catch (e: Exception) {
            installer.abandonSession(sessionId)
            throw e
        }
    }

    private fun writeEntry(session: PackageInstaller.Session, name: String, src: InputStream) {
        session.openWrite(name, 0, -1).use { out ->
            src.copyTo(out, BUFFER)
            session.fsync(out)
        }
    }

    private fun displayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) return c.getString(0) ?: "" }
        return uri.lastPathSegment ?: ""
    }
}
