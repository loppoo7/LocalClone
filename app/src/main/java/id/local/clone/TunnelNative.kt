package id.local.clone

/**
 * Jembatan ke mesin terowongan native (libtunnel.so, dari tunnel_jni.c).
 * Jika library belum ada, available = false dan VPN tidak akan dinyalakan.
 */
object TunnelNative {

    val available: Boolean = try {
        System.loadLibrary("localclone_tunnel")
        true
    } catch (e: UnsatisfiedLinkError) {
        false
    }

    /** Memblokir sampai terowongan berhenti. Jalankan di thread terpisah. Mengembalikan kode hasil. */
    external fun start(config: String, fd: Int): Int

    /** Menghentikan terowongan yang sedang berjalan. */
    external fun stop()
}
