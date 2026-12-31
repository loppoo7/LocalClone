package id.local.clone

import android.app.Activity
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : ThemedActivity() {

    private lateinit var root: LinearLayout
    private lateinit var header: LinearLayout
    private lateinit var headerTitle: TextView
    private lateinit var btnProvision: Button
    private lateinit var btnOpenClone: Button
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.root)
        header = findViewById(R.id.header)
        headerTitle = findViewById(R.id.headerTitle)
        btnProvision = findViewById(R.id.btnProvision)
        btnOpenClone = findViewById(R.id.btnOpenClone)
        status = findViewById(R.id.status)

        btnProvision.setOnClickListener {
            startActivityForResult(WorkProfile.provisionIntent(this), REQ_PROVISION)
        }
        btnOpenClone.setOnClickListener {
            startActivity(Intent(this, CloneActivity::class.java))
        }
        initTheme(findViewById<ImageButton>(R.id.themeToggle))
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PROVISION) refresh()
    }

    override fun renderPalette(p: Palette) {
        root.setBackgroundColor(p.bg)
        header.setBackgroundColor(p.bar)
        headerTitle.setTextColor(p.text)
        status.setTextColor(p.muted)
        btnProvision.background = pill(p.primary)
        btnProvision.setTextColor(p.onPrimary)
        btnOpenClone.background = pill(p.primary)
        btnOpenClone.setTextColor(p.onPrimary)
    }

    private fun pill(color: Int) = GradientDrawable().apply {
        cornerRadius = dp(24f)
        setColor(color)
    }

    private fun refresh() {
        val hasWork = WorkProfile.findWorkProfile(this) != null
        btnProvision.text = if (hasWork) "Work profile sudah ada" else "Buat work profile"
        btnProvision.isEnabled = !hasWork
        btnProvision.alpha = if (hasWork) 0.4f else 1f
        btnOpenClone.isEnabled = hasWork
        btnOpenClone.alpha = if (hasWork) 1f else 0.4f
        status.text = if (hasWork)
            "Work profile siap. Buka pengklon untuk memilih aplikasi."
        else
            "Buat work profile dulu. Setelah itu pengklon bisa dibuka."
    }

    companion object {
        private const val REQ_PROVISION = 1
    }
}
