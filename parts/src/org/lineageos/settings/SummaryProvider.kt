/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import org.lineageos.settings.camera.CameraRingUtils
import org.lineageos.settings.charge.BypassChargingUtils
import org.lineageos.settings.charge.ChargeBoostUtils
import org.lineageos.settings.thermal.ThermalUtils
import org.lineageos.settings.zram.ZramUtils

/**
 * Live subtitles for the Parts entries in Settings. Settings calls the method named by the first
 * path segment of the `com.android.settings.summary_uri` meta-data and shows the returned
 * `com.android.settings.summary` instead of the static summary.
 */
class SummaryProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val context = context ?: return null
        val summary = when (method) {
            METHOD_CHARGE_BOOST -> context.getString(
                if (ChargeBoostUtils.isSupported() && ChargeBoostUtils.isEnabled(context)) {
                    R.string.tile_on
                } else {
                    R.string.tile_off
                }
            )
            METHOD_BYPASS_CHARGING -> context.getString(
                if (BypassChargingUtils.isSupported() && BypassChargingUtils.isEnabled(context)) {
                    R.string.tile_on
                } else {
                    R.string.tile_off
                }
            )
            METHOD_CAMERA_RING -> context.getString(
                if (CameraRingUtils.isSupported(context) && CameraRingUtils.isEnabled(context)) {
                    R.string.tile_on
                } else {
                    R.string.tile_off
                }
            )
            METHOD_ZRAM -> {
                val zramUtils = ZramUtils(context)
                when (zramUtils.currentZramSize) {
                    0 -> context.getString(R.string.zram_disabled)
                    2 -> context.getString(R.string.zram_size_2gb)
                    4 -> context.getString(R.string.zram_size_4gb)
                    6 -> context.getString(R.string.zram_size_6gb)
                    8 -> context.getString(R.string.zram_size_8gb)
                    else -> context.getString(R.string.zram_size_dynamic)
                }
            }
            METHOD_THERMAL -> context.getString(
                ThermalUtils.getProfileLabelRes(ThermalUtils.getManualProfile(context))
            )
            else -> return null
        }
        return Bundle().apply { putString(KEY_SUMMARY, summary) }
    }

    override fun query(
        uri: Uri, projection: Array<String>?, selection: String?,
        selectionArgs: Array<String>?, sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int = 0

    override fun update(
        uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?
    ): Int = 0

    companion object {
        private const val KEY_SUMMARY = "com.android.settings.summary"
        private const val METHOD_CHARGE_BOOST = "chargeBoostSummary"
        private const val METHOD_BYPASS_CHARGING = "bypassChargingSummary"
        private const val METHOD_CAMERA_RING = "cameraRingSummary"
        private const val METHOD_ZRAM = "zramSummary"
        private const val METHOD_THERMAL = "thermalSummary"
    }
}
