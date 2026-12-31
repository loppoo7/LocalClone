package id.local.clone

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.os.UserHandle
import android.os.UserManager
import android.view.View
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : ThemedActivity() {

    private lateinit var root: LinearLayout
    private lateinit var header: LinearLayout
    private lateinit var headerTitle: TextView
    private lateinit var btnProvision: Button
    private lateinit var btnOpenClone: Button
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.root)
        header = findViewById(R.id.header)
        headerTitle = findViewById(R.id.headerTitle)
        btnProvision = findViewById(R.id.btnProvision)
        btnOpenClone = findViewById(R.id.btnOpenClone)
        status = findViewById(R.id.status)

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
        initTheme(findViewById<ImageButton>(R.id.themeToggle))
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PROVISION) refresh()
    }

    override fun renderPalette(p: Palette) {
        root.setBackgroundColor(p.bg)
        header.setBackgroundColor(p.bar)
        headerTitle.setTextColor(p.text)
        status.setTextColor(p.muted)
        btnProvision.background = pill(p.primary)
        btnProvision.setTextColor(p.onPrimary)
        btnOpenClone.background = pill(p.primary)
        btnOpenClone.setTextColor(p.onPrimary)
    }

    private fun pill(color: Int) = GradientDrawable().apply {
        cornerRadius = dp(24f)
        setColor(color)
    }

    private fun refresh() {
        // Salinan di dalam work profile: cukup pastikan profil aktif.
        if (ProfileSetup.isProfileOwner(this)) {
            ProfileSetup.enable(this, "buka aplikasi")
            btnProvision.visibility = View.GONE
            btnOpenClone.visibility = View.GONE
            status.text = "Ini salinan Local Clone di dalam work profile."
            return
        }
        val work = WorkProfile.findWorkProfile(this)
        val hasWork = work != null
        btnProvision.text = if (hasWork) "Buka Local Clone di work profile" else "Buat work profile"
        btnOpenClone.isEnabled = hasWork
        btnOpenClone.alpha = if (hasWork) 1f else 0.4f
        status.text = if (work != null) diagnose(work)
        else "Buat work profile dulu. Setelah itu pengklon bisa dibuka."
    }

    /** Keadaan work profile dilihat dari profil pribadi. */
    private fun diagnose(work: UserHandle): String {
        val um = getSystemService(Context.USER_SERVICE) as UserManager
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
    }
}
