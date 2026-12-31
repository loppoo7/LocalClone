package id.local.clone

import android.content.ContentValues
import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

/** Menyalin APK dari aplikasi yang sudah terpasang di HP. Tidak memakai internet. */
object ClonerUtil {

    private const val FOLDER = "LocalClone"

    /** Menyalin base APK ke cache. Dipakai untuk jalur klon otomatis (Android 11 ke atas). */
    fun copyBaseApk(context: Context, info: ApplicationInfo): File {
        val outDir = File(context.cacheDir, "apk/${info.packageName}").apply {
            deleteRecursively()
            mkdirs()
        }
        val src = File(info.sourceDir)
        val dst = File(outDir, "${info.packageName}.apk")
        src.copyTo(dst, overwrite = true)
        return dst
    }

    /**
     * Menyalin APK ke Download/LocalClone untuk dipasang manual dari pengelola file.
     * Mengembalikan teks lokasi file hasil salinan.
     */
    fun exportToDownloads(context: Context, info: ApplicationInfo, label: String): String {
        val name = "$label-${info.packageName}.apk".replace(Regex("[^A-Za-z0-9._-]"), "_")
        val src = File(info.sourceDir)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "application/vnd.android.package-archive")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("Tidak bisa membuat file di Download")
            resolver.openOutputStream(uri)?.use { out ->
                src.inputStream().use { it.copyTo(out) }
            } ?: throw IllegalStateException("Tidak bisa menulis file")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Download/$FOLDER/$name"
        } else {
            // Android 9 dan 10 memakai izin penyimpanan biasa (diminta di CloneActivity).
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                FOLDER
            ).apply { mkdirs() }
            val dst = File(dir, name)
            src.copyTo(dst, overwrite = true)
            dst.absolutePath
        }
    }
}
