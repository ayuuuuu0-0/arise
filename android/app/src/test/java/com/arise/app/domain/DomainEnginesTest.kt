package com.arise.app.domain

import com.arise.app.data.db.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class DomainEnginesTest {
    @Test
    fun rpgLevelNeverDecreasesAndDay67StartsSeason2() {
        val lvl1 = RpgEngine.computeLevel(0)
        val lvl2 = RpgEngine.computeLevel(250)
        assertEquals(1, lvl1.level)
        assertTrue(lvl2.level >= 2)

        val start = LocalDate.of(2026, 12, 28)
        val day66 = RpgEngine.calculateCampaignDay(start.toString(), start.plusDays(65))
        val day67 = RpgEngine.calculateCampaignDay(start.toString(), start.plusDays(66))
        assertEquals(1 to 66, day66)
        assertEquals(2 to 1, day67)
    }

    @Test
    fun tuesdayAndSaturdayEnforceVegetarianRecommendations() {
        val profile = UserProfileEntity(vegDaysCsv = "2,6", officeDaysCsv = "1,3,5", hasWheyProtein = false)
        val tuesdayPg = PgMenuDayEntity(2, "Tuesday", "Aloo Puri", 520, 9, 68, 22, "Dal & Tori", 430, 13, 66, 11, true)
        val foods = listOf(
            FoodItemEntity("eggs", "Boiled Eggs", "3 eggs", 215, 18, 2, 15, false, 24, "protein_addon"),
            FoodItemEntity("chicken", "Chicken Breast", "150g", 245, 42, 0, 6, false, 75, "protein_addon"),
            FoodItemEntity("soya", "Soya Chunks", "40g", 138, 21, 13, 1, true, 12, "protein_addon"),
            FoodItemEntity("paneer", "Paneer", "100g", 265, 18, 4, 20, true, 45, "protein_addon")
        )
        val plan = NutritionEngine.buildDailyPlan(profile, tuesdayPg, foods, emptyList(), dayOfWeek = 2)
        assertTrue(plan.isVegDay)
        assertEquals(5, plan.exactChecklist.size)
        assertTrue(plan.exactChecklist.none { it.exactItems.contains("Egg", ignoreCase = true) || it.exactItems.contains("Chicken", ignoreCase = true) })
        assertTrue(plan.smartRecommendations.all { it.isVegetarian })
    }

    @Test
    fun avatarEvolvesGraduallyOnlyWhenBothDaysAndLevelAreMet() {
        // Anti-BS rule: Even at Level 15 on Day 1, avatar MUST stay Stage 1!
        assertEquals(1, RpgEngine.avatarStageForProgress(level = 15, campaignDay = 1).stage)
        assertEquals(1, RpgEngine.avatarStageForProgress(level = 10, campaignDay = 14).stage)
        // Unlocks Stage 2 only once BOTH Day 15+ AND Level 3+ are reached
        assertEquals(1, RpgEngine.avatarStageForProgress(level = 2, campaignDay = 15).stage)
        assertEquals(2, RpgEngine.avatarStageForProgress(level = 3, campaignDay = 15).stage)
        // Unlocks Stage 3 at Day 38+ & Level 5+ (with lean weight or active streak)
        assertEquals(2, RpgEngine.avatarStageForProgress(level = 10, campaignDay = 30, currentWeightKg = 72f).stage)
        assertEquals(3, RpgEngine.avatarStageForProgress(level = 5, campaignDay = 38, currentWeightKg = 72f).stage)
        // Unlocks Stage 4 at Day 66+ & Level 7+
        assertEquals(3, RpgEngine.avatarStageForProgress(level = 15, campaignDay = 60, currentWeightKg = 69f).stage)
        assertEquals(4, RpgEngine.avatarStageForProgress(level = 7, campaignDay = 66, currentWeightKg = 69f).stage)
    }

    @Test
    fun tightXpCurvePreventsFinishingLevelsInOneWeek() {
        // Even a superhuman 700 XP week (~100 XP/day) reaches only Level 3 — never Level 7+!
        val afterOneWeek = RpgEngine.computeLevel(700, campaignDay = 7)
        assertTrue("Expected Level <= 3 after 1 week (700 XP), got ${afterOneWeek.level}", afterOneWeek.level <= 3)
        // Day 66 (~5000 XP) reaches ~Level 6–7, leaving Levels 8..25+ for Season 2+!
        val after66Days = RpgEngine.computeLevel(5000, campaignDay = 66)
        assertTrue("Expected Level 6..7 around Day 66, got ${after66Days.level}", after66Days.level in 6..7)
    }

    @Test
    fun physiqueRegressesBackTowardStartingFrameIfUserDropsOff() {
        // Earned Stage 4 at Day 66 & LVL 8 with lean weight (69kg):
        val peak = RpgEngine.avatarStageForProgress(level = 8, campaignDay = 66, currentWeightKg = 69f, daysInactive = 0, currentStreak = 20)
        assertEquals(4, peak.stage)
        assertFalse(peak.isRegressed)

        // 4 days off (rest/travel) -> still Stage 4, no warning
        assertEquals(4, RpgEngine.avatarStageForProgress(level = 8, campaignDay = 66, currentWeightKg = 69f, daysInactive = 4).stage)
        // 7 days off -> warning active, still Stage 4
        val warn = RpgEngine.avatarStageForProgress(level = 8, campaignDay = 66, currentWeightKg = 69f, daysInactive = 7)
        assertEquals(4, warn.stage)
        assertNotNull(warn.regressionWarning)
        // 12 days off -> regresses -1 to Stage 3
        val drop1 = RpgEngine.avatarStageForProgress(level = 8, campaignDay = 66, currentWeightKg = 69f, daysInactive = 12)
        assertEquals(3, drop1.stage)
        assertTrue(drop1.isRegressed)
        // 22 days off -> regresses -2 to Stage 2
        assertEquals(2, RpgEngine.avatarStageForProgress(level = 8, campaignDay = 66, currentWeightKg = 69f, daysInactive = 22).stage)
        // 30+ days off -> regresses all the way back to Stage 1 (Starting Frame)!
        val dropAll = RpgEngine.avatarStageForProgress(level = 8, campaignDay = 66, currentWeightKg = 69f, daysInactive = 32)
        assertEquals(1, dropAll.stage)
        assertTrue(dropAll.isRegressed)
        // Weight rebound back to 76.5kg without active streak also regresses -1 Stage
        val wtRebound = RpgEngine.avatarStageForProgress(level = 8, campaignDay = 66, currentWeightKg = 76.5f, daysInactive = 1, currentStreak = 0)
        assertEquals(3, wtRebound.stage)
    }

    @Test
    fun progressiveOverloadProtectsSoreCalvesAndRewardsCleanProgression() {
        val calfEx = ExerciseEntity("calf", "Standing Calf Raise", "Calves", "gym", 3, 12, 15, 60, "", null, isCalfOrLowerLeg = true)
        val priorSets = listOf(
            WorkoutSetEntity(1, 1, "calf", "Standing Calf Raise", 1, 20f, 15, 7.5f, "2026-12-27"),
            WorkoutSetEntity(2, 1, "calf", "Standing Calf Raise", 2, 20f, 15, 8.0f, "2026-12-27")
        )
        val progressTarget = WorkoutEngine.suggestNextTarget(calfEx, priorSets, recentCalfSoreness = 2)
        assertFalse(progressTarget.deloadSuggested)
        assertTrue(progressTarget.suggestedWeightKg > 20f)

        val soreTarget = WorkoutEngine.suggestNextTarget(calfEx, priorSets, recentCalfSoreness = 7)
        assertTrue(soreTarget.deloadSuggested)
        assertTrue(soreTarget.suggestedWeightKg < 20f)
    }

    @Test
    fun runningSafetyWarningTriggersOnHighCalfDiscomfort() {
        val runs = listOf(RunSessionEntity(1, "2026-12-27", "run_walk", 2.5f, 22, 8.8f, 7, calfDiscomfort = 8, "", 80))
        val advice = WorkoutEngine.recommendRunSession(runs)
        assertTrue(advice.contains("Safety Pause"))
    }

    @Test
    fun cyclingEstimatesCaloriesAndRunEquivalentWithoutDistance() {
        val kcal = WorkoutEngine.estimateCyclingKcal(durationMin = 30, intensity = "medium", weightKg = 76.7f)
        val eqKm = WorkoutEngine.cyclingToEquivalentRunKm(durationMin = 30, intensity = "medium", weightKg = 76.7f)
        assertTrue("Expected ~288 kcal for 30m medium cycling, got $kcal", kcal in 250..330)
        assertTrue("Expected ~3.8 km run eq., got $eqKm", eqKm in 3.2f..4.4f)

        // Zero-distance cycling must NOT corrupt next run distance recommendation!
        val onlyCycling = listOf(RunSessionEntity(1, "2026-12-31", "cycling", 0f, 30, 0f, 6, calfDiscomfort = 1, "Medium cycling", 22))
        val rec = WorkoutEngine.recommendRunSession(onlyCycling)
        assertTrue("Expected Zone-2 re-entry text, got: $rec", rec.contains("Incline Walk"))

        // Verify daily cardio plan exists for all 7 days (lighter on Thu/Sun Leg Days, highest on Sat)
        assertEquals(12, WorkoutEngine.dailyCardioPlan(4).durationMin)
        assertEquals(12, WorkoutEngine.dailyCardioPlan(7).durationMin)
        assertEquals(30, WorkoutEngine.dailyCardioPlan(6).durationMin)
    }

    @Test
    fun inBodyCalibratedDietStaysNear1700KcalAndHighProteinAll7Days() {
        val profile = UserProfileEntity(age = 22, heightCm = 167, currentWeightKg = 78.4f, dailyCalorieTarget = 1700, gradualProteinTargetG = 120)
        for (dow in 1..7) {
            val pg = PgMenuDayEntity(dow, "Day $dow", "BF", 400, 10, 60, 10, "Dinner", 450, 15, 65, 10, dow in setOf(2, 6))
            val plan = NutritionEngine.buildDailyPlan(profile, pg, emptyList(), emptyList(), dayOfWeek = dow)
            assertTrue("Day $dow kcal ${plan.plannedTotalKcal} out of 1350..1750", plan.plannedTotalKcal in 1350..1750)
            assertTrue("Day $dow protein ${plan.plannedTotalProteinG}g < 115g", plan.plannedTotalProteinG >= 115)
        }
    }
}
