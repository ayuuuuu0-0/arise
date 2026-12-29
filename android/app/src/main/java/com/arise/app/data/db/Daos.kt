package com.arise.app.data.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfile(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: UserProfileEntity)
}

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM exercises ORDER BY primaryMuscle, name")
    fun observeExercises(): Flow<List<ExerciseEntity>>

    @Query("SELECT * FROM exercises")
    suspend fun getAllExercises(): List<ExerciseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(items: List<ExerciseEntity>)

    @Query("SELECT * FROM workout_templates ORDER BY dayOfWeek")
    fun observeTemplates(): Flow<List<WorkoutTemplateEntity>>

    @Query("SELECT * FROM workout_templates WHERE mode = :mode ORDER BY dayOfWeek")
    suspend fun getTemplatesByMode(mode: String): List<WorkoutTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTemplates(items: List<WorkoutTemplateEntity>)

    @Query("SELECT * FROM workout_sessions ORDER BY dateIso DESC, id DESC LIMIT 30")
    fun observeRecentSessions(): Flow<List<WorkoutSessionEntity>>

    @Query("SELECT * FROM workout_sessions ORDER BY dateIso DESC, id DESC LIMIT 30")
    suspend fun getRecentSessions(): List<WorkoutSessionEntity>

    @Insert
    suspend fun insertSession(session: WorkoutSessionEntity): Long

    @Query("UPDATE workout_sessions SET syncedToCloud = 1 WHERE id = :sessionId")
    suspend fun markSessionSynced(sessionId: Long)

    @Insert
    suspend fun insertSets(sets: List<WorkoutSetEntity>)

    @Query("SELECT * FROM workout_sets WHERE exerciseId = :exerciseId ORDER BY dateIso DESC, id DESC LIMIT 12")
    suspend fun getRecentSetsForExercise(exerciseId: String): List<WorkoutSetEntity>

    @Query("SELECT * FROM workout_sets ORDER BY dateIso DESC, id DESC LIMIT 60")
    fun observeRecentSets(): Flow<List<WorkoutSetEntity>>

    @Query("SELECT * FROM active_workout_sets ORDER BY id ASC")
    fun observeActiveSets(): Flow<List<ActiveWorkoutSetEntity>>

    @Query("SELECT * FROM active_workout_sets WHERE templateId = :templateId ORDER BY id ASC")
    suspend fun getActiveSetsForTemplate(templateId: String): List<ActiveWorkoutSetEntity>

    @Insert
    suspend fun insertActiveSet(set: ActiveWorkoutSetEntity): Long

    @Query("DELETE FROM active_workout_sets WHERE id = :id")
    suspend fun deleteActiveSet(id: Long)

    @Query("DELETE FROM active_workout_sets WHERE templateId = :templateId")
    suspend fun clearActiveSetsForTemplate(templateId: String)

    @Query("SELECT * FROM run_sessions ORDER BY dateIso DESC, id DESC LIMIT 20")
    fun observeRunSessions(): Flow<List<RunSessionEntity>>

    @Query("SELECT * FROM run_sessions WHERE healthConnectId = :hcId LIMIT 1")
    suspend fun getRunByHealthConnectId(hcId: String): RunSessionEntity?

    @Insert
    suspend fun insertRunSession(run: RunSessionEntity): Long
}

@Dao
interface NutritionDao {
    @Query("SELECT * FROM pg_menu_days ORDER BY dayOfWeek")
    fun observePgMenu(): Flow<List<PgMenuDayEntity>>

    @Query("SELECT * FROM pg_menu_days WHERE dayOfWeek = :dow")
    suspend fun getPgMenuForDay(dow: Int): PgMenuDayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPgMenu(items: List<PgMenuDayEntity>)

    @Query("SELECT * FROM food_items ORDER BY category, name")
    fun observeFoodItems(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items")
    suspend fun getAllFoodItems(): List<FoodItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodItems(items: List<FoodItemEntity>)

    @Query("SELECT * FROM meal_logs WHERE dateIso = :dateIso ORDER BY id DESC")
    fun observeMealsForDate(dateIso: String): Flow<List<MealLogEntity>>

    @Query("SELECT * FROM meal_logs WHERE dateIso >= :sinceIso ORDER BY dateIso DESC, id DESC")
    fun observeMealsSince(sinceIso: String): Flow<List<MealLogEntity>>

    @Query("SELECT * FROM meal_logs WHERE dateIso = :dateIso")
    suspend fun getMealsForDate(dateIso: String): List<MealLogEntity>

    @Insert
    suspend fun insertMeal(meal: MealLogEntity): Long

    @Query("DELETE FROM meal_logs WHERE id = :id")
    suspend fun deleteMeal(id: Long)

    @Query("SELECT * FROM meal_logs WHERE dateIso = :dateIso AND dietPlanSlotId = :slotId LIMIT 1")
    suspend fun getMealByPlanSlot(dateIso: String, slotId: String): MealLogEntity?

    @Query("DELETE FROM meal_logs WHERE dateIso = :dateIso AND dietPlanSlotId = :slotId")
    suspend fun deleteMealByPlanSlot(dateIso: String, slotId: String)

    // Water Tracker persistence (shared by app + Android Home-Screen Widget)
    @Query("SELECT * FROM water_logs WHERE dateIso = :dateIso ORDER BY id DESC")
    fun observeWaterLogsForDate(dateIso: String): Flow<List<WaterLogEntity>>

    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_logs WHERE dateIso = :dateIso")
    fun observeWaterTotalMl(dateIso: String): Flow<Int>

    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_logs WHERE dateIso = :dateIso")
    suspend fun getWaterTotalMl(dateIso: String): Int

    @Insert
    suspend fun insertWaterLog(log: WaterLogEntity): Long

    @Query("DELETE FROM water_logs WHERE id = :id")
    suspend fun deleteWaterLog(id: Long)

    @Query("DELETE FROM water_logs WHERE id = (SELECT id FROM water_logs WHERE dateIso = :dateIso ORDER BY id DESC LIMIT 1)")
    suspend fun deleteLatestWaterLogForDate(dateIso: String)
}

@Dao
interface HabitCampaignDao {
    @Query("SELECT * FROM habits WHERE isActive = 1 ORDER BY isMinimumViable DESC, category")
    fun observeActiveHabits(): Flow<List<HabitEntity>>

    @Query("SELECT * FROM habits WHERE isActive = 1 ORDER BY isMinimumViable DESC, category")
    suspend fun getActiveHabitsList(): List<HabitEntity>

    @Query("SELECT * FROM habits ORDER BY isActive DESC, category")
    fun observeAllHabits(): Flow<List<HabitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabit(habit: HabitEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHabits(habits: List<HabitEntity>)

    @Query("UPDATE habits SET xpReward = :xpReward WHERE id = :id")
    suspend fun updateHabitXpReward(id: String, xpReward: Int)

    @Query("SELECT * FROM habit_logs WHERE dateIso = :dateIso")
    fun observeHabitLogsForDate(dateIso: String): Flow<List<HabitLogEntity>>

    @Query("SELECT * FROM habit_logs WHERE dateIso = :dateIso")
    suspend fun getHabitLogsForDateList(dateIso: String): List<HabitLogEntity>

    @Query("SELECT * FROM habit_logs WHERE habitId = :habitId AND dateIso = :dateIso LIMIT 1")
    suspend fun getHabitLog(habitId: String, dateIso: String): HabitLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabitLog(log: HabitLogEntity)

    @Query("SELECT * FROM campaign_state WHERE id = 1")
    fun observeCampaign(): Flow<CampaignStateEntity?>

    @Query("SELECT * FROM campaign_state WHERE id = 1")
    suspend fun getCampaign(): CampaignStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCampaign(state: CampaignStateEntity)

    @Query("SELECT * FROM streak_days ORDER BY dateIso DESC LIMIT 30")
    fun observeRecentStreakDays(): Flow<List<StreakDayEntity>>

    @Query("SELECT * FROM streak_days WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getStreakDay(dateIso: String): StreakDayEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStreakDay(day: StreakDayEntity)

    @Insert
    suspend fun insertXpEvent(event: XpLedgerEntity)

    @Query("SELECT COUNT(*) FROM xp_ledger WHERE dateIso = :dateIso AND source LIKE :sourcePrefix || '%'")
    suspend fun countXpEventsForDateAndSource(dateIso: String, sourcePrefix: String): Int

    @Query("SELECT * FROM xp_ledger ORDER BY id DESC LIMIT 30")
    fun observeXpLedger(): Flow<List<XpLedgerEntity>>

    @Query("SELECT * FROM achievements ORDER BY unlocked DESC, id")
    fun observeAchievements(): Flow<List<AchievementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievements(items: List<AchievementEntity>)

    @Query("SELECT * FROM daily_checkins ORDER BY dateIso DESC LIMIT 30")
    fun observeRecentCheckIns(): Flow<List<DailyCheckInEntity>>

    @Query("SELECT * FROM daily_checkins WHERE dateIso = :dateIso")
    fun observeCheckIn(dateIso: String): Flow<DailyCheckInEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckIn(checkIn: DailyCheckInEntity)
}

@Dao
interface AbstinenceDao {
    @Query("SELECT * FROM abstinence_state WHERE id = 1")
    fun observeState(): Flow<AbstinenceStateEntity?>

    @Query("SELECT * FROM abstinence_state WHERE id = 1")
    suspend fun getState(): AbstinenceStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertState(state: AbstinenceStateEntity)

    @Query("SELECT * FROM urge_logs ORDER BY id DESC LIMIT 30")
    fun observeUrges(): Flow<List<UrgeLogEntity>>

    @Insert
    suspend fun insertUrge(urge: UrgeLogEntity)

    @Query("SELECT * FROM lapse_reflections ORDER BY id DESC LIMIT 20")
    fun observeLapses(): Flow<List<LapseReflectionEntity>>

    @Insert
    suspend fun insertLapse(lapse: LapseReflectionEntity)

    @Query("DELETE FROM urge_logs")
    suspend fun clearAllUrges()

    @Query("DELETE FROM lapse_reflections")
    suspend fun clearAllLapses()
}

@Dao
interface CoachDao {
    @Query("SELECT * FROM coach_messages ORDER BY id ASC")
    fun observeMessages(): Flow<List<CoachMessageEntity>>

    @Insert
    suspend fun insertMessage(msg: CoachMessageEntity)

    @Query("DELETE FROM coach_messages")
    suspend fun clearMessages()

    @Query("SELECT * FROM coach_recommendations ORDER BY CASE WHEN status='pending' THEN 0 ELSE 1 END, id DESC")
    fun observeRecommendations(): Flow<List<CoachRecommendationEntity>>

    @Insert
    suspend fun insertRecommendation(rec: CoachRecommendationEntity): Long

    @Query("UPDATE coach_recommendations SET status = :status WHERE id = :id")
    suspend fun updateRecommendationStatus(id: Long, status: String)

    @Query("SELECT * FROM coach_memory ORDER BY id DESC")
    fun observeMemory(): Flow<List<CoachMemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMemory(item: CoachMemoryEntity)

    @Query("DELETE FROM coach_memory WHERE id = :id")
    suspend fun deleteMemory(id: Long)

    @Query("DELETE FROM coach_memory")
    suspend fun clearAllMemory()
}
