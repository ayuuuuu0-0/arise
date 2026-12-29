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

            val habits = db.habitCampaignDao().getActiveHabitsList()
            val doneIds = db.habitCampaignDao().getHabitLogsForDateList(today).filter { it.completed }.map { it.habitId }.toSet()
            val nextHabit = habits.firstOrNull { it.id !in doneIds }
            val leftCount = (habits.size - doneIds.size).coerceAtLeast(0)
            val hour = LocalTime.now().hour
            val speech = when {
                lvlInfo.isRegressed -> "Softened after ${daysInactive}d off. One workout starts the comeback!"
                lvlInfo.regressionWarning != null -> "${daysInactive}d inactive! Train today before losing form."
                !litToday && hour >= 19 -> "Don't break our ${streak}d flame — knock out 1 quest tonight!"
                leftCount == 0 -> "All quests cleared today. Rest up & grow stronger."
                hour < 12 -> "Morning! Water & first quest ready?"
                hour < 17 -> "$leftCount quests left. Keep the momentum rolling!"
                else -> "Evening check-in: $leftCount left to lock today."
            }
            val nextLabel = if (nextHabit != null) "✦ ${nextHabit.title}" else "✓ All Quests Complete · 🛡 $freezes/2"
            val dayTag = if ((camp?.seasonNumber ?: 1) == 1) "DAY ${camp?.currentDay ?: 1}/66" else "S${camp?.seasonNumber}·D${camp?.currentDay}"

            appWidgetIds.forEach { appWidgetId ->
                val views = RemoteViews(context.packageName, R.layout.widget_streak_flame)
                views.setImageViewResource(R.id.streak_widget_avatar, avatarRes)
                val bgRes = when {
                    lvlInfo.isRegressed -> R.drawable.widget_bg_mood_regressed
                    isEveningUrgent -> R.drawable.widget_bg_streak_urgent
                    litToday -> R.drawable.widget_bg_mood_lit
                    else -> R.drawable.widget_bg_mood_calm
                }
                views.setInt(R.id.streak_widget_root, "setBackgroundResource", bgRes)
                views.setTextViewText(R.id.streak_widget_speech, speech)
                views.setTextViewText(R.id.streak_widget_tier, "$dayTag · LVL ${lvlInfo.level} · ${tier.multiplier}x XP")
                views.setTextViewText(R.id.streak_widget_status, nextLabel)
                views.setTextViewText(R.id.streak_widget_count, if (litToday) "🔥 $streak" else "⏳ $streak")
                views.setOnClickPendingIntent(R.id.streak_widget_root, openAppIntent)
                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
