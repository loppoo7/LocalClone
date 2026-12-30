package id.local.clone

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView

class AppAdapter(
    private val ctx: Context,
    private val pm: PackageManager
) : BaseAdapter() {

    private var items: List<ApplicationInfo> = emptyList()
    private var textColor = Color.BLACK
    private var mutedColor = Color.GRAY
    private var bgColor = Color.WHITE

    fun submit(list: List<ApplicationInfo>) {
        items = list
        notifyDataSetChanged()
    }

    /** Tidak memanggil notify agar tidak membangun ulang daftar setiap frame animasi. */
    fun setColors(p: Palette) {
        textColor = p.text
        mutedColor = p.muted
        bgColor = p.bg
    }

    override fun getCount(): Int = items.size
    override fun getItem(position: Int): Any = items[position]
    override fun getItemId(position: Int): Long = position.toLong()

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val v = convertView ?: LayoutInflater.from(ctx).inflate(R.layout.item_app, parent, false)
        val info = items[position]
        v.findViewById<TextView>(R.id.name).apply {
            text = pm.getApplicationLabel(info)
            setTextColor(textColor)
        }
        v.findViewById<TextView>(R.id.pkg).apply {
            text = info.packageName
            setTextColor(mutedColor)
        }
        v.setBackgroundColor(bgColor)
        return v
    }
}
