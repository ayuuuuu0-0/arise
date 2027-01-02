package com.arise.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arise.app.data.db.*
import com.arise.app.data.remote.CoachBridgeClient
import com.arise.app.domain.*
import com.arise.app.health.HealthConnectManager
import com.arise.app.notifications.AriseIconStyle
import com.arise.app.notifications.DynamicIconManager
import com.arise.app.notifications.NotificationHelper
import com.arise.app.widget.AriseWidgetSync
import com.arise.app.widget.StreakWidgetProvider
import com.arise.app.widget.WaterTrackerWidgetProvider
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.roundToInt

data class LevelUpBanner(
    val newLevel: Int,
    val rankTitle: String,
    val rewardUnlocked: String,
    val reason: String,
    val avatarStage: Int = 1
)

data class StreakLitBanner(
    val streakDays: Int,
    val tierLabel: String,
    val multiplier: Float,
    val freezesAvailable: Int,
    val freezeJustEarned: Boolean,
    val freezeUsedYesterday: Boolean
)

class ApexViewModel(application: Application) : AndroidViewModel(application) {
    private val db = ApexDatabase.getInstance(application)
    private val bridge = CoachBridgeClient()
    private val todayIso: String get() = LocalDate.now().toString()
    private val todayDow: Int get() = LocalDate.now().dayOfWeek.value

    val profile = db.userProfileDao().observeProfile().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val campaign = db.habitCampaignDao().observeCampaign().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val recentStreakDays = db.habitCampaignDao().observeRecentStreakDays().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val habits = db.habitCampaignDao().observeActiveHabits().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val todayHabitLogs = db.habitCampaignDao().observeHabitLogsForDate(todayIso).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val achievements = db.habitCampaignDao().observeAchievements().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val xpLedger = db.habitCampaignDao().observeXpLedger().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val checkIns = db.habitCampaignDao().observeRecentCheckIns().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exercises = db.workoutDao().observeExercises().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val templates = db.workoutDao().observeTemplates().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recentSessions = db.workoutDao().observeRecentSessions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val recentSets = db.workoutDao().observeRecentSets().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val activeWorkoutSets = db.workoutDao().observeActiveSets().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val runSessions = db.workoutDao().observeRunSessions().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pgMenu = db.nutritionDao().observePgMenu().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val foodItems = db.nutritionDao().observeFoodItems().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val todayMeals = db.nutritionDao().observeMealsForDate(todayIso).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val todayWaterMl = db.nutritionDao().observeWaterTotalMl(todayIso).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val todayWaterLogs = db.nutritionDao().observeWaterLogsForDate(todayIso).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val abstinenceState = db.abstinenceDao().observeState().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val urgeLogs = db.abstinenceDao().observeUrges().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val lapseLogs = db.abstinenceDao().observeLapses().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val coachMessages = db.coachDao().observeMessages().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val coachRecs = db.coachDao().observeRecommendations().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val coachMemory = db.coachDao().observeMemory().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _mvdMode = MutableStateFlow(false)
    val mvdMode: StateFlow<Boolean> = _mvdMode.asStateFlow()

    private val _levelUpBanner = MutableStateFlow<LevelUpBanner?>(null)
    val levelUpBanner: StateFlow<LevelUpBanner?> = _levelUpBanner.asStateFlow()

    private val _streakLitBanner = MutableStateFlow<StreakLitBanner?>(null)
    val streakLitBanner: StateFlow<StreakLitBanner?> = _streakLitBanner.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    init {
        viewModelScope.launch {
            ApexSeeder.seedIfNeeded(db)
            refreshCampaignDay()
            ensureExistingTodayLitBackfill()
            NotificationHelper.scheduleDailyRoutineWorkers(application)
            AriseWidgetSync.refreshAll(application)
        }
    }

    fun dismissLevelUp() { _levelUpBanner.value = null }
    fun dismissStreakLit() { _streakLitBanner.value = null }
    fun clearToast() { _statusToast.value = null }
    fun toggleMvdMode() { _mvdMode.value = !_mvdMode.value }

    fun triggerTestStreakNotification(moodKey: String = "auto") {
        val c = campaign.value
        val p = profile.value
        val lit = c?.streakLitTodayDateIso == todayIso
        val daysInactive = RpgEngine.daysSinceLastActive(c?.lastActiveDateIso)
        val lvl = RpgEngine.computeLevel(
            c?.totalXp ?: 0,
            c?.currentDay ?: 1,
            c?.seasonNumber ?: 1,
            p?.currentWeightKg ?: 76.7f,
            daysInactive,
            c?.overallStreak ?: 0
        )
        NotificationHelper.sendTestStreakAlert(
            getApplication(),
            currentStreak = c?.overallStreak ?: 1,
            litToday = lit,
            freezes = c?.streakFreezesAvailable ?: 1,
            moodKey = moodKey,
            avatarStage = lvl.avatarStage
        )
        _statusToast.value = "Test ${moodKey.uppercase()} notification sent!"
    }

    fun setDynamicIconMode(auto: Boolean, style: AriseIconStyle? = null) {
        val ctx = getApplication<Application>()
        if (auto) {
            DynamicIconManager.setAutoEnabled(ctx, true)
            viewModelScope.launch {
                DynamicIconManager.syncIconForCurrentMood(ctx)
                _statusToast.value = "Auto Dynamic App Icon ON (switches with your streak mood!)"
            }
        } else if (style != null) {
            DynamicIconManager.applyStyle(ctx, style, markManual = true)
            _statusToast.value = "App icon switched to ${style.emoji} ${style.label} (updates on home screen)"
        }
    }

    fun rescheduleLocalAlarms() {
        NotificationHelper.scheduleDailyRoutineWorkers(getApplication())
        _statusToast.value = "All 9 daily smart alarms armed (Meals, Water, Workout & Streak)"
    }

    private suspend fun ensureExistingTodayLitBackfill() {
        val c = db.habitCampaignDao().getCampaign() ?: return
        if (c.lastActiveDateIso == todayIso && c.overallStreak > 0 && c.streakLitTodayDateIso != todayIso) {
            db.habitCampaignDao().upsertCampaign(c.copy(streakLitTodayDateIso = todayIso))
            db.habitCampaignDao().upsertStreakDay(
                StreakDayEntity(todayIso, "LIT", actionsCompleted = 1, multiplierApplied = RpgEngine.streakTier(c.overallStreak).multiplier)
            )
        }
    }

    private suspend fun refreshCampaignDay() {
        val c = db.habitCampaignDao().getCampaign() ?: return
        val (season, day) = RpgEngine.calculateCampaignDay(c.startDateIso)
        if (season != c.seasonNumber || day != c.currentDay) {
            db.habitCampaignDao().upsertCampaign(c.copy(seasonNumber = season, currentDay = day))
        }
    }

    fun updateProfile(transform: (UserProfileEntity) -> UserProfileEntity) {
        viewModelScope.launch {
            val cur = db.userProfileDao().getProfile() ?: UserProfileEntity()
            db.userProfileDao().upsert(transform(cur))
            _statusToast.value = "Profile saved"
        }
    }

    fun toggleHabit(habit: HabitEntity) {
        viewModelScope.launch {
            val existing = db.habitCampaignDao().getHabitLog(habit.id, todayIso)
            val newCompleted = !(existing?.completed ?: false)
            db.habitCampaignDao().upsertHabitLog(
                HabitLogEntity(id = existing?.id ?: 0, habitId = habit.id, dateIso = todayIso, completed = newCompleted)
            )
            val newStreak = if (newCompleted) habit.currentStreak + 1 else (habit.currentStreak - 1).coerceAtLeast(0)
            db.habitCampaignDao().upsertHabit(
                habit.copy(currentStreak = newStreak, bestStreak = maxOf(habit.bestStreak, newStreak))
            )
            if (newCompleted) {
                val src = "Quest: ${habit.title}"
                if (db.habitCampaignDao().countXpEventsForDateAndSource(todayIso, src) == 0) {
                    awardXp(habit.xpReward, habit.category, src)
                } else {
                    AriseWidgetSync.refreshAll(getApplication())
                }
            } else {
                AriseWidgetSync.refreshAll(getApplication())
            }
        }
    }

    fun addCustomHabit(title: String, category: String, isMvd: Boolean) {
        if (title.isBlank()) return
        viewModelScope.launch {
            val id = "custom_${System.currentTimeMillis()}"
            db.habitCampaignDao().upsertHabit(
                HabitEntity(id = id, title = title.trim(), category = category, xpReward = 5, isMinimumViable = isMvd)
            )
            _statusToast.value = "Custom habit added"
        }
    }

    fun addActiveWorkoutSet(
        templateId: String,
        exercise: ExerciseEntity,
        weightKg: Float,
        reps: Int,
        rpe: Float
    ) {
        viewModelScope.launch {
            val currentCount = db.workoutDao().getActiveSetsForTemplate(templateId).count { it.exerciseId == exercise.id }
            db.workoutDao().insertActiveSet(
                ActiveWorkoutSetEntity(
                    templateId = templateId,
                    exerciseId = exercise.id,
                    exerciseName = exercise.name,
                    setNumber = currentCount + 1,
                    weightKg = weightKg,
                    reps = reps,
                    rpe = rpe,
                    dateIso = todayIso
                )
            )
            _statusToast.value = "Saved Set ${currentCount + 1}: ${exercise.name} (${reps} reps) to DB"
        }
    }

    fun deleteActiveWorkoutSet(id: Long) {
        viewModelScope.launch {
            db.workoutDao().deleteActiveSet(id)
        }
    }

    fun completeActiveWorkout(
        template: WorkoutTemplateEntity,
        durationMin: Int,
        rpe: Int,
        calfSoreness: Int,
        notes: String
    ) {
        viewModelScope.launch {
            val draftSets = db.workoutDao().getActiveSetsForTemplate(template.id)
            if (draftSets.isEmpty()) return@launch
            val totalVol = draftSets.sumOf { (it.weightKg * it.reps).toDouble() }.toFloat()
            val xp = (22 + draftSets.size).coerceAtMost(40)
            val sessionId = db.workoutDao().insertSession(
                WorkoutSessionEntity(
                    dateIso = todayIso,
                    templateId = template.id,
                    title = template.dayName,
                    durationMinutes = durationMin,
                    totalVolumeKg = totalVol,
                    totalSets = draftSets.size,
                    perceivedEffort = rpe,
                    calfSoreness = calfSoreness,
                    notes = notes,
                    xpAwarded = xp
                )
            )
            db.workoutDao().insertSets(
                draftSets.map {
                    WorkoutSetEntity(
                        sessionId = sessionId,
                        exerciseId = it.exerciseId,
                        exerciseName = it.exerciseName,
                        setNumber = it.setNumber,
                        weightKg = it.weightKg,
                        reps = it.reps,
                        rpe = it.rpe,
                        dateIso = it.dateIso
                    )
                }
            )
            db.workoutDao().clearActiveSetsForTemplate(template.id)
            awardXp(xp, "fitness", "Workout: ${template.dayName} (${totalVol.toInt()} kg)")
            unlockAchievement("ach_first_workout")
            _statusToast.value = "Workout saved permanently (+$xp XP · ${totalVol.toInt()} kg)"
        }
    }

    fun logRunSession(
        type: String,
        distanceKm: Float,
        durationMin: Int,
        effort: Int,
        calfDiscomfort: Int,
        notes: String,
        avgHeartRateBpm: Int? = null,
        maxHeartRateBpm: Int? = null,
        intensity: String = "medium"
    ) {
        viewModelScope.launch {
            val isMachineCardio = type in setOf("cycling", "incline_walk", "elliptical")
            val wtKg = db.userProfileDao().getProfile()?.currentWeightKg ?: 78.4f
            val estKcal = if (isMachineCardio) WorkoutEngine.estimateCardioKcal(type, durationMin, intensity, wtKg) else 0
            val eqRunKm = if (isMachineCardio) WorkoutEngine.cardioToEquivalentRunKm(type, durationMin, intensity, wtKg) else 0f
            val safeDist = if (isMachineCardio && distanceKm <= 0.05f) 0f else distanceKm
            val pace = if (safeDist > 0.05f) durationMin / safeDist else 0f
            val xp = if (isMachineCardio) {
                (12 + (durationMin / 3)).coerceAtMost(30)
            } else {
                (12 + (safeDist * 3).toInt()).coerceAtMost(30)
            }
            val prettyType = when (type) {
                "incline_walk" -> "Incline Walk"
                "elliptical" -> "Elliptical"
                "cycling" -> "Cycling"
                else -> "Run/Walk"
            }
            val finalNotes = if (isMachineCardio) {
                val base = "${intensity.replaceFirstChar { it.uppercase() }} $prettyType · ~$estKcal kcal (≈${"%.1f".format(eqRunKm)} km run eq.)"
                if (notes.isBlank()) base else "$base · $notes"
            } else notes
            db.workoutDao().insertRunSession(
                RunSessionEntity(
                    dateIso = todayIso,
                    sessionType = type,
                    distanceKm = safeDist,
                    durationMinutes = durationMin,
                    paceMinPerKm = pace,
                    perceivedEffort = effort,
                    calfDiscomfort = calfDiscomfort,
                    notes = finalNotes,
                    xpAwarded = xp,
                    avgHeartRateBpm = avgHeartRateBpm,
                    maxHeartRateBpm = maxHeartRateBpm,
                    source = "manual"
                )
            )
            val xpLabel = if (isMachineCardio) {
                "$prettyType: ${durationMin}m $intensity (~$estKcal kcal)"
            } else {
                "Run/Walk: ${"%.1f".format(safeDist)} km"
            }
            awardXp(xp, "endurance", xpLabel)
            if (runSessions.value.size >= 2) unlockAchievement("ach_calf_care")
            _statusToast.value = when {
                isMachineCardio -> "$prettyType logged (+$xp XP · ~$estKcal kcal ≈ ${"%.1f".format(eqRunKm)} km run)"
                calfDiscomfort >= 7 -> "Run logged — Calf discomfort $calfDiscomfort/10 is high. Prioritize rest & consider physio check."
                else -> "Run/Walk logged (+$xp XP)"
            }
        }
    }

    fun syncRunsFromHealthConnect() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val result = HealthConnectManager.fetchRecentRuns(ctx, daysBack = 14)
            result.onFailure { err ->
                _statusToast.value = "Health Connect: ${err.message ?: "Unable to read sessions"}"
            }.onSuccess { imported ->
                if (imported.isEmpty()) {
                    _statusToast.value = "No recent runs/walks found in Health Connect (check Samsung Health → Health Connect sync)."
                    return@onSuccess
                }
                var addedCount = 0
                val recentCutoff = LocalDate.now().minusDays(1).toString()
                for (item in imported) {
                    if (db.workoutDao().getRunByHealthConnectId(item.healthConnectId) != null) continue
                    // Only award live XP for today/yesterday runs; older historical imports log at 0 XP so they never flood levels!
                    val isRecent = item.dateIso >= recentCutoff
                    val xp = if (isRecent) (12 + (item.distanceKm * 3).toInt()).coerceAtMost(30) else 0
                    db.workoutDao().insertRunSession(
                        RunSessionEntity(
                            dateIso = item.dateIso,
                            sessionType = item.sessionType,
                            distanceKm = item.distanceKm,
                            durationMinutes = item.durationMinutes,
                            paceMinPerKm = item.paceMinPerKm,
                            perceivedEffort = 6,
                            calfDiscomfort = 2,
                            notes = "Synced via Samsung Health / Health Connect (${item.title})",
                            xpAwarded = xp,
                            avgHeartRateBpm = item.avgHeartRateBpm,
                            maxHeartRateBpm = item.maxHeartRateBpm,
                            source = "health_connect",
                            healthConnectId = item.healthConnectId
                        )
                    )
                    if (xp > 0) {
                        awardXp(xp, "endurance", "Samsung Health Run: ${"%.2f".format(item.distanceKm)} km")
                    }
                    addedCount++
                }
                _statusToast.value = if (addedCount > 0) {
                    "Synced $addedCount new run(s) from Samsung Health / Health Connect!"
                } else {
                    "Already up to date (${imported.size} session(s) already synced)."
                }
            }
        }
    }

    fun addWater(amountMl: Int) {
        viewModelScope.launch {
            val before = db.nutritionDao().getWaterTotalMl(todayIso)
            val targetMl = ((db.userProfileDao().getProfile()?.dailyWaterLiters ?: 3.0f) * 1000f).toInt()
            db.nutritionDao().insertWaterLog(
                WaterLogEntity(
                    dateIso = todayIso,
                    amountMl = amountMl,
                    timestampIso = LocalDateTime.now().toString()
                )
            )
            WaterTrackerWidgetProvider.refreshAll(getApplication())
            val after = before + amountMl
            val waterSrc = "Hydration Target Reached (${"%.1f".format(targetMl / 1000f)} L)"
            if (before < targetMl && after >= targetMl && db.habitCampaignDao().countXpEventsForDateAndSource(todayIso, waterSrc) == 0) {
                awardXp(6, "recovery", waterSrc)
                _statusToast.value = "Hydration goal hit! (+6 XP)"
            } else {
                _statusToast.value = "+${amountMl} ml water saved (${"%.2f".format(after / 1000f)} L)"
            }
        }
    }

    fun undoLastWater() {
        viewModelScope.launch {
            db.nutritionDao().deleteLatestWaterLogForDate(todayIso)
            WaterTrackerWidgetProvider.refreshAll(getApplication())
            _statusToast.value = "Removed last water entry"
        }
    }

    fun deleteWaterLog(id: Long) {
        viewModelScope.launch {
            db.nutritionDao().deleteWaterLog(id)
            WaterTrackerWidgetProvider.refreshAll(getApplication())
        }
    }

    fun updateWaterTarget(liters: Float) {
        viewModelScope.launch {
            val cur = db.userProfileDao().getProfile() ?: UserProfileEntity()
            db.userProfileDao().upsert(cur.copy(dailyWaterLiters = liters.coerceIn(1.5f, 5.0f)))
            WaterTrackerWidgetProvider.refreshAll(getApplication())
            _statusToast.value = "Daily water target set to ${"%.1f".format(liters)} L"
        }
    }

    fun logMeal(slot: String, name: String, portion: String, kcal: Int, proteinG: Int, carbsG: Int, fatG: Int, isOutside: Boolean) {
        viewModelScope.launch {
            db.nutritionDao().insertMeal(
                MealLogEntity(
                    dateIso = todayIso,
                    mealSlot = slot,
                    foodName = name,
                    portionLabel = portion,
                    kcal = kcal,
                    proteinG = proteinG,
                    carbsG = carbsG,
                    fatG = fatG,
                    isOutsideFood = isOutside
                )
            )
            val mealXpSrc = "Logged $slot: $name"
            if (db.habitCampaignDao().countXpEventsForDateAndSource(todayIso, mealXpSrc) == 0) {
                awardXp(2, "nutrition", mealXpSrc)
            }
            val prof = db.userProfileDao().getProfile()
            val totalP = db.nutritionDao().getMealsForDate(todayIso).sumOf { it.proteinG }
            val vegDays = prof?.vegDaysCsv?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.toSet() ?: setOf(2, 6)
            if (prof != null && todayDow in vegDays && totalP >= prof.gradualProteinTargetG) {
                unlockAchievement("ach_veg_master")
            }
            _statusToast.value = "Logged $name (+${proteinG}g P)"
        }
    }

    fun deleteMeal(id: Long) {
        viewModelScope.launch { db.nutritionDao().deleteMeal(id) }
    }

    fun toggleDietPlanSlot(slot: NutritionEngine.DietPlanSlot) {
        viewModelScope.launch {
            val existing = db.nutritionDao().getMealByPlanSlot(todayIso, slot.slotId)
            if (existing != null) {
                db.nutritionDao().deleteMealByPlanSlot(todayIso, slot.slotId)
                _statusToast.value = "Unchecked: ${slot.title}"
            } else {
                db.nutritionDao().insertMeal(
                    MealLogEntity(
                        dateIso = todayIso,
                        mealSlot = slot.mealSlot,
                        foodName = slot.exactItems,
                        portionLabel = slot.timeLabel,
                        kcal = slot.kcal,
                        proteinG = slot.proteinG,
                        carbsG = slot.carbsG,
                        fatG = slot.fatG,
                        isOutsideFood = false,
                        dietPlanSlotId = slot.slotId
                    )
                )
                val dietSrc = "Diet Plan: ${slot.title}"
                val firstToday = db.habitCampaignDao().countXpEventsForDateAndSource(todayIso, dietSrc) == 0
                if (firstToday) {
                    awardXp(3, "nutrition", dietSrc)
                }
                val prof = db.userProfileDao().getProfile()
                val totalP = db.nutritionDao().getMealsForDate(todayIso).sumOf { it.proteinG }
                val vegDays = prof?.vegDaysCsv?.split(",")?.mapNotNull { it.trim().toIntOrNull() }?.toSet() ?: setOf(2, 6)
                if (prof != null && todayDow in vegDays && totalP >= prof.gradualProteinTargetG) {
                    unlockAchievement("ach_veg_master")
                }
                _statusToast.value = if (firstToday) "Checked off ${slot.timeLabel} (+${slot.proteinG}g P · +3 XP)" else "Checked off ${slot.timeLabel} (+${slot.proteinG}g P)"
            }
        }
    }

    fun logDailyCheckIn(weightKg: Float?, sleepHrs: Float, energy: Int, steps: Int, waterL: Float, calf: Int, reflection: String) {
        viewModelScope.launch {
            val prof = db.userProfileDao().getProfile() ?: UserProfileEntity()
            val officeDays = prof.officeDaysCsv.split(",").mapNotNull { it.trim().toIntOrNull() }.toSet()
            db.habitCampaignDao().upsertCheckIn(
                DailyCheckInEntity(
                    dateIso = todayIso,
                    weightKg = weightKg,
                    sleepHours = sleepHrs,
                    energyLevel = energy,
                    steps = steps,
                    waterLiters = waterL,
                    isOfficeDay = todayDow in officeDays,
                    isBusyDayMvd = _mvdMode.value,
                    calfDiscomfort = calf,
                    dailyReflection = reflection
                )
            )
            if (weightKg != null && weightKg > 30f) {
                db.userProfileDao().upsert(prof.copy(currentWeightKg = weightKg))
            }
            val checkInSrc = "Daily check-in & reflection"
            val firstCheckIn = db.habitCampaignDao().countXpEventsForDateAndSource(todayIso, checkInSrc) == 0
            if (firstCheckIn) {
                awardXp(6, "recovery", checkInSrc)
            }
            _statusToast.value = if (firstCheckIn) "Daily check-in saved (+6 XP)" else "Daily check-in updated"
        }
    }

    // --- Private Abstinence & Accountability Module ---
    fun confirmCleanDay() {
        viewModelScope.launch {
            val cur = db.abstinenceDao().getState() ?: AbstinenceStateEntity(streakStartDateIso = todayIso)
            if (cur.lastCheckInDateIso == todayIso && cur.dailyCommitmentSigned) {
                _statusToast.value = "Today's clean commitment already logged"
                return@launch
            }
            val nextConsecutive = cur.consecutiveDays + 1
            db.abstinenceDao().upsertState(
                cur.copy(
                    consecutiveDays = nextConsecutive,
                    longestStreakDays = maxOf(cur.longestStreakDays, nextConsecutive),
                    totalCleanDays = cur.totalCleanDays + 1,
                    lastCheckInDateIso = todayIso,
                    dailyCommitmentSigned = true
                )
            )
            awardXp(10, "discipline", "Private Discipline Commitment")
            _statusToast.value = "Clean day logged (+10 XP · Private)"
        }
    }

    fun logUrge(trigger: String, intensity: Int, action: String, resisted: Boolean, note: String) {
        viewModelScope.launch {
            db.abstinenceDao().insertUrge(
                UrgeLogEntity(
                    timestampIso = LocalDateTime.now().toString(),
                    triggerTag = trigger,
                    intensity = intensity,
                    actionTaken = action,
                    outcomeResisted = resisted,
                    privateNote = note
                )
            )
            val urgeSrc = "Urge redirected ($action)"
            val firstUrge = resisted && db.habitCampaignDao().countXpEventsForDateAndSource(todayIso, urgeSrc) == 0
            if (firstUrge) awardXp(5, "discipline", urgeSrc)
            _statusToast.value = if (firstUrge) "Urge logged & redirected (+5 XP)" else "Urge logged privately"
        }
    }

    /**
     * Unified Streak Lapse Handling:
     * Resets the SINGLE unified main flame streak to 0 (and marks today broken on the 7-day strip & widget).
     * Preserves Lifetime Level, Total XP, workouts, meals, and achievements. 100% private on-device.
     */
    fun logLapse(trigger: String, whatLedToIt: String, recoveryAction: String, energy: Int, focus: Int, sleep: Int, motivation: Int, readiness: Int) {
        viewModelScope.launch {
            db.abstinenceDao().insertLapse(
                LapseReflectionEntity(
                    dateIso = todayIso,
                    triggerTag = trigger,
                    whatLedToIt = whatLedToIt,
                    immediateRecoveryAction = recoveryAction,
                    perceivedEnergy = energy,
                    perceivedFocus = focus,
                    perceivedSleep = sleep,
                    perceivedMotivation = motivation,
                    perceivedWorkoutReadiness = readiness
                )
            )
            val cur = db.abstinenceDao().getState() ?: AbstinenceStateEntity(streakStartDateIso = todayIso)
            db.abstinenceDao().upsertState(
                cur.copy(
                    streakStartDateIso = todayIso,
                    consecutiveDays = 0,
                    lastCheckInDateIso = todayIso,
                    dailyCommitmentSigned = false
                )
            )
            // Break the SINGLE unified main flame streak (Streak Shields do not override a logged lapse)
            val camp = db.habitCampaignDao().getCampaign()
            if (camp != null) {
                db.habitCampaignDao().upsertCampaign(
                    camp.copy(
                        overallStreak = 0,
                        streakLitTodayDateIso = "",
                        lastActiveDateIso = ""
                    )
                )
            }
            db.habitCampaignDao().upsertStreakDay(
                StreakDayEntity(dateIso = todayIso, status = "MISSED", actionsCompleted = 0, multiplierApplied = 1.0f)
            )
            AriseWidgetSync.refreshAll(getApplication())
            _statusToast.value = "Logged privately. Unified streak reset to 0 — execute: $recoveryAction"
        }
    }

    fun deleteAllPrivateAbstinenceData() {
        viewModelScope.launch {
            db.abstinenceDao().clearAllUrges()
            db.abstinenceDao().clearAllLapses()
            db.abstinenceDao().upsertState(AbstinenceStateEntity(streakStartDateIso = todayIso))
            _statusToast.value = "All private abstinence records permanently deleted"
        }
    }

    // --- Live AI Coach & Cloud Bridge ---
    fun sendCoachPrompt(prompt: String, mode: String = "chat") {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            val now = LocalDateTime.now().toString()
            db.coachDao().insertMessage(
                CoachMessageEntity(timestampIso = now, sender = "user", mode = mode, summary = prompt, fullBody = prompt, observedPatterns = "", confidenceNote = "")
            )
            val prof = db.userProfileDao().getProfile() ?: UserProfileEntity()
            val pgDay = db.nutritionDao().getPgMenuForDay(todayDow)
            val reply = bridge.askCoach(
                profile = prof,
                prompt = prompt,
                mode = mode,
                history = coachMessages.value,
                memories = coachMemory.value,
                sessions = db.workoutDao().getRecentSessions(),
                todayMeals = db.nutritionDao().getMealsForDate(todayIso),
                habits = habits.value,
                pgDay = pgDay,
                campaign = db.habitCampaignDao().getCampaign(),
                abstinence = db.abstinenceDao().getState()
            )
            db.coachDao().insertMessage(
                CoachMessageEntity(
                    timestampIso = LocalDateTime.now().toString(),
                    sender = "coach",
                    mode = mode,
                    summary = reply.summary,
                    fullBody = reply.fullBody,
                    observedPatterns = reply.observedPatterns,
                    confidenceNote = "${reply.confidenceNote} · ${reply.tokenUsageSummary}",
                    isOfflineFallback = !reply.online
                )
            )
            reply.proposedRecommendation?.let { db.coachDao().insertRecommendation(it) }
        }
    }

    fun syncToCloudBridge() {
        viewModelScope.launch {
            val prof = db.userProfileDao().getProfile() ?: return@launch
            val res = bridge.syncSnapshot(
                profile = prof,
                sessions = db.workoutDao().getRecentSessions(),
                meals = db.nutritionDao().getMealsForDate(todayIso),
                habits = habits.value,
                campaign = db.habitCampaignDao().getCampaign(),
                abstinence = db.abstinenceDao().getState()
            )
            _statusToast.value = res.fold(
                onSuccess = { "Synced authorized categories to Personal Coaching Bridge" },
                onFailure = { "Offline / Bridge unavailable: ${it.message}. Local data remains intact." }
            )
        }
    }

    fun respondToRecommendation(rec: CoachRecommendationEntity, approved: Boolean) {
        viewModelScope.launch {
            db.coachDao().updateRecommendationStatus(rec.id, if (approved) "approved" else "rejected")
            if (approved) {
                db.coachDao().upsertMemory(
                    CoachMemoryEntity(category = rec.category, factText = "Approved adjustment: ${rec.title} (${rec.whatToChange})", updatedIso = todayIso)
                )
                awardXp(4, "focus", "Applied Coach Recommendation")
            }
            _statusToast.value = if (approved) "Recommendation approved & applied" else "Recommendation rejected"
        }
    }

    fun deleteCoachMemory(id: Long) {
        viewModelScope.launch { db.coachDao().deleteMemory(id) }
    }

    fun exportAllDataJson(): String {
        val prof = profile.value
        val camp = campaign.value
        return JSONObject().apply {
            put("exportedAt", LocalDateTime.now().toString())
            put("profile", JSONObject().apply {
                put("weightKg", prof?.currentWeightKg)
                put("heightCm", prof?.heightCm)
                put("goal", prof?.primaryGoal)
                put("gymConfirmed", prof?.gymConfirmed)
            })
            put("campaign", JSONObject().apply {
                put("season", camp?.seasonNumber)
                put("day", camp?.currentDay)
                put("level", camp?.level)
                put("totalXp", camp?.totalXp)
            })
            put("workoutsCount", recentSessions.value.size)
            put("runsCount", runSessions.value.size)
            put("todayMealsCount", todayMeals.value.size)
        }.toString(2)
    }

    private suspend fun awardXp(delta: Int, category: String, reason: String) {
        val cur = db.habitCampaignDao().getCampaign() ?: CampaignStateEntity(startDateIso = todayIso)
        val today = LocalDate.now()
        val yesterdayIso = today.minusDays(1).toString()

        val alreadyLitToday = cur.streakLitTodayDateIso == todayIso
        var newStreak = cur.overallStreak
        var newFreezes = cur.streakFreezesAvailable
        var lastFreezeEarned = cur.lastFreezeEarnedStreak
        var freezeUsedYesterday = false
        var freezeJustEarned = false

        if (!alreadyLitToday) {
            val yestRec = db.habitCampaignDao().getStreakDay(yesterdayIso)
            val continuedFromYesterday = cur.lastActiveDateIso == yesterdayIso || yestRec?.status == "LIT" || yestRec?.status == "FROZEN"
            val missedExactlyOneDay = cur.lastActiveDateIso == today.minusDays(2).toString()

            newStreak = when {
                cur.overallStreak == 0 -> 1
                continuedFromYesterday -> cur.overallStreak + 1
                missedExactlyOneDay && newFreezes > 0 -> {
                    // Auto-protect yesterday with a banked Streak Shield (Duolingo Freeze!)
                    newFreezes -= 1
                    freezeUsedYesterday = true
                    db.habitCampaignDao().upsertStreakDay(StreakDayEntity(yesterdayIso, "FROZEN", 0, 1.0f))
                    cur.overallStreak + 1
                }
                else -> 1 // Streak restarts cleanly, while Lifetime Level & Total XP NEVER decrease!
            }

            // Earn +1 Streak Freeze every 7 consecutive lit days (capped at 2, never paid!)
            if (newStreak > 0 && newStreak % 7 == 0 && newStreak > lastFreezeEarned && newFreezes < 2) {
                newFreezes += 1
                lastFreezeEarned = newStreak
                freezeJustEarned = true
            }
        } else {
            newStreak = cur.overallStreak.coerceAtLeast(1)
        }

        val tier = RpgEngine.streakTier(newStreak)
        val boostedDelta = (delta * tier.multiplier).roundToInt().coerceAtLeast(delta)
        val newXp = (cur.totalXp + boostedDelta).coerceAtLeast(0)
        val levelInfo = RpgEngine.computeLevel(newXp, cur.currentDay, cur.seasonNumber)
        // Rule: Level NEVER decreases
        val finalLevel = maxOf(cur.level, levelInfo.level)

        val updated = cur.copy(
            totalXp = newXp,
            level = finalLevel,
            rankTitle = levelInfo.rankTitle,
            strStat = cur.strStat + if (category == "fitness") 2 else 0,
            endStat = cur.endStat + if (category == "endurance") 2 else 0,
            disStat = cur.disStat + if (category == "discipline") 2 else 0,
            nutStat = cur.nutStat + if (category == "nutrition") 2 else 0,
            focStat = cur.focStat + if (category == "focus") 2 else 0,
            recStat = cur.recStat + if (category == "recovery") 2 else 0,
            overallStreak = newStreak,
            bestOverallStreak = maxOf(cur.bestOverallStreak, newStreak),
            lastActiveDateIso = todayIso,
            streakLitTodayDateIso = todayIso,
            streakFreezesAvailable = newFreezes,
            lastFreezeEarnedStreak = lastFreezeEarned
        )
        db.habitCampaignDao().upsertCampaign(updated)

        val existingDay = db.habitCampaignDao().getStreakDay(todayIso)
        db.habitCampaignDao().upsertStreakDay(
            StreakDayEntity(
                dateIso = todayIso,
                status = "LIT",
                actionsCompleted = (existingDay?.actionsCompleted ?: 0) + 1,
                multiplierApplied = tier.multiplier
            )
        )
        db.habitCampaignDao().insertXpEvent(
            XpLedgerEntity(
                dateIso = todayIso,
                source = if (tier.multiplier > 1.0f) "$reason (${tier.multiplier}x)" else reason,
                xpDelta = boostedDelta,
                statAffected = category
            )
        )

        AriseWidgetSync.refreshAll(getApplication())

        if (!alreadyLitToday) {
            _streakLitBanner.value = StreakLitBanner(
                streakDays = newStreak,
                tierLabel = tier.label,
                multiplier = tier.multiplier,
                freezesAvailable = newFreezes,
                freezeJustEarned = freezeJustEarned,
                freezeUsedYesterday = freezeUsedYesterday
            )
        }

        if (finalLevel > cur.lastCelebratedLevel) {
            db.habitCampaignDao().upsertCampaign(updated.copy(lastCelebratedLevel = finalLevel))
            _levelUpBanner.value = LevelUpBanner(
                newLevel = finalLevel,
                rankTitle = levelInfo.rankTitle,
                rewardUnlocked = levelInfo.rewardUnlocked,
                reason = reason,
                avatarStage = levelInfo.avatarStage
            )
        }
        if (newStreak >= 7) unlockAchievement("ach_7_day_streak")
        if (finalLevel >= 5) unlockAchievement("ach_level_5")
    }

    private suspend fun unlockAchievement(id: String) {
        val current = achievements.value.find { it.id == id } ?: return
        if (!current.unlocked) {
            db.habitCampaignDao().upsertAchievements(listOf(current.copy(unlocked = true, unlockedDateIso = todayIso)))
        }
    }
}
