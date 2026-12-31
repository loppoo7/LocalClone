package id.local.clone

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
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
     * Mengaktifkan profil dan mengizinkan APK dikirim dari profil pribadi ke work profile.
     * Aman dipanggil berulang.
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
            Log.i(TAG, "Profil aktif dan filter lintas profil terpasang")
            "aktif"
        } catch (e: SecurityException) {
            Log.e(TAG, "Gagal: ${e.message}", e)
            "gagal: ${e.message}"
        }
    }

    /** Dipanggil dari receiver atau activity provisioning, dengan pesan singkat. */
    fun enable(context: Context, source: String) {
        if (!isProfileOwner(context)) return
        val result = ensure(context)
        Toast.makeText(context.applicationContext, "Work profile ($source): $result", Toast.LENGTH_LONG).show()
    }
}
