/*
 * SPDX-FileCopyrightText: 2026 Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.thermal

import android.graphics.drawable.Icon
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import org.lineageos.settings.R

class ThermalProfileTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val current = ThermalUtils.getManualProfile(this)
        val idx = ThermalUtils.ALL_PROFILES.indexOf(current)
        val next = ThermalUtils.ALL_PROFILES[(idx + 1) % ThermalUtils.ALL_PROFILES.size]
        ThermalUtils.setManualProfile(this, next)
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val profile = ThermalUtils.getManualProfile(this)
        tile.label = getString(R.string.thermal_tile_title)
        tile.subtitle = getString(ThermalUtils.getProfileLabelRes(profile))
        tile.icon = Icon.createWithResource(this, ThermalUtils.getProfileIconRes(profile))
        tile.state = if (profile == ThermalUtils.PROFILE_DEFAULT) {
            Tile.STATE_INACTIVE
        } else {
            Tile.STATE_ACTIVE
        }
        tile.updateTile()
    }
}
