/*
 * SPDX-FileCopyrightText: 2026 Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.camera

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.UserHandle
import android.provider.Settings
import android.util.Log
import android.view.Display

object CameraRingUtils {
    private const val TAG = "CameraRingUtils"
    private const val PACKAGE_SYSTEMUI = "com.android.systemui"
    private const val SETTING_CAMERA_RING = "camera_ring_enabled"

    fun isSupported(context: Context): Boolean {
        val pm = context.packageManager
        if (!pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)) {
            return false
        }
        val cutout = context.getSystemService(DisplayManager::class.java)
            ?.getDisplay(Display.DEFAULT_DISPLAY)
            ?.cutout
        if (cutout == null || cutout.isEmpty) {
            return false
        }
        return try {
            val sysUiRes = pm.getResourcesForApplication(PACKAGE_SYSTEMUI)
            val resId = sysUiRes.getIdentifier(
                "config_enableDisplayCutoutProtection",
                "bool",
                PACKAGE_SYSTEMUI,
            )
            resId != 0 && sysUiRes.getBoolean(resId)
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun syncAvailability(context: Context) {
        val state = if (isSupported(context)) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        val pm = context.packageManager
        for (cls in arrayOf(CameraRingActivity::class.java, CameraRingTileService::class.java)) {
            val cn = ComponentName(context, cls)
            if (pm.getComponentEnabledSetting(cn) != state) {
                pm.setComponentEnabledSetting(cn, state, PackageManager.DONT_KILL_APP)
            }
        }
    }

    fun isEnabled(context: Context): Boolean {
        return Settings.Secure.getIntForUser(
            context.contentResolver,
            SETTING_CAMERA_RING,
            0,
            UserHandle.USER_CURRENT,
        ) == 1
    }

    fun setEnabled(context: Context, enabled: Boolean): Boolean {
        return try {
            Settings.Secure.putIntForUser(
                context.contentResolver,
                SETTING_CAMERA_RING,
                if (enabled) 1 else 0,
                UserHandle.USER_CURRENT,
            )
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to set camera_ring_enabled", e)
            false
        }
    }
}
