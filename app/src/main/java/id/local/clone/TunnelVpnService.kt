package id.local.clone

import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import java.io.File

/**
 * Layanan VPN yang hanya menangkap lalu lintas work profile (karena dijalankan dari salinan
 * di work profile). Izin VPN harus diberikan lewat VpnService.prepare sebelum layanan dimulai.
 */
class TunnelVpnService : VpnService() {

    private var pfd: ParcelFileDescriptor? = null
    private val handler = Handler(Looper.getMainLooper())

    /** Memeriksa apakah mesin native masih berjalan. Jika berhenti, status diperbarui. */
    private val watchdog = object : Runnable {
        override fun run() {
            if (state.startsWith("Terhubung") && !TunnelNative.isRunning()) {
                setState("Terputus: mesin berhenti. Tekan Hubungkan lagi.")
                pfd = null
                stopSelf()
                return
            }
            if (state.startsWith("Terhubung")) handler.postDelayed(this, 3000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTunnel()
        } else {
            startTunnel()
        }
        return START_NOT_STICKY
    }

    private fun startTunnel() {
        if (pfd != null) return
        if (!TunnelNative.available) {
            setState("Mesin terowongan belum terpasang. VPN tidak dinyalakan agar internet work profile tetap jalan.")
            stopSelf()
            return
        }
        val cfg = TunnelConfig.load(this)
        TunnelConfig.validate(cfg)?.let {
            setState(it)
            stopSelf()
            return
        }

        val builder = Builder()
            .setSession("Local Clone")
            .setMtu(TunnelConfig.MTU)
            .addAddress("198.18.0.1", 32)
            .addRoute("0.0.0.0", 0)
            .addDnsServer(TunnelConfig.dnsAddress(cfg))
        try {
            // Koneksi ke server proxy dari aplikasi ini sendiri tidak boleh masuk ke VPN, supaya tidak berputar.
            builder.addDisallowedApplication(packageName)
        } catch (e: PackageManager.NameNotFoundException) {
            setState("Gagal mengatur pengecualian aplikasi: ${e.message}")
            stopSelf()
            return
        }

        val fd = builder.establish()
        if (fd == null) {
            setState("Izin VPN belum diberikan.")
            stopSelf()
            return
        }

        // Konfigurasi ditulis ke file, karena mesin native membacanya dari path.
        val configFile = File(filesDir, "hev-socks5-tunnel.yml")
        configFile.writeText(TunnelConfig.yaml(cfg, TunnelConfig.udpEnabled(this)))

        // Mulai terowongan. Kepemilikan fd dipindahkan ke mesin native, jadi tidak ditutup di sini.
        val nativeFd = fd.detachFd()
        val ok = TunnelNative.start(configFile.absolutePath, nativeFd)
        if (ok) {
            pfd = null
            setState("Terhubung ke ${cfg.host}:${cfg.port}")
            handler.postDelayed(watchdog, 3000)
        } else {
            setState("Gagal memulai mesin terowongan.")
            stopSelf()
        }
    }

    private fun stopTunnel() {
        handler.removeCallbacks(watchdog)
        if (TunnelNative.available) TunnelNative.stop()
        pfd?.close()
        pfd = null
        setState("Terputus")
        stopSelf()
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "id.local.clone.VPN_START"
        const val ACTION_STOP = "id.local.clone.VPN_STOP"

        @Volatile
        var state: String = "Terputus"
            private set

        private fun setState(s: String) {
            state = s
        }

        fun isActive(): Boolean = state.startsWith("Terhubung") || state.startsWith("Menghubungkan")
    }
}
