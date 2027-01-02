package com.arise.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "Challenger",
    val age: Int = 22,
    val heightCm: Int = 165, // Conservative barefoot height (165 cm; InBody sheet mis-entered 157 cm)
    val currentWeightKg: Float = 78.4f, // InBody 260S baseline (2027-01-02)
    val targetWeightKg: Float = 63.0f, // Lean athletic target for 165 cm (~14–16% BF, SMM ~29–30 kg)
    val primaryGoal: String = "Drop Visceral Fat & Build Leg Muscle",
    val gymConfirmed: Boolean = true, // Cult Elite active!
    val gymName: String = "Cult Elite (Active)",
    val trainingDaysPerWeek: Int = 6, // 6-day Anti-Rush 2x-Legs + Visceral-Fat Shred Split
    val preferredWorkoutTime: String = "07:00",
    val officeDaysCsv: String = "1,3,5", // Mon, Wed, Fri (ISO 1=Mon..7=Sun)
    val officeLunchTime: String = "13:30",
    val vegDaysCsv: String = "2,6", // Tuesday, Saturday strictly vegetarian
    val hasWheyProtein: Boolean = false,
    val gradualProteinTargetG: Int = 120, // ~2.45g/kg FFM (~49.1 kg) to build legs while cutting belly fat
    val dailyCalorieTarget: Int = 1650, // Conservative cut for 165 cm, 78.4 kg, Age 22 (~550 kcal deficit)
    val dailyWaterLiters: Float = 4.0f,
    val dailyStepTarget: Int = 10000, // High-NEAT visceral fat burner
    val sleepTargetTime: String = "23:00",
    val wakeTargetTime: String = "06:30",
    val monthlyFoodBudgetInr: Int = 4000,
    val allergiesNotes: String = "",
    val calfRecoveryMode: Boolean = true,
    val privateMedicationNote: String = "Finasteride 1 mg (Private — never auto-shared)",
    val onboardingConfirmed: Boolean = false,
    // Privacy, Live Gemini API & Cloud Bridge settings
    val geminiApiKey: String = "",
    val geminiModel: String = "gemini-2.5-flash",
    val backendBaseUrl: String = "http://10.0.2.2:8787",
    val pairingToken: String = "arise-local-dev-token",
    val syncFitness: Boolean = true,
    val syncNutrition: Boolean = true,
    val syncLifestyle: Boolean = true,
    val syncProgress: Boolean = true,
    val syncHealthPrivate: Boolean = false, // OFF by default
    val syncAbstinencePrivate: Boolean = false, // OFF by default
    val aiConsentGranted: Boolean = false,
    val quietHoursStart: String = "22:30",
    val quietHoursEnd: String = "06:30"
)

@Entity(tableName = "exercises")
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val primaryMuscle: String,
    val equipment: String, // gym | dumbbell | bodyweight
    val defaultSets: Int,
    val repRangeMin: Int,
    val repRangeMax: Int,
    val restSeconds: Int,
    val instructions: String,
    val substituteId: String?,
    val isCalfOrLowerLeg: Boolean = false
)

@Entity(tableName = "workout_templates")
data class WorkoutTemplateEntity(
    @PrimaryKey val id: String,
    val dayName: String, // e.g., "Full Body A (Push + Legs)", "Full Body B (Pull + Calves)", "Full Body C (Athletic)"
    val dayOfWeek: Int, // 1=Mon..7=Sun
    val mode: String, // gym | home
    val exerciseIdsCsv: String,
    val warmupNotes: String,
    val estimatedMinutes: Int
)

@Entity(tableName = "workout_sessions")
data class WorkoutSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val templateId: String,
    val title: String,
    val durationMinutes: Int,
    val totalVolumeKg: Float,
    val totalSets: Int,
    val perceivedEffort: Int, // 1-10 RPE
    val calfSoreness: Int, // 0-10
    val notes: String,
    val xpAwarded: Int,
    val syncedToCloud: Boolean = false
)

@Entity(tableName = "workout_sets")
data class WorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val exerciseId: String,
    val exerciseName: String,
    val setNumber: Int,
    val weightKg: Float,
    val reps: Int,
    val rpe: Float,
    val dateIso: String
)

@Entity(tableName = "active_workout_sets")
data class ActiveWorkoutSetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val templateId: String,
    val exerciseId: String,
    val exerciseName: String,
    val setNumber: Int,
    val weightKg: Float,
    val reps: Int,
    val rpe: Float,
    val dateIso: String
)

@Entity(tableName = "run_sessions")
data class RunSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val sessionType: String, // walk | run_walk | easy_run | tempo_5k | cycling
    val distanceKm: Float,
    val durationMinutes: Int,
    val paceMinPerKm: Float,
    val perceivedEffort: Int, // 1-10
    val calfDiscomfort: Int, // 0-10 (triggers safety warning if >= 7)
    val notes: String,
    val xpAwarded: Int,
    val avgHeartRateBpm: Int? = null,
    val maxHeartRateBpm: Int? = null,
    val source: String = "manual", // manual | health_connect
    val healthConnectId: String? = null
)

@Entity(tableName = "water_logs")
data class WaterLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val amountMl: Int,
    val timestampIso: String
)

@Entity(tableName = "pg_menu_days")
data class PgMenuDayEntity(
    @PrimaryKey val dayOfWeek: Int, // 1=Mon..7=Sun
    val dayLabel: String,
    val breakfastName: String,
    val breakfastKcal: Int,
    val breakfastProteinG: Int,
    val breakfastCarbsG: Int,
    val breakfastFatG: Int,
    val dinnerName: String,
    val dinnerKcal: Int,
    val dinnerProteinG: Int,
    val dinnerCarbsG: Int,
    val dinnerFatG: Int,
    val isDefaultVegDay: Boolean
)

@Entity(tableName = "food_items")
data class FoodItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val portionLabel: String,
    val kcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val isVegetarian: Boolean,
    val approxCostInr: Int,
    val category: String, // pg | office | protein_addon | outside
    val digestionNote: String = ""
)

@Entity(tableName = "meal_logs")
data class MealLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val mealSlot: String, // breakfast | lunch | snack | dinner | outside
    val foodName: String,
    val portionLabel: String,
    val kcal: Int,
    val proteinG: Int,
    val carbsG: Int,
    val fatG: Int,
    val isOutsideFood: Boolean = false,
    val isEstimate: Boolean = true,
    val dietPlanSlotId: String? = null
)

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String, // fitness | nutrition | discipline | focus | recovery
    val xpReward: Int,
    val isMinimumViable: Boolean,
    val isActive: Boolean = true,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0
)

@Entity(tableName = "habit_logs")
data class HabitLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: String,
    val dateIso: String,
    val completed: Boolean
)

@Entity(tableName = "campaign_state")
data class CampaignStateEntity(
    @PrimaryKey val id: Int = 1,
    val startDateIso: String,
    val seasonNumber: Int = 1, // Season 1 = 66-Day Reset; Season 2+ = Infinite Day 67+ progression!
    val currentDay: Int = 1,
    val totalXp: Int = 0,
    val level: Int = 1, // NEVER decreases
    val rankTitle: String = "Initiate I",
    val activeAvatarTheme: String = "Obsidian Forge",
    val strStat: Int = 20,
    val endStat: Int = 20,
    val disStat: Int = 20,
    val nutStat: Int = 20,
    val focStat: Int = 20,
    val recStat: Int = 20,
    val overallStreak: Int = 0,
    val bestOverallStreak: Int = 0,
    val lastActiveDateIso: String = "",
    val lastCelebratedLevel: Int = 1,
    val streakFreezesAvailable: Int = 1, // Earned every 7 consecutive days (max 2, never paid!)
    val streakLitTodayDateIso: String = "",
    val lastFreezeEarnedStreak: Int = 0
)

@Entity(tableName = "streak_days")
data class StreakDayEntity(
    @PrimaryKey val dateIso: String,
    val status: String, // LIT | FROZEN | MISSED
    val actionsCompleted: Int = 1,
    val multiplierApplied: Float = 1.0f
)

@Entity(tableName = "xp_ledger")
data class XpLedgerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val source: String,
    val xpDelta: Int,
    val statAffected: String
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val rewardUnlock: String,
    val unlocked: Boolean = false,
    val unlockedDateIso: String? = null
)

@Entity(tableName = "abstinence_state")
data class AbstinenceStateEntity(
    @PrimaryKey val id: Int = 1,
    val streakStartDateIso: String,
    val consecutiveDays: Int = 0,
    val longestStreakDays: Int = 0,
    val totalCleanDays: Int = 0,
    val lastCheckInDateIso: String = "",
    val dailyCommitmentSigned: Boolean = false
)

@Entity(tableName = "urge_logs")
data class UrgeLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampIso: String,
    val triggerTag: String, // alone | weekend | late_night_phone | bed_with_phone | unstructured | disrupted_sleep
    val intensity: Int, // 1-10
    val actionTaken: String, // left_room | short_walk | focus_session | phone_free_bed | workout
    val outcomeResisted: Boolean,
    val privateNote: String
)

@Entity(tableName = "lapse_reflections")
data class LapseReflectionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val dateIso: String,
    val triggerTag: String,
    val whatLedToIt: String,
    val immediateRecoveryAction: String,
    val perceivedEnergy: Int, // 1-5 subjective
    val perceivedFocus: Int, // 1-5 subjective
    val perceivedSleep: Int, // 1-5 subjective
    val perceivedMotivation: Int, // 1-5 subjective
    val perceivedWorkoutReadiness: Int // 1-5 subjective
)

@Entity(tableName = "daily_checkins")
data class DailyCheckInEntity(
    @PrimaryKey val dateIso: String,
    val weightKg: Float?,
    val sleepHours: Float,
    val energyLevel: Int, // 1-5
    val steps: Int,
    val waterLiters: Float,
    val isOfficeDay: Boolean,
    val isBusyDayMvd: Boolean,
    val calfDiscomfort: Int, // 0-10
    val dailyReflection: String
)

@Entity(tableName = "coach_messages")
data class CoachMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampIso: String,
    val sender: String, // user | coach
    val mode: String, // chat | problem_solving | daily_review | weekly_review | proactive
    val summary: String,
    val fullBody: String,
    val observedPatterns: String,
    val confidenceNote: String,
    val isOfflineFallback: Boolean = false
)

@Entity(tableName = "coach_recommendations")
data class CoachRecommendationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdIso: String,
    val category: String, // workout | nutrition | schedule | habit | recovery
    val title: String,
    val whatToChange: String,
    val whyChange: String,
    val supportingData: String,
    val expectedOutcome: String,
    val isTemporary: Boolean,
    val status: String = "pending" // pending | approved | rejected
)

@Entity(tableName = "coach_memory")
data class CoachMemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // goal | training | nutrition | schedule | struggle | preference
    val factText: String,
    val updatedIso: String
)
