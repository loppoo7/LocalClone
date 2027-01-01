package id.local.clone

import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ClipData
import android.content.ComponentName
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.UserHandle
import android.os.UserManager
import android.view.View
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

class MainActivity : ThemedActivity() {

    private lateinit var root: LinearLayout
    private lateinit var header: LinearLayout
    private lateinit var headerTitle: TextView
    private lateinit var btnProvision: Button
    private lateinit var btnOpenClone: Button
    private lateinit var btnImport: Button
    private lateinit var btnDestroy: Button
    private lateinit var status: TextView
    private lateinit var progress: ProgressBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.root)
        header = findViewById(R.id.header)
        headerTitle = findViewById(R.id.headerTitle)
        btnProvision = findViewById(R.id.btnProvision)
        btnOpenClone = findViewById(R.id.btnOpenClone)
        btnImport = findViewById(R.id.btnImport)
        btnDestroy = findViewById(R.id.btnDestroy)
        status = findViewById(R.id.status)
        progress = findViewById(R.id.progress)

        btnProvision.setOnClickListener {
            val work = WorkProfile.findWorkProfile(this)
            if (work == null) {
                startActivityForResult(WorkProfile.provisionIntent(this), REQ_PROVISION)
            } else {
                openInWorkProfile(work)
            }
        }
        btnOpenClone.setOnClickListener {
            startActivity(Intent(this, CloneActivity::class.java))
        }
        btnImport.setOnClickListener {
            val picker = Intent(Intent.ACTION_OPEN_DOCUMENT)
                .addCategory(Intent.CATEGORY_OPENABLE)
                .setType("*/*")
                .putExtra(
                    Intent.EXTRA_MIME_TYPES,
                    arrayOf(
                        "application/vnd.android.package-archive",
                        "application/zip",
                        "application/octet-stream"
                    )
                )
            try {
                startActivityForResult(picker, REQ_PICK)
            } catch (e: android.content.ActivityNotFoundException) {
                status.text = "Work profile tidak punya pengelola file untuk memilih file. " +
                    "Kirim file dari pengelola file profil pribadi lewat Switch to work profile."
            }
        }
        btnDestroy.setOnClickListener { confirmDestroy() }
        initTheme(findViewById<ImageButton>(R.id.themeToggle))
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_PROVISION -> refresh()
            REQ_PICK -> {
                val uri = data?.data
                if (resultCode == RESULT_OK && uri != null) installFromUri(uri)
            }
        }
    }

    override fun renderPalette(p: Palette) {
        root.setBackgroundColor(p.bg)
        header.setBackgroundColor(p.bar)
        headerTitle.setTextColor(p.text)
        status.setTextColor(p.muted)
        for (b in listOf(btnProvision, btnOpenClone, btnImport)) {
            b.background = pill(p.primary)
            b.setTextColor(p.onPrimary)
        }
        btnDestroy.background = pill(DESTROY_RED)
        btnDestroy.setTextColor(0xFFFFFFFF.toInt())
    }

    private fun pill(color: Int) = GradientDrawable().apply {
        cornerRadius = dp(24f)
        setColor(color)
    }

    /** Tampilan berbeda untuk profil pribadi dan untuk salinan di work profile. */
    private fun refresh() {
        if (ProfileSetup.isProfileOwner(this)) {
            ProfileSetup.ensure(this)
            btnProvision.visibility = View.GONE
            btnOpenClone.visibility = View.GONE
            btnImport.visibility = View.VISIBLE
            btnDestroy.visibility = View.VISIBLE
            status.text = "Ini salinan Local Clone di dalam work profile."
            return
        }
        btnImport.visibility = View.GONE
        btnDestroy.visibility = View.GONE
        btnProvision.visibility = View.VISIBLE
        btnOpenClone.visibility = View.VISIBLE

        val work = WorkProfile.findWorkProfile(this)
        btnProvision.text = if (work != null) "Buka Local Clone di work profile" else "Buat work profile"
        btnOpenClone.isEnabled = work != null
        btnOpenClone.alpha = if (work != null) 1f else 0.4f
        status.text = if (work != null) diagnose(work)
        else "Buat work profile dulu. Setelah itu pengklon bisa dibuka."
    }

    /** Memasang APK/XAPK/APKS di thread terpisah dengan indikator proses. */
    private fun installFromUri(uri: android.net.Uri) {
        busy(true, "Memproses file...")
        Thread {
            val msg = try {
                ApkInstaller.install(this, uri)
            } catch (e: SecurityException) {
                "Izin membaca file ditolak sistem: ${e.message}"
            } catch (e: Exception) {
                "Gagal menyiapkan pemasangan: ${e.message}"
            }
            runOnUiThread { busy(false, msg) }
        }.start()
    }

    private fun busy(on: Boolean, text: String) {
        progress.visibility = if (on) View.VISIBLE else View.GONE
        btnImport.isEnabled = !on
        status.text = text
    }

    private fun confirmDestroy() {
        AlertDialog.Builder(this)
            .setTitle("Hapus work profile?")
            .setMessage("Semua aplikasi dan data di work profile ini akan dihapus permanen, termasuk salinan Local Clone ini.")
            .setPositiveButton("Hapus") { _, _ -> destroyWorkProfile() }
            .setNegativeButton("Batal", null)
            .show()
    }

    /**
     * wipeData menghapus profil tempat aplikasi ini berjalan, jadi proses akan dimatikan sistem.
     * Tombol dikunci dan pesan ditampilkan dulu agar tidak terlihat seperti crash.
     */
    private fun destroyWorkProfile() {
        busy(true, "Menghapus work profile...")
        btnDestroy.isEnabled = false
        try {
            val dpm = getSystemService(DevicePolicyManager::class.java)
            dpm.wipeData(0)
        } catch (e: Exception) {
            btnDestroy.isEnabled = true
            busy(false, "Gagal menghapus work profile: ${e.message}")
        }
    }

    /** Keadaan work profile dilihat dari profil pribadi. */
    private fun diagnose(work: UserHandle): String {
        val um = getSystemService(USER_SERVICE) as UserManager
        val inside = getSystemService(LauncherApps::class.java)
            .getActivityList(packageName, work).isNotEmpty()
        fun yn(v: Boolean) = if (v) "ya" else "tidak"
        return "Status work profile:\n" +
            "Dijeda: ${yn(um.isQuietModeEnabled(work))}\n" +
            "Sudah terbuka (unlocked): ${yn(um.isUserUnlocked(work))}\n" +
            "Local Clone terlihat di dalamnya: ${yn(inside)}"
    }

    /** Membuka salinan di work profile tanpa bergantung pada launcher HP. */
    private fun openInWorkProfile(work: UserHandle) {
        val launcher = getSystemService(LauncherApps::class.java)
        val target = launcher.getActivityList(packageName, work).firstOrNull()
        if (target == null) {
            status.text = diagnose(work) +
                "\n\nLocal Clone belum terlihat di work profile. Profil belum aktif, " +
                "atau dibuat oleh aplikasi lain. Hapus work profile lalu buat lagi."
            return
        }
        try {
            launcher.startMainActivity(target.componentName, work, null, null)
        } catch (e: Exception) {
            status.text = "Gagal membuka: ${e.message}"
        }
    }

    companion object {
        private const val REQ_PROVISION = 1
        private const val REQ_PICK = 3
        private const val DESTROY_RED = 0xFFD32F2F.toInt()
    }
}
