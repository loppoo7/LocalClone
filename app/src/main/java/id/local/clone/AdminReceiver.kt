package id.local.clone

import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent

/**
 * Menerima callback dari sistem. Setelah provisioning selesai, work profile
 * masih nonaktif, jadi profile owner harus mengaktifkannya agar aplikasi dan
 * pengklon di dalamnya bisa dipakai.
 */
class AdminReceiver : DeviceAdminReceiver() {

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val admin = getComponentName(context)
        dpm.setProfileName(admin, "Work")
        dpm.setProfileEnabled(admin)
    }
}
