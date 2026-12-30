package id.local.clone

import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.widget.ImageButton
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.ImageViewCompat

/**
 * Dasar semua layar: mengatur palet tema, animasi perpindahan warna,
 * dan animasi ikon saat tombol bulan/matahari ditekan.
 */
abstract class ThemedActivity : AppCompatActivity() {

    protected lateinit var toggle: ImageButton
    protected var shown: Palette = Palette.LIGHT
    private var anim: ValueAnimator? = null

    /** Setiap layar mengisi warna view-nya di sini. */
    protected abstract fun renderPalette(p: Palette)

    /** Dipanggil setelah view ditemukan, sebelum layar tampil. */
    protected fun initTheme(toggleButton: ImageButton) {
        toggle = toggleButton
        shown = ThemeHelper.palette(this)
        applyPalette(shown)
        toggle.setImageResource(if (ThemeHelper.isDark(this)) R.drawable.ic_sun else R.drawable.ic_moon)
        toggle.setOnClickListener { toggleTheme() }
    }

    protected fun applyPalette(p: Palette) {
        renderPalette(p)
        ImageViewCompat.setImageTintList(toggle, ColorStateList.valueOf(p.text))
    }

    protected fun dp(v: Float): Float = v * resources.displayMetrics.density

    private fun toggleTheme() {
        val toDark = !ThemeHelper.isDark(this)
        ThemeHelper.setDark(this, toDark)
        val from = shown
        val to = if (toDark) Palette.DARK else Palette.LIGHT

        // Cegah tombol ditekan lagi sebelum animasi selesai, supaya ikon tidak tidak sinkron.
        toggle.isEnabled = false
        anim?.cancel()
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ThemeHelper.DURATION_MS
            addUpdateListener {
                shown = from.lerp(to, it.animatedFraction)
                applyPalette(shown)
            }
            start()
        }
        ThemeHelper.animateIcon(toggle, showSun = toDark) { toggle.isEnabled = true }
    }
}
