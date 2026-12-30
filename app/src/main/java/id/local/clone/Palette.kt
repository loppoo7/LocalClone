package id.local.clone

import android.animation.ArgbEvaluator
import android.graphics.Color

/** Kumpulan warna satu tema. Warna dicampur (lerp) saat animasi berjalan. */
data class Palette(
    val bg: Int, val bar: Int, val text: Int, val muted: Int,
    val primary: Int, val onPrimary: Int, val card: Int,
    val toggleBg: Int, val divider: Int
) {
    fun lerp(to: Palette, f: Float): Palette {
        val e = ArgbEvaluator()
        fun c(a: Int, b: Int) = e.evaluate(f, a, b) as Int
        return Palette(
            c(bg, to.bg), c(bar, to.bar), c(text, to.text), c(muted, to.muted),
            c(primary, to.primary), c(onPrimary, to.onPrimary), c(card, to.card),
            c(toggleBg, to.toggleBg), c(divider, to.divider)
        )
    }

    companion object {
        val LIGHT = Palette(
            bg = Color.parseColor("#EDF3F7"), bar = Color.parseColor("#D3E2EC"),
            text = Color.parseColor("#22313F"), muted = Color.parseColor("#55667A"),
            primary = Color.parseColor("#4A7FA0"), onPrimary = Color.WHITE,
            card = Color.parseColor("#DFE9F0"), toggleBg = Color.parseColor("#1A22313F"),
            divider = Color.parseColor("#C5D6E2")
        )
        val DARK = Palette(
            bg = Color.parseColor("#1E2430"), bar = Color.parseColor("#262D3B"),
            text = Color.parseColor("#D5DCE8"), muted = Color.parseColor("#8D98AB"),
            primary = Color.parseColor("#8AA4C8"), onPrimary = Color.parseColor("#1E2430"),
            card = Color.parseColor("#262D3B"), toggleBg = Color.parseColor("#1AD5DCE8"),
            divider = Color.parseColor("#343D4E")
        )
    }
}
