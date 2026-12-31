package id.local.clone

import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.ClipData
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.CrossProfileApps
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import java.io.File

object WorkProfile {

    /** Work profile ada jika ada profil selain profil pemilik. Berjalan dari Android 5 ke atas. */
    fun findWorkProfile(context: Context): UserHandle? {
        val um = context.getSystemService(Context.USER_SERVICE) as UserManager
        val me = Process.myUserHandle()
        return um.userProfiles.firstOrNull { it != me }
    }

    /** Intent provisioning resmi Android. Pengguna mengonfirmasi di layar sistem, tanpa adb. */
    fun provisionIntent(context: Context): Intent =
        Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            // Ketiga extra ini wajib menurut dokumentasi ACTION_PROVISION_MANAGED_PROFILE.
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,
                ComponentName(context, AdminReceiver::class.java))
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_PACKAGE_NAME,
                context.packageName)
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEFAULT_MANAGED_PROFILE_NAME, "Work")
        }

    /** Klon lintas profil hanya didukung di Android 11 ke atas (CrossProfileApps). */
    fun isCloneSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    /** Mengirim APK ke work profile. Mengembalikan false jika tidak didukung atau akses belum aktif. */
    fun installInto(activity: Activity, apk: File, target: UserHandle): Boolean {
        if (!isCloneSupported()) return false
        return installIntoR(activity, apk, target)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun installIntoR(activity: Activity, apk: File, target: UserHandle): Boolean {
        val cpa = activity.getSystemService(CrossProfileApps::class.java) ?: return false
        if (!cpa.canInteractAcrossProfiles()) return false

        val uri: Uri = FileProvider.getUriForFile(
            activity, "${activity.packageName}.fileprovider", apk
        )
        val intent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri("apk", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            putExtra(Intent.EXTRA_RETURN_RESULT, false)
        }
        cpa.startActivity(intent, target, activity)
        return true
    }
}
