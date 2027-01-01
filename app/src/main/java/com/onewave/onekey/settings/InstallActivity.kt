package com.onewave.onekey.settings

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Bundle
import android.widget.Toast

/**
 * Hears from Android how an update went. Closed to other apps, because it
 * opens the confirmation screen that Android hands over.
 */
class InstallActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION") val ask = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (state == null && ask != null) runCatching { startActivity(ask) }.onFailure { AppUpdates.status = "Could not open the installer. Tap Install to retry." }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> AppUpdates.status = "Install cancelled. Tap Install to try again."
            else -> Toast.makeText(this, "The update was not installed. Your current version still works.", Toast.LENGTH_LONG).show()
        }
        finish()
    }
}
