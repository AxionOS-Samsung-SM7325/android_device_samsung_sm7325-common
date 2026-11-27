/*
 * SPDX-FileCopyrightText: 2026 Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.thermal

import android.content.Context
import android.content.Intent
import android.hardware.power.Mode
import android.os.IPowerManager
import android.os.RemoteException
import android.os.ServiceManager
import android.os.UserHandle
import android.util.Log
import androidx.preference.PreferenceManager
import org.lineageos.settings.R

object ThermalUtils {
    private const val TAG = "SamsungThermalUtils"
    private const val PREF_KEY_MANUAL_PROFILE = "thermal_manual_profile"
    private const val PREF_PREFIX_APP = "thermal_app_"

    const val PROFILE_DEFAULT = 0
    const val PROFILE_GAMING = 1
    const val PROFILE_BENCHMARK = 2
    const val PROFILE_STREAMING = 3
    const val PROFILE_BROWSER = 4
    const val PROFILE_CAMERA = 5

    val ALL_PROFILES = listOf(
        PROFILE_DEFAULT,
        PROFILE_GAMING,
        PROFILE_BENCHMARK,
        PROFILE_STREAMING,
        PROFILE_BROWSER,
        PROFILE_CAMERA,
    )

    private var activeProfile = PROFILE_DEFAULT

    private fun powerModeForProfile(profile: Int): Int? = when (profile) {
        PROFILE_GAMING -> Mode.GAME.toInt()
        PROFILE_BENCHMARK -> Mode.FIXED_PERFORMANCE.toInt()
        PROFILE_STREAMING -> Mode.AUDIO_STREAMING_LOW_LATENCY.toInt()
        PROFILE_BROWSER -> Mode.AUTOMOTIVE_PROJECTION.toInt()
        PROFILE_CAMERA -> Mode.CAMERA_STREAMING_HIGH.toInt()
        else -> null
    }

    fun startService(context: Context) {
        context.startServiceAsUser(
            Intent(context, ThermalService::class.java),
            UserHandle.CURRENT,
        )
    }

    fun restoreOnBoot(context: Context) {
        val manual = getManualProfile(context)
        applyProfile(manual)
    }

    fun getManualProfile(context: Context): Int {
        return PreferenceManager.getDefaultSharedPreferences(context)
            .getInt(PREF_KEY_MANUAL_PROFILE, PROFILE_DEFAULT)
    }

    fun isManualProfileActive(context: Context): Boolean {
        return getManualProfile(context) != PROFILE_DEFAULT
    }

    fun setManualProfile(context: Context, profile: Int) {
        val valid = if (profile in ALL_PROFILES) profile else PROFILE_DEFAULT
        PreferenceManager.getDefaultSharedPreferences(context)
            .edit()
            .putInt(PREF_KEY_MANUAL_PROFILE, valid)
            .apply()
        applyProfile(valid)
    }

    fun getAppProfile(context: Context, packageName: String): Int {
        return PreferenceManager.getDefaultSharedPreferences(context)
            .getInt(PREF_PREFIX_APP + packageName, PROFILE_DEFAULT)
    }

    fun setAppProfile(context: Context, packageName: String, profile: Int) {
        val valid = if (profile in ALL_PROFILES) profile else PROFILE_DEFAULT
        val editor = PreferenceManager.getDefaultSharedPreferences(context).edit()
        if (valid == PROFILE_DEFAULT) {
            editor.remove(PREF_PREFIX_APP + packageName)
        } else {
            editor.putInt(PREF_PREFIX_APP + packageName, valid)
        }
        editor.apply()
    }

    fun getActiveProfile(): Int = activeProfile

    @Synchronized
    fun applyProfile(profile: Int) {
        val target = if (profile in ALL_PROFILES) profile else PROFILE_DEFAULT
        val pm = IPowerManager.Stub.asInterface(
            ServiceManager.getService(Context.POWER_SERVICE)
        )
        if (pm == null) {
            Log.e(TAG, "IPowerManager service unavailable")
            return
        }
        try {
            // Clear any previously enabled custom profile mode first.
            for (p in ALL_PROFILES) {
                val m = powerModeForProfile(p) ?: continue
                if (p != target) {
                    pm.setPowerModeChecked(m, false)
                }
            }
            val targetMode = powerModeForProfile(target)
            if (targetMode != null) {
                pm.setPowerModeChecked(targetMode, true)
            }
            activeProfile = target
        } catch (e: RemoteException) {
            Log.e(TAG, "Failed to set power mode for profile $target", e)
        }
    }

    fun getProfileLabelRes(profile: Int): Int = when (profile) {
        PROFILE_GAMING -> R.string.thermal_profile_gaming
        PROFILE_BENCHMARK -> R.string.thermal_profile_benchmark
        PROFILE_STREAMING -> R.string.thermal_profile_streaming
        PROFILE_BROWSER -> R.string.thermal_profile_browser
        PROFILE_CAMERA -> R.string.thermal_profile_camera
        else -> R.string.thermal_profile_default
    }

    fun getProfileIconRes(profile: Int): Int = when (profile) {
        PROFILE_GAMING -> R.drawable.ic_thermal_gaming
        PROFILE_BENCHMARK -> R.drawable.ic_thermal_benchmark
        PROFILE_STREAMING -> R.drawable.ic_thermal_streaming
        PROFILE_BROWSER -> R.drawable.ic_thermal_browser
        PROFILE_CAMERA -> R.drawable.ic_thermal_camera
        else -> R.drawable.ic_thermal_default
    }
}
