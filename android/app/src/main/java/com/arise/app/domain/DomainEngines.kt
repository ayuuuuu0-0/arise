package com.arise.app.domain

import com.arise.app.data.db.*
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 1. RPG & 66-Day -> Day 67+ Campaign Engine
 */
object RpgEngine {
    data class LevelInfo(
        val level: Int,
        val currentLevelXp: Int,
        val xpNeededForNext: Int,
        val rankTitle: String,
        val rewardUnlocked: String,
        val avatarStage: Int, // 1..4 (strictly gated by BOTH real Campaign Days AND Level, and decays if inactive!)
        val avatarStageLabel: String,
        val nextEvolutionLevel: Int?,
        val nextEvolutionDay: Int?,
        val nextEvolutionText: String,
        val peakAvatarStage: Int = avatarStage,
        val isRegressed: Boolean = false,
        val regressionWarning: String? = null
    )

    private val rankTitles = listOf(
        "E-Rank Initiate", "E-Rank Challenger", "D-Rank Striker", "D-Rank Vanguard",
        "C-Rank Ironclad", "C-Rank Sentinel", "B-Rank Ascendant", "B-Rank Catalyst",
        "A-Rank Sovereign", "A-Rank Warlord", "S-Rank Apex", "S-Rank Shadow",
        "National Rank · Titan", "Monarch of Discipline"
    )

    private val levelRewards = listOf(
        "Baseline Profile & 66-Day Campaign Unlocked",
        "Title: 'Consistent Starter' + Minimum Viable Day Mode",
        "Stage 2 Level Requirement Met (Evolves @ Day 15!)",
        "Title: 'PG Macro Tactician' + Veg-Day Protein Mastery",
        "Stage 3 Level Requirement Met (Evolves @ Day 38!)",
        "Badge: 'Iron Discipline' + Deep Weekly Analytics",
        "Stage 4 Level Requirement Met (Evolves @ Day 66!)",
        "Title: 'Resilient Runner' + Deload Intelligence",
        "Title: 'Peak Operator' + High-Volume Strength Mode",
        "Title: 'A-Rank Vanguard' + Season 2 Mastery Crest",
        "Title: 'S-Rank Apex' + Elite Year-Round Progression",
        "Title: 'Shadow Monarch' + Infinite Mastery Prestige"
    )

    /**
     * Exact calendar days elapsed since the user last logged any activity.
     */
    fun daysSinceLastActive(lastActiveDateIso: String?, today: LocalDate = LocalDate.now()): Int {
        if (lastActiveDateIso.isNullOrBlank()) return 0
        val last = runCatching { LocalDate.parse(lastActiveDateIso) }.getOrNull() ?: return 0
        return ChronoUnit.DAYS.between(last, today).toInt().coerceAtLeast(0)
    }

    /**
     * Gradual, realistic body transformation + "Use It or Lose It" detraining regression:
     * - Earned Peak Stage requires BOTH real Campaign Days AND Level:
     *   Stage 1 (Days 1–14) | Stage 2 (Day 15+ & LVL 3+) | Stage 3 (Day 38+ & LVL 5+) | Stage 4 (Day 66+ & LVL 7+)
     * - Detraining / Regain Decay (if you get fit then drop off):
     *   * 0–4 inactive days: maintained (normal rest/travel)
     *   * 5–9 inactive days: Detraining Warning (no stage drop yet)
     *   * 10–19 inactive days: -1 Avatar Stage (softening)
     *   * 20–29 inactive days: -2 Avatar Stages (noticeable regain)
     *   * 30+ inactive days: back to Stage 1 (Starting Frame — you got fat again!)
     * - Weight-rebound check: if at Stage 3/4 and logged weight rebounds >= 76.0 kg without an active 5d+ streak, -1 Stage.
     * - Lifetime Level & Total XP NEVER decrease — only current physique form regresses until you train again!
     */
    fun avatarStageForProgress(
        level: Int,
        campaignDay: Int = 1,
        seasonNumber: Int = 1,
        currentWeightKg: Float = 76.7f,
        daysInactive: Int = 0,
        currentStreak: Int = 0
    ): AvatarStageInfo {
        val totalDays = ((seasonNumber - 1).coerceAtLeast(0) * 66) + campaignDay.coerceAtLeast(1)
        val wtStr = "%.1f kg".format(currentWeightKg)
        val peakStage = when {
            totalDays >= 66 && level >= 7 -> 4
            totalDays >= 38 && level >= 5 -> 3
            totalDays >= 15 && level >= 3 -> 2
            else -> 1
        }

        val inactivityDrop = when {
            peakStage <= 1 -> 0
            daysInactive >= 30 -> 3
            daysInactive >= 20 -> 2
            daysInactive >= 10 -> 1
            else -> 0
        }
        val weightReboundDrop = if (peakStage >= 3 && currentWeightKg >= 76.0f && currentStreak < 5) 1 else 0
        val effectiveStage = (peakStage - maxOf(inactivityDrop, weightReboundDrop)).coerceIn(1, 4)
        val isRegressed = effectiveStage < peakStage

        val warning = when {
            inactivityDrop >= 3 -> "REGRESSED TO STAGE 1 (${daysInactive}d inactive) · Log a workout to rebuild!"
            inactivityDrop > 0 -> "PHYSIQUE REGRESSED (-$inactivityDrop stage · ${daysInactive}d inactive) · Train to restore Stage $peakStage"
            weightReboundDrop > 0 -> "WEIGHT REBOUND ($wtStr) · Regressed to Stage $effectiveStage until 5d streak or cut"
            peakStage > 1 && daysInactive in 5..9 -> "DETRAINING WARNING (${daysInactive}d inactive) · Log today before losing form!"
            else -> null
        }

        val label = when (effectiveStage) {
            4 -> "Stage 4 · Apex Sovereign"
            3 -> if (isRegressed) "Stage 3 · Softened (was Stage $peakStage)" else "Stage 3 · Lean Athletic"
            2 -> if (isRegressed) "Stage 2 · Detraining (was Stage $peakStage)" else "Stage 2 · Rebuilding Frame"
            else -> if (isRegressed) "Stage 1 · Regained ($wtStr · was Stage $peakStage)" else "Stage 1 · Starting Frame ($wtStr)"
        }
        val (nextLvl, nextDay, nextText) = when (effectiveStage) {
            4 -> Triple(null, null, "MAX FORM")
            3 -> Triple(7, 66, if (isRegressed) "Train to restore Stage $peakStage" else "Day 66 & LVL 7")
            2 -> Triple(5, 38, if (isRegressed) "Train to restore Stage $peakStage" else "Day 38 & LVL 5")
            else -> Triple(3, 15, if (isRegressed) "Train to restore Stage $peakStage" else "Day 15 & LVL 3")
        }
        return AvatarStageInfo(effectiveStage, label, nextLvl, nextDay, nextText, peakStage, isRegressed, warning)
    }

    data class AvatarStageInfo(
        val stage: Int,
        val label: String,
        val nextLevel: Int?,
        val nextDay: Int?,
        val nextText: String,
        val peakStage: Int = stage,
        val isRegressed: Boolean = false,
        val regressionWarning: String? = null
    )

    fun computeLevel(
        totalXp: Int,
        campaignDay: Int = 1,
        seasonNumber: Int = 1,
        currentWeightKg: Float = 76.7f,
        daysInactive: Int = 0,
        currentStreak: Int = 0
    ): LevelInfo {
        var lvl = 1
        var remaining = totalXp.coerceAtLeast(0)
        while (true) {
            val needed = xpForLevel(lvl)
            if (remaining >= needed) {
                remaining -= needed
                lvl++
            } else {
                val rank = rankTitles[((lvl - 1) / 2).coerceAtMost(rankTitles.lastIndex)]
                val reward = levelRewards[(lvl - 1).coerceAtMost(levelRewards.lastIndex)]
                val evo = avatarStageForProgress(lvl, campaignDay, seasonNumber, currentWeightKg, daysInactive, currentStreak)
                return LevelInfo(
                    lvl, remaining, needed, rank, reward,
                    evo.stage, evo.label, evo.nextLevel, evo.nextDay, evo.nextText,
                    evo.peakStage, evo.isRegressed, evo.regressionWarning
                )
            }
        }
    }

    /**
     * Long-term RPG XP curve (with tight ~55–95 XP/day economy):
     * L1→2: 180 XP (~3 days) | L3: ~10 days | L5: ~35 days | L7: ~Day 66+ | L10: ~6 months | L15+: 1.5+ years!
     */
    fun xpForLevel(level: Int): Int = (180.0 * level.toDouble().pow(1.32)).roundToInt()

    fun campaignStageForDay(day: Int, season: Int): Pair<String, String> {
        if (season > 1 || day > 66) {
            return "Season ${if (day > 66) season + 1 else season} · Infinite Mastery" to
                "Day 67+: Sustain lean physique, hit strength PRs, and lock lifetime discipline."
        }
        return when (day) {
            in 1..7 -> "Stage 1 · Establishing Baseline" to "Confirm gym/PG rhythm, gentle protein ramp, zero overwhelm."
            in 8..16 -> "Stage 2 · Rebuilding Consistency" to "Show up 3x/wk, walk/run gently, protect phone-free sleep."
            in 17..25 -> "Stage 3 · Building Physical Capacity" to "Add controlled reps/load, strengthen calves & lower legs."
            in 26..34 -> "Stage 4 · Dialing PG Nutrition" to "Master Tue/Sat veg protein and office-day lunch pairing."
            in 35..44 -> "Stage 5 · Developing Lean Strength" to "Consistent double-progression across compound lifts."
            in 45..53 -> "Stage 6 · Rebuilding 5K Endurance" to "Gradual pain-free running volume & aerobic base."
            in 54..60 -> "Stage 7 · Unshakeable Discipline" to "High-risk weekend & alone-time mastery."
            else -> "Stage 8 · Consolidation → Season 2" to "Lock in permanent identity and transition into Day 67+."
        }
    }

    fun calculateCampaignDay(startDateIso: String, today: LocalDate = LocalDate.now()): Pair<Int, Int> {
        val start = runCatching { LocalDate.parse(startDateIso) }.getOrDefault(today)
        val elapsed = ChronoUnit.DAYS.between(start, today).toInt().coerceAtLeast(0) + 1
        return if (elapsed <= 66) 1 to elapsed
        else (((elapsed - 1) / 66) + 1) to (((elapsed - 1) % 66) + 1)
    }

    data class StreakTier(
        val label: String,
        val multiplier: Float,
        val daysToNextFreeze: Int
    )

    fun streakTier(streakDays: Int): StreakTier {
        val (label, mult) = when {
            streakDays >= 66 -> "Apex Sovereign" to 1.35f
            streakDays >= 30 -> "Unbreakable" to 1.25f
            streakDays >= 14 -> "Locked In" to 1.15f
            streakDays >= 7 -> "Iron Week" to 1.10f
            streakDays >= 3 -> "Ignited" to 1.05f
            else -> "Spark" to 1.0f
        }
        val rem = 7 - (streakDays % 7)
        return StreakTier(label, mult, if (rem == 0) 7 else rem)
    }

    data class WeekDayFlame(
        val dateIso: String,
        val shortLabel: String, // M T W T F S S
        val status: String, // LIT | FROZEN | TODAY_UNLIT | MISSED | FUTURE
        val isToday: Boolean
    )

    fun buildCurrentWeekFlameStrip(
        streakDays: List<StreakDayEntity>,
        today: LocalDate = LocalDate.now()
    ): List<WeekDayFlame> {
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        val map = streakDays.associateBy { it.dateIso }
        val labels = listOf("M", "T", "W", "T", "F", "S", "S")
        return (0..6).map { offset ->
            val d = monday.plusDays(offset.toLong())
            val iso = d.toString()
            val rec = map[iso]
            val status = when {
                rec != null -> rec.status
                d.isEqual(today) -> "TODAY_UNLIT"
                d.isAfter(today) -> "FUTURE"
                else -> "MISSED"
            }
            WeekDayFlame(iso, labels[offset], status, d.isEqual(today))
        }
    }
}

/**
 * 2. Progressive Overload & Gradual Running Engine
 */
object WorkoutEngine {
    data class NextTarget(
        val suggestedWeightKg: Float,
        val suggestedReps: Int,
        val rationale: String,
        val deloadSuggested: Boolean = false
    )

    fun suggestNextTarget(
        exercise: ExerciseEntity,
        recentSets: List<WorkoutSetEntity>,
        recentCalfSoreness: Int
    ): NextTarget {
        if (recentSets.isEmpty()) {
            val startWeight = if (exercise.equipment == "bodyweight") 0f else 10f
            return NextTarget(startWeight, exercise.repRangeMin, "Re-entry baseline: focus on clean form and RPE 7–8.")
        }
        val latestDate = recentSets.first().dateIso
        val lastSessionSets = recentSets.filter { it.dateIso == latestDate }
        val avgWeight = lastSessionSets.map { it.weightKg }.average().toFloat()
        val minReps = lastSessionSets.minOf { it.reps }
        val avgRpe = lastSessionSets.map { it.rpe }.average().toFloat()

        if (exercise.isCalfOrLowerLeg && recentCalfSoreness >= 6) {
            return NextTarget(
                (avgWeight * 0.85f).coerceAtLeast(0f),
                exercise.repRangeMin,
                "Calf soreness ($recentCalfSoreness/10) elevated — reduce load 15% and keep tempo slow.",
                deloadSuggested = true
            )
        }
        if (avgRpe >= 9.5f) {
            return NextTarget(
                (avgWeight * 0.9f).coerceAtLeast(0f),
                exercise.repRangeMin,
                "Last session RPE very high (${"%.1f".format(avgRpe)}) — take a controlled lighter session.",
                deloadSuggested = true
            )
        }
        if (minReps >= exercise.repRangeMax && avgRpe <= 8.5f) {
            val inc = if (exercise.equipment == "bodyweight") 0f else if (exercise.primaryMuscle in listOf("Legs", "Hamstrings")) 2.5f else 2.0f
            val nextReps = if (inc > 0f) exercise.repRangeMin else exercise.repRangeMax + 2
            return NextTarget(
                avgWeight + inc,
                nextReps,
                "Hit top of rep range ($minReps reps @ RPE ${"%.1f".format(avgRpe)}) — earn +${if (inc > 0f) "${inc}kg" else "2 reps"}."
            )
        }
        return NextTarget(avgWeight, (minReps + 1).coerceAtMost(exercise.repRangeMax), "Keep load steady (${avgWeight}kg) and aim for +1 clean rep per set.")
    }

    fun estimateCyclingKcal(durationMin: Int, intensity: String, weightKg: Float = 76.7f): Int {
        val met = when (intensity.lowercase()) {
            "easy" -> 5.5f
            "hard" -> 10.0f
            else -> 7.5f // medium
        }
        return (met * weightKg.coerceIn(40f, 150f) * (durationMin.coerceAtLeast(1) / 60f)).roundToInt()
    }

    /**
     * Converts estimated cycling calories to equivalent running km (~1.0 kcal/kg/km)
     * so users can compare cycling without tracking exact distance!
     */
    fun cyclingToEquivalentRunKm(durationMin: Int, intensity: String, weightKg: Float = 76.7f): Float {
        val kcal = estimateCyclingKcal(durationMin, intensity, weightKg)
        val eq = kcal / weightKg.coerceIn(40f, 150f)
        return (eq * 10f).roundToInt() / 10f
    }

    fun recommendRunSession(recentRuns: List<RunSessionEntity>): String {
        val lastRun = recentRuns.firstOrNull { it.sessionType != "cycling" && it.distanceKm > 0.1f }
            ?: return "Cardio Re-entry: 15–20m Medium Cycling (no distance needed!) or 20m Brisk Walk + 4×(1m jog / 2m walk). Stop if calves > 4/10."
        if (lastRun.calfDiscomfort >= 7) {
            return "Safety Pause: Last calf discomfort was ${lastRun.calfDiscomfort}/10. Switch to low-impact Cycling or walking and consider a physio check if pain persists."
        }
        if (lastRun.calfDiscomfort >= 4) {
            return "Hold Volume: Keep easy 2.0–2.5 km run/walk or 20m Medium Cycling today. Add slow calf raises on Thu."
        }
        val nextDist = (lastRun.distanceKm + 0.5f).coerceAtMost(5.0f)
        return "Gradual Build: Aim for ${"%.1f".format(nextDist)} km easy run OR 20–25m Medium Cycling (RPE 6/10)."
    }
}

/**
 * 3. Exact Daily Indian PG Diet Plan + Interactive Checklist Engine
 */
object NutritionEngine {
    data class DietPlanSlot(
        val slotId: String,
        val timeLabel: String,
        val mealSlot: String, // breakfast | lunch | snack | dinner
        val title: String,
        val exactItems: String,
        val portionTip: String,
        val kcal: Int,
        val proteinG: Int,
        val carbsG: Int,
        val fatG: Int,
        val approxExtraCostInr: Int,
        val isChecked: Boolean = false,
        val pgActionBadge: String = "LEAN PLAN" // USE PG | TRIM PG | SKIP PG · SWAP | OFFICE | LEAN PLAN
    )

    data class DailyNutritionPlan(
        val dayLabel: String,
        val isVegDay: Boolean,
        val isOfficeDay: Boolean,
        val pgBreakfast: String,
        val pgDinner: String,
        val officeLunchNote: String,
        val consumedKcal: Int,
        val consumedProteinG: Int,
        val targetKcal: Int,
        val targetProteinG: Int,
        val remainingProteinG: Int,
        val remainingKcal: Int,
        val exactChecklist: List<DietPlanSlot>,
        val plannedTotalKcal: Int,
        val plannedTotalProteinG: Int,
        val smartRecommendations: List<FoodItemEntity>,
        val guidanceSummary: String
    )

    fun buildDailyPlan(
        profile: UserProfileEntity,
        pgDay: PgMenuDayEntity,
        allFoods: List<FoodItemEntity>,
        todayMeals: List<MealLogEntity>,
        dayOfWeek: Int = LocalDate.now().dayOfWeek.value
    ): DailyNutritionPlan {
        val vegDays = profile.vegDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        val officeDays = profile.officeDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
        val isVeg = dayOfWeek in vegDays
        val isOffice = dayOfWeek in officeDays
        val checkedSlotIds = todayMeals.mapNotNull { it.dietPlanSlotId }.toSet()

        val slots = buildExactSlots(profile, pgDay, isVeg, isOffice, checkedSlotIds)

        val consumedKcal = todayMeals.sumOf { it.kcal }
        val consumedProtein = todayMeals.sumOf { it.proteinG }
        val remProtein = (profile.gradualProteinTargetG - consumedProtein).coerceAtLeast(0)
        val remKcal = (profile.dailyCalorieTarget - consumedKcal).coerceAtLeast(0)

        val candidates = allFoods.filter { item ->
            item.category == "protein_addon" &&
                (!isVeg || item.isVegetarian) &&
                (profile.hasWheyProtein || item.id != "whey_1_scoop")
        }.sortedByDescending { it.proteinG.toFloat() / (it.approxCostInr.coerceAtLeast(10)) }

        val hasOutside = todayMeals.any { it.isOutsideFood }
        val guidance = buildString {
            if (isVeg) append("Strict Veg Day (${pgDay.dayLabel}): Zero eggs/chicken — using curd, soya chunks (≤40g dry), paneer/tofu & dals. ")
            else append("Non-Veg Allowed (${pgDay.dayLabel}): Boiled eggs & grilled chicken give the cleanest protein-per-rupee. ")
            if (hasOutside) {
                append("Outside meal logged — day is NOT ruined! Do not starve or add punishment cardio; simply follow your next checklist meal.")
            } else if (remProtein > 0) {
                append("Check off each meal below (~${remProtein}g protein left; estimates ±15%).")
            } else {
                append("Daily protein target achieved! Stay hydrated and protect sleep.")
            }
        }

        return DailyNutritionPlan(
            dayLabel = pgDay.dayLabel,
            isVegDay = isVeg,
            isOfficeDay = isOffice,
            pgBreakfast = "${pgDay.breakfastName} (~${pgDay.breakfastKcal} kcal, ~${pgDay.breakfastProteinG}g P)",
            pgDinner = "${pgDay.dinnerName} (~${pgDay.dinnerKcal} kcal, ~${pgDay.dinnerProteinG}g P)",
            officeLunchNote = if (isOffice) "Office Lunch (~${profile.officeLunchTime}): Salad + Curd" else "WFH Day Lunch",
            consumedKcal = consumedKcal,
            consumedProteinG = consumedProtein,
            targetKcal = profile.dailyCalorieTarget,
            targetProteinG = profile.gradualProteinTargetG,
            remainingProteinG = remProtein,
            remainingKcal = remKcal,
            exactChecklist = slots,
            plannedTotalKcal = slots.sumOf { it.kcal },
            plannedTotalProteinG = slots.sumOf { it.proteinG },
            smartRecommendations = candidates.take(4),
            guidanceSummary = guidance
        )
    }

    private fun buildExactSlots(
        profile: UserProfileEntity,
        pgDay: PgMenuDayEntity,
        isVeg: Boolean,
        isOffice: Boolean,
        checked: Set<String>
    ): List<DietPlanSlot> {
        val list = mutableListOf<DietPlanSlot>()

        // Slot 1: Wake Hydration
        list.add(
            DietPlanSlot(
                slotId = "slot_wake",
                timeLabel = "07:00 AM",
                mealSlot = "snack",
                title = "Wake Hydration & Pre-Session",
                exactItems = "500 ml water + pinch of salt (optional black coffee before training)",
                portionTip = "Zero calories — suppresses morning hunger & kickstarts digestion.",
                kcal = 5, proteinG = 0, carbsG = 1, fatG = 0, approxExtraCostInr = 0,
                isChecked = "slot_wake" in checked,
                pgActionBadge = "ZERO KCAL"
            )
        )

        // Slot 2: Smart Calorie-Deficit Breakfast — KEEP ONLY useful PG breakfasts, TRIM oil/carbs, SKIP fried/oil-bombs!
        val bfSlot = when (pgDay.dayOfWeek) {
            // Mon: Idli (low fat, fermented) -> TRIM to 2 plain idlis + sambar (skip coconut chutney) + eggs
            1 -> DietPlanSlot(
                slotId = "slot_breakfast",
                timeLabel = "09:00 AM",
                mealSlot = "breakfast",
                title = "PG Idli (Trimmed) + Eggs",
                exactItems = if (profile.hasWheyProtein) "2 Plain Idlis + Sambar (no chutney) + 1 scoop Whey"
                else "2 Plain Idlis + Sambar (skip coconut chutney) + 3 Whole Boiled Eggs + 2 Egg Whites",
                portionTip = "Keep 2 idlis for workout carbs & skip calorie-dense chutney. Hits ~32g protein!",
                kcal = if (profile.hasWheyProtein) 310 else 440,
                proteinG = if (profile.hasWheyProtein) 30 else 32,
                carbsG = 42, fatG = 15, approxExtraCostInr = if (profile.hasWheyProtein) 70 else 36,
                isChecked = "slot_breakfast" in checked,
                pgActionBadge = "TRIM PG"
            )
            // Tue (VEG): Aloo Puri -> SKIP PG BREAKFAST! Fried puri + potato blows deficit with ~9g protein
            2 -> DietPlanSlot(
                slotId = "slot_breakfast",
                timeLabel = "09:00 AM",
                mealSlot = "breakfast",
                title = "Skip PG Aloo Puri → Lean Veg Bowl",
                exactItems = "SKIP Aloo Puri · Eat 200g Plain Curd + 100g Sautéed Tofu/Low-Fat Paneer + Cucumber",
                portionTip = "Aloo Puri is deep-fried (~520 kcal, only 9g P). Skipping it saves ~240 kcal & doubles protein!",
                kcal = 295, proteinG = 28, carbsG = 16, fatG = 13, approxExtraCostInr = 55,
                isChecked = "slot_breakfast" in checked,
                pgActionBadge = "SKIP PG · SWAP"
            )
            // Wed: Dosa -> TRIM to 1 plain dosa (no potato masala/chutney) + eggs
            3 -> DietPlanSlot(
                slotId = "slot_breakfast",
                timeLabel = "09:00 AM",
                mealSlot = "breakfast",
                title = "1 Plain PG Dosa + Eggs",
                exactItems = if (profile.hasWheyProtein) "1 Plain Dosa (no potato masala) + Sambar + 1 scoop Whey"
                else "1 Plain Dosa (leave out masala/chutney) + Sambar + 3 Whole Boiled Eggs + 2 Egg Whites",
                portionTip = "Leave out oily potato stuffing & 2nd dosa — saves ~220 kcal while staying full.",
                kcal = if (profile.hasWheyProtein) 320 else 445,
                proteinG = if (profile.hasWheyProtein) 30 else 31,
                carbsG = 38, fatG = 17, approxExtraCostInr = if (profile.hasWheyProtein) 70 else 36,
                isChecked = "slot_breakfast" in checked,
                pgActionBadge = "TRIM PG"
            )
            // Thu: Paratha -> TRIM to 1 dry paratha (leave 2nd & butter) + eggs
            4 -> DietPlanSlot(
                slotId = "slot_breakfast",
                timeLabel = "09:00 AM",
                mealSlot = "breakfast",
                title = "1 PG Paratha (Max) + Eggs",
                exactItems = if (profile.hasWheyProtein) "1 Paratha (no butter) + Curd + 1 scoop Whey"
                else "1 Paratha (skip 2nd & butter) + 2 Whole Boiled Eggs + 3 Egg Whites",
                portionTip = "PG parathas are oil-heavy (~240 kcal each). Cap at 1 + eggs to protect your deficit.",
                kcal = if (profile.hasWheyProtein) 360 else 425,
                proteinG = if (profile.hasWheyProtein) 31 else 30,
                carbsG = 34, fatG = 18, approxExtraCostInr = if (profile.hasWheyProtein) 70 else 36,
                isChecked = "slot_breakfast" in checked,
                pgActionBadge = "TRIM PG"
            )
            // Fri: Besan Cheela -> BEST PG BREAKFAST! USE IT + eggs!
            5 -> DietPlanSlot(
                slotId = "slot_breakfast",
                timeLabel = "09:00 AM",
                mealSlot = "breakfast",
                title = "PG Besan Cheela + Eggs",
                exactItems = if (profile.hasWheyProtein) "2 Besan Cheelas + 1 scoop Whey"
                else "2 Besan Cheelas + 2 Whole Boiled Eggs + 2 Egg Whites",
                portionTip = "Best PG breakfast of the week — chickpea flour adds 16g protein + fiber naturally!",
                kcal = if (profile.hasWheyProtein) 460 else 510,
                proteinG = if (profile.hasWheyProtein) 40 else 35,
                carbsG = 46, fatG = 19, approxExtraCostInr = if (profile.hasWheyProtein) 70 else 30,
                isChecked = "slot_breakfast" in checked,
                pgActionBadge = "USE PG"
            )
            // Sat (VEG): Aloo Sabji + Roti -> SKIP oily Aloo Sabji, keep 1–2 dry rotis + lean veg protein
            6 -> DietPlanSlot(
                slotId = "slot_breakfast",
                timeLabel = "09:00 AM",
                mealSlot = "breakfast",
                title = "1 PG Roti (Skip Aloo) + Tofu/Curd",
                exactItems = "1–2 Dry PG Rotis (SKIP oily Aloo Sabji) + 120g Sautéed Tofu/Paneer + 200g Curd",
                portionTip = "Keep the dry roti, leave out the oily potato sabzi — clean veg macros.",
                kcal = 435, proteinG = 31, carbsG = 42, fatG = 15, approxExtraCostInr = 55,
                isChecked = "slot_breakfast" in checked,
                pgActionBadge = "TRIM PG"
            )
            // Sun: Pulihora Rice -> SKIP PG BREAKFAST! Oil + tamarind rice has ~8g protein
            else -> DietPlanSlot(
                slotId = "slot_breakfast",
                timeLabel = "09:00 AM",
                mealSlot = "breakfast",
                title = "Skip PG Pulihora → High-Protein Eggs",
                exactItems = "SKIP Pulihora Rice · Eat 3 Whole Boiled Eggs + 3 Egg Whites + Cucumber/1 Fruit",
                portionTip = "Pulihora is ~430 kcal of oil & white rice with only 8g P. Skip it to save calories for Sunday Chicken Dinner!",
                kcal = 330, proteinG = 30, carbsG = 18, fatG = 15, approxExtraCostInr = 42,
                isChecked = "slot_breakfast" in checked,
                pgActionBadge = "SKIP PG · SWAP"
            )
        }
        list.add(bfSlot)

        // Slot 3: Office Lunch vs WFH Lunch (Calorie-Deficit Lean Protein Anchor)
        val lunchSlot = if (isOffice) {
            if (!isVeg) {
                DietPlanSlot(
                    slotId = "slot_lunch",
                    timeLabel = profile.officeLunchTime,
                    mealSlot = "lunch",
                    title = "Office Salad + Curd + Lean Chicken",
                    exactItems = "Office Salad + 200g Curd + 150g Boiled/Grilled Chicken Breast (or 4 Egg Whites + 2 Whole Eggs)",
                    portionTip = "Eat salad + curd first for gut comfort; ~52g protein for ~455 kcal!",
                    kcal = 455, proteinG = 52, carbsG = 20, fatG = 14, approxExtraCostInr = 75,
                    isChecked = "slot_lunch" in checked,
                    pgActionBadge = "OFFICE"
                )
            } else {
                DietPlanSlot(
                    slotId = "slot_lunch",
                    timeLabel = profile.officeLunchTime,
                    mealSlot = "lunch",
                    title = "Office Salad + Curd + Soya Chunks",
                    exactItems = "Office Salad + 250g Curd + 40g Dry Boiled Soya Chunks (well-squeezed & lightly spiced)",
                    portionTip = "Keep soya ≤40g dry/day for easy digestion; ultra-lean veg deficit lunch.",
                    kcal = 360, proteinG = 32, carbsG = 34, fatG = 9, approxExtraCostInr = 15,
                    isChecked = "slot_lunch" in checked,
                    pgActionBadge = "OFFICE"
                )
            }
        } else {
            if (!isVeg) {
                DietPlanSlot(
                    slotId = "slot_lunch",
                    timeLabel = "01:30 PM",
                    mealSlot = "lunch",
                    title = "WFH Lean Protein Lunch",
                    exactItems = "150g Boiled/Pan-Seared Chicken Breast (or 2 Whole + 4 Egg Whites Bhurji) + Cucumber Salad + 200g Curd",
                    portionTip = "High protein, low oil — drives steady fat loss without hunger.",
                    kcal = 430, proteinG = 50, carbsG = 14, fatG = 14, approxExtraCostInr = 75,
                    isChecked = "slot_lunch" in checked,
                    pgActionBadge = "LEAN PLAN"
                )
            } else {
                DietPlanSlot(
                    slotId = "slot_lunch",
                    timeLabel = "01:30 PM",
                    mealSlot = "lunch",
                    title = "WFH Veg Protein Lunch",
                    exactItems = "40g Dry Boiled Soya Chunks + 100g Tofu/Low-Fat Paneer + 200g Curd + Cucumber Salad",
                    portionTip = "Well-soaked soya + probiotic curd keeps gut light on Tue/Sat.",
                    kcal = 435, proteinG = 45, carbsG = 22, fatG = 14, approxExtraCostInr = 55,
                    isChecked = "slot_lunch" in checked,
                    pgActionBadge = "LEAN PLAN"
                )
            }
        }
        list.add(lunchSlot)

        // Slot 4: Evening Snack (Kills late-evening hunger without breaking deficit)
        list.add(
            DietPlanSlot(
                slotId = "slot_evening",
                timeLabel = "05:30 PM",
                mealSlot = "snack",
                title = "Evening Anti-Craving Fuel",
                exactItems = if (!isVeg) "30g Roasted Chana + 3 Boiled Egg Whites (or Black Coffee + 1 Banana pre-gym)"
                else "35g Roasted Chana + 1 Bowl Lightly Steamed Sprouted Moong",
                portionTip = "Lean ~160–190 kcal snack prevents unstructured evening/late-night eating.",
                kcal = 175, proteinG = 17, carbsG = 22, fatG = 2, approxExtraCostInr = 20,
                isChecked = "slot_evening" in checked,
                pgActionBadge = "LEAN PLAN"
            )
        )

        // Slot 5: Smart Calorie-Deficit PG Dinner — KEEP Dal/Tori/Rajma/Moong/Chole/Chicken, SKIP oily potatoes & Saturday Yellow Rice!
        val dinnerSlot = when (pgDay.dayOfWeek) {
            1 -> DietPlanSlot(
                slotId = "slot_dinner",
                timeLabel = "08:30 PM",
                mealSlot = "dinner",
                title = "PG Dal (Skip Aloo) + 2 Rotis",
                exactItems = "2 Bowls PG Dal (leave out oily Aloo pieces) + 2 Dry Rotis + 150g Curd",
                portionTip = "Dal + curd is great; skipping oily aloo saves ~140 kcal and keeps you in deficit.",
                kcal = 445, proteinG = 20, carbsG = 62, fatG = 11, approxExtraCostInr = 15,
                isChecked = "slot_dinner" in checked,
                pgActionBadge = "TRIM PG"
            )
            2 -> DietPlanSlot(
                slotId = "slot_dinner",
                timeLabel = "08:30 PM",
                mealSlot = "dinner",
                title = "PG Dal & Tori + Extra Veg Protein",
                exactItems = "1.5 Bowls PG Dal + Generous Tori Sabji + 1 Roti + 40g Boiled Soya Chunks (or 100g Tofu)",
                portionTip = "Tori (ridge gourd) is awesome low-cal volume! Pair with soya/tofu to finish Tue veg protein.",
                kcal = 470, proteinG = 35, carbsG = 52, fatG = 11, approxExtraCostInr = 15,
                isChecked = "slot_dinner" in checked,
                pgActionBadge = "USE PG"
            )
            3 -> DietPlanSlot(
                slotId = "slot_dinner",
                timeLabel = "08:30 PM",
                mealSlot = "dinner",
                title = "PG Rajma (Portion-Controlled)",
                exactItems = "1.5 Bowls PG Rajma (drain top oil) + 1 Roti OR 1 Small Bowl Rice (not both!)",
                portionTip = "Great fiber + legume protein — just never combine rice AND roti at dinner.",
                kcal = 430, proteinG = 18, carbsG = 64, fatG = 9, approxExtraCostInr = 0,
                isChecked = "slot_dinner" in checked,
                pgActionBadge = "USE PG"
            )
            4 -> DietPlanSlot(
                slotId = "slot_dinner",
                timeLabel = "08:30 PM",
                mealSlot = "dinner",
                title = "PG Whole Moong Dal + 2 Rotis",
                exactItems = "2 Bowls PG Whole Moong Dal + 2 Dry Rotis (skip rice)",
                portionTip = "Gold-tier PG dinner: high protein (~20g), slow carbs, easy digestion.",
                kcal = 440, proteinG = 21, carbsG = 66, fatG = 8, approxExtraCostInr = 0,
                isChecked = "slot_dinner" in checked,
                pgActionBadge = "USE PG"
            )
            5 -> DietPlanSlot(
                slotId = "slot_dinner",
                timeLabel = "08:30 PM",
                mealSlot = "dinner",
                title = "PG Chole (Drain Oil) + 1–2 Rotis",
                exactItems = "1.5 Bowls PG Chole (drain top oil) + 1–2 Dry Rotis + Salad",
                portionTip = "Solid plant protein & fiber — skimming gravy oil saves ~100 hidden calories.",
                kcal = 450, proteinG = 18, carbsG = 64, fatG = 11, approxExtraCostInr = 0,
                isChecked = "slot_dinner" in checked,
                pgActionBadge = "USE PG"
            )
            6 -> DietPlanSlot(
                slotId = "slot_dinner",
                timeLabel = "08:30 PM",
                mealSlot = "dinner",
                title = "Skip PG Yellow Rice → Lean Veg Dinner",
                exactItems = "SKIP Yellow Rice · Eat 40g Boiled Soya Chunks + 100g Tofu/Paneer + 200g Curd + Cucumber Salad",
                portionTip = "Yellow rice is ~470 kcal pure carbs with only 11g protein. Swapping keeps Sat in deficit & hits 115g+ P!",
                kcal = 410, proteinG = 44, carbsG = 24, fatG = 13, approxExtraCostInr = 55,
                isChecked = "slot_dinner" in checked,
                pgActionBadge = "SKIP PG · SWAP"
            )
            else -> DietPlanSlot(
                slotId = "slot_dinner",
                timeLabel = "08:30 PM",
                mealSlot = "dinner",
                title = "PG Chicken Curry (Meat First) + 2 Rotis",
                exactItems = "PG Chicken Curry (scoop lean chicken pieces, leave oily gravy) + 2 Rotis (skip rice)",
                portionTip = "Best PG dinner! Prioritizing chicken pieces over gravy keeps it ~480 kcal & ~34g P.",
                kcal = 480, proteinG = 34, carbsG = 46, fatG = 15, approxExtraCostInr = 0,
                isChecked = "slot_dinner" in checked,
                pgActionBadge = "USE PG"
            )
        }
        list.add(dinnerSlot)

        return list
    }

    fun generateWeeklyShoppingList(profile: UserProfileEntity): List<String> {
        val list = mutableListOf(
            "Eggs (1 tray / 18–24 eggs) — Mon, Wed, Thu, Fri, Sun affordable protein",
            "Curd / Dahi (2–3 packs, 400g each) — gut-friendly daily probiotic protein",
            "Soya Chunks (1 pack, 200g) — cheap Tue/Sat veg protein (≤40g dry/day)",
            "Paneer or Tofu (2 packs, 200g) — Tue/Sat vegetarian protein anchor",
            "Roasted Chana (250g) — 5:30 PM office/WFH desk snack",
            "Whole Moong (250g) — lightly steamed sprouts",
            "Chicken Breast (500g, optional for 2–3 non-veg lunches)"
        )
        if (profile.hasWheyProtein) list.add("Whey Protein (already owned — 1 scoop on busy days)")
        return list
    }
}
