package id.local.clone

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.net.ProxyInfo

/**
 * Proxy yang direkomendasikan untuk work profile. Profile owner bisa mengaturnya dengan
 * setRecommendedGlobalProxy (API 23+). Aplikasi yang membaca pengaturan proxy sistem
 * akan memakainya, tetapi aplikasi yang tidak memakainya tetap berjalan tanpa proxy.
 */
object ProxySetup {

    private const val PREFS = "proxy"

    fun savedHost(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("host", "") ?: ""

    fun savedPort(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("port", "") ?: ""

    fun savedExclude(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("exclude", "") ?: ""

    /** Menerapkan proxy. Mengembalikan pesan status untuk ditampilkan. */
    fun apply(context: Context, host: String, portText: String, exclude: String = ""): String {
        val port = portText.toIntOrNull()
        if (host.isBlank() || port == null || port !in 1..65535) {
            return "Isi host dan port (1-65535) dengan benar."
        }
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(context, AdminReceiver::class.java)
        return try {
            // Daftar pengecualian dipisah koma, dibersihkan dari spasi kosong.
            val exclusions = exclude.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            dpm.setRecommendedGlobalProxy(
                admin, ProxyInfo.buildDirectProxy(host.trim(), port, exclusions)
            )
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString("host", host.trim())
                .putString("port", port.toString())
                .putString("exclude", exclude.trim())
                .apply()
            "Proxy ${host.trim()}:$port diterapkan untuk work profile." +
                if (exclusions.isEmpty()) "" else " Dikecualikan: ${exclusions.joinToString()}."
        } catch (e: SecurityException) {
            "Gagal menerapkan proxy: ${e.message}"
        } catch (e: IllegalArgumentException) {
            "Alamat proxy tidak valid: ${e.message}"
        }
    }

    /** Menghapus proxy yang direkomendasikan. */
    fun clear(context: Context): String {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        val admin = ComponentName(context, AdminReceiver::class.java)
        return try {
            dpm.setRecommendedGlobalProxy(admin, null)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
            "Proxy work profile dihapus."
        } catch (e: SecurityException) {
            "Gagal menghapus proxy: ${e.message}"
        }
    }
}
