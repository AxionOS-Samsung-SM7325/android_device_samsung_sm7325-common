/*
 * SPDX-FileCopyrightText: The LineageOS Project
 *                         Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.charge

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import org.lineageos.settings.R

class BypassChargingTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val newState = !BypassChargingUtils.isEnabled(this)
        BypassChargingUtils.setEnabled(this, newState)
        updateTile()

        val toastRes = if (newState) {
            R.string.bypass_charging_toast_enabled
        } else {
            R.string.bypass_charging_toast_disabled
        }
        Toast.makeText(this, toastRes, Toast.LENGTH_SHORT).show()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        if (!BypassChargingUtils.isSupported()) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.subtitle = getString(R.string.charge_boost_unsupported)
            tile.updateTile()
            return
        }

        val enabled = BypassChargingUtils.isEnabled(this)
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = getString(if (enabled) R.string.tile_on else R.string.tile_off)
        tile.updateTile()
    }
}
