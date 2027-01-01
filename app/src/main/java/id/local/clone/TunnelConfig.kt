package id.local.clone

import android.content.Context

/** Pengaturan VPN work profile: server SOCKS5, autentikasi, dan DNS. */
object TunnelConfig {

    private const val PREFS = "tunnel"

    val DNS_OPTIONS = listOf(
        "Proxy (1.1.1.1 lewat terowongan)",
        "Cloudflare 1.1.1.1",
        "Google 8.8.8.8",
        "Custom"
    )

    data class Config(
        val host: String,
        val port: Int,
        val user: String,
        val pass: String,
        val dnsIndex: Int,
        val customDns: String
    )

    fun load(ctx: Context): Config {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Config(
            host = p.getString("host", "") ?: "",
            port = p.getInt("port", 0),
            user = p.getString("user", "") ?: "",
            pass = p.getString("pass", "") ?: "",
            dnsIndex = p.getInt("dns", 0),
            customDns = p.getString("customDns", "") ?: ""
        )
    }

    fun save(ctx: Context, c: Config) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("host", c.host.trim())
            .putInt("port", c.port)
            .putString("user", c.user)
            .putString("pass", c.pass)
            .putInt("dns", c.dnsIndex)
            .putString("customDns", c.customDns.trim())
            .apply()
    }

    /** Alamat DNS yang dipasang ke VPN. Pilihan "Proxy" memakai 1.1.1.1 yang lalu lewat terowongan. */
    fun dnsAddress(c: Config): String = when (c.dnsIndex) {
        0, 1 -> "1.1.1.1"
        2 -> "8.8.8.8"
        else -> c.customDns.trim()
    }

    /** Pesan error jika pengaturan belum lengkap, atau null jika sudah valid. */
    fun validate(c: Config): String? {
        if (c.host.isBlank()) return "Isi host server SOCKS5."
        if (c.port !in 1..65535) return "Port harus 1-65535."
        if (c.dnsIndex == 3 && c.customDns.isBlank()) return "Isi alamat DNS custom."
        if (c.user.isNotBlank() && c.pass.isBlank()) return "Username dan password harus diisi keduanya."
        if (c.user.isBlank() && c.pass.isNotBlank()) return "Username dan password harus diisi keduanya."
        return null
    }

    /** MTU 1500 agar paket tidak terlalu besar untuk jalur ke server (MTU 8500 membuat koneksi macet). */
    const val MTU = 1500

    fun udpEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("udp", true)

    fun setUdpEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("udp", on).apply()
    }

    /** Konfigurasi untuk mesin terowongan (format YAML). */
    fun yaml(c: Config, udp: Boolean): String {
        val sb = StringBuilder()
        sb.append("tunnel:\n")
        sb.append("  mtu: $MTU\n")
        sb.append("  ipv4: 198.18.0.1\n")
        sb.append("socks5:\n")
        sb.append("  address: ${c.host}\n")
        sb.append("  port: ${c.port}\n")
        sb.append("  udp: '${if (udp) "udp" else "tcp"}'\n")
        if (c.user.isNotBlank()) {
            // hev mewajibkan username dan password keduanya jika salah satunya diisi.
            sb.append("  username: '${c.user.replace("'", "''")}'\n")
            sb.append("  password: '${c.pass.replace("'", "''")}'\n")
        }
        return sb.toString()
    }
}
