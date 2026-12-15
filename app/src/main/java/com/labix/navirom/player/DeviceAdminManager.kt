package com.labix.navirom.player

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent

class DeviceAdminManager(context: Context) {
    private val appContext = context.applicationContext
    private val component = ComponentName(appContext, NaviromDeviceAdminReceiver::class.java)
    private val dpm = appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager

    fun isActive(): Boolean = try {
        dpm?.isAdminActive(component) == true
    } catch (_: Throwable) {
        false
    }

    fun activationIntent(): Intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
        putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, component)
        putExtra(
            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
            "Locks the screen when the sleep timer ends"
        )
    }

    fun lockNow(): Boolean {
        if (!isActive()) return false
        return try {
            dpm?.lockNow()
            true
        } catch (_: Throwable) {
            false
        }
    }
}
