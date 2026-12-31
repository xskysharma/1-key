package com.onewave.onekey.ime

import android.Manifest
import android.app.Activity
import android.os.Bundle

/** A keyboard cannot ask for the microphone itself, so this empty screen does. */
class PermissionActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        if (state == null) requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
    }

    override fun onRequestPermissionsResult(code: Int, names: Array<out String>, results: IntArray) = finish()
}
