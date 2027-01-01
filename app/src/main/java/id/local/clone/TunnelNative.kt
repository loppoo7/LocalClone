package id.local.clone

import hev.htproxy.TProxyService

/**
 * Pembungkus tipis di atas TProxyService (bawaan hev-socks5-tunnel).
 * available = false jika libhev-socks5-tunnel.so tidak ikut terkompilasi.
 */
object TunnelNative {

    val available: Boolean = try {
        System.loadLibrary("hev-socks5-tunnel")
        true
    } catch (e: UnsatisfiedLinkError) {
        false
    }

    /** Memulai terowongan di thread native. Mengembalikan true jika berhasil dimulai. */
    fun start(configPath: String, fd: Int): Boolean = TProxyService.TProxyStartService(configPath, fd)

    /** Menghentikan terowongan dan menunggu thread-nya selesai. */
    fun stop(): Boolean = TProxyService.TProxyStopService()

    fun isRunning(): Boolean = available && TProxyService.TProxyIsRunning()
}
