package id.local.clone

import android.app.AlertDialog
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.os.UserHandle
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.core.widget.ImageViewCompat
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable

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
        ImageViewCompat.setImageTintList(btnBack, ColorStateList.valueOf(p.text))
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
        val target = WorkProfile.findWorkProfile(this) ?: return
        val label = pm.getApplicationLabel(info)
        AlertDialog.Builder(this)
            .setTitle("Klon ke work profile?")
            .setMessage("$label akan disalin dari APK di HP ini lalu pemasangnya dibuka di work profile.")
            .setPositiveButton("Klon") { _, _ -> cloneApp(info, target) }
            .setNegativeButton("Batal", null)
            .show()
    }

    /** Penyalinan APK dijalankan di thread terpisah agar tidak membuat aplikasi macet. */
    private fun cloneApp(info: ApplicationInfo, target: UserHandle) {
        status.text = "Menyalin APK..."
        Thread {
            val result = try {
                val apk = ClonerUtil.copyBaseApk(this, info)
                val ok = WorkProfile.installInto(this, apk, target)
                if (ok) "Pemasang dibuka di work profile. Konfirmasi di sana."
                else "Akses lintas profil belum aktif. Coba lagi nanti."
            } catch (e: Exception) {
                "Gagal: ${e.message}"
            }
            runOnUiThread { status.text = result }
        }.start()
    }
}
