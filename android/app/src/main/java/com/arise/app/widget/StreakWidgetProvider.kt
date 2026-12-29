package com.arise.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.arise.app.MainActivity
import com.arise.app.R
import com.arise.app.data.db.ApexDatabase
import com.arise.app.domain.RpgEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class StreakWidgetProvider : AppWidgetProvider() {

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

    companion object {
        fun refreshAll(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, StreakWidgetProvider::class.java))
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
            val camp = db.habitCampaignDao().getCampaign()
            val streak = camp?.overallStreak ?: 0
            val litToday = camp?.streakLitTodayDateIso == today || db.habitCampaignDao().getStreakDay(today)?.status == "LIT"
            val freezes = camp?.streakFreezesAvailable ?: 1
            val prof = db.userProfileDao().getProfile()
            val daysInactive = RpgEngine.daysSinceLastActive(camp?.lastActiveDateIso)
            val lvlInfo = RpgEngine.computeLevel(
                camp?.totalXp ?: 0,
                camp?.currentDay ?: 1,
                camp?.seasonNumber ?: 1,
                prof?.currentWeightKg ?: 76.7f,
                daysInactive,
                streak
            )
            val tier = RpgEngine.streakTier(streak)
            val isEveningUrgent = !litToday && LocalTime.now().hour >= 18

            val avatarRes = when (lvlInfo.avatarStage) {
                1 -> R.drawable.avatar_stage_1
                2 -> R.drawable.avatar_stage_2
                3 -> R.drawable.avatar_stage_3
                else -> R.drawable.avatar_stage_4
            }

            val openAppIntent = PendingIntent.getActivity(
                context, 300,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val xpPct = ((lvlInfo.currentLevelXp.toFloat() / lvlInfo.xpNeededForNext.coerceAtLeast(1)) * 100f).toInt().coerceIn(5, 100)
            val dayTag = if ((camp?.seasonNumber ?: 1) == 1) "DAY ${camp?.currentDay ?: 1}/66" else "S${camp?.seasonNumber} · D${camp?.currentDay}"

            appWidgetIds.forEach { appWidgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_streak_flame)
                views.setImageViewResource(R.id.streak_widget_avatar, avatarRes)
                views.setTextViewText(R.id.streak_widget_lvl_badge, "LVL ${lvlInfo.level}")
                views.setInt(
                    R.id.streak_widget_root,
                    "setBackgroundResource",
                    if (isEveningUrgent) R.drawable.widget_bg_streak_urgent else R.drawable.widget_bg_obsidian
                )
                views.setTextViewText(R.id.streak_widget_tier, "$dayTag · ${tier.label.uppercase()}")
                views.setTextViewText(R.id.streak_widget_mult, "${tier.multiplier}x XP")
                views.setTextViewText(
                    R.id.streak_widget_count,
                    if (litToday) "🔥 $streak ${if (streak == 1) "DAY" else "DAYS"}" else "⏳ $streak ${if (streak == 1) "DAY" else "DAYS"}"
                )
                views.setProgressBar(R.id.streak_widget_xp_bar, 100, xpPct, false)
                views.setTextViewText(
                    R.id.streak_widget_status,
                    when {
                        litToday -> "✓ FLAME LIT · 🛡 $freezes/2"
                        isEveningUrgent -> "⚠ LIGHT FLAME BEFORE MIDNIGHT!"
                        else -> "○ TAP TO LIGHT TODAY'S FLAME"
                    }
                )
                views.setTextColor(
                    R.id.streak_widget_status,
                    when {
                        litToday -> Color.parseColor("#4ADE80")
                        isEveningUrgent -> Color.parseColor("#E55B4D")
                        else -> Color.parseColor("#DFA94B")
                    }
                )
                views.setTextViewText(
                    R.id.streak_widget_sub,
                    "${camp?.totalXp ?: 0} XP · Stage ${lvlInfo.avatarStage}/4 · ${lvlInfo.rankTitle}"
                )
                views.setOnClickPendingIntent(R.id.streak_widget_root, openAppIntent)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
