package id.local.clone

import android.app.admin.DeviceAdminReceiver

/** Dibutuhkan agar aplikasi bisa dijadikan profile owner lewat provisioning. */
class AdminReceiver : DeviceAdminReceiver()
