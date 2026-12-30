package id.local.clone

import android.content.Context
import android.content.pm.ApplicationInfo
import java.io.File

/** Menyalin APK dari aplikasi yang sudah terpasang di HP. Tidak memakai internet. */
object ClonerUtil {

    /** Menyalin base APK ke cache. Split APK belum didukung di jalur ini. */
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
}
