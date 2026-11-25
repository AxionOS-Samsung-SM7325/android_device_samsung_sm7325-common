/*
 * SPDX-FileCopyrightText: The LineageOS Project
 *                         Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import android.util.Log
import androidx.preference.PreferenceManager
import org.lineageos.settings.utils.FileUtils

/**
 * Bypass Charging (Direct Power / Pass-through) for Samsung Galaxy A52s 5G / SM7325.
 *
 * Interacts with Samsung sec_battery driver node:
 * - charging_enabled: 0 to suspend battery charging while keeping USB power alive; 1 to resume.
 *
 * NOTE: Never write to normal_mode_bypass! On SM5714 charger IC, normal_mode_bypass
 * activates factory jig test mode (SM5714_CHG_REG_FACTORY1 ENBYPASS), which disables
 * reverse current protection (OFFREVERSE=1) and disables input current limiting (AICLEN_VBUS=0).
 * On a retail device with battery attached, this causes an instantaneous system rail
 * brownout that triggers Qualcomm PMIC hardware SMPL (Sudden Momentary Power Loss) panic.
 */
object BypassChargingUtils {
    private const val TAG = "BypassCharging"

    const val KEY_BYPASS = "bypass_charging_enabled"

    // Kernel power supply node
    private const val NODE_CHARGING_ENABLED = "/sys/class/power_supply/battery/charging_enabled"

    fun isSupported(): Boolean = FileUtils.fileExists(NODE_CHARGING_ENABLED)

    fun isEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context).getBoolean(KEY_BYPASS, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(KEY_BYPASS, enabled).apply()
        applyBypass(context, enabled)
        notifyTile(context)
    }

    /**
     * Applies bypass charging state to sysfs nodes.
     * When enabled: charging_enabled = 0 (stops charging battery while maintaining USB power)
     * When disabled: charging_enabled = 1 (normal charging resumed)
     */
    fun applyBypass(context: Context, enabled: Boolean = isEnabled(context)) {
        if (!isSupported()) {
            Log.w(TAG, "Bypass charging is not supported on this device")
            return
        }

        val chgOk = FileUtils.writeLine(NODE_CHARGING_ENABLED, if (enabled) "0" else "1")

        Log.i(
            TAG,
            "Bypass charging " + (if (enabled) "ENABLED" else "DISABLED") + " " +
                    "(charging_enabled=" + (if (enabled) 0 else 1) + ":" + chgOk + ")"
        )
    }

    fun restoreOnBoot(context: Context) {
        if (isEnabled(context)) {
            Log.i(TAG, "Restoring bypass charging on boot")
            applyBypass(context, true)
        }
    }

    fun notifyTile(context: Context) {
        runCatching {
            TileService.requestListeningState(
                context,
                ComponentName(context, BypassChargingTileService::class.java)
            )
        }
    }
}
