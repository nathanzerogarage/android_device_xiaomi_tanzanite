/*
 * Copyright (C) 2026 Paranoid Android
 *
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.display

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.xiaomi.settings.R

class HbmTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile(HbmUtils.isHbmEnabled())
    }

    override fun onClick() {
        super.onClick()
        if (!HbmUtils.isHbmSupported()) return
        val newState = !HbmUtils.isHbmEnabled()
        HbmUtils.setHbmEnabled(newState)
        updateTile(newState)
    }

    private fun updateTile(enabled: Boolean) {
        val tile = qsTile ?: return
        if (!HbmUtils.isHbmSupported()) {
            tile.state = Tile.STATE_UNAVAILABLE
            tile.subtitle = getString(R.string.hbm_tile_unavailable)
        } else {
            tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.subtitle = getString(if (enabled) R.string.hbm_tile_on else R.string.hbm_tile_off)
        }
        tile.updateTile()
    }
}
