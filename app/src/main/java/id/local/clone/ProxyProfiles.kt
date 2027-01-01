package id.local.clone

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Satu profil proxy hasil impor, termasuk nama dan protokol asalnya. */
data class Profile(val name: String, val protocol: String, val cfg: TunnelConfig.Config)

/**
 * Menyimpan dan mengimpor daftar proxy. Format impor mengikuti file export Super Proxy
 * (header "# superproxy:proxylist:v1" lalu JSON dengan kunci "proxies").
 */
object ProxyProfiles {

    private const val PREFS = "tunnel"
    private const val KEY = "profiles"
    private const val SELECTED = "selected"

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context): List<Profile> {
        val arr = JSONArray(prefs(ctx).getString(KEY, "[]") ?: "[]")
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Profile(
                name = o.optString("name"),
                protocol = o.optString("protocol"),
                cfg = TunnelConfig.Config(
                    host = o.optString("server"),
                    port = o.optInt("port"),
                    user = o.optString("username"),
                    pass = o.optString("password"),
                    dnsIndex = o.optInt("dns"),
                    customDns = o.optString("customDns")
                )
            )
        }
    }

    fun save(ctx: Context, list: List<Profile>) {
        val arr = JSONArray()
        for (p in list) {
            arr.put(
                JSONObject()
                    .put("name", p.name)
                    .put("protocol", p.protocol)
                    .put("server", p.cfg.host)
                    .put("port", p.cfg.port)
                    .put("username", p.cfg.user)
                    .put("password", p.cfg.pass)
                    .put("dns", p.cfg.dnsIndex)
                    .put("customDns", p.cfg.customDns)
            )
        }
        prefs(ctx).edit().putString(KEY, arr.toString()).apply()
    }

    fun selected(ctx: Context): Int = prefs(ctx).getInt(SELECTED, 0)

    fun setSelected(ctx: Context, index: Int) {
        prefs(ctx).edit().putInt(SELECTED, index).apply()
    }

    /** Membaca isi file export. Baris yang diawali '#' dilewati. */
    fun parse(text: String): List<Profile> {
        val body = text.lines().filter { !it.trimStart().startsWith("#") }.joinToString("\n").trim()
        val root: Any = when {
            body.startsWith("{") -> JSONObject(body)
            body.startsWith("[") -> JSONArray(body)
            else -> throw IllegalArgumentException("Format file tidak dikenali.")
        }
        val arr = when (root) {
            is JSONObject -> root.optJSONArray("proxies")
                ?: throw IllegalArgumentException("Tidak ada daftar \"proxies\" di file.")
            else -> root as JSONArray
        }

        val out = mutableListOf<Profile>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val server = o.optString("server")
            if (server.isBlank()) continue
            val dnsName = o.optString("dnsResolution").lowercase()
            val dns = when {
                dnsName.contains("cloudflare") -> 1
                dnsName.contains("google") -> 2
                dnsName.contains("custom") -> 3
                else -> 0
            }
            val protocol = o.optString("protocol").ifBlank { o.optString("type") }
            out.add(
                Profile(
                    name = o.optString("name").ifBlank { server },
                    protocol = protocol,
                    cfg = TunnelConfig.Config(
                        host = server,
                        port = o.optInt("port"),
                        user = o.optString("username"),
                        pass = o.optString("password"),
                        dnsIndex = dns,
                        customDns = o.optString("dnsServer")
                    )
                )
            )
        }
        if (out.isEmpty()) throw IllegalArgumentException("Tidak ada proxy yang valid di file.")
        return out
    }
}
