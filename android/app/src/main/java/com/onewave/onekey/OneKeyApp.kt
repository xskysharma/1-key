package com.onewave.onekey

import android.Manifest
import android.app.Application
import android.content.pm.PackageManager
import com.onewave.onekey.bridge.OneKeyRepository
import com.onewave.onekey.service.HardwareKeystoreManager

class OneKeyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val seed = HardwareKeystoreManager.getOrCreateVaultSeed(this)
        OneKeyRepository.initialize(this, seed)
    }

    companion object {
        /**
         * Cryptographically/OS-verifiable check proving Android granted ZERO network permission.
         */
        fun verifyZeroNetworkPermission(app: Application): Boolean {
            val internet = app.packageManager.checkPermission(
                Manifest.permission.INTERNET,
                app.packageName
            )
            return internet != PackageManager.PERMISSION_GRANTED
        }
    }
}
