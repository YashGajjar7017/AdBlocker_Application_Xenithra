package com.prismshield.adblocker.vpn

import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.RequiresApi
import com.prismshield.adblocker.PrismShieldApp
import com.prismshield.adblocker.ui.MainActivity

@RequiresApi(Build.VERSION_CODES.N)
class PrismTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val repo = PrismShieldApp.instance.repository
        if (repo.isVpnRunning.value) {
            if (repo.hasYtPin.value && repo.shieldPinLockEnabled.value) {
                val launch = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra(PrismVpnService.EXTRA_PENDING_PIN_ACTION, "deactivate")
                }
                startActivityAndCollapse(launch)
            } else {
                PrismVpnService.stop(this, pinVerified = true)
            }
        } else {
            val prepareIntent = VpnService.prepare(this)
            if (prepareIntent == null) {
                PrismVpnService.start(this)
            } else {
                // Need user confirmation in activity if VPN consent hasn't been granted yet
                val launch = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivityAndCollapse(launch)
            }
        }
        syncTileState()
    }

    private fun syncTileState() {
        val tile = qsTile ?: return
        val repo = PrismShieldApp.instance.repository
        val active = repo.isVpnRunning.value
        val paused = repo.isProtectionPaused.value

        tile.state = when {
            active && !paused -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                active && paused -> "Paused"
                active -> "${repo.stats.value.blockedToday} blocked"
                else -> "Tap to shield"
            }
        }
        tile.updateTile()
    }
}
