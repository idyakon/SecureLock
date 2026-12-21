package com.idyakon.securelock

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class SecureLockTileService : TileService() {
    private val adminComponent by lazy {
        ComponentName(this, LockAdminReceiver::class.java)
    }
    private val policyManager by lazy {
        getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    }

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let {
            it.label = getString(R.string.tile_label)
            it.state = if (policyManager.isAdminActive(adminComponent)) {
                Tile.STATE_ACTIVE
            } else {
                Tile.STATE_INACTIVE
            }
            it.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (!policyManager.isAdminActive(adminComponent)) {
            // The app must be activated once before the tile can lock the device.
            return
        }
        // Android's lockNow() requires the primary device credential after locking.
        policyManager.lockNow()
    }
}
