package id.local.clone

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.widget.Toast

/** Menerima hasil sesi PackageInstaller. Jika sistem butuh konfirmasi, dialognya dibuka di sini. */
class InstallResultReceiver : BroadcastReceiver() {

    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val detail = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                confirm?.let {
                    it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(it)
                }
            }
            PackageInstaller.STATUS_SUCCESS -> report(context, "Berhasil terpasang.")
            PackageInstaller.STATUS_FAILURE_BLOCKED -> report(context,
                "Diblokir kebijakan work profile. $detail")
            else -> report(context, "Gagal memasang (status $status): ${detail.ifEmpty { "tidak ada rincian dari sistem" }}")
        }
    }

    private fun report(context: Context, text: String) {
        ApkInstaller.lastResult = text
        Toast.makeText(context.applicationContext, text, Toast.LENGTH_LONG).show()
    }
}
