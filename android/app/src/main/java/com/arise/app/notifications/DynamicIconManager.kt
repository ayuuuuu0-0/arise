package com.arise.app.notifications

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.arise.app.data.db.ApexDatabase
import com.arise.app.domain.RpgEngine
import java.time.LocalDate
import java.time.LocalTime

/**
 * Duolingo-style dynamic launcher icon manager.
 * Switches between 4 adaptive launcher aliases targeting MainActivity:
 * - DEFAULT ("Obsidian Gold"): Classic Arise crest
 * - BLAZE ("Ignited Flame"): Vibrant fiery orange aura when today's streak is LIT
 * - URGENT ("Midnight Rescue"): Intense crimson icon after 6 PM when flame is unlit
 * - SHIELD ("Apex Gold"): Golden sovereign crest when Streak Shields protect you / Stage 3+
 */
enum class AriseIconStyle(val key: String, val aliasClass: String, val label: String, val emoji: String) {
    DEFAULT("default", "com.arise.app.IconDefault", "Obsidian", "⚫"),
    BLAZE("blaze", "com.arise.app.IconBlaze", "Ignited", "🔥"),
    URGENT("urgent", "com.arise.app.IconUrgent", "Rescue", "🚨"),
    SHIELD("shield", "com.arise.app.IconShield", "Apex Gold", "🛡️")
}

object DynamicIconManager {
    private const val PREFS = "arise_ui_prefs"
    private const val KEY_AUTO = "auto_dynamic_icon"
    private const val KEY_MANUAL = "manual_icon_key"

    fun isAutoEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_AUTO, true)

    fun setAutoEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_AUTO, enabled)
            .apply()
    }

    fun getSelectedStyle(context: Context): AriseIconStyle {
        val key = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_MANUAL, AriseIconStyle.DEFAULT.key)
        return AriseIconStyle.entries.firstOrNull { it.key == key } ?: AriseIconStyle.DEFAULT
    }

    fun getActiveAliasStyle(context: Context): AriseIconStyle {
        val pm = context.packageManager
        for (style in AriseIconStyle.entries) {
            val state = pm.getComponentEnabledSetting(ComponentName(context, style.aliasClass))
            if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return style
        }
        return AriseIconStyle.DEFAULT
    }

    fun applyStyle(context: Context, target: AriseIconStyle, markManual: Boolean = false) {
        if (markManual) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_AUTO, false)
                .putString(KEY_MANUAL, target.key)
                .apply()
        }
        val pm = context.packageManager
        val current = getActiveAliasStyle(context)
        if (current == target) return

        // Enable target first so the app NEVER disappears from the launcher even for a millisecond!
        pm.setComponentEnabledSetting(
            ComponentName(context, target.aliasClass),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        for (other in AriseIconStyle.entries) {
            if (other != target) {
                pm.setComponentEnabledSetting(
                    ComponentName(context, other.aliasClass),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }

    /**
     * Evaluates streak & mood state from Room and updates the launcher icon seamlessly when auto-mode is ON.
     */
    suspend fun syncIconForCurrentMood(context: Context) {
        if (!isAutoEnabled(context)) return
        val db = ApexDatabase.getInstance(context)
        val today = LocalDate.now().toString()
        val camp = db.habitCampaignDao().getCampaign()
        val prof = db.userProfileDao().getProfile()
        val streak = camp?.overallStreak ?: 0
        val litToday = camp?.streakLitTodayDateIso == today || db.habitCampaignDao().getStreakDay(today)?.status == "LIT"
        val hour = LocalTime.now().hour
        val daysInactive = RpgEngine.daysSinceLastActive(camp?.lastActiveDateIso)
        val lvl = RpgEngine.computeLevel(
            camp?.totalXp ?: 0,
            camp?.currentDay ?: 1,
            camp?.seasonNumber ?: 1,
            prof?.currentWeightKg ?: 76.7f,
            daysInactive,
            streak
        )

        val desired = when {
            !litToday && (hour >= 18 || lvl.isRegressed || lvl.regressionWarning != null) -> AriseIconStyle.URGENT
            litToday && lvl.avatarStage >= 3 -> AriseIconStyle.SHIELD
            litToday && streak > 0 -> AriseIconStyle.BLAZE
            else -> AriseIconStyle.DEFAULT
        }
        applyStyle(context, desired, markManual = false)
    }
}
