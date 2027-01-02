package com.arise.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.LocalDate

@Database(
    entities = [
        UserProfileEntity::class,
        ExerciseEntity::class,
        WorkoutTemplateEntity::class,
        WorkoutSessionEntity::class,
        WorkoutSetEntity::class,
        ActiveWorkoutSetEntity::class,
        RunSessionEntity::class,
        WaterLogEntity::class,
        PgMenuDayEntity::class,
        FoodItemEntity::class,
        MealLogEntity::class,
        HabitEntity::class,
        HabitLogEntity::class,
        CampaignStateEntity::class,
        StreakDayEntity::class,
        XpLedgerEntity::class,
        AchievementEntity::class,
        AbstinenceStateEntity::class,
        UrgeLogEntity::class,
        LapseReflectionEntity::class,
        DailyCheckInEntity::class,
        CoachMessageEntity::class,
        CoachRecommendationEntity::class,
        CoachMemoryEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class ApexDatabase : RoomDatabase() {
    abstract fun userProfileDao(): UserProfileDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun nutritionDao(): NutritionDao
    abstract fun habitCampaignDao(): HabitCampaignDao
    abstract fun abstinenceDao(): AbstinenceDao
    abstract fun coachDao(): CoachDao

    companion object {
        @Volatile
        private var INSTANCE: ApexDatabase? = null

        /**
         * Explicit non-destructive SQL migration from v2 -> v3:
         * Preserves ALL user profile, workout history, meals, XP, streaks, and private logs across updates!
         */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `active_workout_sets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `templateId` TEXT NOT NULL,
                        `exerciseId` TEXT NOT NULL,
                        `exerciseName` TEXT NOT NULL,
                        `setNumber` INTEGER NOT NULL,
                        `weightKg` REAL NOT NULL,
                        `reps` INTEGER NOT NULL,
                        `rpe` REAL NOT NULL,
                        `dateIso` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        /**
         * Explicit non-destructive SQL migration from v3 -> v4:
         * Adds persistent water_logs table (for in-app tracker + Android Home-Screen Widget)
         * and Health Connect / Heart Rate columns to run_sessions with ZERO data loss.
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `water_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `dateIso` TEXT NOT NULL,
                        `amountMl` INTEGER NOT NULL,
                        `timestampIso` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `run_sessions` ADD COLUMN `avgHeartRateBpm` INTEGER")
                db.execSQL("ALTER TABLE `run_sessions` ADD COLUMN `maxHeartRateBpm` INTEGER")
                db.execSQL("ALTER TABLE `run_sessions` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'manual'")
                db.execSQL("ALTER TABLE `run_sessions` ADD COLUMN `healthConnectId` TEXT")
            }
        }

        /**
         * Explicit non-destructive SQL migration from v4 -> v5:
         * Adds Duolingo-style streak_days history table + earned streak freezes & flame tracking
         * to campaign_state with ZERO data loss.
         */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `streak_days` (
                        `dateIso` TEXT NOT NULL,
                        `status` TEXT NOT NULL,
                        `actionsCompleted` INTEGER NOT NULL,
                        `multiplierApplied` REAL NOT NULL,
                        PRIMARY KEY(`dateIso`)
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `campaign_state` ADD COLUMN `streakFreezesAvailable` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `campaign_state` ADD COLUMN `streakLitTodayDateIso` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `campaign_state` ADD COLUMN `lastFreezeEarnedStreak` INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): ApexDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApexDatabase::class.java,
                    "arise_v1.db"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object ApexSeeder {
    suspend fun seedIfNeeded(db: ApexDatabase) {
        val today = LocalDate.now().toString()
        val existingProfile = db.userProfileDao().getProfile()
        if (existingProfile == null) {
            db.userProfileDao().upsert(UserProfileEntity())
        } else {
            var updatedProf = existingProfile
            if (updatedProf.dailyCalorieTarget >= 1800 || updatedProf.heightCm == 164 || updatedProf.age == 25) {
                updatedProf = updatedProf.copy(
                    age = 22,
                    heightCm = 157,
                    currentWeightKg = 78.4f,
                    targetWeightKg = 58.0f,
                    primaryGoal = "Drop Visceral Fat (17→<8) & Build Leg Muscle",
                    dailyCalorieTarget = 1500,
                    gradualProteinTargetG = 115,
                    dailyStepTarget = 10000
                )
            }
            if (updatedProf.dailyWaterLiters == 3.0f) {
                updatedProf = updatedProf.copy(dailyWaterLiters = 4.0f)
            }
            if (!updatedProf.gymConfirmed || updatedProf.gymName.contains("Pending", ignoreCase = true) || updatedProf.trainingDaysPerWeek < 6) {
                updatedProf = updatedProf.copy(
                    gymConfirmed = true,
                    gymName = "Cult Elite (Active)",
                    trainingDaysPerWeek = 6
                )
            }
            if (updatedProf != existingProfile) {
                db.userProfileDao().upsert(updatedProf)
            }
        }
        if (db.habitCampaignDao().getCampaign() == null) {
            db.habitCampaignDao().upsertCampaign(
                CampaignStateEntity(startDateIso = today, lastActiveDateIso = today)
            )
        }
        if (db.abstinenceDao().getState() == null) {
            db.abstinenceDao().upsertState(
                AbstinenceStateEntity(streakStartDateIso = today, consecutiveDays = 0, lastCheckInDateIso = today)
            )
        }
        if (db.workoutDao().getAllExercises().isEmpty()) {
            db.workoutDao().insertExercises(defaultExercises())
            db.workoutDao().insertTemplates(defaultTemplates())
            db.coachDao().upsertMemory(
                CoachMemoryEntity(
                    6,
                    "training",
                    "Has a pull-up bar in room; cannot do a strict pull-up yet — building toward first strict pull-up using 5s slow negatives + scapular pull-ups + dead hangs.",
                    today
                )
            )
        } else {
            // Non-destructive update: migrate Doorframe/Towel Row -> Room Bar Pull-Up Negatives & Scapular Pull-Ups
            db.workoutDao().insertExercises(
                listOf(
                    ExerciseEntity(
                        "pullup_negatives",
                        "Pull-Up Negatives (5s Slow Lower)",
                        "Back",
                        "bodyweight",
                        3,
                        4,
                        6,
                        90,
                        "Step/jump to chin over bar, pause 1s at top, lower slowly over 4–5 sec to full hang. Fastest path to your first strict pull-up.",
                        "lat_pulldown"
                    ),
                    ExerciseEntity(
                        "scapular_pullup_hang",
                        "Scapular Pull-Ups + 15s Dead Hang",
                        "Back",
                        "bodyweight",
                        3,
                        6,
                        10,
                        60,
                        "Hang straight on room bar, pull shoulder blades down & back without bending elbows, hold 1s, finish set with 15s dead hang for grip & posture.",
                        "cable_row"
                    )
                )
            )
            db.workoutDao().insertTemplates(defaultTemplates())
            db.coachDao().upsertMemory(
                CoachMemoryEntity(
                    6,
                    "training",
                    "Has a pull-up bar in room; cannot do a strict pull-up yet — building toward first strict pull-up using 5s slow negatives + scapular pull-ups + dead hangs.",
                    today
                )
            )
        }
        db.coachDao().upsertMemory(
            CoachMemoryEntity(
                7,
                "training",
                "InBody 260S (2027-01-02): 157cm, Age 22, 78.4kg, SMM 24.7kg, Body Fat 33.9kg (43.2%), Visceral Fat Level 17, WHR 1.01, BMR 1332 kcal, Legs UNDER-muscled (6.51/6.53kg). Plan: 1500 kcal / 115g P / 10k steps + 6-day Cult Elite 2x-Legs + Zone-2 Cycling/Incline Walk (Mon Pull+Cardio, Tue Legs A Quads/Glutes, Wed Chest/Shoulders+Cardio, Thu Legs B Hamstrings/Glutes/Calves, Fri Upper Pull+Cycling, Sat Upper Push+Zone-2 Cardio, Sun Rest).",
                today
            )
        )
        if (db.nutritionDao().getPgMenuForDay(1) == null) {
            db.nutritionDao().insertPgMenu(defaultPgMenu())
            db.nutritionDao().insertFoodItems(defaultFoodCatalog())
        }
        if (db.habitCampaignDao().getActiveHabitsList().isEmpty()) {
            db.habitCampaignDao().insertHabits(defaultHabits())
        } else {
            // Non-destructive XP rebalance: tighten seeded habit XP (5–7 XP) while preserving every streak!
            defaultHabits().forEach { h ->
                db.habitCampaignDao().updateHabitXpReward(h.id, h.xpReward)
            }
        }
        db.habitCampaignDao().upsertAchievements(defaultAchievements())

        // Initial structured coach memory from user's known profile (editable & deletable)
        val existingMem = db.coachDao().observeMemory()
        // Seed once using profile check
        if (db.workoutDao().getRecentSessions().isEmpty() && db.nutritionDao().getMealsForDate(today).isEmpty()) {
            val defaultMem = listOf(
                CoachMemoryEntity(1, "goal", "Primary physique goal: Lean, athletic, visibly defined (76.7kg -> ~70kg, 5'4.5\"). Avoid excessive bodybuilding volume.", today),
                CoachMemoryEntity(2, "nutrition", "PG fixed weekly menu. Strictly vegetarian on Tuesday & Saturday. Office lunch (Salad + Curd) ~1:30 PM on office days.", today),
                CoachMemoryEntity(3, "nutrition", "No whey currently. Ramp protein gradually to avoid digestive discomfort using eggs, chicken, soya chunks, paneer, curd, dal.", today),
                CoachMemoryEntity(4, "training", "Returning after exam/travel break; calves & legs feel weaker. Use gradual re-entry 3x/wk full-body + progressive run/walk.", today),
                CoachMemoryEntity(5, "schedule", "Office 3 days/week helps routine. Extended alone time, unstructured weekends, and late-night phone in bed are high-risk periods.", today)
            )
            defaultMem.forEach { db.coachDao().upsertMemory(it) }
        }
    }

    private fun defaultExercises() = listOf(
        ExerciseEntity("incline_db_press", "Incline Dumbbell Press", "Chest", "gym", 3, 8, 12, 90, "30° bench, control 2s descent, drive elbows smoothly without flaring.", "push_up"),
        ExerciseEntity("lat_pulldown", "Lat Pulldown / Assisted Pull-Up", "Back", "gym", 3, 8, 12, 90, "Pull chest toward bar, depress shoulder blades, pause 1s at bottom.", "pullup_negatives"),
        ExerciseEntity("goblet_squat", "Goblet / Barbell Squat", "Legs", "gym", 3, 8, 10, 120, "Brace core, knees track toes, full controlled depth.", "bulgarian_split_squat"),
        ExerciseEntity("rdl_db", "Romanian Deadlift (DB)", "Hamstrings", "gym", 3, 8, 12, 90, "Hinge at hips with soft knees, feel hamstring stretch, squeeze glutes up.", "glute_bridge"),
        ExerciseEntity("ohp_db", "Seated Dumbbell Overhead Press", "Shoulders", "gym", 3, 8, 12, 90, "Ribs down, press vertically, avoid lower-back arch.", "pike_push_up"),
        ExerciseEntity("cable_row", "Seated Cable / Dumbbell Row", "Back", "gym", 3, 10, 12, 75, "Pull to lower ribs, squeeze mid-back for athletic posture.", "band_or_towel_row"),
        ExerciseEntity("standing_calf_raise", "Standing Calf Raise (Slow Tempo)", "Calves", "gym", 3, 12, 15, 60, "2s pause at full stretch, full rise onto big toe. Essential for running return.", "single_leg_calf_raise", isCalfOrLowerLeg = true),
        ExerciseEntity("tibialis_raise", "Wall Tibialis Raise", "Lower Leg", "bodyweight", 2, 15, 20, 45, "Back against wall, heels 1 ft out, lift toes high to protect shins & calves.", null, isCalfOrLowerLeg = true),
        ExerciseEntity("dead_bug_plank", "RKC Plank / Dead Bug", "Core", "bodyweight", 3, 30, 45, 45, "Brace abs hard, posterior pelvic tilt, steady breathing.", null),
        // Home / Bodyweight equivalents
        ExerciseEntity("push_up", "Tempo Push-Up", "Chest", "bodyweight", 3, 10, 15, 75, "2s down, chest near floor, crisp lockout.", "incline_db_press"),
        ExerciseEntity("bulgarian_split_squat", "Bulgarian Split Squat", "Legs", "bodyweight", 3, 8, 12, 90, "Rear foot elevated on bed/chair, vertical shin, control balance.", "goblet_squat"),
        ExerciseEntity("pullup_negatives", "Pull-Up Negatives (5s Slow Lower)", "Back", "bodyweight", 3, 4, 6, 90, "Step/jump to chin over bar, pause 1s at top, lower slowly over 4–5 sec to full hang. Fastest path to your first strict pull-up.", "lat_pulldown"),
        ExerciseEntity("scapular_pullup_hang", "Scapular Pull-Ups + 15s Dead Hang", "Back", "bodyweight", 3, 6, 10, 60, "Hang straight on room bar, pull shoulder blades down & back without bending elbows, hold 1s, finish set with 15s dead hang for grip & posture.", "cable_row"),
        ExerciseEntity("pike_push_up", "Pike Push-Up", "Shoulders", "bodyweight", 3, 8, 12, 75, "Hips high, lower crown of head forward of hands.", "ohp_db"),
        ExerciseEntity("single_leg_calf_raise", "Single-Leg Step Calf Raise", "Calves", "bodyweight", 3, 12, 15, 45, "Hold railing for balance, slow eccentric for tendon resilience.", "standing_calf_raise", isCalfOrLowerLeg = true),
        ExerciseEntity("glute_bridge", "Single-Leg Glute Bridge", "Hamstrings", "bodyweight", 3, 12, 15, 60, "Drive through heel, full hip extension without lumbar arch.", "rdl_db")
    )

    private fun defaultTemplates() = listOf(
        // 6-Day InBody Recomp & Visceral-Fat Shred Split (2x/wk Legs on Tue & Thu + Anti-Rush Mon Pull + Zone-2 Cardio!)
        WorkoutTemplateEntity(
            "gym_fb_a",
            "Mon Anti-Rush · Back, Pull-Ups & Zone-2 Cardio",
            1,
            "gym",
            "lat_pulldown,cable_row,pullup_negatives,scapular_pullup_hang,dead_bug_plank",
            "Beats Mon chest rush! Finish with 15–20m Zone-2 Incline Walk or Medium Cycling (visceral fat burn)",
            55
        ),
        WorkoutTemplateEntity(
            "gym_d2_tue",
            "Tue Legs A · Quads, Glutes & Calves (Fix Under-Legs)",
            2,
            "gym",
            "goblet_squat,bulgarian_split_squat,glute_bridge,standing_calf_raise,tibialis_raise",
            "Priority #1 for InBody (Legs 6.5kg Under): 5m light spin + hip/ankle mobility. Builds metabolism!",
            55
        ),
        WorkoutTemplateEntity(
            "gym_fb_b",
            "Wed Open-Bench · Chest, Shoulders & Cardio",
            3,
            "gym",
            "incline_db_press,ohp_db,push_up,pike_push_up,dead_bug_plank",
            "Benches are free mid-week! Finish with 15–20m Medium Cycling or Incline Walk",
            55
        ),
        WorkoutTemplateEntity(
            "gym_fb_c",
            "Thu Legs B · Hamstrings, Glutes & Lower-Leg Armor",
            4,
            "gym",
            "rdl_db,goblet_squat,bulgarian_split_squat,standing_calf_raise,tibialis_raise",
            "2nd weekly leg hit (48h post-Tue): 5m brisk walk + hip hinge warmup. Drives SMM up & burns belly fat!",
            55
        ),
        WorkoutTemplateEntity(
            "gym_d5_fri",
            "Fri Shred · Back, Pull-Ups & Zone-2 Cycling",
            5,
            "gym",
            "lat_pulldown,pullup_negatives,cable_row,scapular_pullup_hang,dead_bug_plank",
            "Upper Pull + 20m Zone-2 Medium Cycling finisher (visceral fat melts fastest in Zone 2!)",
            55
        ),
        WorkoutTemplateEntity(
            "gym_d6_sat",
            "Sat Visceral Burn · Upper Push + 25m Zone-2 Cardio",
            6,
            "gym",
            "incline_db_press,ohp_db,push_up,dead_bug_plank",
            "Short crisp Push lifts + 25–30m Medium Cycling or Incline Treadmill Walk (HR 125–145 bpm)",
            55
        ),
        // Home Room Pull-Up Bar Split (Backup whenever skipping gym)
        WorkoutTemplateEntity(
            "home_fb_a",
            "Mon Home · Pull-Up Bar, Back & Core",
            1,
            "home",
            "pullup_negatives,scapular_pullup_hang,glute_bridge,dead_bug_plank,tibialis_raise",
            "3m brisk march + shoulder dislocates + 2×10s dead hangs + core brace",
            35
        ),
        WorkoutTemplateEntity(
            "home_fb_b",
            "Wed Home · Push, Shoulders & Core",
            3,
            "home",
            "push_up,pike_push_up,scapular_pullup_hang,dead_bug_plank",
            "3m brisk march + wrist warmup + shoulder circles + scapular push-ups",
            35
        ),
        WorkoutTemplateEntity(
            "home_fb_c",
            "Thu Home Legs · Split Squat, Hinge & Calves",
            4,
            "home",
            "bulgarian_split_squat,glute_bridge,goblet_squat,single_leg_calf_raise,tibialis_raise",
            "3m brisk march + ankle mobility + leg swings + glute activation",
            35
        )
    )

    // User's exact weekly PG food schedule!
    private fun defaultPgMenu() = listOf(
        PgMenuDayEntity(1, "Monday", "Idli (3-4 pcs) + Sambar/Chutney", 360, 10, 68, 4, "Dal with Aloo + 2 Roti / Rice", 490, 14, 78, 12, false),
        PgMenuDayEntity(2, "Tuesday", "Aloo Puri (3 puris + sabzi)", 520, 9, 68, 22, "Dal & Tori + 2 Roti", 430, 13, 66, 11, true),
        PgMenuDayEntity(3, "Wednesday", "Dosa (2 plain/masala) + Sambar", 410, 10, 64, 12, "Rajma + Rice/Roti", 510, 18, 82, 10, false),
        PgMenuDayEntity(4, "Thursday", "Paratha (2 stuffed/plain) + Curd", 480, 12, 62, 18, "Whole Moong Dal + 2 Roti", 450, 19, 68, 9, false),
        PgMenuDayEntity(5, "Friday", "Besan Cheela (2 pcs)", 350, 16, 44, 11, "Chole + 2 Roti / Rice", 520, 18, 78, 13, false),
        PgMenuDayEntity(6, "Saturday", "Aloo Sabji with Roti (2-3)", 440, 10, 72, 11, "Yellow Rice with Vegetables", 470, 11, 84, 9, true),
        PgMenuDayEntity(7, "Sunday", "Pulihora Rice (1 bowl)", 430, 8, 76, 10, "Chicken Curry with Rice or Roti", 560, 32, 62, 18, false)
    )

    // Affordable, practical Indian protein & meal catalog
    private fun defaultFoodCatalog() = listOf(
        FoodItemEntity("office_lunch", "Office Lunch: Salad + Curd Bowl", "1 plate salad + 200g curd", 210, 10, 20, 8, true, 0, "office", "Light, gut-friendly base — pair with protein add-on"),
        FoodItemEntity("boiled_eggs_3", "Boiled Eggs (3 whole)", "3 eggs", 215, 18, 2, 15, false, 24, "protein_addon", "Easy digestion, high bioavailable protein"),
        FoodItemEntity("egg_whites_4", "Boiled Egg Whites (4)", "4 whites", 68, 14, 1, 0, false, 32, "protein_addon", "Ultra-lean protein boost (~70 kcal)"),
        FoodItemEntity("chicken_breast_150", "Grilled / Boiled Chicken Breast", "150g cooked", 245, 42, 0, 6, false, 75, "protein_addon", "Best lean protein on non-veg days"),
        FoodItemEntity("soya_chunks_40", "Boiled Soya Chunks (40g dry)", "40g dry (soak & squeeze well)", 138, 21, 13, 1, true, 12, "protein_addon", "Keep <=40g dry/day initially for comfortable digestion"),
        FoodItemEntity("paneer_100", "Low-Fat / Regular Paneer Bhurji", "100g", 265, 18, 4, 20, true, 45, "protein_addon", "Great Tue/Sat vegetarian protein option"),
        FoodItemEntity("tofu_120", "Sautéed Tofu Cubes", "120g", 145, 16, 3, 8, true, 40, "protein_addon", "Lighter on stomach than paneer on veg days"),
        FoodItemEntity("curd_250", "Plain Curd / Dahi", "250g bowl", 150, 9, 11, 8, true, 25, "protein_addon", "Probiotic — helps gut adapt to higher protein"),
        FoodItemEntity("roasted_chana_50", "Roasted Chana (Sattu / Snack)", "50g", 180, 10, 29, 3, true, 15, "protein_addon", "Cheap office snack"),
        FoodItemEntity("sprouted_moong", "Sprouted Whole Moong Salad", "1 bowl (100g)", 120, 9, 20, 1, true, 15, "protein_addon", "Lightly steamed is easier on digestion"),
        FoodItemEntity("whey_1_scoop", "Whey Protein (1 scoop, if bought)", "30g scoop", 120, 24, 3, 1, true, 70, "protein_addon", "Optional if you decide to buy whey later"),
        FoodItemEntity("outside_biryani", "Outside Meal: Chicken/Veg Biryani", "1 regular plate", 680, 26, 85, 24, false, 180, "outside", "Log honestly — no guilt, just return to normal next meal"),
        FoodItemEntity("outside_thali", "Outside Meal: Regular Indian Thali", "1 plate", 620, 18, 92, 18, true, 120, "outside", "Balanced normal meal")
    )

    private fun defaultHabits() = listOf(
        HabitEntity("h_morning_water", "Morning Hydration + 5-Min Mobility", "fitness", 5, isMinimumViable = true),
        HabitEntity("h_protein_target", "Hit Gradual Protein Target (PG + Add-on)", "nutrition", 7, isMinimumViable = true),
        HabitEntity("h_steps", "8,000 Steps / Post-Dinner Walk", "fitness", 6, isMinimumViable = true),
        HabitEntity("h_phone_free_bed", "Phone-Free Bedtime (30m before sleep)", "discipline", 7, isMinimumViable = true),
        HabitEntity("h_deep_focus", "1 Deep Focus Block (25–45 min)", "focus", 5, isMinimumViable = false),
        HabitEntity("h_evening_review", "2-Min Evening Check-In & Tomorrow Plan", "recovery", 5, isMinimumViable = false)
    )

    private fun defaultAchievements() = listOf(
        AchievementEntity("ach_first_workout", "First Iron Logged", "Complete your first structured workout session", "Unlocks 'Steel Resolve' Title"),
        AchievementEntity("ach_calf_care", "Resilient Stride", "Log 3 gradual run/walk sessions with calf care", "Unlocks 'Trail Runner' Badge"),
        AchievementEntity("ach_veg_master", "Smart PG Fueler", "Hit protein target on a Vegetarian day (Tue/Sat)", "Unlocks 'Macro Tactician' Title"),
        AchievementEntity("ach_7_day_streak", "Week One Locked", "Maintain a 7-day consistency streak", "Unlocks 'Emerald Pulse' Accent"),
        AchievementEntity("ach_level_5", "Vanguard Tier", "Reach Level 5 through cumulative lifetime XP", "Unlocks 'Vanguard' Avatar Crest"),
        AchievementEntity("ach_day_66", "66-Day Reset Complete", "Finish Season 1 and unlock Season 2+ Infinite Progression", "Unlocks 'Apex Sovereign' Title + Season 2")
    )
}
