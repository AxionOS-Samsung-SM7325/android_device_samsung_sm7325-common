/*
 * SPDX-FileCopyrightText: The Evolution X Project
 *                         Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.preference.PreferenceManager
import org.lineageos.settings.utils.FileUtils
import java.io.File

/**
 * Wired fast charge boost for Samsung Galaxy A52s 5G / SM7325.
 *
 * Interacts with Samsung sec_battery driver nodes:
 * - siop_level: Samsung Intelligent Overheating Prevention (100 = unthrottled maximum charging)
 * - hv_charger_set: Forces high-voltage 9V/25W AFC/PD charger negotiation
 * - system_temp_level: Qualcomm battery thermal level (0 = unthrottled)
 * - thermal cooling devices of type "battery"
 */
object ChargeBoostUtils {
    private const val TAG = "ChargeBoost"

    const val KEY_BOOST = "charge_boost_enabled"
    const val KEY_FORCE_AUTH = "charge_boost_force_auth"

    // Samsung sec_battery nodes
    private const val NODE_SIOP_LEVEL = "/sys/class/power_supply/battery/siop_level"
    private const val NODE_HV_CHARGER_SET = "/sys/class/power_supply/battery/hv_charger_set"

    // Qualcomm power supply & thermal nodes
    private const val NODE_SYSTEM_TEMP_LEVEL = "/sys/class/power_supply/battery/system_temp_level"
    private const val NODE_SYSTEM_TEMP_LEVEL_ALT =
        "/sys/devices/platform/soc/soc:battery/power_supply/battery/system_temp_level"

    // Battery temperature guard, in tenths of a degree Celsius.
    const val TEMP_HOT = 420
    const val TEMP_RESUME = 400

    /** Set by [ChargeBoostService] while the battery is above the temperature guard. */
    @Volatile
    var hot = false

    private fun getBatteryCoolingNode(): String? {
        val base = File("/sys/class/thermal")
        if (!base.exists() || !base.isDirectory) return null
        val dirs = base.listFiles { file -> file.name.startsWith("cooling_device") } ?: return null
        for (dir in dirs) {
            val typeFile = File(dir, "type")
            if (typeFile.exists() && runCatching { typeFile.readText().trim() }.getOrNull() == "battery") {
                val curState = File(dir, "cur_state")
                if (curState.exists()) return curState.absolutePath
            }
        }
        return null
    }

    fun isSupported(): Boolean =
        FileUtils.fileExists(NODE_SIOP_LEVEL) ||
        FileUtils.fileExists(NODE_HV_CHARGER_SET) ||
        FileUtils.fileExists(NODE_SYSTEM_TEMP_LEVEL) ||
        FileUtils.fileExists(NODE_SYSTEM_TEMP_LEVEL_ALT) ||
        getBatteryCoolingNode() != null

    fun isEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context).getBoolean(KEY_BOOST, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(KEY_BOOST, enabled).apply()
        applyBoost(context)
    }

    fun isForceAuthEnabled(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context).getBoolean(KEY_FORCE_AUTH, false)

    fun setForceAuthEnabled(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putBoolean(KEY_FORCE_AUTH, enabled).apply()
        nudgeAuthentication(context)
    }

    fun applyBoost(context: Context) {
        val on = isEnabled(context) && !hot

        // Samsung SIOP (Samsung Intelligent Overheating Prevention)
        val siop = FileUtils.fileExists(NODE_SIOP_LEVEL) &&
                FileUtils.writeLine(NODE_SIOP_LEVEL, if (on) "100" else "100")

        // Qualcomm battery supply & cooling nodes: Level 0 = unthrottled maximum FCC
        val sysTemp = when {
            FileUtils.fileExists(NODE_SYSTEM_TEMP_LEVEL) ->
                FileUtils.writeLine(NODE_SYSTEM_TEMP_LEVEL, if (on) "0" else "1")
            FileUtils.fileExists(NODE_SYSTEM_TEMP_LEVEL_ALT) ->
                FileUtils.writeLine(NODE_SYSTEM_TEMP_LEVEL_ALT, if (on) "0" else "1")
            else -> false
        }

        val cdevPath = getBatteryCoolingNode()
        val cdev = cdevPath != null && FileUtils.writeLine(cdevPath, if (on) "0" else "1")

        Log.i(
            TAG, "Boost ${if (on) "on" else "off"} (siop=$siop, " +
                    "system_temp_level=$sysTemp, cdev=$cdev)"
        )
    }

    /**
     * Forces high-voltage 9V/25W AFC/PD negotiation if enabled.
     */
    fun nudgeAuthentication(context: Context) {
        if (!isForceAuthEnabled(context) || !isEnabled(context) || hot) return
        if (FileUtils.fileExists(NODE_HV_CHARGER_SET)) {
            val ok = FileUtils.writeLine(NODE_HV_CHARGER_SET, "1")
            Log.i(TAG, "Wrote hv_charger_set: $ok")
        }
    }

    fun startService(context: Context) {
        if (isSupported()) {
            context.startService(Intent(context, ChargeBoostService::class.java))
        }
    }
}
