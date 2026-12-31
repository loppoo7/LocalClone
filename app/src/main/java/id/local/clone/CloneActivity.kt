package id.local.clone

import android.app.AlertDialog
import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.os.UserHandle
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ProgressBar
import android.view.View
import android.widget.TextView
import androidx.core.content.FileProvider

class CloneActivity : ThemedActivity() {

    private lateinit var root: LinearLayout
    private lateinit var header: LinearLayout
    private lateinit var headerTitle: TextView
    private lateinit var btnBack: ImageButton
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar
    private lateinit var list: ListView
    private lateinit var adapter: AppAdapter

    private val pm by lazy { packageManager }
    private var apps: List<ApplicationInfo> = emptyList()
    private var pendingExport: ApplicationInfo? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_clone)

        root = findViewById(R.id.root)
        header = findViewById(R.id.header)
        headerTitle = findViewById(R.id.headerTitle)
        btnBack = findViewById(R.id.btnBack)
        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)
        list = findViewById(R.id.appList)

        adapter = AppAdapter(this, pm)
        list.adapter = adapter
        list.setOnItemClickListener { _, _, pos, _ -> confirmClone(apps[pos]) }
        btnBack.setOnClickListener { finish() }

        initTheme(findViewById(R.id.themeToggle))
    }

    override fun onResume() {
        super.onResume()
        if (WorkProfile.findWorkProfile(this) == null) {
            finish()
            return
        }
        loadApps()
    }

    override fun renderPalette(p: Palette) {
        root.setBackgroundColor(p.bg)
        header.setBackgroundColor(p.bar)
        headerTitle.setTextColor(p.text)
        status.setTextColor(p.muted)
        btnBack.imageTintList = ColorStateList.valueOf(p.text)
        list.setBackgroundColor(p.bg)
        adapter.setColors(p)
        list.invalidateViews()
    }

    private fun busy(on: Boolean, text: String) {
        progress.visibility = if (on) View.VISIBLE else View.GONE
        list.isEnabled = !on
        status.text = text
    }

    private fun loadApps() {
        apps = pm.getInstalledApplications(0)
            .filter { it.flags and ApplicationInfo.FLAG_SYSTEM == 0 }
            .filter { it.packageName != packageName }
            .sortedBy { pm.getApplicationLabel(it).toString().lowercase() }
        adapter.submit(apps)
        status.text = "Pilih aplikasi untuk diklon ke work profile."
    }

    private fun confirmClone(info: ApplicationInfo) {
        val label = pm.getApplicationLabel(info)
        val target = WorkProfile.findWorkProfile(this) ?: return
        if (WorkProfile.isCloneSupported()) {
            AlertDialog.Builder(this)
                .setTitle("Klon ke work profile?")
                .setMessage("$label akan disalin dari APK di HP ini lalu pemasangnya dibuka di work profile.")
                .setPositiveButton("Klon") { _, _ -> cloneApp(info, target) }
                .setNegativeButton("Batal", null)
                .show()
        } else {
            AlertDialog.Builder(this)
                .setTitle("$label")
                .setMessage("Android 10 ke bawah: kirim APK ke work profile, atau salin ke folder Download.")
                .setPositiveButton("Kirim ke work") { _, _ -> sendToWork(info) }
                .setNeutralButton("Salin ke Download") { _, _ -> exportWithPermission(info) }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    /** Android 11 ke atas: klon otomatis lewat CrossProfileApps. */
    private fun cloneApp(info: ApplicationInfo, target: UserHandle) {
        busy(true, "Menyalin APK...")
        Thread {
            val result = try {
                val apk = ClonerUtil.copyBaseApk(this, info)
                val ok = WorkProfile.installInto(this, apk, target)
                if (ok) "Pemasang dibuka di work profile. Konfirmasi di sana."
                else "Akses lintas profil belum aktif. Coba lagi nanti."
            } catch (e: Exception) {
                "Gagal: ${e.message}"
            }
            runOnUiThread { busy(false, result) }
        }.start()
    }

    /**
     * Android 9 dan 10: kirim APK lewat share sheet (ACTION_SEND). Share sheet menampilkan
     * tombol "Switch to work profile", sehingga file bisa dikirim ke work profile.
     */
    private fun sendToWork(info: ApplicationInfo) {
        busy(true, "Menyiapkan APK...")
        Thread {
            val error = try {
                val apk = ClonerUtil.copyBaseApk(this, info)
                val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apk)
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "application/vnd.android.package-archive"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = ClipData.newRawUri("apk", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runOnUiThread {
                    try {
                        startActivity(Intent.createChooser(share, "Kirim APK"))
                        busy(false, "Pilih \"Switch to work profile\", lalu pilih Local Clone di work profile.")
                    } catch (e: Exception) {
                        busy(false, "Gagal membuka share sheet: ${e.message}")
                    }
                }
                null
            } catch (e: Exception) {
                "Gagal menyiapkan APK: ${e.message}"
            }
            if (error != null) runOnUiThread { busy(false, error) }
        }.start()
    }

    private fun exportWithPermission(info: ApplicationInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            exportApk(info)
        } else {
            pendingExport = info
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_STORAGE)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_STORAGE) {
            val info = pendingExport
            pendingExport = null
            if (info != null && grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                exportApk(info)
            } else {
                status.text = "Izin penyimpanan ditolak. Tidak bisa menyalin APK."
            }
        }
    }

    private fun exportApk(info: ApplicationInfo) {
        busy(true, "Menyalin APK...")
        val label = pm.getApplicationLabel(info).toString()
        Thread {
            val result = try {
                val path = ClonerUtil.exportToDownloads(this, info, label)
                "APK disalin ke $path. Catatan: folder ini ada di profil pribadi, " +
                    "jadi tidak terlihat dari pengelola file work profile. Pakai \"Kirim ke work\"."
            } catch (e: Exception) {
                "Gagal menyalin: ${e.message}"
            }
            runOnUiThread { busy(false, result) }
        }.start()
    }

    companion object {
        private const val REQ_STORAGE = 2
    }
}
