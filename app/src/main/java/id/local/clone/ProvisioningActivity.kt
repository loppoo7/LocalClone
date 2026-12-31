package id.local.clone

import android.app.Activity
import android.os.Bundle

/** Jalur kedua (Android 8+): sistem membuka activity ini setelah provisioning berhasil. */
class ProvisioningActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ProfileSetup.enable(this, "activity")
        finish()
    }
}
