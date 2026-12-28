package com.arise.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.arise.app.MainActivity
import com.arise.app.R
import com.arise.app.data.db.ApexDatabase
import com.arise.app.data.db.WaterLogEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime

class WaterTrackerWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgetsNow(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == ACTION_ADD_250 || action == ACTION_ADD_500 || action == ACTION_UNDO) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = ApexDatabase.getInstance(context)
                    val today = LocalDate.now().toString()
                    when (action) {
                        ACTION_ADD_250 -> db.nutritionDao().insertWaterLog(
                            WaterLogEntity(dateIso = today, amountMl = 250, timestampIso = LocalDateTime.now().toString())
                        )
                        ACTION_ADD_500 -> db.nutritionDao().insertWaterLog(
                            WaterLogEntity(dateIso = today, amountMl = 500, timestampIso = LocalDateTime.now().toString())
                        )
                        ACTION_UNDO -> db.nutritionDao().deleteLatestWaterLogForDate(today)
                    }
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(ComponentName(context, WaterTrackerWidgetProvider::class.java))
                    updateWidgetsNow(context, manager, ids)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_ADD_250 = "com.arise.app.ACTION_ADD_WATER_250"
        const val ACTION_ADD_500 = "com.arise.app.ACTION_ADD_WATER_500"
        const val ACTION_UNDO = "com.arise.app.ACTION_UNDO_WATER"

        fun refreshAll(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, WaterTrackerWidgetProvider::class.java))
                if (ids.isNotEmpty()) {
                    updateWidgetsNow(context, manager, ids)
                }
            }
        }

        private suspend fun updateWidgetsNow(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val db = ApexDatabase.getInstance(context)
            val today = LocalDate.now().toString()
            val totalMl = db.nutritionDao().getWaterTotalMl(today)
            val targetLiters = db.userProfileDao().getProfile()?.dailyWaterLiters ?: 3.0f
            val targetMl = (targetLiters * 1000f).toInt().coerceAtLeast(1000)
            val pct = ((totalMl.toFloat() / targetMl.toFloat()) * 100f).toInt().coerceIn(0, 100)
            val litersStr = "%.2f L / %.1f L".format(totalMl / 1000f, targetLiters)

            val openAppIntent = PendingIntent.getActivity(
                context, 100,
                Intent(context, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            fun broadcastPi(action: String, reqCode: Int): PendingIntent {
                val i = Intent(context, WaterTrackerWidgetProvider::class.java).apply { this.action = action }
                return PendingIntent.getBroadcast(
                    context, reqCode, i,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }

            appWidgetIds.forEach { appWidgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_water_tracker)
                views.setTextViewText(R.id.widget_amount, litersStr)
                views.setTextViewText(R.id.widget_percent, if (pct >= 100) "✓ $pct%" else "$pct%")
                views.setProgressBar(R.id.widget_progress, 100, pct, false)
                views.setOnClickPendingIntent(R.id.widget_amount, openAppIntent)
                views.setOnClickPendingIntent(R.id.widget_tag, openAppIntent)
                views.setOnClickPendingIntent(R.id.widget_btn_250, broadcastPi(ACTION_ADD_250, 201))
                views.setOnClickPendingIntent(R.id.widget_btn_500, broadcastPi(ACTION_ADD_500, 202))
                views.setOnClickPendingIntent(R.id.widget_btn_undo, broadcastPi(ACTION_UNDO, 203))
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
