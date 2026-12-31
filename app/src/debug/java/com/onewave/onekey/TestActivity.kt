package com.onewave.onekey

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout

/** Debug builds only: an empty screen with fields, so tests never touch other apps. */
class TestActivity : Activity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val pad = (20 * resources.displayMetrics.density).toInt()
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF6A4C93.toInt())
            setOnApplyWindowInsetsListener { v, i ->
                @Suppress("DEPRECATION")
                v.setPadding(pad, i.systemWindowInsetTop + pad, pad, 0)
                i
            }
        }
        fun field(name: String, type: Int) = EditText(this).apply {
            hint = name
            contentDescription = name
            inputType = type
            isSaveEnabled = false
            column.addView(this, LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        }
        val text = InputType.TYPE_CLASS_TEXT
        field("Message", text or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE).requestFocus()
        field("Password", text or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        field("Number", InputType.TYPE_CLASS_NUMBER)
        setContentView(column)
        intent.getStringExtra("field")?.let { name -> (0 until column.childCount).map(column::getChildAt).first { it.contentDescription == name }.requestFocus() }
        intent.getStringExtra("speech")?.let { name ->
            val sound = java.io.File(filesDir, name).readBytes()
            var at = 44
            com.onewave.onekey.engine.Voice.recording = { out ->
                Thread.sleep(100)
                for (i in out.indices) { out[i] = if (at + 1 < sound.size) ((sound[at].toInt() and 255) or (sound[at + 1].toInt() shl 8)).toShort() else 0; at += 2 }
                out.size
            }
        }
        if (intent.getBooleanExtra("keys", false)) column.post { KeyTest(this).run() }
    }
}
