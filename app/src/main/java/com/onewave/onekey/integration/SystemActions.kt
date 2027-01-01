package com.onewave.onekey.integration

import android.app.PendingIntent
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.onewave.onekey.R
import com.onewave.onekey.settings.SettingsActivity

/** Launcher actions and Quick Settings are optional OS surfaces, not permissions to read other apps. */
object SystemActions {
    fun register(context: Context) = runCatching {
        val manager = context.getSystemService(ShortcutManager::class.java) ?: return@runCatching
        if (manager.isRateLimitingActive) return@runCatching
        val activity = ComponentName(context, SettingsActivity::class.java)
        val entries = listOf(
            Triple("writing", "Writing tools", Intent(context, WritingActivity::class.java).setAction(Intent.ACTION_VIEW)),
            Triple("snippets", "Snippets", Intent(context, SettingsActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("page", "shortcuts")),
            Triple("themes", "Keyboard themes", Intent(context, SettingsActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("page", "themes"))
        ).take(manager.maxShortcutCountPerActivity)
        val existing = manager.dynamicShortcuts.filter { it.id != "themes" || it.intent?.getStringExtra("page") == "themes" }.map { it.id }.toSet()
        val fresh = entries.filterNot { it.first in existing }.mapIndexed { i, (id, title, target) ->
            ShortcutInfo.Builder(context, id).setActivity(activity).setShortLabel(title)
                .setIcon(Icon.createWithResource(context, R.drawable.onekey_action)).setRank(i).setIntent(target).build()
        }
        if (fresh.isNotEmpty()) manager.addDynamicShortcuts(fresh)
    }

    fun addTile(activity: SettingsActivity) {
        if (Build.VERSION.SDK_INT < 33) {
            activity.say("Open Quick Settings, tap Edit, and add 1-key writing tools.")
            return
        }
        runCatching {
            activity.getSystemService(StatusBarManager::class.java).requestAddTileService(
                ComponentName(activity, WritingTile::class.java), "1-key writing tools",
                Icon.createWithResource(activity, R.drawable.onekey_action), activity.mainExecutor
            ) { }
        }.onFailure { activity.say("Open Quick Settings, tap Edit, and add 1-key writing tools.") }
    }
}

class WritingTile : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
    }
    override fun onClick() {
        super.onClick()
        val launch = Runnable {
            val target = Intent(this, WritingActivity::class.java).setAction(Intent.ACTION_VIEW).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 11, target, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(target)
            }
        }
        if (isLocked) unlockAndRun(launch) else launch.run()
    }
}
