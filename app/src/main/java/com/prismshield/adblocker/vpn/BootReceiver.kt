package com.prismshield.adblocker.vpn

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.prismshield.adblocker.PrismShieldApp

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            val repo = PrismShieldApp.instance.repository
            if (repo.autoStartOnBoot.value && repo.wasVpnEnabledBeforeReboot()) {
                // Only auto-start if VPN permission was already granted by the user
                if (VpnService.prepare(context) == null) {
                    PrismVpnService.start(context)
                }
            }
        }
    }
}
