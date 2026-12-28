package com.arise.app.data.remote

import com.arise.app.data.db.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.TimeUnit

data class BridgeCoachReply(
    val online: Boolean,
    val providerLabel: String,
    val summary: String,
    val fullBody: String,
    val observedPatterns: String,
    val confidenceNote: String,
    val proposedRecommendation: CoachRecommendationEntity? = null,
    val tokenUsageSummary: String = ""
)

class CoachBridgeClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun syncSnapshot(
        profile: UserProfileEntity,
        sessions: List<WorkoutSessionEntity>,
        meals: List<MealLogEntity>,
        habits: List<HabitEntity>,
        campaign: CampaignStateEntity?,
        abstinence: AbstinenceStateEntity?
    ): Result<String> = withContext(Dispatchers.IO) {
        if (!profile.aiConsentGranted) {
            return@withContext Result.failure(IllegalStateException("AI sync consent not enabled"))
        }
        runCatching {
            val payload = buildContextJson(profile, sessions, meals, habits, campaign, abstinence, null)
            val req = Request.Builder()
                .url("${profile.backendBaseUrl.trimEnd('/')}/api/sync")
                .header("Authorization", "Bearer ${profile.pairingToken}")
                .post(payload.toString().toRequestBody(jsonMedia))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.string() ?: "Synced"
            }
        }
    }

    /**
     * Live AI Coach priority:
     * 1. Direct Google Gemini API (gemini-2.5-flash) if user entered their free Google AI Studio key.
     * 2. Personal Coaching Bridge (Railway / Local) if aiConsentGranted & bridge reachable.
     * 3. Honest setup prompt + dynamic data-backed fallback (never pretends to be live AI).
     */
    suspend fun askCoach(
        profile: UserProfileEntity,
        prompt: String,
        mode: String,
        history: List<CoachMessageEntity>,
        memories: List<CoachMemoryEntity>,
        sessions: List<WorkoutSessionEntity>,
        todayMeals: List<MealLogEntity>,
        habits: List<HabitEntity>,
        pgDay: PgMenuDayEntity?,
        campaign: CampaignStateEntity?,
        abstinence: AbstinenceStateEntity?
    ): BridgeCoachReply = withContext(Dispatchers.IO) {
        // 1. Live Direct Gemini API (Free Tier Google AI Studio key)
        if (profile.geminiApiKey.isNotBlank()) {
            val geminiRes = callGeminiDirect(
                profile, prompt, mode, history, memories, sessions, todayMeals, habits, pgDay, campaign, abstinence
            )
            if (geminiRes != null) return@withContext geminiRes
        }

        // 2. Cloud Bridge / Railway MCP Server
        if (profile.aiConsentGranted && profile.backendBaseUrl.isNotBlank()) {
            val remote = callCloudBridge(profile, prompt, mode)
            if (remote != null) return@withContext remote
        }

        // 3. Honest No-Key Setup Guidance + Real DB Snapshot
        val todayP = todayMeals.sumOf { it.proteinG }
        val todayKcal = todayMeals.sumOf { it.kcal }
        val lastSession = sessions.firstOrNull()
        BridgeCoachReply(
            online = false,
            providerLabel = "AI Key Required",
            summary = "Connect Free Gemini API Key for Live Coaching",
            fullBody = "Live conversational AI is not connected yet. Tap 'Set Gemini API Key' above and paste a free Google AI Studio key (gemini-2.5-flash) to unlock full real-time coaching on your actual data.\n\n" +
                "Live snapshot for your question (\"$prompt\"):\n" +
                "• Today (${pgDay?.dayLabel ?: "Today"}): ${if (pgDay?.isDefaultVegDay == true) "Strict Veg Day" else "Non-Veg Allowed"}\n" +
                "• Logged so far: ${todayP}g / ${profile.gradualProteinTargetG}g protein · $todayKcal / ${profile.dailyCalorieTarget} kcal\n" +
                "• Latest workout: ${lastSession?.let { "${it.title} (${it.totalVolumeKg.toInt()} kg, calf ${it.calfSoreness}/10)" } ?: "None logged yet"}\n" +
                "• Campaign: Season ${campaign?.seasonNumber ?: 1} · Day ${campaign?.currentDay ?: 1} · Level ${campaign?.level ?: 1}",
            observedPatterns = "API Key: Not configured · Bridge: Offline",
            confidenceNote = "Configure free Gemini API key (aistudio.google.com) to enable real AI reasoning."
        )
    }

    private fun callGeminiDirect(
        profile: UserProfileEntity,
        prompt: String,
        mode: String,
        history: List<CoachMessageEntity>,
        memories: List<CoachMemoryEntity>,
        sessions: List<WorkoutSessionEntity>,
        todayMeals: List<MealLogEntity>,
        habits: List<HabitEntity>,
        pgDay: PgMenuDayEntity?,
        campaign: CampaignStateEntity?,
        abstinence: AbstinenceStateEntity?
    ): BridgeCoachReply? = runCatching {
        val ctxJson = buildContextJson(profile, sessions, todayMeals, habits, campaign, abstinence, pgDay)
        val memSummary = memories.joinToString("\n") { "- [${it.category}] ${it.factText}" }

        val systemInstruction = """
            You are Arise Personal Transformation Coach built specifically for this user.
            You know their real body (~${profile.currentWeightKg}kg, ${profile.heightCm}cm, lean athletic goal), PG food schedule, Tue/Sat vegetarian rule, office lunch (Salad + Curd ~1:30 PM), gradual protein ramp (avoid digestive issues), and calf weakness returning to running.
            Rules:
            - Be direct, practical, honest, and specific to their actual logged numbers below. Never give generic motivational fluff.
            - Never shame or suggest starvation/punishment cardio after outside meals.
            - Never invent medical diagnoses or change medications. Recommend a physio/doctor for persistent pain.
            - Respond in strict JSON with keys:
              "summary": short 5-8 word headline,
              "observedPatterns": 1 sentence citing their actual logged stats/dates,
              "recommendation": actionable, conversational, specific coaching advice answering their exact question,
              "confidence": short note on what you observed vs any missing info,
              "proposedChange": null OR { "category": "workout|nutrition|schedule|recovery", "title": "...", "whatToChange": "...", "whyChange": "...", "supportingData": "...", "expectedOutcome": "...", "isTemporary": true }

            LONG-TERM MEMORY:
            $memSummary

            LIVE USER SNAPSHOT (privacy-filtered):
            $ctxJson
        """.trimIndent()

        val contents = JSONArray()
        history.takeLast(8).forEach { msg ->
            contents.put(JSONObject().apply {
                put("role", if (msg.sender == "user") "user" else "model")
                put("parts", JSONArray().put(JSONObject().put("text", msg.fullBody)))
            })
        }
        contents.put(JSONObject().apply {
            put("role", "user")
            put("parts", JSONArray().put(JSONObject().put("text", "[$mode] $prompt")))
        })

        val reqBody = JSONObject().apply {
            put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemInstruction))))
            put("contents", contents)
            put("generationConfig", JSONObject().apply {
                put("responseMimeType", "application/json")
                put("temperature", 0.6)
                put("maxOutputTokens", 700)
            })
        }

        val url = "https://generativelanguage.googleapis.com/v1beta/models/${profile.geminiModel}:generateContent?key=${profile.geminiApiKey.trim()}"
        val req = Request.Builder().url(url).post(reqBody.toString().toRequestBody(jsonMedia)).build()

        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string() ?: ""
            if (!resp.isSuccessful) {
                return@use BridgeCoachReply(
                    online = false,
                    providerLabel = "Gemini API Error",
                    summary = "Gemini API returned HTTP ${resp.code}",
                    fullBody = "Check your Gemini API key or quota in Profile/Coach setup. Response: ${raw.take(220)}",
                    observedPatterns = "Model: ${profile.geminiModel}",
                    confidenceNote = "Direct Gemini API error"
                )
            }
            val root = JSONObject(raw)
            val text = root.getJSONArray("candidates").getJSONObject(0)
                .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
            val tokens = root.optJSONObject("usageMetadata")?.optInt("totalTokenCount", 0) ?: 0
            val parsed = JSONObject(text)
            val recObj = parsed.optJSONObject("proposedChange")
            val rec = recObj?.let {
                CoachRecommendationEntity(
                    createdIso = LocalDate.now().toString(),
                    category = it.optString("category", "workout"),
                    title = it.optString("title", "Coach Proposal"),
                    whatToChange = it.optString("whatToChange", ""),
                    whyChange = it.optString("whyChange", ""),
                    supportingData = it.optString("supportingData", ""),
                    expectedOutcome = it.optString("expectedOutcome", ""),
                    isTemporary = it.optBoolean("isTemporary", true)
                )
            }
            BridgeCoachReply(
                online = true,
                providerLabel = "Live ${profile.geminiModel}",
                summary = parsed.optString("summary", "Personal Coach"),
                fullBody = parsed.optString("recommendation", text),
                observedPatterns = parsed.optString("observedPatterns", ""),
                confidenceNote = parsed.optString("confidence", "Live Gemini API"),
                proposedRecommendation = rec,
                tokenUsageSummary = "$tokens tokens (${profile.geminiModel})"
            )
        }
    }.getOrNull()

    private fun callCloudBridge(profile: UserProfileEntity, prompt: String, mode: String): BridgeCoachReply? = runCatching {
        val body = JSONObject().apply {
            put("prompt", prompt)
            put("mode", mode)
        }
        val req = Request.Builder()
            .url("${profile.backendBaseUrl.trimEnd('/')}/api/coach/ask")
            .header("Authorization", "Bearer ${profile.pairingToken}")
            .post(body.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code}")
            val j = JSONObject(resp.body?.string() ?: "{}")
            val recObj = j.optJSONObject("proposedChange")
            val rec = recObj?.let {
                CoachRecommendationEntity(
                    createdIso = LocalDate.now().toString(),
                    category = it.optString("category", "workout"),
                    title = it.optString("title", "Suggested Plan Adjustment"),
                    whatToChange = it.optString("whatToChange", ""),
                    whyChange = it.optString("whyChange", ""),
                    supportingData = it.optString("supportingData", ""),
                    expectedOutcome = it.optString("expectedOutcome", ""),
                    isTemporary = it.optBoolean("isTemporary", true)
                )
            }
            BridgeCoachReply(
                online = true,
                providerLabel = "Coaching Bridge",
                summary = j.optString("summary", "Coach Response"),
                fullBody = j.optString("recommendation", ""),
                observedPatterns = j.optString("observedPatterns", ""),
                confidenceNote = j.optString("confidence", "Personal Coaching Bridge"),
                proposedRecommendation = rec,
                tokenUsageSummary = j.optString("usage", "")
            )
        }
    }.getOrNull()

    private fun buildContextJson(
        profile: UserProfileEntity,
        sessions: List<WorkoutSessionEntity>,
        meals: List<MealLogEntity>,
        habits: List<HabitEntity>,
        campaign: CampaignStateEntity?,
        abstinence: AbstinenceStateEntity?,
        pgDay: PgMenuDayEntity?
    ): JSONObject = JSONObject().apply {
        put("today", LocalDate.now().toString())
        put("profile", JSONObject().apply {
            put("weightKg", profile.currentWeightKg)
            put("targetWeightKg", profile.targetWeightKg)
            put("heightCm", profile.heightCm)
            put("goal", profile.primaryGoal)
            put("gymConfirmed", profile.gymConfirmed)
            put("officeDaysCsv", profile.officeDaysCsv)
            put("vegDaysCsv", profile.vegDaysCsv)
            put("proteinTargetG", profile.gradualProteinTargetG)
            put("calorieTarget", profile.dailyCalorieTarget)
            put("hasWhey", profile.hasWheyProtein)
            put("calfRecoveryMode", profile.calfRecoveryMode)
            if (profile.syncHealthPrivate) put("privateMedicationNote", profile.privateMedicationNote)
        })
        pgDay?.let {
            put("todayPgMenu", JSONObject().apply {
                put("day", it.dayLabel)
                put("breakfast", it.breakfastName)
                put("dinner", it.dinnerName)
                put("isVegDay", it.isDefaultVegDay)
            })
        }
        if (profile.syncFitness) {
            put("workouts", JSONArray().apply {
                sessions.take(8).forEach { s ->
                    put(JSONObject().apply {
                        put("date", s.dateIso)
                        put("title", s.title)
                        put("volumeKg", s.totalVolumeKg)
                        put("sets", s.totalSets)
                        put("rpe", s.perceivedEffort)
                        put("calfSoreness", s.calfSoreness)
                    })
                }
            })
        }
        if (profile.syncNutrition) {
            put("todayMeals", JSONArray().apply {
                meals.forEach { m ->
                    put(JSONObject().apply {
                        put("slot", m.mealSlot)
                        put("name", m.foodName)
                        put("kcal", m.kcal)
                        put("proteinG", m.proteinG)
                        put("outside", m.isOutsideFood)
                    })
                }
            })
        }
        if (profile.syncLifestyle) {
            put("habits", JSONArray().apply {
                habits.forEach { h ->
                    put(JSONObject().apply {
                        put("title", h.title)
                        put("streak", h.currentStreak)
                    })
                }
            })
        }
        if (profile.syncProgress && campaign != null) {
            put("campaign", JSONObject().apply {
                put("season", campaign.seasonNumber)
                put("day", campaign.currentDay)
                put("level", campaign.level)
                put("totalXp", campaign.totalXp)
                put("streak", campaign.overallStreak)
            })
        }
        if (profile.syncAbstinencePrivate && abstinence != null) {
            put("abstinence", JSONObject().apply {
                put("consecutiveDays", abstinence.consecutiveDays)
                put("longestStreak", abstinence.longestStreakDays)
            })
        }
    }
}
