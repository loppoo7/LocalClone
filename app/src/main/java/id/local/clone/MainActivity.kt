package id.local.clone

import android.app.AlertDialog
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.LauncherApps
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.net.VpnService
import android.content.ComponentName
import android.os.Bundle
import android.os.Process
import android.widget.Toast
import android.os.UserHandle
import android.os.UserManager
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

class MainActivity : ThemedActivity() {

    private lateinit var root: LinearLayout
    private lateinit var header: LinearLayout
    private lateinit var headerTitle: TextView
    private lateinit var pageHome: View
    private lateinit var pageProxy: View
    private lateinit var bottomBar: LinearLayout
    private lateinit var btnNavHome: Button
    private lateinit var btnNavProxy: Button
    private lateinit var btnProvision: Button
    private lateinit var btnOpenClone: Button
    private lateinit var btnImport: Button
    private lateinit var btnDestroy: Button
    private lateinit var progress: ProgressBar
    private lateinit var status: TextView
    private lateinit var etHost: EditText
    private lateinit var etPort: EditText
    private lateinit var etUser: EditText
    private lateinit var etPass: EditText
    private lateinit var btnDns: Button
    private lateinit var etCustomDns: EditText
    private lateinit var btnVpn: Button
    private lateinit var btnImportProxy: Button
    private lateinit var btnUdp: Button
    private lateinit var btnPickProxy: Button
    private lateinit var proxyStatus: TextView

    private var onProxyPage = false
    private var dnsIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.root)
        header = findViewById(R.id.header)
        headerTitle = findViewById(R.id.headerTitle)
        pageHome = findViewById(R.id.pageHome)
        pageProxy = findViewById(R.id.pageProxy)
        bottomBar = findViewById(R.id.bottomBar)
        btnNavHome = findViewById(R.id.btnNavHome)
        btnNavProxy = findViewById(R.id.btnNavProxy)
        btnProvision = findViewById(R.id.btnProvision)
        btnOpenClone = findViewById(R.id.btnOpenClone)
        btnImport = findViewById(R.id.btnImport)
        btnDestroy = findViewById(R.id.btnDestroy)
        progress = findViewById(R.id.progress)
        status = findViewById(R.id.status)
        etHost = findViewById(R.id.etHost)
        etPort = findViewById(R.id.etPort)
        etUser = findViewById(R.id.etUser)
        etPass = findViewById(R.id.etPass)
        btnDns = findViewById(R.id.btnDns)
        etCustomDns = findViewById(R.id.etCustomDns)
        btnVpn = findViewById(R.id.btnVpn)
        btnImportProxy = findViewById(R.id.btnImportProxy)
        btnUdp = findViewById(R.id.btnUdp)
        btnUdp.text = udpLabel()
        btnUdp.setOnClickListener {
            TunnelConfig.setUdpEnabled(this, !TunnelConfig.udpEnabled(this))
            btnUdp.text = udpLabel()
        }
        btnPickProxy = findViewById(R.id.btnPickProxy)
        proxyStatus = findViewById(R.id.proxyStatus)

        btnNavHome.setOnClickListener { showPage(proxy = false) }
        btnNavProxy.setOnClickListener { showPage(proxy = true) }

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
            } catch (e: ActivityNotFoundException) {
                status.text = "Work profile tidak punya pengelola file untuk memilih file. " +
                    "Kirim file dari pengelola file profil pribadi lewat Switch to work profile."
            }
        }
        btnDestroy.setOnClickListener { confirmDestroy() }

        val cfg = TunnelConfig.load(this)
        etHost.setText(cfg.host)
        etPort.setText(if (cfg.port > 0) cfg.port.toString() else "")
        etUser.setText(cfg.user)
        etPass.setText(cfg.pass)
        etCustomDns.setText(cfg.customDns)
        dnsIndex = cfg.dnsIndex
        btnDns.text = dnsLabel()
        btnDns.setOnClickListener {
            dnsIndex = (dnsIndex + 1) % TunnelConfig.DNS_OPTIONS.size
            btnDns.text = dnsLabel()
        }
        btnVpn.setOnClickListener { toggleVpn() }

        btnImportProxy.setOnClickListener {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*")
                    .putExtra(
                        Intent.EXTRA_MIME_TYPES,
                        arrayOf("application/json", "text/plain", "application/octet-stream")
                    ),
                REQ_PROXY_IMPORT
            )
        }
        btnPickProxy.setOnClickListener {
            val list = ProxyProfiles.load(this)
            if (list.isEmpty()) {
                proxyStatus.text = "Belum ada proxy. Impor daftar proxy dulu."
                return@setOnClickListener
            }
            val next = (ProxyProfiles.selected(this) + 1) % list.size
            ProxyProfiles.setSelected(this, next)
            applyProfile(list[next])
        }
        ProxyProfiles.load(this).getOrNull(ProxyProfiles.selected(this))?.let { btnPickProxy.text = "Proxy: ${it.name}" }

        initTheme(findViewById<ImageButton>(R.id.themeToggle))
    }

    override fun onResume() {
        super.onResume()
        refresh()
        refreshVpn()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_PROVISION -> refresh()
            REQ_PICK -> {
                val uri = data?.data
                if (resultCode == RESULT_OK && uri != null) installFromUri(uri)
            }
            REQ_PROXY_IMPORT -> {
                val uri = data?.data
                if (resultCode == RESULT_OK && uri != null) importProxies(uri)
            }
            REQ_VPN -> {
                if (resultCode == RESULT_OK) startTunnel() else proxyStatus.text = "Izin VPN ditolak."
            }
        }
    }

    override fun renderPalette(p: Palette) {
        root.setBackgroundColor(p.bg)
        header.setBackgroundColor(p.bar)
        headerTitle.setTextColor(p.text)
        status.setTextColor(p.muted)
        proxyStatus.setTextColor(p.muted)
        for (b in listOf(btnProvision, btnOpenClone, btnImport, btnDns, btnVpn, btnImportProxy, btnPickProxy, btnUdp)) {
            b.background = pill(p.primary)
            b.setTextColor(p.onPrimary)
        }
        btnDestroy.background = pill(DESTROY_RED)
        btnDestroy.setTextColor(0xFFFFFFFF.toInt())

        for (field in listOf(etHost, etPort, etUser, etPass, etCustomDns)) {
            field.background = pill(p.card)
            field.setTextColor(p.text)
            field.setHintTextColor(p.muted)
        }

        bottomBar.setBackgroundColor(p.bar)
        styleNav(btnNavHome, selected = !onProxyPage, p)
        styleNav(btnNavProxy, selected = onProxyPage, p)
    }

    private fun styleNav(btn: Button, selected: Boolean, p: Palette) {
        btn.background = pill(if (selected) p.primary else p.toggleBg)
        btn.setTextColor(if (selected) p.onPrimary else p.text)
    }

    private fun pill(color: Int) = GradientDrawable().apply {
        cornerRadius = dp(24f)
        setColor(color)
    }

    private fun showPage(proxy: Boolean) {
        onProxyPage = proxy
        pageHome.visibility = if (proxy) View.GONE else View.VISIBLE
        pageProxy.visibility = if (proxy) View.VISIBLE else View.GONE
        applyPalette(shown)
        if (proxy) refreshVpn()
    }

    /** Membaca file export Super Proxy, menyimpan daftarnya, lalu memilih proxy pertama. */
    private fun importProxies(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: throw IllegalStateException("File tidak bisa dibaca")
            val list = ProxyProfiles.parse(text)
            ProxyProfiles.save(this, list)
            ProxyProfiles.setSelected(this, 0)
            applyProfile(list[0])
            val socks = list.count { it.protocol.equals("SOCKS5", ignoreCase = true) }
            proxyStatus.text = "${list.size} proxy diimpor ($socks SOCKS5). Tekan \"Pilih proxy\" untuk ganti."
        } catch (e: Exception) {
            proxyStatus.text = "Gagal impor: ${e.message}"
        }
    }

    /** Mengisi form dengan data proxy yang dipilih. */
    private fun applyProfile(p: Profile) {
        etHost.setText(p.cfg.host)
        etPort.setText(if (p.cfg.port > 0) p.cfg.port.toString() else "")
        etUser.setText(p.cfg.user)
        etPass.setText(p.cfg.pass)
        dnsIndex = p.cfg.dnsIndex
        btnDns.text = dnsLabel()
        etCustomDns.setText(p.cfg.customDns)
        btnPickProxy.text = "Proxy: ${p.name}"
        proxyStatus.text = if (p.protocol.equals("SOCKS5", ignoreCase = true)) {
            "Dipilih: ${p.name} (SOCKS5)"
        } else {
            "Dipilih: ${p.name} (${p.protocol}). VPN hanya mendukung SOCKS5, pilih proxy SOCKS5."
        }
    }

    private fun udpLabel(): String = "UDP: " + if (TunnelConfig.udpEnabled(this)) "aktif" else "nonaktif"

    private fun dnsLabel(): String = "DNS: " + TunnelConfig.DNS_OPTIONS[dnsIndex]

    /** Menyimpan isi form, memeriksa izin VPN, lalu menyalakan layanan. */
    private fun toggleVpn() {
        if (TunnelVpnService.isActive()) {
            startService(Intent(this, TunnelVpnService::class.java).setAction(TunnelVpnService.ACTION_STOP))
            proxyStatus.postDelayed({ refreshVpn() }, 500)
            return
        }
        val cfg = readForm()
        TunnelConfig.save(this, cfg)
        TunnelConfig.validate(cfg)?.let {
            proxyStatus.text = it
            return
        }
        val consent = VpnService.prepare(this)
        if (consent != null) {
            startActivityForResult(consent, REQ_VPN)
        } else {
            startTunnel()
        }
    }

    private fun readForm(): TunnelConfig.Config = TunnelConfig.Config(
        host = etHost.text.toString(),
        port = etPort.text.toString().toIntOrNull() ?: 0,
        user = etUser.text.toString(),
        pass = etPass.text.toString(),
        dnsIndex = dnsIndex,
        customDns = etCustomDns.text.toString()
    )

    private fun startTunnel() {
        startService(Intent(this, TunnelVpnService::class.java).setAction(TunnelVpnService.ACTION_START))
        proxyStatus.text = "Menghubungkan..."
        proxyStatus.postDelayed({ refreshVpn() }, 800)
    }

    private fun refreshVpn() {
        btnVpn.text = if (TunnelVpnService.isActive()) "Putuskan VPN" else "Hubungkan VPN"
        if (onProxyPage) proxyStatus.text = "Status: ${TunnelVpnService.state}"
    }

    /** Tampilan berbeda untuk profil pribadi dan untuk salinan di work profile. */
    private fun refresh() {
        if (ProfileSetup.isProfileOwner(this)) {
            ProfileSetup.ensure(this)
            btnProvision.visibility = View.GONE
            btnOpenClone.visibility = View.GONE
            btnImport.visibility = View.VISIBLE
            btnDestroy.visibility = View.VISIBLE
            bottomBar.visibility = View.VISIBLE
            status.text = ApkInstaller.lastResult.ifEmpty { "Ini salinan Local Clone di dalam work profile." }
            showPage(proxy = onProxyPage)
            return
        }
        bottomBar.visibility = View.GONE
        pageProxy.visibility = View.GONE
        pageHome.visibility = View.VISIBLE
        onProxyPage = false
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
    private fun installFromUri(uri: Uri) {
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
        val dpm = getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(this, AdminReceiver::class.java)
        val removed = try {
            // Profile owner menghapus profilnya sendiri. Ini jalur yang dirancang untuk work profile.
            dpm.removeUser(admin, Process.myUserHandle())
        } catch (e: Exception) {
            false
        }
        if (!removed) {
            val owner = dpm.isProfileOwnerApp(packageName)
            val active = dpm.isAdminActive(admin)
            btnDestroy.isEnabled = true
            busy(false,
                "Aplikasi ini tidak bisa menghapus work profile sendiri (profile owner: $owner, admin aktif: $active). " +
                "Hapus lewat Pengaturan > Pengguna & akun > Work profile > Hapus.")
            return
        }
        Toast.makeText(this, "Work profile dihapus.", Toast.LENGTH_SHORT).show()
    }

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
        private const val REQ_VPN = 4
        private const val REQ_PROXY_IMPORT = 5
        private const val DESTROY_RED = 0xFFD32F2F.toInt()
    }
}
