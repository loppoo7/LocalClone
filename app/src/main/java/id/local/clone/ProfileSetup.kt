package id.local.clone

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.UserManager
import android.util.Log
import android.widget.Toast

/** Pengaturan yang dijalankan hanya oleh salinan yang menjadi profile owner (di work profile). */
object ProfileSetup {

    private const val TAG = "LocalCloneSetup"
    private const val MIME_APK = "application/vnd.android.package-archive"

    fun isProfileOwner(context: Context): Boolean =
        context.getSystemService(DevicePolicyManager::class.java)
            .isProfileOwnerApp(context.packageName)

    /**
     * Mengaktifkan profil, mengizinkan APK dikirim dari profil pribadi, dan melonggarkan
     * pembatasan pemasangan yang membuat muncul "Blocked by IT admin". Aman dipanggil berulang.
     */
    fun ensure(context: Context): String {
        if (!isProfileOwner(context)) return "bukan profile owner"
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(context, AdminReceiver::class.java)
        return try {
            dpm.setProfileName(admin, "Work")
            dpm.setProfileEnabled(admin)
            // Verifikasi APK (Play Protect) butuh layanan Google di dalam profil. Tanpa ini,
            // pemasangan gagal dengan "verification failed". Hanya berefek jika paketnya ada di sistem.
            for (pkg in listOf("com.google.android.gms", "com.android.vending")) {
                try {
                    dpm.enableSystemApp(admin, pkg)
                } catch (e: Exception) {
                    Log.w(TAG, "Tidak bisa mengaktifkan $pkg: ${e.message}")
                }
            }
            val filter = IntentFilter(Intent.ACTION_VIEW).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                addDataType(MIME_APK)
            }
            dpm.clearCrossProfileIntentFilters(admin)
            dpm.addCrossProfileIntentFilter(admin, filter,
                DevicePolicyManager.FLAG_PARENT_CAN_ACCESS_MANAGED)
            val restrictions = relaxInstallRestrictions(context, dpm, admin)
            Log.i(TAG, "Profil aktif. $restrictions")
            "aktif. $restrictions"
        } catch (e: SecurityException) {
            Log.e(TAG, "Gagal: ${e.message}", e)
            "gagal: ${e.message}"
        }
    }

    /**
     * Melepas pembatasan instalasi yang dipasang pada work profile, lalu membaca ulang
     * hasilnya. clearUserRestriction tersedia sejak Android 5 (API 21) untuk profile owner.
     */
    private fun relaxInstallRestrictions(context: Context, dpm: DevicePolicyManager, admin: ComponentName): String {
        // ENSURE_VERIFY_APPS memaksa Play Protect memeriksa setiap APK. Bisa jadi sumber "verification failed".
        val keys = listOf(
            UserManager.DISALLOW_INSTALL_APPS,
            UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES,
            UserManager.ENSURE_VERIFY_APPS
        )
        for (key in keys) {
            try {
                dpm.clearUserRestriction(admin, key)
            } catch (e: SecurityException) {
                Log.e(TAG, "Tidak bisa melepas $key: ${e.message}")
            }
        }
        val bundle = context.getSystemService(UserManager::class.java).userRestrictions
        val stillActive = keys.filter { bundle.getBoolean(it) }
        return if (stillActive.isEmpty()) "Tidak ada pembatasan instalasi aktif."
        else "Pembatasan yang masih aktif: ${stillActive.joinToString()}."
    }

    /** Dipanggil dari receiver atau activity provisioning, dengan pesan singkat. */
    fun enable(context: Context, source: String) {
        if (!isProfileOwner(context)) return
        val result = ensure(context)
        Toast.makeText(context.applicationContext, "Work profile ($source): $result", Toast.LENGTH_LONG).show()
    }
}
