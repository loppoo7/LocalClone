package id.local.clone

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/** Dipanggil sistem di dalam work profile setelah provisioning selesai. */
class AdminReceiver : DeviceAdminReceiver() {

    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        ProfileSetup.enable(context, "broadcast")
    }
}
