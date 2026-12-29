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
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import android.widget.RemoteViews
import com.arise.app.MainActivity
import com.arise.app.R
import com.arise.app.data.db.ApexDatabase
import com.arise.app.data.db.CampaignStateEntity
import com.arise.app.data.db.HabitLogEntity
import com.arise.app.data.db.StreakDayEntity
import com.arise.app.data.db.XpLedgerEntity
import com.arise.app.domain.RpgEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Central coordinator that refreshes ALL 5 Life Reset-styled Arise home-screen widgets in lockstep.
 */
object AriseWidgetSync {
    fun refreshAll(context: Context) {
        WaterTrackerWidgetProvider.refreshAll(context)
        StreakWidgetProvider.refreshAll(context)
        CharacterSmallWidgetProvider.refreshAll(context)
        JourneyWidgetProvider.refreshAll(context)
        QuestsWidgetProvider.refreshAll(context)
    }

    internal fun avatarResForStage(stage: Int): Int = when (stage) {
        1 -> R.drawable.avatar_stage_1
        2 -> R.drawable.avatar_stage_2
        3 -> R.drawable.avatar_stage_3
        else -> R.drawable.avatar_stage_4
    }

    internal fun openAppPendingIntent(context: Context, reqCode: Int): PendingIntent {
        return PendingIntent.getActivity(
            context,
            reqCode,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * Widget 1: Arise Character Small (2x2) — inspired by Life Reset's RiseCharacterSmallWidget.
 * Full-bleed evolving anime portrait, LVL orange pill, D1/66 pill, live streak & XP bar.
 */
class CharacterSmallWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateNow(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, CharacterSmallWidgetProvider::class.java))
                if (ids.isNotEmpty()) updateNow(context, mgr, ids)
            }
        }

        private suspend fun updateNow(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val db = ApexDatabase.getInstance(context)
            val today = LocalDate.now().toString()
            val camp = db.habitCampaignDao().getCampaign()
            val xp = camp?.totalXp ?: 0
            val streak = camp?.overallStreak ?: 0
            val lit = camp?.streakLitTodayDateIso == today || db.habitCampaignDao().getStreakDay(today)?.status == "LIT"
            val prof = db.userProfileDao().getProfile()
            val daysInactive = RpgEngine.daysSinceLastActive(camp?.lastActiveDateIso)
            val lvl = RpgEngine.computeLevel(
                xp,
                camp?.currentDay ?: 1,
                camp?.seasonNumber ?: 1,
                prof?.currentWeightKg ?: 76.7f,
                daysInactive,
                streak
            )
            val xpPct = ((lvl.currentLevelXp.toFloat() / lvl.xpNeededForNext.coerceAtLeast(1)) * 100f).toInt().coerceIn(4, 100)
            val dayStr = if ((camp?.seasonNumber ?: 1) == 1) "D${camp?.currentDay ?: 1}/66" else "S${camp?.seasonNumber}·D${camp?.currentDay}"
            val openPi = AriseWidgetSync.openAppPendingIntent(context, 401)

            ids.forEach { id ->
                val v = RemoteViews(context.packageName, R.layout.widget_character_small)
                v.setImageViewResource(R.id.char_small_avatar, AriseWidgetSync.avatarResForStage(lvl.avatarStage))
                v.setTextViewText(R.id.char_small_lvl, "LVL ${lvl.level}")
                v.setTextViewText(R.id.char_small_day, dayStr)
                v.setTextViewText(R.id.char_small_streak, if (lit) "🔥 ${streak}d" else "⏳ ${streak}d")
                v.setTextViewText(R.id.char_small_rank, "${lvl.rankTitle.uppercase()} · $xp XP")
                v.setProgressBar(R.id.char_small_xp_bar, 100, xpPct, false)
                v.setOnClickPendingIntent(R.id.char_small_root, openPi)
                mgr.updateAppWidget(id, v)
            }
        }
    }
}

/**
 * Widget 3: Arise 66-Day Journey (4x2) — inspired by Life Reset's RiseJourneyWidget.
 * Giant DAY X / 66 headline, campaign progress bar, stage name & 3 crisp stat tiles.
 */
class JourneyWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateNow(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, JourneyWidgetProvider::class.java))
                if (ids.isNotEmpty()) updateNow(context, mgr, ids)
            }
        }

        private fun render66DayDotMatrix(currentDay: Int, season: Int): Bitmap {
            val cols = 11
            val rows = 6
            val cell = 24
            val gap = 8
            val w = cols * cell + (cols - 1) * gap
            val h = rows * cell + (rows - 1) * gap
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val activeDay = if (season > 1) 66 else currentDay.coerceIn(1, 66)
            val rect = RectF()
            for (r in 0 until rows) {
                for (c in 0 until cols) {
                    val idx = r * cols + c + 1
                    val left = (c * (cell + gap)).toFloat()
                    val top = (r * (cell + gap)).toFloat()
                    rect.set(left, top, left + cell, top + cell)
                    paint.color = when {
                        idx < activeDay -> Color.parseColor("#FF6B00") // Completed day: Blaze Orange
                        idx == activeDay -> Color.parseColor("#F5EFE6") // Today: Bone Ivory glow
                        else -> Color.parseColor("#2B2620") // Upcoming day: Warm Charcoal
                    }
                    canvas.drawRoundRect(rect, 6f, 6f, paint)
                }
            }
            return bmp
        }

        private suspend fun updateNow(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val db = ApexDatabase.getInstance(context)
            val today = LocalDate.now().toString()
            val camp = db.habitCampaignDao().getCampaign()
            val prof = db.userProfileDao().getProfile()
            val day = camp?.currentDay ?: 1
            val season = camp?.seasonNumber ?: 1
            val streak = camp?.overallStreak ?: 0
            val daysInactive = RpgEngine.daysSinceLastActive(camp?.lastActiveDateIso)
            val lvl = RpgEngine.computeLevel(
                camp?.totalXp ?: 0,
                day,
                season,
                prof?.currentWeightKg ?: 76.7f,
                daysInactive,
                streak
            )
            val habits = db.habitCampaignDao().getActiveHabitsList()
            val doneIds = db.habitCampaignDao().getHabitLogsForDateList(today).filter { it.completed }.map { it.habitId }.toSet()
            val leftCount = (habits.size - habits.count { it.id in doneIds }).coerceAtLeast(0)
            val matrixBmp = render66DayDotMatrix(day, season)
            val openPi = AriseWidgetSync.openAppPendingIntent(context, 402)

            ids.forEach { id ->
                val v = RemoteViews(context.packageName, R.layout.widget_journey_66)
                v.setImageViewResource(R.id.journey_avatar, AriseWidgetSync.avatarResForStage(lvl.avatarStage))
                v.setTextViewText(R.id.journey_day_big, if (season == 1) "$day/66" else "S$season·$day")
                v.setTextViewText(R.id.journey_stage_badge, "LVL ${lvl.level}")
                v.setTextViewText(
                    R.id.journey_stage_title,
                    if (leftCount == 0) "All quests done today · 🔥 ${streak}d" else "$leftCount quests left · 🔥 ${streak}d"
                )
                v.setImageViewBitmap(R.id.journey_dot_matrix, matrixBmp)
                v.setOnClickPendingIntent(R.id.journey_widget_root, openPi)
                mgr.updateAppWidget(id, v)
            }
        }
    }
}

/**
 * Widget 4: Arise Interactive Daily Quests (4x3) — inspired by Life Reset's Quests/To-Do widget.
 * Tap any quest row directly from the Android home screen to complete it, light your flame & earn XP!
 */
class QuestsWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateNow(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_QUEST) {
            val habitId = intent.getStringExtra(EXTRA_HABIT_ID) ?: return
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    toggleHabitFromWidget(context, habitId)
                    AriseWidgetSync.refreshAll(context)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_QUEST = "com.arise.app.ACTION_WIDGET_TOGGLE_QUEST"
        const val EXTRA_HABIT_ID = "habit_id"

        fun refreshAll(context: Context) {
            CoroutineScope(Dispatchers.IO).launch {
                val mgr = AppWidgetManager.getInstance(context)
                val ids = mgr.getAppWidgetIds(ComponentName(context, QuestsWidgetProvider::class.java))
                if (ids.isNotEmpty()) updateNow(context, mgr, ids)
            }
        }

        private suspend fun toggleHabitFromWidget(context: Context, habitId: String) {
            val db = ApexDatabase.getInstance(context)
            val today = LocalDate.now().toString()
            val habits = db.habitCampaignDao().getActiveHabitsList()
            val habit = habits.find { it.id == habitId } ?: return
            val existing = db.habitCampaignDao().getHabitLog(habitId, today)
            val newCompleted = !(existing?.completed ?: false)
            db.habitCampaignDao().upsertHabitLog(
                HabitLogEntity(id = existing?.id ?: 0, habitId = habitId, dateIso = today, completed = newCompleted)
            )
            val newHabitStreak = if (newCompleted) habit.currentStreak + 1 else (habit.currentStreak - 1).coerceAtLeast(0)
            db.habitCampaignDao().upsertHabit(
                habit.copy(currentStreak = newHabitStreak, bestStreak = maxOf(habit.bestStreak, newHabitStreak))
            )
            if (newCompleted) {
                val cur = db.habitCampaignDao().getCampaign() ?: CampaignStateEntity(startDateIso = today)
                val alreadyLit = cur.streakLitTodayDateIso == today
                val yest = LocalDate.now().minusDays(1).toString()
                val nextStreak = when {
                    alreadyLit -> cur.overallStreak.coerceAtLeast(1)
                    cur.overallStreak == 0 -> 1
                    cur.lastActiveDateIso == yest -> cur.overallStreak + 1
                    else -> 1
                }
                val tier = RpgEngine.streakTier(nextStreak)
                val boosted = (habit.xpReward * tier.multiplier).roundToInt().coerceAtLeast(habit.xpReward)
                val newXp = cur.totalXp + boosted
                val lvl = RpgEngine.computeLevel(newXp)
                db.habitCampaignDao().upsertCampaign(
                    cur.copy(
                        totalXp = newXp,
                        level = maxOf(cur.level, lvl.level),
                        rankTitle = lvl.rankTitle,
                        overallStreak = nextStreak,
                        bestOverallStreak = maxOf(cur.bestOverallStreak, nextStreak),
                        lastActiveDateIso = today,
                        streakLitTodayDateIso = today
                    )
                )
                db.habitCampaignDao().upsertStreakDay(
                    StreakDayEntity(today, "LIT", actionsCompleted = 1, multiplierApplied = tier.multiplier)
                )
                db.habitCampaignDao().insertXpEvent(
                    XpLedgerEntity(dateIso = today, source = "Widget Quest: ${habit.title}", xpDelta = boosted, statAffected = habit.category)
                )
            }
        }

        private suspend fun updateNow(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val db = ApexDatabase.getInstance(context)
            val today = LocalDate.now().toString()
            val habits = db.habitCampaignDao().getActiveHabitsList()
            val doneIds = db.habitCampaignDao().getHabitLogsForDateList(today).filter { it.completed }.map { it.habitId }.toSet()
            val doneCount = habits.count { it.id in doneIds }
            val camp = db.habitCampaignDao().getCampaign()
            val streak = camp?.overallStreak ?: 0

            val rowIds = listOf(R.id.quest_row_0, R.id.quest_row_1, R.id.quest_row_2, R.id.quest_row_3)
            val checkIds = listOf(R.id.quest_check_0, R.id.quest_check_1, R.id.quest_check_2, R.id.quest_check_3)
            val labelIds = listOf(R.id.quest_label_0, R.id.quest_label_1, R.id.quest_label_2, R.id.quest_label_3)
            val xpIds = listOf(R.id.quest_xp_0, R.id.quest_xp_1, R.id.quest_xp_2, R.id.quest_xp_3)

            // Prioritize uncompleted quests first so the widget stays immediately actionable!
            val ordered = habits.sortedBy { it.id in doneIds }.take(4)
            val openPi = AriseWidgetSync.openAppPendingIntent(context, 403)

            ids.forEach { id ->
                val v = RemoteViews(context.packageName, R.layout.widget_daily_quests)
                v.setTextViewText(R.id.quests_widget_count, "$doneCount / ${habits.size}")
                v.setTextViewText(
                    R.id.quests_widget_sub,
                    if (doneCount == habits.size && habits.isNotEmpty()) "✦ ALL QUESTS COMPLETE · 🔥 ${streak}d"
                    else "Tap to complete · 🔥 ${streak}d streak"
                )
                v.setOnClickPendingIntent(R.id.quests_widget_title, openPi)

                for (i in 0 until 4) {
                    val h = ordered.getOrNull(i)
                    if (h == null) {
                        v.setViewVisibility(rowIds[i], View.GONE)
                    } else {
                        val isDone = h.id in doneIds
                        v.setViewVisibility(rowIds[i], View.VISIBLE)
                        v.setInt(rowIds[i], "setBackgroundResource", if (isDone) R.drawable.widget_tile_done else R.drawable.widget_tile_dark)
                        v.setTextViewText(checkIds[i], if (isDone) "✓" else "○")
                        v.setTextColor(checkIds[i], Color.parseColor(if (isDone) "#4ADE80" else "#FF6B00"))
                        v.setTextViewText(labelIds[i], h.title)
                        v.setTextColor(labelIds[i], Color.parseColor(if (isDone) "#B3AAA0" else "#F5EFE6"))
                        v.setTextViewText(xpIds[i], if (isDone) "DONE" else "+${h.xpReward}")
                        v.setTextColor(xpIds[i], Color.parseColor(if (isDone) "#4ADE80" else "#DFA94B"))

                        val toggleIntent = Intent(context, QuestsWidgetProvider::class.java).apply {
                            action = ACTION_TOGGLE_QUEST
                            putExtra(EXTRA_HABIT_ID, h.id)
                        }
                        val togglePi = PendingIntent.getBroadcast(
                            context,
                            500 + i,
                            toggleIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        v.setOnClickPendingIntent(rowIds[i], togglePi)
                    }
                }
                mgr.updateAppWidget(id, v)
            }
        }
    }
}
