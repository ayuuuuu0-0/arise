package com.arise.app.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.arise.app.MainActivity
import com.arise.app.data.db.ApexDatabase
import com.arise.app.data.db.WaterLogEntity
import com.arise.app.domain.RpgEngine
import com.arise.app.widget.AriseWidgetSync
import com.arise.app.widget.StreakWidgetProvider
import com.arise.app.widget.WaterTrackerWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object NotificationHelper {
    const val CHANNEL_ROUTINE = "arise_routine"
    const val CHANNEL_STREAK_RESCUE = "arise_streak_rescue"

    const val ACTION_ALARM_TRIGGER = "com.arise.app.ACTION_APEX_ALARM"
    const val ACTION_QUICK_WATER = "com.arise.app.ACTION_NOTIF_WATER"
    const val EXTRA_SLOT = "slot"
    const val EXTRA_WATER_ML = "water_ml"

    private data class AlarmSlot(val code: Int, val slotId: String, val hour: Int, val minute: Int)

    private val DAILY_SLOTS = listOf(
        AlarmSlot(301, "morning_launch", 7, 45),
        AlarmSlot(302, "hydration_am", 11, 30),
        AlarmSlot(303, "hydration_pm", 16, 0),
        AlarmSlot(304, "streak_gentle", 18, 0),
        AlarmSlot(305, "streak_rescue", 21, 0),
        AlarmSlot(306, "streak_final", 23, 15)
    )

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val routine = NotificationChannel(
                CHANNEL_ROUTINE,
                "Daily Plan & Hydration",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Morning briefs and smart hydration nudges (skipped automatically if goal is met)."
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
            }
            val streak = NotificationChannel(
                CHANNEL_STREAK_RESCUE,
                "Streak Flame Rescue Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Duolingo-style evening streak rescue alerts (skipped silently if today's flame is already lit)."
                enableVibration(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PRIVATE
            }
            nm.createNotificationChannel(routine)
            nm.createNotificationChannel(streak)
        }
    }

    /**
     * Schedules all 6 exact daily local alarms via AlarmManager (works 100% offline, $0/mo).
     * Automatically skips firing when user has already lit their flame or hit their water pace.
     */
    fun scheduleDailyRoutineWorkers(context: Context) {
        ensureChannels(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = LocalDateTime.now()

        for (slot in DAILY_SLOTS) {
            var trigger = now.withHour(slot.hour).withMinute(slot.minute).withSecond(0).withNano(0)
            if (!trigger.isAfter(now)) {
                trigger = trigger.plusDays(1)
            }
            val triggerMillis = trigger.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val intent = Intent(context, ApexNotificationReceiver::class.java).apply {
                action = ACTION_ALARM_TRIGGER
                putExtra(EXTRA_SLOT, slot.slotId)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                slot.code,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            runCatching {
                val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) am.canScheduleExactAlarms() else true
                if (canExact) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMillis, pi)
                }
            }
        }
    }

    /**
     * Privacy rule: NEVER expose private abstinence or medication details in any notification text.
     */
    fun showSafeReminder(
        context: Context,
        id: Int,
        title: String,
        body: String,
        highPriority: Boolean = false,
        includeWaterActions: Boolean = false
    ) {
        ensureChannels(context)
        val openIntent = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, if (highPriority) CHANNEL_STREAK_RESCUE else CHANNEL_ROUTINE)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(if (highPriority) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openIntent)
            .setAutoCancel(true)

        if (includeWaterActions) {
            val pi250 = PendingIntent.getBroadcast(
                context, 9250,
                Intent(context, ApexNotificationReceiver::class.java).apply {
                    action = ACTION_QUICK_WATER
                    putExtra(EXTRA_WATER_ML, 250)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val pi500 = PendingIntent.getBroadcast(
                context, 9500,
                Intent(context, ApexNotificationReceiver::class.java).apply {
                    action = ACTION_QUICK_WATER
                    putExtra(EXTRA_WATER_ML, 500)
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(0, "+250 ml", pi250)
            builder.addAction(0, "+500 ml", pi500)
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(id, builder.build()) }
    }

    fun sendTestStreakAlert(context: Context, currentStreak: Int, litToday: Boolean, freezes: Int) {
        val title = if (litToday) {
            "🔥 ${currentStreak}-Day Flame is Lit!"
        } else {
            "🔥 Don't break your ${currentStreak.coerceAtLeast(1)}-day streak!"
        }
        val body = if (litToday) {
            "Notifications are working! Tonight's rescue alerts will stay silent since you already showed up today. (Shields: $freezes/2)"
        } else {
            "Test Rescue Alert · Log 1 meal, water goal, or quick quest to lock today's flame and boost your XP multiplier."
        }
        showSafeReminder(context, 4999, title, body, highPriority = true, includeWaterActions = false)
    }
}

class ApexNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return

        if (action == Intent.ACTION_BOOT_COMPLETED) {
            NotificationHelper.scheduleDailyRoutineWorkers(context)
            return
        }

        if (action == NotificationHelper.ACTION_QUICK_WATER) {
            val ml = intent.getIntExtra(NotificationHelper.EXTRA_WATER_ML, 250)
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val db = ApexDatabase.getInstance(context)
                    val today = LocalDate.now().toString()
                    db.nutritionDao().insertWaterLog(
                        WaterLogEntity(dateIso = today, amountMl = ml, timestampIso = LocalDateTime.now().toString())
                    )
                    WaterTrackerWidgetProvider.refreshAll(context)
                    val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                    nm.cancel(402)
                    nm.cancel(403)
                } finally {
                    pending.finish()
                }
            }
            return
        }

        if (action == NotificationHelper.ACTION_ALARM_TRIGGER) {
            val slot = intent.getStringExtra(NotificationHelper.EXTRA_SLOT) ?: return
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    handleSmartAlarm(context, slot)
                    // Reschedule all slots for tomorrow so exact alarms never stop
                    NotificationHelper.scheduleDailyRoutineWorkers(context)
                    AriseWidgetSync.refreshAll(context)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    private suspend fun handleSmartAlarm(context: Context, slot: String) {
        val db = ApexDatabase.getInstance(context)
        val today = LocalDate.now().toString()
        val dow = LocalDate.now().dayOfWeek.value
        val camp = db.habitCampaignDao().getCampaign()
        val prof = db.userProfileDao().getProfile()
        val streak = camp?.overallStreak ?: 0
        val litToday = camp?.streakLitTodayDateIso == today || db.habitCampaignDao().getStreakDay(today)?.status == "LIT"
        val freezes = camp?.streakFreezesAvailable ?: 1
        val tier = RpgEngine.streakTier(streak)

        val waterMl = db.nutritionDao().getWaterTotalMl(today)
        val waterTargetMl = ((prof?.dailyWaterLiters ?: 3.0f) * 1000f).toInt().coerceAtLeast(1500)
        val waterPct = (waterMl * 100) / waterTargetMl

        when (slot) {
            "morning_launch" -> {
                val isStrength = dow in setOf(1, 3, 4) // Mon Pull, Wed Push, Thu Legs
                val dayNum = camp?.currentDay ?: 1
                val body = if (isStrength) {
                    "Strength Day (Anti-Rush Split) + Calorie-Deficit PG Diet ready. Start with 500 ml water to light Day $dayNum."
                } else {
                    "Non-Gym Day: Optional Gradual Run/Walk on Tue/Sat (or easy 8k recovery walk). Check today's PG swaps & hydrate early."
                }
                NotificationHelper.showSafeReminder(
                    context, 401,
                    "✦ Day $dayNum/66 · Light Your Flame Early",
                    body,
                    highPriority = false,
                    includeWaterActions = true
                )
            }
            "hydration_am" -> {
                // Smart check: ONLY notify if behind 40% hydration pace
                if (waterPct < 40) {
                    NotificationHelper.showSafeReminder(
                        context, 402,
                        "💧 Hydration Check (${"%.2f".format(waterMl / 1000f)}L / ${"%.1f".format(waterTargetMl / 1000f)}L)",
                        "Drink a glass before office/WFH lunch to stay sharp and curb cravings.",
                        highPriority = false,
                        includeWaterActions = true
                    )
                }
            }
            "hydration_pm" -> {
                // Smart check: ONLY notify if behind 70% hydration pace
                if (waterPct < 70) {
                    NotificationHelper.showSafeReminder(
                        context, 403,
                        "💧 Afternoon Water Boost (${waterPct}%)",
                        "Quick 500 ml now + structured 5:30 PM snack keeps evening cravings away.",
                        highPriority = false,
                        includeWaterActions = true
                    )
                }
            }
            "streak_gentle" -> {
                // Duolingo smart rule: SILENT if flame is already lit today!
                if (!litToday) {
                    NotificationHelper.showSafeReminder(
                        context, 404,
                        "🔥 Your ${streak.coerceAtLeast(1)}-day flame is still unlit",
                        "Complete 1 workout, log your PG meal, or check off a quick quest to lock in today (${tier.multiplier}x XP).",
                        highPriority = false
                    )
                }
            }
            "streak_rescue" -> {
                // Duolingo 9 PM Rescue Alert: SILENT if already lit!
                if (!litToday) {
                    NotificationHelper.showSafeReminder(
                        context, 405,
                        "⚠️ Don't lose your ${streak}-day streak!",
                        "Your flame expires at midnight. Open Arise for a 2-minute Minimum Viable rescue quest! (Shields left: $freezes/2)",
                        highPriority = true
                    )
                }
            }
            "streak_final" -> {
                // Duolingo 11:15 PM Final Countdown: SILENT if already lit!
                if (!litToday) {
                    val shieldNote = if (freezes > 0) "A Streak Shield ($freezes/2) will protect you if you miss, or tap now to keep it lit!"
                    else "Zero shields left — 45 minutes to save your ${streak}-day streak!"
                    NotificationHelper.showSafeReminder(
                        context, 406,
                        "🚨 45 mins left to save your flame!",
                        shieldNote,
                        highPriority = true
                    )
                }
            }
        }
    }
}
