/*
 * SPDX-FileCopyrightText: 2026 Project Kernel Panic
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.camera

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import org.lineageos.settings.R

class CameraRingTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        if (!CameraRingUtils.isSupported(this)) {
            updateTile()
            return
        }
        val newState = !CameraRingUtils.isEnabled(this)
        if (CameraRingUtils.setEnabled(this, newState)) {
            updateTile()
            val toastRes = if (newState) {
                R.string.camera_ring_toast_enabled
            } else {
                R.string.camera_ring_toast_disabled
            }
            Toast.makeText(this, toastRes, Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        if (!CameraRingUtils.isSupported(this)) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.subtitle = getString(R.string.camera_ring_unsupported)
            tile.updateTile()
            return
        }

        val enabled = CameraRingUtils.isEnabled(this)
        tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = getString(if (enabled) R.string.tile_on else R.string.tile_off)
        tile.updateTile()
    }
}
