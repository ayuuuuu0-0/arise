package com.arise.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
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

        private fun renderSegmentedHydrationBar(fraction: Float, segments: Int = 8): Bitmap {
            val w = 640
            val h = 44
            val gap = 10f
            val segW = (w - gap * (segments - 1)) / segments
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#25211D") }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#3B352D")
                style = Paint.Style.STROKE
                strokeWidth = 2f
            }
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), 0f,
                    Color.parseColor("#FF6B00"), Color.parseColor("#DFA94B"),
                    Shader.TileMode.CLAMP
                )
            }
            val clamped = fraction.coerceIn(0f, 1f)
            val totalFill = clamped * segments
            val rect = RectF()
            for (i in 0 until segments) {
                val left = i * (segW + gap)
                rect.set(left, 2f, left + segW, h - 2f)
                canvas.drawRoundRect(rect, 10f, 10f, bgPaint)
                val segFill = (totalFill - i).coerceIn(0f, 1f)
                if (segFill > 0.01f) {
                    val fillRect = RectF(left, 2f, left + segW * segFill, h - 2f)
                    canvas.drawRoundRect(fillRect, 10f, 10f, fillPaint)
                }
                canvas.drawRoundRect(rect, 10f, 10f, borderPaint)
            }
            return bmp
        }

        private suspend fun updateWidgetsNow(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val db = ApexDatabase.getInstance(context)
            val today = LocalDate.now().toString()
            val totalMl = db.nutritionDao().getWaterTotalMl(today)
            val targetLiters = db.userProfileDao().getProfile()?.dailyWaterLiters ?: 4.0f
            val targetMl = (targetLiters * 1000f).toInt().coerceAtLeast(1000)
            val fraction = (totalMl.toFloat() / targetMl.toFloat()).coerceIn(0f, 1f)
            val pct = (fraction * 100f).toInt().coerceIn(0, 100)
            val remLiters = ((targetMl - totalMl).coerceAtLeast(0)) / 1000f
            val cupsDone = totalMl / 250
            val cupsGoal = (targetMl / 250).coerceAtLeast(1)

            val segBmp = renderSegmentedHydrationBar(fraction, segments = 8)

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
                views.setTextViewText(R.id.widget_amount, "%.2f L".format(totalMl / 1000f))
                views.setTextViewText(R.id.widget_target, "/ %.1f L GOAL".format(targetLiters))
                views.setTextViewText(R.id.widget_glasses, "$cupsDone / $cupsGoal cups")
                views.setTextViewText(
                    R.id.widget_remaining,
                    if (pct >= 100) "✓ GOAL HIT · $pct%" else "%.2f L left · $pct%%".format(remLiters, pct)
                )
                views.setTextColor(
                    R.id.widget_remaining,
                    if (pct >= 100) Color.parseColor("#4ADE80") else Color.parseColor("#DFA94B")
                )
                views.setImageViewBitmap(R.id.widget_water_segments, segBmp)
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
