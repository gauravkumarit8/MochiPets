package com.mochipets.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.Toast

/**
 * Home screen widget: the selected pet, its level and mood, today's quest progress and a treat button.
 * Everything is read from the app's own saved data. The widget makes no network requests.
 */
class PetWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val views = build(context)
        for (id in appWidgetIds) manager.updateAppWidget(id, views)
    }

    companion object {
        const val ACTION_TREAT = "com.mochipets.app.WIDGET_TREAT"

        /** Redraws every placed widget. Safe to call when none is placed. */
        fun refresh(context: Context) {
            val app = context.applicationContext
            val manager = AppWidgetManager.getInstance(app)
            val ids = manager.getAppWidgetIds(ComponentName(app, PetWidget::class.java))
            if (ids.isEmpty()) return
            val views = build(app)
            for (id in ids) manager.updateAppWidget(id, views)
        }

        private fun selected(prefs: android.content.SharedPreferences): CharacterType {
            val saved = CharacterType.fromId(prefs.getString(Prefs.KEY_CHARACTER, null))
            return if (Unlocks.isUnlocked(prefs, saved)) saved else CharacterType.MOCHI
        }

        private fun build(context: Context): RemoteViews {
            val prefs = context.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            val type = selected(prefs)
            val s = PetStats.snapshot(prefs, type.id, now)
            val quests = Quests.items(prefs, now)
            val left = PetStats.treatCooldownLeftMs(prefs, now)

            val v = RemoteViews(context.packageName, R.layout.widget_pet)
            v.setImageViewBitmap(R.id.widget_image, PetIcon.portrait(context, type, 220, Costume.selected(prefs)))
            v.setTextViewText(R.id.widget_title, "${type.displayName}  -  Level ${s.level}")
            v.setTextViewText(
                R.id.widget_sub,
                "${PetStats.moodWord(s.happiness)}  -  Quests ${quests.count { it.done }}/${quests.size}"
            )
            v.setTextViewText(
                R.id.widget_treat,
                if (left > 0L) "Treat in ${(left + 59_999L) / 60_000L} min" else "Give treat"
            )

            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.widget_root, open)
            val treat = PendingIntent.getBroadcast(
                context, 1,
                Intent(context, PetWidgetActions::class.java).setAction(ACTION_TREAT),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            v.setOnClickPendingIntent(R.id.widget_treat, treat)
            return v
        }
    }
}

/** Receives the widget's treat button. Not exported, so only the widget itself can trigger it. */
class PetWidgetActions : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != PetWidget.ACTION_TREAT) return
        val prefs = context.getSharedPreferences(Prefs.NAME, Context.MODE_PRIVATE)
        val saved = CharacterType.fromId(prefs.getString(Prefs.KEY_CHARACTER, null))
        val type = if (Unlocks.isUnlocked(prefs, saved)) saved else CharacterType.MOCHI
        val result = PetStats.giveTreat(prefs, type.id, System.currentTimeMillis())
        if (result >= 0) {
            var msg = "${type.displayName} loved the treat!"
            if (result > 0) msg += "  Level $result!"
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            Quests.consumeNotice(prefs)?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
        }
        PetWidget.refresh(context)
    }
}
