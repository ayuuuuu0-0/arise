package com.arise.app.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import androidx.core.app.NotificationCompat
import com.arise.app.MainActivity
import com.arise.app.R
import com.arise.app.data.db.ApexDatabase
import com.arise.app.data.db.WaterLogEntity
import com.arise.app.domain.RpgEngine
import com.arise.app.widget.AriseWidgetSync
import com.arise.app.widget.WaterTrackerWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

enum class NotificationMood(
    val colorHex: Int,
    val badgeEmoji: String,
    val highPriority: Boolean
) {
    LAUNCH(Color.parseColor("#FF6B00"), "⚡", false),
    HYDRATION(Color.parseColor("#DFA94B"), "💧", false),
    GENTLE(Color.parseColor("#9B87F5"), "👀", false),
    RESCUE(Color.parseColor("#E53935"), "🔥", true),
    FINAL_CALL(Color.parseColor("#FF1744"), "🚨", true),
    LIT(Color.parseColor("#FF6B00"), "🔥", false),
    MILESTONE(Color.parseColor("#F0BC56"), "🏆", true)
}

object NotificationHelper {
    const val CHANNEL_ROUTINE = "arise_routine"
    const val CHANNEL_STREAK_RESCUE = "arise_streak_rescue"

    const val ACTION_ALARM_TRIGGER = "com.arise.app.ACTION_APEX_ALARM"
    const val ACTION_QUICK_WATER = "com.arise.app.ACTION_NOTIF_WATER"
    const val EXTRA_SLOT = "slot"
    const val EXTRA_WATER_ML = "water_ml"
    const val EXTRA_OPEN_TOOL = "open_tool"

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

    private fun avatarResForStage(stage: Int): Int = when (stage) {
        1 -> R.drawable.avatar_stage_1
        2 -> R.drawable.avatar_stage_2
        3 -> R.drawable.avatar_stage_3
        else -> R.drawable.avatar_stage_4
    }

    /**
     * Renders a crisp Duolingo-style circular notification avatar with a glowing mood ring
     * and corner emoji badge!
     */
    private fun buildMoodAvatarBitmap(context: Context, stage: Int, mood: NotificationMood): Bitmap {
        val size = 192
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val raw = runCatching { BitmapFactory.decodeResource(context.resources, avatarResForStage(stage)) }.getOrNull()

        val cx = size / 2f
        val cy = size / 2f
        val ringR = size / 2f - 6f

        // Dark backing circle
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#141210") }
        canvas.drawCircle(cx, cy, ringR, bgPaint)

        // Cropped circular avatar
        if (raw != null) {
            val minSide = minOf(raw.width, raw.height)
            val square = Bitmap.createBitmap(raw, (raw.width - minSide) / 2, 0, minSide, minSide)
            val scaled = Bitmap.createScaledBitmap(square, size - 24, size - 24, true)
            val shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val matrix = android.graphics.Matrix().apply { postTranslate(12f, 12f) }
            shader.setLocalMatrix(matrix)
            val imgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }
            canvas.drawCircle(cx, cy, ringR - 8f, imgPaint)
            if (square !== raw) square.recycle()
            if (scaled !== square) scaled.recycle()
        }

        // Glowing mood ring
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mood.colorHex
            style = Paint.Style.STROKE
            strokeWidth = 9f
        }
        canvas.drawCircle(cx, cy, ringR - 4f, ringPaint)

        // Corner emoji pill badge (Duolingo signature flair)
        val badgeR = 32f
        val bx = size - 36f
        val by = size - 36f
        val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0E0D0B") }
        val badgeBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mood.colorHex
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawCircle(bx, by, badgeR, badgeBg)
        canvas.drawCircle(bx, by, badgeR, badgeBorder)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = 34f
            textAlign = Paint.Align.CENTER
        }
        val fontMetrics = textPaint.fontMetrics
        val baseline = by - (fontMetrics.ascent + fontMetrics.descent) / 2f
        canvas.drawText(mood.badgeEmoji, bx, baseline, textPaint)

        return bmp
    }

    /**
     * Privacy rule: NEVER expose private abstinence or medication details in any notification text.
     */
    fun showSafeReminder(
        context: Context,
        id: Int,
        title: String,
        body: String,
        mood: NotificationMood = NotificationMood.LAUNCH,
        avatarStage: Int = 1,
        includeWaterActions: Boolean = false,
        openTool: String? = null
    ) {
        ensureChannels(context)
        val openIntent = PendingIntent.getActivity(
            context,
            id,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                if (!openTool.isNullOrBlank()) {
                    putExtra(EXTRA_OPEN_TOOL, openTool)
                }
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val largeIcon = runCatching { buildMoodAvatarBitmap(context, avatarStage, mood) }.getOrNull()

        val builder = NotificationCompat.Builder(
            context,
            if (mood.highPriority) CHANNEL_STREAK_RESCUE else CHANNEL_ROUTINE
        )
            .setSmallIcon(R.drawable.ic_stat_arise)
            .setColor(mood.colorHex)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body).setBigContentTitle(title))
            .setPriority(if (mood.highPriority) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(openIntent)
            .setAutoCancel(true)

        if (largeIcon != null) {
            builder.setLargeIcon(largeIcon)
        }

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
            builder.addAction(0, "🥤 +250 ml", pi250)
            builder.addAction(0, "💧 +500 ml", pi500)
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching { nm.notify(id, builder.build()) }
    }

    fun sendTestStreakAlert(
        context: Context,
        currentStreak: Int,
        litToday: Boolean,
        freezes: Int,
        moodKey: String = "auto",
        avatarStage: Int = 1
    ) {
        when (moodKey) {
            "hydration" -> showSafeReminder(
                context, 4997,
                "💧 Quick sip check! (1.50 L / 4.0 L)",
                "A quick glass right now keeps energy sharp and kills evening cravings. Tap a button below — no need to even open Arise!",
                mood = NotificationMood.HYDRATION,
                avatarStage = avatarStage,
                includeWaterActions = true,
                openTool = "water"
            )
            "rescue" -> showSafeReminder(
                context, 4998,
                "🚨 Don't let ${currentStreak.coerceAtLeast(1)} days turn to zero!",
                "Midnight is closing in! Knock out 1 quick quest (2 mins) to protect your flame & multiplier. (Shields: $freezes/2)",
                mood = NotificationMood.FINAL_CALL,
                avatarStage = avatarStage
            )
            "lit" -> showSafeReminder(
                context, 4999,
                "🔥 ${currentStreak.coerceAtLeast(1)}-Day Flame LOCKED!",
                "You showed up today! Your icon stays Ignited 🔥 and tonight's rescue alerts stay silent. (Shields: $freezes/2)",
                mood = NotificationMood.LIT,
                avatarStage = avatarStage
            )
            else -> {
                if (litToday) {
                    sendTestStreakAlert(context, currentStreak, true, freezes, "lit", avatarStage)
                } else {
                    sendTestStreakAlert(context, currentStreak, false, freezes, "rescue", avatarStage)
                }
            }
        }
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
                    DynamicIconManager.syncIconForCurrentMood(context)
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
                    NotificationHelper.scheduleDailyRoutineWorkers(context)
                    AriseWidgetSync.refreshAll(context)
                    DynamicIconManager.syncIconForCurrentMood(context)
                } finally {
                    pending.finish()
                }
            }
        }
    }

    private suspend fun handleSmartAlarm(context: Context, slot: String) {
        val db = ApexDatabase.getInstance(context)
        val today = LocalDate.now().toString()
        val daySeed = LocalDate.now().dayOfYear
        val dow = LocalDate.now().dayOfWeek.value
        val camp = db.habitCampaignDao().getCampaign()
        val prof = db.userProfileDao().getProfile()
        val streak = camp?.overallStreak ?: 0
        val litToday = camp?.streakLitTodayDateIso == today || db.habitCampaignDao().getStreakDay(today)?.status == "LIT"
        val freezes = camp?.streakFreezesAvailable ?: 1
        val tier = RpgEngine.streakTier(streak)
        val daysInactive = RpgEngine.daysSinceLastActive(camp?.lastActiveDateIso)
        val lvlInfo = RpgEngine.computeLevel(
            camp?.totalXp ?: 0,
            camp?.currentDay ?: 1,
            camp?.seasonNumber ?: 1,
            prof?.currentWeightKg ?: 76.7f,
            daysInactive,
            streak
        )

        val waterMl = db.nutritionDao().getWaterTotalMl(today)
        val waterTargetMl = ((prof?.dailyWaterLiters ?: 4.0f) * 1000f).toInt().coerceAtLeast(1500)
        val waterPct = (waterMl * 100) / waterTargetMl

        when (slot) {
            "morning_launch" -> {
                val isStrength = dow in setOf(1, 3, 4) // Mon Pull, Wed Push, Thu Legs
                val dayNum = camp?.currentDay ?: 1
                val titles = listOf(
                    "⚡ Day $dayNum/66 · Rise & lock it in!",
                    "🌅 Fresh day, fresh flame (${streak}d)",
                    "💪 Let's own Day $dayNum today!"
                )
                val body = if (isStrength) {
                    "🏋️ Strength Day (Anti-Rush Split) + Calorie-Deficit PG Diet ready. Start with +500 ml water below!"
                } else {
                    "👟 Non-Gym Day: Optional Run/Walk (Tue/Sat) or easy 8k steps. Check PG swaps & hydrate early!"
                }
                NotificationHelper.showSafeReminder(
                    context, 401,
                    titles[daySeed % titles.size],
                    body,
                    mood = NotificationMood.LAUNCH,
                    avatarStage = lvlInfo.avatarStage,
                    includeWaterActions = true,
                    openTool = if (isStrength) "workout" else "running"
                )
            }
            "hydration_am" -> {
                if (waterPct < 40) {
                    val titles = listOf(
                        "💧 Quick sip check! (${"%.2f".format(waterMl / 1000f)}L / ${"%.1f".format(waterTargetMl / 1000f)}L)",
                        "🫗 Don't run dry before lunch!"
                    )
                    NotificationHelper.showSafeReminder(
                        context, 402,
                        titles[daySeed % titles.size],
                        "Grab a glass right now — keeps focus high and stops mindless snacking. Tap below to log instantly!",
                        mood = NotificationMood.HYDRATION,
                        avatarStage = lvlInfo.avatarStage,
                        includeWaterActions = true,
                        openTool = "water"
                    )
                }
            }
            "hydration_pm" -> {
                if (waterPct < 70) {
                    val titles = listOf(
                        "🧊 Afternoon recharge · $waterPct% water",
                        "💧 You're at $waterPct% — quick catch-up!"
                    )
                    NotificationHelper.showSafeReminder(
                        context, 403,
                        titles[daySeed % titles.size],
                        "500 ml right now + your 5:30 PM snack keeps evening cravings away effortlessly.",
                        mood = NotificationMood.HYDRATION,
                        avatarStage = lvlInfo.avatarStage,
                        includeWaterActions = true,
                        openTool = "water"
                    )
                }
            }
            "streak_gentle" -> {
                if (!litToday) {
                    val titles = listOf(
                        "👀 Your ${streak.coerceAtLeast(1)}d flame is waiting…",
                        "⏳ Still time to keep Day ${camp?.currentDay ?: 1} alive!"
                    )
                    NotificationHelper.showSafeReminder(
                        context, 404,
                        titles[daySeed % titles.size],
                        "Check off 1 workout, PG meal, or quick quest before tonight (${tier.multiplier}x XP active).",
                        mood = NotificationMood.GENTLE,
                        avatarStage = lvlInfo.avatarStage
                    )
                }
            }
            "streak_rescue" -> {
                if (!litToday) {
                    val titles = listOf(
                        "🔥 Don't let ${streak}d turn to zero!",
                        "😮‍💨 3 hours left on your ${streak}d streak"
                    )
                    NotificationHelper.showSafeReminder(
                        context, 405,
                        titles[daySeed % titles.size],
                        "Your flame expires at midnight. Open Arise for a 2-minute rescue quest! (Shields: $freezes/2)",
                        mood = NotificationMood.RESCUE,
                        avatarStage = lvlInfo.avatarStage
                    )
                }
            }
            "streak_final" -> {
                if (!litToday) {
                    val titles = listOf(
                        "🚨 LAST CALL · 45 mins left!",
                        "🆘 Save your ${streak}d flame before midnight"
                    )
                    val shieldNote = if (freezes > 0) "🛡 A Streak Shield ($freezes/2) saves you if you miss, or tap now to earn it clean!"
                    else "Zero shields left — 45 minutes to save your ${streak}-day streak!"
                    NotificationHelper.showSafeReminder(
                        context, 406,
                        titles[daySeed % titles.size],
                        shieldNote,
                        mood = NotificationMood.FINAL_CALL,
                        avatarStage = lvlInfo.avatarStage
                    )
                }
            }
        }
    }
}
