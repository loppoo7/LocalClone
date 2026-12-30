package id.local.clone

import android.content.Context
import android.widget.ImageButton
import android.view.animation.OvershootInterpolator

/** Menyimpan pilihan tema dan mengatur animasi ikon bulan/matahari. */
object ThemeHelper {
    const val DURATION_MS = 800L
    private const val PREFS = "ui"
    private const val KEY = "dark"

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isDark(c: Context): Boolean = prefs(c).getBoolean(KEY, false)

    fun setDark(c: Context, dark: Boolean) {
        prefs(c).edit().putBoolean(KEY, dark).apply()
    }

    fun palette(c: Context): Palette = if (isDark(c)) Palette.DARK else Palette.LIGHT

    /**
     * Ikon berputar keluar, berganti gambar di tengah jalan, lalu berputar masuk.
     * onDone dipanggil setelah animasi selesai, dipakai untuk mengaktifkan kembali tombol.
     */
    fun animateIcon(btn: ImageButton, showSun: Boolean, onDone: () -> Unit) {
        val start = if (showSun) 200f else -200f
        btn.animate()
            .rotation(start).scaleX(0f).scaleY(0f).alpha(0f)
            .setDuration(250)
            .withEndAction {
                btn.setImageResource(if (showSun) R.drawable.ic_sun else R.drawable.ic_moon)
                btn.rotation = -start
                btn.animate()
                    .rotation(0f).scaleX(1f).scaleY(1f).alpha(1f)
                    .setDuration(450)
                    .setInterpolator(OvershootInterpolator(1.2f))
                    .withEndAction { onDone() }
                    .start()
            }
            .start()
    }
}
