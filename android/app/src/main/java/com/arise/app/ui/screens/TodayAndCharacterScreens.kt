package com.arise.app.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arise.app.R
import com.arise.app.data.db.*
import com.arise.app.domain.*
import com.arise.app.ui.ApexViewModel
import com.arise.app.ui.LevelUpBanner
import com.arise.app.ui.StreakLitBanner
import com.arise.app.ui.components.*
import com.arise.app.ui.theme.ApexColors
import com.arise.app.widget.StreakWidgetProvider
import java.time.LocalDate

@Composable
fun TodayScreen(
    vm: ApexViewModel,
    onNavigateToTool: (String) -> Unit
) {
    val context = LocalContext.current
    val profile by vm.profile.collectAsState()
    val campaign by vm.campaign.collectAsState()
    val streakDays by vm.recentStreakDays.collectAsState()
    val habits by vm.habits.collectAsState()
    val habitLogs by vm.todayHabitLogs.collectAsState()
    val pgMenu by vm.pgMenu.collectAsState()
    val foods by vm.foodItems.collectAsState()
    val todayMeals by vm.todayMeals.collectAsState()
    val templates by vm.templates.collectAsState()
    val mvdMode by vm.mvdMode.collectAsState()
    val abstinence by vm.abstinenceState.collectAsState()
    val todayWaterMl by vm.todayWaterMl.collectAsState()

    val prof = profile ?: UserProfileEntity()
    val camp = campaign ?: CampaignStateEntity(startDateIso = LocalDate.now().toString())
    val daysInactive = RpgEngine.daysSinceLastActive(camp.lastActiveDateIso)
    val levelInfo = RpgEngine.computeLevel(camp.totalXp, camp.currentDay, camp.seasonNumber, prof.currentWeightKg, daysInactive, camp.overallStreak)
    val (stageTitle, _) = RpgEngine.campaignStageForDay(camp.currentDay, camp.seasonNumber)

    val dow = LocalDate.now().dayOfWeek.value
    val todayPg = pgMenu.find { it.dayOfWeek == dow }
    val nutritionPlan = todayPg?.let { NutritionEngine.buildDailyPlan(prof, it, foods, todayMeals, dow) }

    val completedIds = habitLogs.filter { it.completed }.map { it.habitId }.toSet()
    val visibleHabits = if (mvdMode) habits.filter { it.isMinimumViable } else habits
    val doneCount = visibleHabits.count { it.id in completedIds }
    val mealsDone = nutritionPlan?.exactChecklist?.count { it.isChecked } ?: 0
    val mealsTotal = nutritionPlan?.exactChecklist?.size ?: 5

    val activeMode = if (prof.gymConfirmed) "gym" else "home"
    val isStrengthDay = if (activeMode == "gym") dow in 2..7 else dow in setOf(1, 3, 4) // Cult Elite 6-day PPL (Tue–Sun), Mon Rest
    val isNonGymRunDay = false // Mon is pure Rest + 10k easy steps; Tue–Sun include Zone-2 Cardio
    val todayTemplate = templates.find { it.mode == activeMode && it.dayOfWeek == dow }
        ?: templates.firstOrNull { it.mode == activeMode }
    val waterTargetMl = (prof.dailyWaterLiters * 1000f).toInt().coerceAtLeast(1500)
    val waterProgress = (todayWaterMl.toFloat() / waterTargetMl.toFloat()).coerceIn(0f, 1f)

    var todaySection by remember { mutableIntStateOf(0) } // 0 = Command, 1 = Diet Plan, 2 = Quests
    var showAddHabitDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ApexColors.Obsidian)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
    ) {
        // 1. Compact Top RPG Status Bar
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(color = ApexColors.AmberMuted, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ApexColors.Amber.copy(alpha = 0.5f))) {
                        Text("🔥 ${camp.overallStreak}d", Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = ApexColors.Amber, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                    Surface(color = ApexColors.CardDark, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ApexColors.CardBorder)) {
                        Text("✦ ${camp.totalXp} XP", Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = ApexColors.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                    Surface(color = ApexColors.EmeraldMuted, shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ApexColors.Emerald.copy(alpha = 0.5f))) {
                        Text("LVL ${levelInfo.level}", Modifier.padding(horizontal = 10.dp, vertical = 5.dp), color = ApexColors.Emerald, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }
                Text(
                    if (camp.seasonNumber == 1) "DAY ${camp.currentDay}/66" else "S${camp.seasonNumber} · D${camp.currentDay}",
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp,
                    color = ApexColors.Amber
                )
            }
        }

        // 1B. Duolingo-Style 7-Day Flame Strip + Multiplier + Earned Shields + 1-Tap Streak Widget Pin
        item {
            val todayIso = LocalDate.now().toString()
            val litToday = camp.streakLitTodayDateIso == todayIso || streakDays.any { it.dateIso == todayIso && it.status == "LIT" }
            val tier = RpgEngine.streakTier(camp.overallStreak)
            val weekStrip = RpgEngine.buildCurrentWeekFlameStrip(streakDays)

            RpgHudFrame(accentColor = if (litToday) ApexColors.Amber else ApexColors.Gold) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (litToday) "🔥 ${camp.overallStreak}d · ${tier.label.uppercase()}" else "⏳ LIGHT TODAY'S FLAME",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (litToday) ApexColors.Amber else ApexColors.Gold
                        )
                        Surface(
                            color = ApexColors.AmberMuted,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, ApexColors.Amber.copy(alpha = 0.5f))
                        ) {
                            Text(
                                "${tier.multiplier}x XP",
                                Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = ApexColors.Amber
                            )
                        }
                    }
                    Surface(
                        color = ApexColors.CardDark,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ApexColors.Gold.copy(alpha = 0.5f)),
                        modifier = Modifier.clickable {
                            val awm = AppWidgetManager.getInstance(context)
                            val provider = ComponentName(context, StreakWidgetProvider::class.java)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && awm.isRequestPinAppWidgetSupported) {
                                awm.requestPinAppWidget(provider, null, null)
                                Toast.makeText(context, "Confirm 'Add' to pin Arise Streak Flame to your home screen!", Toast.LENGTH_LONG).show()
                            } else {
                                Toast.makeText(context, "Long-press home screen → Widgets → Arise Streak Flame", Toast.LENGTH_LONG).show()
                            }
                        }
                    ) {
                        Text(
                            "🛡 ${camp.streakFreezesAvailable}/2 · Pin Widget",
                            Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = ApexColors.Gold
                        )
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    weekStrip.forEach { d ->
                        val bg = when (d.status) {
                            "LIT" -> ApexColors.Amber
                            "FROZEN" -> ApexColors.Gold
                            "TODAY_UNLIT" -> ApexColors.AmberMuted
                            else -> ApexColors.Obsidian
                        }
                        val borderCol = when (d.status) {
                            "LIT" -> ApexColors.Amber
                            "FROZEN" -> ApexColors.Gold
                            "TODAY_UNLIT" -> ApexColors.Amber
                            else -> ApexColors.CardBorder
                        }
                        val symbol = when (d.status) {
                            "LIT" -> "🔥"
                            "FROZEN" -> "🛡"
                            "TODAY_UNLIT" -> "•"
                            else -> ""
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .border(if (d.isToday) 2.dp else 1.dp, borderCol, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    symbol,
                                    fontSize = if (d.status == "TODAY_UNLIT") 18.sp else 14.sp,
                                    color = if (d.status == "TODAY_UNLIT") ApexColors.Amber else ApexColors.Obsidian
                                )
                            }
                            Text(
                                d.shortLabel,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = if (d.isToday) FontWeight.ExtraBold else FontWeight.Medium,
                                color = if (d.isToday) ApexColors.Amber else ApexColors.TextMuted
                            )
                        }
                    }
                }

                Text(
                    if (litToday) "Arise Daily Streak locked · Next Shield in ${tier.daysToNextFreeze}d · Best: ${camp.bestOverallStreak}d"
                    else "Single Arise Daily Streak — log 1 meal, workout, cardio, or quest before midnight (rescue @ 9:30 PM).",
                    fontSize = 11.sp,
                    color = ApexColors.TextSecondary
                )
            }
        }

        // 2. Quick Baseline Confirmation (only until confirmed)
        if (!prof.onboardingConfirmed) {
            item {
                RpgHudFrame(accentColor = ApexColors.Amber) {
                    SystemTagPill("SYSTEM · CONFIRM BASELINE", ApexColors.Amber)
                    Text(
                        "~${prof.currentWeightKg} kg · ${prof.heightCm} cm · Lean Athletic · PG Menu · Tue/Sat Veg · 3 Office Days/wk",
                        fontSize = 13.sp,
                        color = ApexColors.TextPrimary
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.updateProfile { it.copy(gymConfirmed = true, gymName = "Cult Elite (Active)", onboardingConfirmed = true) } },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                        ) { Text("Cult Elite Active", color = ApexColors.Obsidian, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { vm.updateProfile { it.copy(gymConfirmed = false, gymName = "Home Re-Entry", onboardingConfirmed = true) } },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, ApexColors.Amber)
                        ) { Text("Home For Now", color = ApexColors.Amber, fontSize = 12.sp) }
                    }
                }
            }
        }

        // 3. Evolving Anime Character Hero HUD (TopCenter alignment so head/hair never crop!)
        item {
            RpgHudFrame(accentColor = ApexColors.Amber) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(width = 92.dp, height = 124.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.5.dp, ApexColors.Amber.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                    ) {
                        Image(
                            painter = painterResource(avatarDrawableForStage(levelInfo.avatarStage)),
                            contentDescription = levelInfo.avatarStageLabel,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xD90E0D0B)).padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (levelInfo.isRegressed) "REGRESSED ${levelInfo.avatarStage}/4" else "STAGE ${levelInfo.avatarStage}/4",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (levelInfo.isRegressed) ApexColors.Coral else ApexColors.Amber
                            )
                        }
                    }

                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        SystemTagPill(levelInfo.rankTitle.uppercase(), ApexColors.Amber)
                        Text(levelInfo.avatarStageLabel, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = ApexColors.TextPrimary)
                        Text(stageTitle, fontSize = 11.sp, color = ApexColors.TextSecondary)
                        LinearProgressIndicator(
                            progress = { (levelInfo.currentLevelXp.toFloat() / levelInfo.xpNeededForNext.coerceAtLeast(1)).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                            color = ApexColors.Amber,
                            trackColor = ApexColors.Obsidian
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${levelInfo.currentLevelXp}/${levelInfo.xpNeededForNext} XP", fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = ApexColors.Amber)
                            Text(
                                if (levelInfo.nextEvolutionDay != null) "Next: ${levelInfo.nextEvolutionText}" else "MAX FORM",
                                fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = ApexColors.Emerald
                            )
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("STR ${camp.strStat}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Amber)
                            Text("END ${camp.endStat}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Gold)
                            Text("DIS ${camp.disStat}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Violet)
                            Text("NUT ${camp.nutStat}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Emerald)
                        }
                    }
                }
            }
        }

        // 4. Clean 3-Section Switcher so Today stays scannable & instant!
        item {
            ApexSegmentedBar(
                labels = listOf("Command", "Diet ($mealsDone/$mealsTotal)", "Quests ($doneCount/${visibleHabits.size})"),
                selectedIndex = todaySection,
                onSelect = { todaySection = it }
            )
        }

        if (todaySection == 0) {
            // COMMAND VIEW: Smart Gym vs Non-Gym Run Banner + Water HUD + Diet Banner + Quick Vault/Check-in
            item {
                if (isStrengthDay) {
                    IllustratedBannerCard(
                        imageRes = R.drawable.banner_workout,
                        tag = if (prof.gymConfirmed) "CULT ELITE · 6-DAY ANTI-RUSH" else "HOME PULL-UP BAR · STRENGTH",
                        tagColor = ApexColors.Amber,
                        title = todayTemplate?.dayName ?: "Anti-Rush Strength Session",
                        subtitle = todayTemplate?.warmupNotes ?: "Calf-resilient warmup · Animated form GIFs ready",
                        badgeRight = "${todayTemplate?.estimatedMinutes ?: 40} MIN",
                        onClick = { onNavigateToTool("workout") }
                    ) {
                        Button(
                            onClick = { onNavigateToTool("workout") },
                            colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("▶ START WORKOUT", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { onNavigateToTool("running") },
                            border = BorderStroke(1.dp, ApexColors.Bone.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Run / Sync", color = ApexColors.Bone, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    }
                } else {
                    IllustratedBannerCard(
                        imageRes = R.drawable.banner_running,
                        tag = if (isNonGymRunDay) "NON-GYM DAY · OPTIONAL RUN/WALK" else "ACTIVE RECOVERY DAY",
                        tagColor = ApexColors.Gold,
                        title = if (isNonGymRunDay) "Gradual Run / Walk (Calf-Safe)" else "Recovery & Easy Steps",
                        subtitle = if (isNonGymRunDay) {
                            "Optional running — if calves feel >3/10, swap to a 30m brisk walk (counts 100%). Sync Samsung Health or log manually."
                        } else {
                            "Protect leg & tendon recovery (8k easy steps + hydration). Next strength session ready."
                        },
                        badgeRight = if (isNonGymRunDay) "20–30 MIN" else "RECOVERY",
                        onClick = { onNavigateToTool("running") }
                    ) {
                        Button(
                            onClick = { onNavigateToTool("running") },
                            colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("▶ SYNC / LOG RUN", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { onNavigateToTool("workout") },
                            border = BorderStroke(1.dp, ApexColors.Bone.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(10.dp)
                        ) { Text("Gym Split", color = ApexColors.Bone, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
            }

            // Interactive Water Tracker HUD Card (synced live with Home-Screen Widget!)
            item {
                RpgHudFrame(accentColor = ApexColors.Gold) {
                    Row(
                        Modifier.fillMaxWidth().clickable { onNavigateToTool("water") },
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("HYDRATION TRACKER", style = MaterialTheme.typography.labelMedium, color = ApexColors.Gold)
                            Text(
                                "${"%.2f".format(todayWaterMl / 1000f)} L / ${"%.1f".format(prof.dailyWaterLiters)} L",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp,
                                color = ApexColors.TextPrimary
                            )
                        }
                        Surface(
                            color = ApexColors.CardDark,
                            border = BorderStroke(1.dp, ApexColors.Gold.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable { onNavigateToTool("water") }
                        ) {
                            Text(
                                "Widget →",
                                Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = ApexColors.Gold
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { waterProgress },
                        modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (waterProgress >= 1f) ApexColors.Emerald else ApexColors.Amber,
                        trackColor = ApexColors.Obsidian
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.addWater(250) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                        ) { Text("+250 ml", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { vm.addWater(500) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            border = BorderStroke(1.dp, ApexColors.Gold)
                        ) { Text("+500 ml", color = ApexColors.Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { vm.undoLastWater() },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            border = BorderStroke(1.dp, ApexColors.CardBorder)
                        ) { Text("−", color = ApexColors.Coral, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp) }
                    }
                }
            }

            if (nutritionPlan != null) {
                item {
                    IllustratedBannerCard(
                        imageRes = R.drawable.banner_nutrition,
                        tag = "PG DIET · ${nutritionPlan.dayLabel.uppercase()}",
                        tagColor = if (nutritionPlan.isVegDay) ApexColors.Emerald else ApexColors.Amber,
                        title = "${nutritionPlan.consumedProteinG}g / ${nutritionPlan.targetProteinG}g Protein",
                        subtitle = "${nutritionPlan.consumedKcal}/${nutritionPlan.targetKcal} kcal · Tap to check off today's 5 exact meals",
                        badgeRight = if (nutritionPlan.isVegDay) "VEG DAY" else "NON-VEG OK",
                        progress = nutritionPlan.consumedProteinG.toFloat() / nutritionPlan.targetProteinG.coerceAtLeast(1),
                        onClick = { todaySection = 1 }
                    )
                }
            }

            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RpgHudFrame(accentColor = ApexColors.Violet, modifier = Modifier.weight(1f).clickable { onNavigateToTool("abstinence") }) {
                        Text("PRIVATE VAULT", style = MaterialTheme.typography.labelMedium, color = ApexColors.Violet)
                        Text("🔥 ${camp.overallStreak}d Unified", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = ApexColors.TextPrimary)
                        Text("On-device · Strict rule", fontSize = 11.sp, color = ApexColors.TextMuted)
                    }
                    RpgHudFrame(accentColor = ApexColors.Gold, modifier = Modifier.weight(1f).clickable { onNavigateToTool("checkin") }) {
                        Text("EVENING REVIEW", style = MaterialTheme.typography.labelMedium, color = ApexColors.Gold)
                        Text("Weight & Sleep", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = ApexColors.TextPrimary)
                        Text("+20 XP Check-In", fontSize = 11.sp, color = ApexColors.TextMuted)
                    }
                }
            }
        } else if (todaySection == 1 && nutritionPlan != null) {
            // EXACT DIET PLAN CHECKLIST VIEW
            item {
                IllustratedBannerCard(
                    imageRes = R.drawable.banner_nutrition,
                    tag = "EXACT DIET · ${nutritionPlan.dayLabel.uppercase()}",
                    tagColor = if (nutritionPlan.isVegDay) ApexColors.Emerald else ApexColors.Amber,
                    title = "${nutritionPlan.consumedProteinG}g / ${nutritionPlan.targetProteinG}g Protein",
                    subtitle = nutritionPlan.guidanceSummary,
                    badgeRight = if (nutritionPlan.isVegDay) "VEG DAY" else "NON-VEG OK",
                    progress = nutritionPlan.consumedProteinG.toFloat() / nutritionPlan.targetProteinG.coerceAtLeast(1),
                    compact = true,
                    onClick = { onNavigateToTool("nutrition") }
                )
            }
            items(nutritionPlan.exactChecklist, key = { it.slotId }) { slot ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (slot.isChecked) ApexColors.EmeraldMuted.copy(alpha = 0.4f) else ApexColors.CardDark),
                    border = BorderStroke(1.dp, if (slot.isChecked) ApexColors.Emerald else ApexColors.CardBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { vm.toggleDietPlanSlot(slot) }
                ) {
                    Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(slot.timeLabel, fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Amber)
                                val badgeCol = when {
                                    slot.pgActionBadge.startsWith("SKIP") -> ApexColors.Coral
                                    slot.pgActionBadge.startsWith("TRIM") -> ApexColors.Gold
                                    slot.pgActionBadge.startsWith("USE") -> ApexColors.Emerald
                                    else -> ApexColors.TextSecondary
                                }
                                Surface(
                                    color = badgeCol.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(5.dp),
                                    border = BorderStroke(1.dp, badgeCol.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        slot.pgActionBadge,
                                        Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = badgeCol
                                    )
                                }
                            }
                            Text(slot.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ApexColors.TextPrimary)
                            Text(slot.exactItems, fontSize = 12.sp, color = ApexColors.TextPrimary)
                            Text(
                                "~${slot.proteinG}g P · ~${slot.kcal} kcal" + if (slot.approxExtraCostInr > 0) " · ~₹${slot.approxExtraCostInr}" else " · PG/Office",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = ApexColors.Emerald
                            )
                        }
                        ApexCheckCircle(checked = slot.isChecked, onToggle = { vm.toggleDietPlanSlot(slot) })
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = { onNavigateToTool("nutrition") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ApexColors.Emerald)
                ) { Text("Open Full 7-Day PG Planner, Swaps & Shopping List", color = ApexColors.Emerald, fontSize = 12.sp) }
            }
        } else {
            // DAILY QUESTS VIEW
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("DAILY QUESTS ($doneCount/${visibleHabits.size})", style = MaterialTheme.typography.labelMedium, color = ApexColors.Amber)
                        Surface(
                            color = if (mvdMode) ApexColors.Amber else ApexColors.CardDark,
                            border = BorderStroke(1.dp, if (mvdMode) ApexColors.Amber else ApexColors.CardBorder),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable { vm.toggleMvdMode() }
                        ) {
                            Text(
                                if (mvdMode) "⚡ Busy Day ON" else "⚡ Busy Day (MVD)",
                                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (mvdMode) ApexColors.Obsidian else ApexColors.TextSecondary
                            )
                        }
                    }
                    TextButton(onClick = { showAddHabitDialog = true }) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp), tint = ApexColors.Amber)
                        Text("Add", color = ApexColors.Amber, fontSize = 12.sp)
                    }
                }
            }
            items(visibleHabits, key = { it.id }) { habit ->
                val isDone = habit.id in completedIds
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (isDone) ApexColors.EmeraldMuted.copy(alpha = 0.45f) else ApexColors.CardDark),
                    border = BorderStroke(1.dp, if (isDone) ApexColors.Emerald else ApexColors.CardBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { vm.toggleHabit(habit) }
                ) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(habit.title, color = ApexColors.TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(
                                "${habit.category.uppercase()} · +${habit.xpReward} XP · 🔥 ${habit.currentStreak}d",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = if (isDone) ApexColors.Emerald else ApexColors.TextSecondary
                            )
                        }
                        ApexCheckCircle(checked = isDone, onToggle = { vm.toggleHabit(habit) })
                    }
                }
            }
        }
    }

    if (showAddHabitDialog) {
        var title by remember { mutableStateOf("") }
        var isMvd by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showAddHabitDialog = false },
            containerColor = ApexColors.CardDark,
            title = { Text("Add Personal Quest", color = ApexColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Quest title") })
                    ApexSwitchRow("Include in Minimum Viable Day", checked = isMvd, onCheckedChange = { isMvd = it })
                }
            },
            confirmButton = {
                Button(onClick = { vm.addCustomHabit(title, "discipline", isMvd); showAddHabitDialog = false }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddHabitDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun CharacterScreen(vm: ApexViewModel) {
    val profile by vm.profile.collectAsState()
    val campaign by vm.campaign.collectAsState()
    val achievements by vm.achievements.collectAsState()
    val ledger by vm.xpLedger.collectAsState()
    val sessions by vm.recentSessions.collectAsState()
    val checkIns by vm.checkIns.collectAsState()

    val prof = profile ?: UserProfileEntity()
    val camp = campaign ?: CampaignStateEntity(startDateIso = LocalDate.now().toString())
    val daysInactive = RpgEngine.daysSinceLastActive(camp.lastActiveDateIso)
    val levelInfo = RpgEngine.computeLevel(camp.totalXp, camp.currentDay, camp.seasonNumber, prof.currentWeightKg, daysInactive, camp.overallStreak)
    var previewStage by remember(levelInfo.avatarStage) { mutableIntStateOf(levelInfo.avatarStage) }

    val stages = listOf(
        "1. Baseline (D1–7)",
        "2. Consistency (D8–16)",
        "3. Physical Capacity (D17–25)",
        "4. PG Nutrition Mastery (D26–34)",
        "5. Lean Strength (D35–44)",
        "6. 5K Endurance (D45–53)",
        "7. Deep Discipline (D54–60)",
        "8. Consolidation (D61–66)",
        "∞ Season 2+ (Day 67+ Forever)"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ApexColors.Obsidian).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp)
    ) {
        // 1. Character Evolution Showcase (TopCenter framed — full head & silhouette crisp!)
        item {
            RpgHudFrame(accentColor = ApexColors.Amber) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SystemTagPill("CHARACTER EVOLUTION", ApexColors.Amber)
                    Text("LVL ${levelInfo.level} · ${levelInfo.rankTitle}", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = ApexColors.Emerald)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(370.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF12100E))
                        .border(1.dp, ApexColors.Amber.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                ) {
                    Image(
                        painter = painterResource(avatarDrawableForStage(previewStage)),
                        contentDescription = "Character Stage $previewStage",
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xF00E0D0B))))
                            .padding(12.dp)
                    ) {
                        val unlocked = previewStage <= levelInfo.avatarStage
                        Column {
                            Text(
                                when (previewStage) {
                                    1 -> "Stage 1 · Starting Point (Days 1–14 · ${"%.1f".format(prof.currentWeightKg)} kg)"
                                    2 -> "Stage 2 · Rebuilding Frame (Day 15+ & LVL 5+)"
                                    3 -> "Stage 3 · Lean Athletic (Day 38+ & LVL 12+)"
                                    else -> "Stage 4 · Apex Sovereign (Day 60+ & LVL 20+)"
                                },
                                fontWeight = FontWeight.ExtraBold,
                                color = if (unlocked) ApexColors.Amber else ApexColors.TextSecondary,
                                fontSize = 14.sp
                            )
                            Text(
                                if (unlocked) "UNLOCKED · Active Form (Day ${camp.currentDay} · LVL ${levelInfo.level})"
                                else "LOCKED · Real transformation takes time (Currently Day ${camp.currentDay}, LVL ${levelInfo.level})",
                                fontSize = 11.sp,
                                color = if (unlocked) ApexColors.Emerald else ApexColors.TextMuted
                            )
                        }
                    }
                }
                ApexSegmentedBar(
                    labels = (1..4).map { s -> if (s <= levelInfo.avatarStage) "Stage $s" else "🔒 S$s" },
                    selectedIndex = previewStage - 1,
                    onSelect = { previewStage = it + 1 }
                )
                Text("Lifetime XP: ${camp.totalXp} · Level NEVER decreases · Reward: ${levelInfo.rewardUnlocked}", fontSize = 11.sp, color = ApexColors.TextSecondary)
            }
        }

        // 2. 6-Axis Hexagon Radar Chart
        item {
            RpgHudFrame(accentColor = ApexColors.Gold) {
                SystemTagPill("6-PILLAR ATTRIBUTE RADAR", ApexColors.Gold)
                HexagonRadarChart(
                    stats = listOf(
                        "STR" to camp.strStat,
                        "END" to camp.endStat,
                        "DIS" to camp.disStat,
                        "NUT" to camp.nutStat,
                        "FOC" to camp.focStat,
                        "REC" to camp.recStat
                    )
                )
            }
        }

        // 3. Full-Width 66-Day + Day 67+ Campaign Map
        item {
            RpgHudFrame(accentColor = ApexColors.Emerald) {
                SystemTagPill("66-DAY CAMPAIGN → DAY 67+ INFINITE", ApexColors.Emerald)
                val activeIdx = when {
                    camp.seasonNumber > 1 -> 8
                    camp.currentDay <= 7 -> 0
                    camp.currentDay <= 16 -> 1
                    camp.currentDay <= 25 -> 2
                    camp.currentDay <= 34 -> 3
                    camp.currentDay <= 44 -> 4
                    camp.currentDay <= 53 -> 5
                    camp.currentDay <= 60 -> 6
                    else -> 7
                }
                stages.forEachIndexed { idx, s ->
                    val color = when {
                        idx < activeIdx -> ApexColors.Emerald
                        idx == activeIdx -> ApexColors.Amber
                        else -> ApexColors.TextMuted
                    }
                    val prefix = when {
                        idx < activeIdx -> "✓ "
                        idx == activeIdx -> "▶ "
                        else -> "○ "
                    }
                    Text("$prefix$s", color = color, fontWeight = if (idx == activeIdx) FontWeight.Bold else FontWeight.Normal, fontSize = 13.sp)
                }
            }
        }

        // 4. Weekly Progress Snapshot
        item {
            val avgWeight = checkIns.mapNotNull { it.weightKg }.take(7).let { if (it.isEmpty()) null else it.average() }
            val avgSleep = checkIns.map { it.sleepHours }.take(7).let { if (it.isEmpty()) null else it.average() }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = ApexColors.CardDark),
                border = BorderStroke(1.dp, ApexColors.CardBorder),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("WEEKLY PROGRESS SNAPSHOT", style = MaterialTheme.typography.labelMedium, color = ApexColors.Gold)
                    Text("Workouts logged: ${sessions.size} · Total volume: ${sessions.sumOf { it.totalVolumeKg.toDouble() }.toInt()} kg", fontSize = 13.sp, color = ApexColors.TextPrimary)
                    Text("7-day avg weight: ${avgWeight?.let { "%.1f kg".format(it) } ?: "Log check-ins to track"}", fontSize = 13.sp, color = ApexColors.TextSecondary)
                    Text("7-day avg sleep: ${avgSleep?.let { "%.1f hrs".format(it) } ?: "Log check-ins to track"}", fontSize = 13.sp, color = ApexColors.TextSecondary)
                }
            }
        }

        item { Text("ACHIEVEMENTS (${achievements.count { it.unlocked }}/${achievements.size})", style = MaterialTheme.typography.labelMedium, color = ApexColors.Amber) }
        items(achievements, key = { it.id }) { ach ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = if (ach.unlocked) ApexColors.AmberMuted.copy(alpha = 0.35f) else ApexColors.CardDark),
                border = BorderStroke(1.dp, if (ach.unlocked) ApexColors.Amber else ApexColors.CardBorder)
            ) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (ach.unlocked) Icons.Default.EmojiEvents else Icons.Default.Lock, null, tint = if (ach.unlocked) ApexColors.Amber else ApexColors.TextMuted)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(ach.title, fontWeight = FontWeight.Bold, color = ApexColors.TextPrimary)
                        Text(ach.description, fontSize = 12.sp, color = ApexColors.TextSecondary)
                        Text("Reward: ${ach.rewardUnlock}", fontSize = 11.sp, color = ApexColors.Amber)
                    }
                }
            }
        }

        if (ledger.isNotEmpty()) {
            item { Text("RECENT XP LOG", style = MaterialTheme.typography.labelMedium, color = ApexColors.TextSecondary) }
            items(ledger.take(8)) { ev ->
                Text("+${ev.xpDelta} XP · ${ev.source} (${ev.dateIso})", fontSize = 12.sp, color = ApexColors.TextSecondary)
            }
        }
    }
}

@Composable
fun LevelUpCelebrationDialog(banner: LevelUpBanner, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ApexColors.CardDark,
        title = { Text("LEVEL ${banner.newLevel} UNLOCKED!", color = ApexColors.Amber, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Image(
                    painter = painterResource(avatarDrawableForStage(banner.avatarStage)),
                    contentDescription = "Avatar Stage ${banner.avatarStage}",
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.size(150.dp).clip(RoundedCornerShape(14.dp)).border(2.dp, ApexColors.Amber, RoundedCornerShape(14.dp))
                )
                Text("Rank: ${banner.rankTitle}", fontWeight = FontWeight.Bold, color = ApexColors.TextPrimary)
                Text("Earned from: ${banner.reason}", color = ApexColors.TextSecondary, fontSize = 12.sp)
                Surface(color = ApexColors.EmeraldMuted, shape = RoundedCornerShape(10.dp)) {
                    Text("Reward: ${banner.rewardUnlocked}", modifier = Modifier.padding(10.dp), color = ApexColors.Emerald, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss, colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)) {
                Text("Claim & Continue", color = ApexColors.Obsidian, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun StreakLitCelebrationDialog(banner: StreakLitBanner, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ApexColors.CardDark,
        title = {
            Text(
                "🔥 ${banner.streakDays}-DAY STREAK IGNITED!",
                color = ApexColors.Amber,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = ApexColors.AmberMuted,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ApexColors.Amber)
                ) {
                    Text(
                        "✦ ${banner.tierLabel.uppercase()} · ${banner.multiplier}x XP ACTIVE TODAY",
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ApexColors.Amber
                    )
                }
                if (banner.freezeUsedYesterday) {
                    Text(
                        "🛡 Your banked Streak Shield protected yesterday so your streak stayed alive!",
                        fontSize = 12.sp,
                        color = ApexColors.Gold,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (banner.freezeJustEarned) {
                    Text(
                        "🎉 7-Day Milestone Bonus: +1 Streak Shield earned (${banner.freezesAvailable}/2 banked)!",
                        fontSize = 12.sp,
                        color = ApexColors.Emerald,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    "Today's evening rescue notifications are automatically silenced. Keep stacking wins — Lifetime Level never drops!",
                    fontSize = 12.sp,
                    color = ApexColors.TextSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
            ) {
                Text("Keep Going 🔥", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold)
            }
        }
    )
}
