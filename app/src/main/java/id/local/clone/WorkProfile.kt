package id.local.clone

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.CrossProfileApps
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.core.content.FileProvider
import java.io.File

object WorkProfile {

    /** Work profile ada jika ada profil selain profil pemilik. */
    fun findWorkProfile(context: Context): UserHandle? {
        val um = context.getSystemService(Context.USER_SERVICE) as UserManager
        val me = Process.myUserHandle()
        return um.userProfiles.firstOrNull { it != me }
    }

    /** Intent provisioning resmi Android. Pengguna mengonfirmasi di layar sistem, tanpa adb. */
    fun provisionIntent(context: Context): Intent =
        Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            putExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                ComponentName(context, AdminReceiver::class.java)
            )
        }

    /** Mengirim APK ke work profile lewat CrossProfileApps, lalu membuka pemasang di profil itu. */
    fun installInto(activity: Activity, apk: File, target: UserHandle): Boolean {
        val cpa = activity.getSystemService(CrossProfileApps::class.java) ?: return false
        if (!cpa.canInteractAcrossProfiles()) return false

        val uri: Uri = FileProvider.getUriForFile(
            activity, "${activity.packageName}.fileprovider", apk
        )
        val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            // ClipData membuat pemberian izin baca URI ke profil lain andal.
            clipData = ClipData.newRawUri("apk", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            putExtra(Intent.EXTRA_RETURN_RESULT, false)
        }
        cpa.startActivity(intent, target, activity)
        return true
    }
}
