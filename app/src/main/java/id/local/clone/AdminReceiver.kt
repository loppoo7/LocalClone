package id.local.clone

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Dipanggil sistem di dalam work profile setelah provisioning selesai.
 * Profil baru tetap tersembunyi sampai profile owner memanggil setProfileEnabled.
 */
class AdminReceiver : DeviceAdminReceiver() {

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(context, AdminReceiver::class.java)
        try {
            dpm.setProfileName(admin, "Work")
            dpm.setProfileEnabled(admin)
            Log.i(TAG, "Work profile diaktifkan")
        } catch (e: SecurityException) {
            Log.e(TAG, "Gagal mengaktifkan work profile: ${e.message}", e)
        }
    }

    companion object {
        private const val TAG = "LocalCloneAdmin"
    }
}
