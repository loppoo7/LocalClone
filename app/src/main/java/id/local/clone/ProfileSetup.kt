package id.local.clone

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.widget.Toast

/** Mengaktifkan work profile. Hanya berefek di salinan aplikasi yang menjadi profile owner. */
object ProfileSetup {

    fun isProfileOwner(context: Context): Boolean =
        context.getSystemService(DevicePolicyManager::class.java)
            .isProfileOwnerApp(context.packageName)

    /** Aman dipanggil berulang. Hasilnya ditampilkan sebagai toast agar bisa dilihat tanpa PC. */
    fun enable(context: Context, source: String) {
        if (!isProfileOwner(context)) return
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(context, AdminReceiver::class.java)
        val message = try {
            dpm.setProfileName(admin, "Work")
            dpm.setProfileEnabled(admin)
            "Work profile diaktifkan ($source)"
        } catch (e: SecurityException) {
            "Gagal mengaktifkan ($source): ${e.message}"
        }
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_LONG).show()
    }
}
