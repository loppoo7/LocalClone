package id.local.clone

import android.content.Intent
import android.content.pm.PackageManager
import android.net.VpnService
import android.os.ParcelFileDescriptor

/**
 * Layanan VPN yang hanya menangkap lalu lintas work profile (karena dijalankan dari salinan
 * di work profile). Izin VPN harus diberikan lewat VpnService.prepare sebelum layanan dimulai.
 */
class TunnelVpnService : VpnService() {

    private var pfd: ParcelFileDescriptor? = null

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
        val error = TunnelConfig.validate(cfg)
        if (error != null) {
            setState(error)
            stopSelf()
            return
        }

        val builder = Builder()
            .setSession("Local Clone")
            .setMtu(8500)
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
        pfd = fd
        val yaml = TunnelConfig.yaml(cfg)
        setState("Terhubung ke ${cfg.host}:${cfg.port}")
        Thread {
            val code = TunnelNative.start(yaml, fd.fd)
            setState(if (code == 0) "Terputus" else "Gagal (kode $code)")
        }.start()
    }

    private fun stopTunnel() {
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
