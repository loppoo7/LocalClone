package id.local.clone

import android.app.AlertDialog
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.os.UserHandle
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.content.res.ColorStateList
import android.content.pm.PackageManager
import android.os.Build

class CloneActivity : ThemedActivity() {

    private lateinit var root: LinearLayout
    private lateinit var header: LinearLayout
    private lateinit var headerTitle: TextView
    private lateinit var btnBack: ImageButton
    private lateinit var status: TextView
    private lateinit var list: ListView
    private lateinit var adapter: AppAdapter

    private val pm by lazy { packageManager }
    private var apps: List<ApplicationInfo> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_clone)

        root = findViewById(R.id.root)
        header = findViewById(R.id.header)
        headerTitle = findViewById(R.id.headerTitle)
        btnBack = findViewById(R.id.btnBack)
        status = findViewById(R.id.status)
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
            // Pengklon hanya bisa dipakai setelah work profile ada.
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

    /** Hanya aplikasi pengguna yang sudah terpasang di HP ini. */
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
        if (WorkProfile.isCloneSupported()) {
            val target = WorkProfile.findWorkProfile(this) ?: return
            AlertDialog.Builder(this)
                .setTitle("Klon ke work profile?")
                .setMessage("$label akan disalin dari APK di HP ini lalu pemasangnya dibuka di work profile.")
                .setPositiveButton("Klon") { _, _ -> cloneApp(info, target) }
                .setNegativeButton("Batal", null)
                .show()
        } else {
            AlertDialog.Builder(this)
                .setTitle("Salin APK ke Download?")
                .setMessage("$label akan disalin ke Download/LocalClone. Pasang dari pengelola file di work profile.")
                .setPositiveButton("Salin") { _, _ -> exportWithPermission(info) }
                .setNegativeButton("Batal", null)
                .show()
        }
    }

    /** Android 9 dan 10 perlu izin penyimpanan sebelum menyalin ke Download. */
    private var pendingExport: ApplicationInfo? = null

    private fun exportWithPermission(info: ApplicationInfo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
            checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            exportApk(info)
        } else {
            pendingExport = info
            requestPermissions(arrayOf(android.Manifest.permission.WRITE_EXTERNAL_STORAGE), REQ_STORAGE)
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
        status.text = "Menyalin APK..."
        val label = pm.getApplicationLabel(info).toString()
        Thread {
            val result = try {
                val path = ClonerUtil.exportToDownloads(this, info, label)
                "APK disalin ke $path. Buka pengelola file di work profile lalu pasang dari sana."
            } catch (e: Exception) {
                "Gagal menyalin: ${e.message}"
            }
            runOnUiThread { status.text = result }
        }.start()
    }

    companion object {
        private const val REQ_STORAGE = 2
    }

    /** Penyalinan APK dijalankan di thread terpisah agar tidak membuat aplikasi macet. */
    private fun cloneApp(info: ApplicationInfo, target: UserHandle) {
        status.text = "Menyalin APK..."
        Thread {
            val result = try {
                if (!WorkProfile.isCloneSupported()) {
                    "Klon ke work profile butuh Android 11 atau lebih baru. Work profile tetap bisa dibuat di Android 9."
                } else {
                    val apk = ClonerUtil.copyBaseApk(this, info)
                    val ok = WorkProfile.installInto(this, apk, target)
                    if (ok) "Pemasang dibuka di work profile. Konfirmasi di sana."
                    else "Akses lintas profil belum aktif. Coba lagi nanti."
                }
            } catch (e: Exception) {
                "Gagal: ${e.message}"
            }
            runOnUiThread { status.text = result }
        }.start()
    }
}
