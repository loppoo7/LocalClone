package id.local.clone

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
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
     * Membaca pembatasan instalasi yang aktif dan mencoba melepasnya.
     * clearUserRestriction hanya tersedia di Android 11 ke atas.
     */
    private fun relaxInstallRestrictions(context: Context, dpm: DevicePolicyManager, admin: ComponentName): String {
        val um = context.getSystemService(UserManager::class.java)
        val bundle = um.userRestrictions
        val keys = listOf(UserManager.DISALLOW_INSTALL_APPS, UserManager.DISALLOW_INSTALL_UNKNOWN_SOURCES)
        val active = keys.filter { bundle.getBoolean(it) }
        val activeText = if (active.isEmpty()) "tidak ada" else active.joinToString()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return "Pembatasan aktif: $activeText. Pelonggaran butuh Android 11 ke atas."
        }
        val cleared = mutableListOf<String>()
        val failed = mutableListOf<String>()
        for (key in active) {
            try {
                dpm.clearUserRestriction(admin, key)
                cleared.add(key)
            } catch (e: SecurityException) {
                failed.add(key)
            }
        }
        val clearedText = if (cleared.isEmpty()) "tidak ada" else cleared.joinToString()
        val failedText = if (failed.isEmpty()) "tidak ada" else failed.joinToString()
        return "Pembatasan aktif: $activeText. Dilonggarkan: $clearedText. Gagal: $failedText."
    }

    /** Dipanggil dari receiver atau activity provisioning, dengan pesan singkat. */
    fun enable(context: Context, source: String) {
        if (!isProfileOwner(context)) return
        val result = ensure(context)
        Toast.makeText(context.applicationContext, "Work profile ($source): $result", Toast.LENGTH_LONG).show()
    }
}
