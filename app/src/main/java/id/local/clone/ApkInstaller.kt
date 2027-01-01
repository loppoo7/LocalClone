package id.local.clone

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import java.io.File
import java.io.InputStream
import java.util.Collections
import java.util.zip.ZipException
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

/**
 * Memasang APK, XAPK, dan APKS lewat satu sesi PackageInstaller.
 *
 * - .apk: langsung ditulis ke sesi.
 * - Arsip: coba dialirkan dulu (cepat, tanpa salinan). Kalau ada entri yang disimpan tanpa
 *   kompresi, ZipInputStream menolaknya, lalu arsip disalin ke cache dan dibaca dengan
 *   akses acak. Salinan itu dihapus setelah selesai.
 */
object ApkInstaller {

    const val ACTION_RESULT = "id.local.clone.INSTALL_RESULT"

    /** Hasil pemasangan terakhir, ditampilkan di layar utama setelah sistem selesai memproses. */
    @Volatile
    var lastResult: String = ""
    private const val BUFFER = 1 shl 20 // 1 MB

    private data class Written(val count: Int, val obbSkipped: Boolean)

    fun install(context: Context, uri: Uri): String {
        // Di work profile, pastikan blokir pemasangan sudah dilepas sebelum membuat sesi.
        if (ProfileSetup.isProfileOwner(context)) ProfileSetup.ensure(context)

        val name = displayName(context, uri).lowercase()
        val installer = context.packageManager.packageInstaller

        if (name.endsWith(".apk")) {
            return runSession(context, installer) { session ->
                openInput(context, uri).use { writeEntry(session, "base.apk", it) }
                Written(1, false)
            }
        }

        return try {
            runSession(context, installer) { session ->
                openInput(context, uri).use { streamArchive(session, it) }
            }
        } catch (e: ZipException) {
            // Cadangan: arsip berisi entri tanpa kompresi. Salin ke cache lalu baca dengan akses acak.
            val tmp = File(context.cacheDir, "import_archive.bin")
            try {
                openInput(context, uri).use { src ->
                    tmp.outputStream().use { src.copyTo(it, BUFFER) }
                }
                runSession(context, installer) { session ->
                    ZipFile(tmp).use { zf -> writeFromZipFile(session, zf) }
                }
            } finally {
                tmp.delete()
            }
        }
    }

    /** Membuka sesi, menulis lewat [write], lalu meng-commit. Sesi dibatalkan jika gagal. */
    private fun runSession(
        context: Context,
        installer: PackageInstaller,
        write: (PackageInstaller.Session) -> Written
    ): String {
        val sessionId = installer.createSession(
            PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        )
        try {
            installer.openSession(sessionId).use { session ->
                val written = write(session)
                if (written.count == 0) throw IllegalStateException("Tidak ada file APK di dalam arsip")

                val result = Intent(ACTION_RESULT).setPackage(context.packageName)
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
                val pi = PendingIntent.getBroadcast(context, sessionId, result, flags)
                session.commit(pi.intentSender)

                val obb = if (written.obbSkipped) " OBB dilewati, perlu dipindah manual." else ""
                return "${written.count} APK dikirim ke sistem. Hasil akan muncul di sini.$obb"
            }
        } catch (e: Exception) {
            installer.abandonSession(sessionId)
            throw e
        }
    }

    private fun streamArchive(session: PackageInstaller.Session, input: InputStream): Written {
        var count = 0
        var obb = false
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val entryName = entry.name.substringAfterLast('/')
                if (!entry.isDirectory && entryName.endsWith(".apk", ignoreCase = true)) {
                    writeEntry(session, "${count}_$entryName", zip)
                    count++
                } else if (entryName.endsWith(".obb", ignoreCase = true)) {
                    obb = true
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return Written(count, obb)
    }

    private fun writeFromZipFile(session: PackageInstaller.Session, zf: ZipFile): Written {
        var count = 0
        var obb = false
        for (entry in Collections.list(zf.entries())) {
            if (entry.isDirectory) continue
            val entryName = entry.name.substringAfterLast('/')
            if (entryName.endsWith(".apk", ignoreCase = true)) {
                zf.getInputStream(entry).use { writeEntry(session, "${count}_$entryName", it) }
                count++
            } else if (entryName.endsWith(".obb", ignoreCase = true)) {
                obb = true
            }
        }
        return Written(count, obb)
    }

    private fun writeEntry(session: PackageInstaller.Session, name: String, src: InputStream) {
        session.openWrite(name, 0, -1).use { out ->
            src.copyTo(out, BUFFER)
            session.fsync(out)
        }
    }

    private fun openInput(context: Context, uri: Uri): InputStream =
        context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("File tidak bisa dibaca")

    private fun displayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) return c.getString(0) ?: "" }
        return uri.lastPathSegment ?: ""
    }
}
