package com.arise.app.ui.screens

import android.app.AppOpsManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.arise.app.R
import com.arise.app.data.db.*
import com.arise.app.domain.*
import com.arise.app.health.HealthConnectAvailability
import com.arise.app.health.HealthConnectManager
import com.arise.app.ui.ApexViewModel
import com.arise.app.ui.components.*
import com.arise.app.ui.theme.ApexColors
import com.arise.app.widget.CharacterSmallWidgetProvider
import com.arise.app.widget.JourneyWidgetProvider
import com.arise.app.widget.QuestsWidgetProvider
import com.arise.app.widget.StreakWidgetProvider
import com.arise.app.widget.WaterTrackerWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun ToolsHubScreen(
    vm: ApexViewModel,
    initialSubTool: String = "hub",
    onSubToolChanged: (String) -> Unit = {}
) {
    var activeTool by rememberSaveable(initialSubTool) { mutableStateOf(initialSubTool) }
    val setTool: (String) -> Unit = { next ->
        activeTool = next
        onSubToolChanged(next)
    }

    // Platform-native Android Back: step back to Tools Hub instead of exiting the app!
    BackHandler(enabled = activeTool != "hub") {
        setTool("hub")
    }

    Column(Modifier.fillMaxSize().background(ApexColors.Obsidian)) {
        if (activeTool != "hub") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { setTool("hub") }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = ApexColors.Amber)
                }
                Text(
                    when (activeTool) {
                        "workout" -> "Workout & Progressive Overload"
                        "running" -> "Cardio: Run, Walk & Cycling"
                        "nutrition" -> "Calorie-Deficit PG Nutrition"
                        "water" -> "Water Tracker & Home Widget"
                        "widgets" -> "Home-Screen Widgets Gallery"
                        "focus" -> "Focus Lock (Sealed-Inspired)"
                        "abstinence" -> "Private Discipline Vault"
                        else -> "Daily Check-In & Reflection"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = ApexColors.TextPrimary
                )
            }
        }

        when (activeTool) {
            "workout" -> WorkoutToolScreen(vm)
            "running" -> RunningToolScreen(vm)
            "nutrition" -> NutritionToolScreen(vm)
            "water" -> WaterToolScreen(vm)
            "widgets" -> WidgetsGalleryScreen()
            "focus" -> FocusLockToolScreen()
            "abstinence" -> AbstinenceVaultScreen(vm)
            "checkin" -> CheckInToolScreen(vm)
            else -> {
                LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
                ) {
                    item { Text("TRANSFORMATION TOOLS", style = MaterialTheme.typography.headlineMedium, color = ApexColors.TextPrimary) }
                    item {
                        IllustratedBannerCard(
                            imageRes = R.drawable.banner_workout,
                            tag = "ANTI-RUSH · REAL 3D GPU",
                            tagColor = ApexColors.Amber,
                            title = "Workout Engine",
                            subtitle = "Cult Elite 6-day anti-rush split · Live 360° 3D demos & DB set save",
                            compact = true,
                            onClick = { setTool("workout") }
                        )
                    }
                    item {
                        IllustratedBannerCard(
                            imageRes = R.drawable.banner_nutrition,
                            tag = "DEFICIT-FIRST PG FILTER",
                            tagColor = ApexColors.Emerald,
                            title = "Indian PG Nutrition Engine",
                            subtitle = "Keeps useful PG meals, skips oil-bombs · 110g+ protein deficit",
                            compact = true,
                            onClick = { setTool("nutrition") }
                        )
                    }
                    item {
                        IllustratedBannerCard(
                            imageRes = R.drawable.banner_running,
                            tag = "RUNNING · WALK · CYCLING",
                            tagColor = ApexColors.Gold,
                            title = "Cardio & Samsung Health Sync",
                            subtitle = "Log cycling (kcal → run eq., no distance needed!) or sync runs",
                            compact = true,
                            onClick = { setTool("running") }
                        )
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RpgHudFrame(accentColor = ApexColors.Gold, modifier = Modifier.weight(1f).clickable { setTool("water") }) {
                                Text("HYDRATION", style = MaterialTheme.typography.labelMedium, color = ApexColors.Gold)
                                Text("Water Tracker", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = ApexColors.TextPrimary)
                                Text("Log & +250ml widget", fontSize = 11.sp, color = ApexColors.TextMuted)
                            }
                            RpgHudFrame(accentColor = ApexColors.Amber, modifier = Modifier.weight(1f).clickable { setTool("widgets") }) {
                                Text("5 WIDGETS", style = MaterialTheme.typography.labelMedium, color = ApexColors.Amber)
                                Text("Widget Gallery", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = ApexColors.TextPrimary)
                                Text("Pin Life Reset-style", fontSize = 11.sp, color = ApexColors.TextMuted)
                            }
                        }
                    }
                    item {
                        IllustratedBannerCard(
                            imageRes = R.drawable.banner_discipline,
                            tag = "SEALED-INSPIRED FOCUS",
                            tagColor = ApexColors.Violet,
                            title = "Focus Lock",
                            subtitle = "Pomodoro timer + transparent UsageStats distraction lock",
                            compact = true,
                            onClick = { setTool("focus") }
                        )
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            RpgHudFrame(accentColor = ApexColors.Violet, modifier = Modifier.weight(1f).clickable { setTool("abstinence") }) {
                                Text("PRIVATE VAULT", style = MaterialTheme.typography.labelMedium, color = ApexColors.Violet)
                                Text("Discipline & Urges", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ApexColors.TextPrimary)
                                Text("100% On-device", fontSize = 11.sp, color = ApexColors.TextMuted)
                            }
                            RpgHudFrame(accentColor = ApexColors.Amber, modifier = Modifier.weight(1f).clickable { setTool("checkin") }) {
                                Text("DAILY REVIEW", style = MaterialTheme.typography.labelMedium, color = ApexColors.Amber)
                                Text("Weight & Sleep", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ApexColors.TextPrimary)
                                Text("Log + Reflection", fontSize = 11.sp, color = ApexColors.TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutToolScreen(vm: ApexViewModel) {
    val profile by vm.profile.collectAsState()
    val templates by vm.templates.collectAsState()
    val exercises by vm.exercises.collectAsState()
    val recentSessions by vm.recentSessions.collectAsState()
    val recentSets by vm.recentSets.collectAsState()
    val allActiveSets by vm.activeWorkoutSets.collectAsState()

    val mode = if (profile?.gymConfirmed == true) "gym" else "home"
    val modeTemplates = templates.filter { it.mode == mode }.sortedBy { it.dayOfWeek }
    val todayDow = LocalDate.now().dayOfWeek.value
    // Default to TODAY's scheduled workout (e.g., Wed = Push+Shld), or next upcoming split day on non-gym days
    val defaultTodayIdx = remember(modeTemplates, todayDow) {
        val exact = modeTemplates.indexOfFirst { it.dayOfWeek == todayDow }
        if (exact >= 0) exact
        else {
            val next = modeTemplates.indexOfFirst { it.dayOfWeek > todayDow }
            if (next >= 0) next else 0
        }
    }
    val haptics = LocalHapticFeedback.current
    var selectedIdx by rememberSaveable(modeTemplates.size, todayDow) { mutableIntStateOf(defaultTodayIdx) }
    val selectedTemplate = modeTemplates.getOrNull(selectedIdx)
    val templateActiveSets = selectedTemplate?.let { tmpl -> allActiveSets.filter { it.templateId == tmpl.id } } ?: emptyList()

    val exerciseMap = exercises.associateBy { it.id }
    val templateExercises = selectedTemplate?.exerciseIdsCsv?.split(",")?.mapNotNull { exerciseMap[it.trim()] } ?: emptyList()

    var restSecondsLeft by remember { mutableIntStateOf(0) }
    var rpeInput by remember { mutableFloatStateOf(7f) }
    var calfSoreness by remember { mutableFloatStateOf(2f) }
    var notes by remember { mutableStateOf("") }

    LaunchedEffect(restSecondsLeft) {
        if (restSecondsLeft > 0) {
            delay(1000)
            restSecondsLeft--
        }
    }

    LazyColumn(
        Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        if (modeTemplates.isNotEmpty()) {
            item {
                val labels = modeTemplates.mapIndexed { idx, t ->
                    when (t.dayOfWeek) {
                        1 -> "Mon · Pull"
                        2 -> "Tue · Pull+Z2"
                        3 -> "Wed · Push+Z2"
                        4 -> "Thu · Legs A"
                        5 -> "Fri · Pull+Z2"
                        6 -> "Sat · Push+Z2"
                        7 -> "Sun · Legs B"
                        else -> "Day ${idx + 1}"
                    }
                }
                val todayDot = modeTemplates.indexOfFirst { it.dayOfWeek == todayDow }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    labels.forEachIndexed { idx, label ->
                        val isSel = idx == selectedIdx
                        val isToday = idx == todayDot
                        Surface(
                            color = if (isSel) ApexColors.Bone else ApexColors.CardDark,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isSel -> ApexColors.Bone
                                    isToday -> ApexColors.Amber
                                    else -> ApexColors.CardBorder
                                }
                            ),
                            modifier = Modifier.clickable { selectedIdx = idx }
                        ) {
                            Column(
                                Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = if (isSel) ApexColors.Obsidian else ApexColors.TextSecondary,
                                    maxLines = 1
                                )
                                if (isToday) {
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        Modifier.size(4.dp).clip(CircleShape)
                                            .background(if (isSel) ApexColors.Obsidian else ApexColors.Amber)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        selectedTemplate?.let { tmpl ->
            item {
                IllustratedBannerCard(
                    imageRes = R.drawable.banner_workout,
                    tag = if (mode == "gym") "CULT ELITE · 6-DAY ANTI-RUSH" else "HOME PULL-UP BAR SPLIT",
                    tagColor = ApexColors.Amber,
                    title = tmpl.dayName,
                    subtitle = "Warmup: ${tmpl.warmupNotes}",
                    badgeRight = "${tmpl.estimatedMinutes} MIN",
                    compact = true,
                    onClick = {}
                )
            }
            // Exact Daily Fat-Loss Cardio Prescription (Incline Walk / Cycling / Elliptical)
            item {
                val cardio = WorkoutEngine.dailyCardioPlan(tmpl.dayOfWeek)
                RpgHudFrame(accentColor = ApexColors.Gold) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        SystemTagPill("POST-LIFT CARDIO · ${cardio.durationMin} MIN", ApexColors.Gold)
                        Text("${cardio.estKcalRange} · ♥ ${cardio.targetHrBpm}", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Emerald)
                    }
                    Text(cardio.headline, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = ApexColors.TextPrimary)
                    Text(
                        "• ${cardio.inclineWalkSpec}\n• ${cardio.cyclingSpec}\n• ${cardio.ellipticalSpec}",
                        fontSize = 11.5.sp,
                        color = ApexColors.TextSecondary,
                        lineHeight = 17.sp
                    )
                    Text(cardio.whyNote, fontSize = 10.5.sp, color = ApexColors.Amber)
                }
            }
        }

        if (restSecondsLeft > 0) {
            item {
                RpgHudFrame(accentColor = ApexColors.Amber) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("REST TIMER · ${restSecondsLeft}s", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = ApexColors.Amber)
                        TextButton(onClick = { restSecondsLeft = 0 }) { Text("Skip Rest", color = ApexColors.TextPrimary) }
                    }
                }
            }
        }

        items(templateExercises, key = { it.id }) { ex ->
            val exSets = recentSets.filter { it.exerciseId == ex.id }
            val target = WorkoutEngine.suggestNextTarget(ex, exSets, calfSoreness.toInt())
            var weightStr by remember(ex.id) { mutableStateOf(if (target.suggestedWeightKg > 0f) target.suggestedWeightKg.toString() else "0") }
            var repsStr by remember(ex.id) { mutableStateOf(target.suggestedReps.toString()) }
            val exActiveSets = templateActiveSets.filter { it.exerciseId == ex.id }
            val countDone = exActiveSets.size

            Card(
                colors = CardDefaults.cardColors(containerColor = ApexColors.CardDark),
                border = BorderStroke(1.dp, if (target.deloadSuggested) ApexColors.Coral else ApexColors.CardBorder),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ex.name, fontWeight = FontWeight.Bold, color = ApexColors.TextPrimary, modifier = Modifier.weight(1f))
                        Text("$countDone/${ex.defaultSets} sets", fontFamily = FontFamily.Monospace, color = ApexColors.Emerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("${ex.primaryMuscle} · ${ex.repRangeMin}–${ex.repRangeMax} reps · Rest ${ex.restSeconds}s", fontSize = 11.sp, color = ApexColors.TextMuted)
                    // Native 60–120 FPS anatomical Exercise Motion Demo (tap to expand, 0.5x slow-mo, pause)
                    ExerciseMotionPlayer(
                        exerciseId = ex.id,
                        exerciseName = ex.name,
                        instructions = ex.instructions
                    )
                    Text("Target: ${target.rationale}", fontSize = 12.sp, color = if (target.deloadSuggested) ApexColors.Coral else ApexColors.Gold)
                    Text(ex.instructions, fontSize = 11.sp, color = ApexColors.TextSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = weightStr,
                            onValueChange = { weightStr = it },
                            label = { Text("kg") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = repsStr,
                            onValueChange = { repsStr = it },
                            label = { Text("reps") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Button(
                            onClick = {
                                val tmplId = selectedTemplate?.id ?: return@Button
                                val w = weightStr.toFloatOrNull() ?: 0f
                                val r = repsStr.toIntOrNull() ?: ex.repRangeMin
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.addActiveWorkoutSet(tmplId, ex, w, r, rpeInput)
                                restSecondsLeft = ex.restSeconds
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Emerald)
                        ) { Text("+Set", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold) }
                    }
                    if (exActiveSets.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            exActiveSets.forEach { s ->
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(ApexColors.Obsidian).padding(horizontal = 10.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "✓ Set ${s.setNumber}: ${if (s.weightKg > 0f) "${s.weightKg}kg × " else ""}${s.reps} reps (Saved in DB)",
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 11.sp,
                                        color = ApexColors.Emerald
                                    )
                                    Text(
                                        "Undo",
                                        fontSize = 11.sp,
                                        color = ApexColors.Coral,
                                        modifier = Modifier.clickable { vm.deleteActiveWorkoutSet(s.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            RpgHudFrame(accentColor = ApexColors.Amber) {
                SystemTagPill("FINISH SESSION · ${templateActiveSets.size} SETS SAVED IN DB", ApexColors.Amber)
                ApexSliderRow("Session Effort (RPE)", "${rpeInput.toInt()}/10", rpeInput, 1f..10f, { rpeInput = it }, ApexColors.Amber)
                ApexSliderRow("Calf / Lower-Leg Soreness", "${calfSoreness.toInt()}/10", calfSoreness, 0f..10f, { calfSoreness = it }, if (calfSoreness >= 6f) ApexColors.Coral else ApexColors.Gold)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Session notes (optional)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                Button(
                    onClick = {
                        selectedTemplate?.let { tmpl ->
                            vm.completeActiveWorkout(tmpl, tmpl.estimatedMinutes, rpeInput.toInt(), calfSoreness.toInt(), notes)
                            notes = ""
                        }
                    },
                    enabled = templateActiveSets.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                ) { Text("Complete & Save Workout", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold) }
            }
        }

        if (recentSessions.isNotEmpty()) {
            item { Text("RECENT WORKOUT HISTORY", style = MaterialTheme.typography.labelMedium, color = ApexColors.TextSecondary) }
            items(recentSessions.take(6)) { s ->
                Card(colors = CardDefaults.cardColors(containerColor = ApexColors.CardDark), border = BorderStroke(1.dp, ApexColors.CardBorder)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(s.title, fontWeight = FontWeight.SemiBold, color = ApexColors.TextPrimary, fontSize = 13.sp)
                            Text("${s.dateIso} · ${s.totalSets} sets · RPE ${s.perceivedEffort} · Calf ${s.calfSoreness}/10", fontSize = 11.sp, color = ApexColors.TextSecondary)
                        }
                        Text("${s.totalVolumeKg.toInt()} kg", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = ApexColors.Amber)
                    }
                }
            }
        }
    }
}

@Composable
private fun RunningToolScreen(vm: ApexViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val profile by vm.profile.collectAsState()
    val runs by vm.runSessions.collectAsState()
    val rec = WorkoutEngine.recommendRunSession(runs)
    val userWeightKg = profile?.currentWeightKg ?: 76.7f

    val hcAvailability = remember { HealthConnectManager.checkAvailability(context) }
    var hcConnected by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        hcConnected = HealthConnectManager.hasAllPermissions(context)
    }

    val hcPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { granted ->
        hcConnected = granted.containsAll(HealthConnectManager.REQUIRED_PERMISSIONS)
        if (hcConnected) {
            vm.syncRunsFromHealthConnect()
        } else {
            Toast.makeText(context, "Grant Health Connect read permissions to import Samsung Health runs", Toast.LENGTH_LONG).show()
        }
    }

    val runTypes = listOf(
        "incline_walk" to "Incline",
        "cycling" to "Cycling",
        "elliptical" to "Elliptical",
        "run_walk" to "Run/Walk"
    )
    val intensities = listOf("easy" to "Easy", "medium" to "Medium", "hard" to "Hard")
    val todayCardio = remember { WorkoutEngine.dailyCardioPlan(LocalDate.now().dayOfWeek.value) }
    var selectedTypeIdx by rememberSaveable { mutableIntStateOf(0) } // Default to Incline Walk / Machine Cardio
    var selectedIntensityIdx by rememberSaveable { mutableIntStateOf(1) } // Medium default
    var distStr by rememberSaveable { mutableStateOf("") }
    var durStr by rememberSaveable { mutableStateOf(todayCardio.durationMin.toString()) }
    var avgHrStr by rememberSaveable { mutableStateOf("") }
    var maxHrStr by rememberSaveable { mutableStateOf("") }
    var effort by remember { mutableFloatStateOf(6f) }
    var calf by remember { mutableFloatStateOf(2f) }
    var notes by remember { mutableStateOf("") }

    val selectedTypeKey = runTypes[selectedTypeIdx].first
    val isMachineCardio = selectedTypeKey in setOf("cycling", "incline_walk", "elliptical")
    val selectedIntensityKey = intensities[selectedIntensityIdx].first
    val parsedDist = distStr.toFloatOrNull() ?: 0f
    val parsedDur = durStr.toIntOrNull() ?: 0
    val machineEstKcal = if (isMachineCardio && parsedDur > 0) WorkoutEngine.estimateCardioKcal(selectedTypeKey, parsedDur, selectedIntensityKey, userWeightKg) else 0
    val machineRunEqKm = if (isMachineCardio && parsedDur > 0) WorkoutEngine.cardioToEquivalentRunKm(selectedTypeKey, parsedDur, selectedIntensityKey, userWeightKg) else 0f
    val livePaceStr = if (!isMachineCardio && parsedDist > 0.05f && parsedDur > 0) {
        val paceMin = parsedDur.toFloat() / parsedDist
        val mins = paceMin.toInt()
        val secs = ((paceMin - mins) * 60).toInt()
        "$mins:${"%02d".format(secs)} /km"
    } else "— /km"

    LazyColumn(
        Modifier.fillMaxSize().imePadding().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            IllustratedBannerCard(
                imageRes = R.drawable.banner_running,
                tag = "ZONE-2 FAT LOSS · INCLINE · BIKE · ELLIPTICAL",
                tagColor = ApexColors.Gold,
                title = todayCardio.headline,
                subtitle = "${todayCardio.durationMin}m · ${todayCardio.estKcalRange} · ♥ ${todayCardio.targetHrBpm} · ${todayCardio.whyNote}",
                compact = true,
                onClick = {}
            )
        }

        // Exact Machine Settings for Today
        item {
            RpgHudFrame(accentColor = ApexColors.Gold) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SystemTagPill("TODAY'S EXACT CARDIO SETTINGS", ApexColors.Gold)
                    Text("${todayCardio.durationMin} MIN", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = ApexColors.Amber)
                }
                Text(
                    "• ${todayCardio.inclineWalkSpec}\n• ${todayCardio.cyclingSpec}\n• ${todayCardio.ellipticalSpec}",
                    fontSize = 12.sp,
                    color = ApexColors.TextPrimary,
                    lineHeight = 18.sp
                )
            }
        }

        // Weekly Schedule Plan Card (Cult Elite 6-Day Anti-Rush Shred Split!)
        item {
            RpgHudFrame(accentColor = ApexColors.Amber) {
                SystemTagPill("CULT ELITE 6-DAY ANTI-RUSH SCHEDULE", ApexColors.Amber)
                Text(
                    "Cult Elite PPL×2: Mon Full Rest · Tue–Sun Gym (72h Recovery)",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                    color = ApexColors.TextPrimary
                )
                Text(
                    "• Mon: FULL REST & 10,000 easy steps (zero Monday gym rush!).\n" +
                        "• Tue: Pull A (Back, Pull-Ups + 15–20m Zone-2 Cycling/Incline Walk).\n" +
                        "• Wed: Push A (Chest, Shoulders + 15–20m Zone-2 Cardio).\n" +
                        "• Thu: Legs A (Quads, Glutes & Calves — fixes under-muscled legs!).\n" +
                        "• Fri: Pull B (Back, Pull-Ups & Arms + 20m Zone-2 Cycling).\n" +
                        "• Sat: Push B (Upper Push + 25–30m Zone-2 Cycling/Incline Walk).\n" +
                        "• Sun: Legs B (Hamstrings, Glutes & Calves + Sunday Chicken recovery!).",
                    fontSize = 12.sp,
                    color = ApexColors.TextSecondary,
                    lineHeight = 18.sp
                )
            }
        }

        // Real Samsung Health via Android Health Connect Sync Card
        item {
            RpgHudFrame(accentColor = ApexColors.Emerald) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SystemTagPill("SAMSUNG HEALTH · HEALTH CONNECT", ApexColors.Emerald)
                    Text(
                        when {
                            hcConnected -> "CONNECTED"
                            hcAvailability == HealthConnectAvailability.AVAILABLE -> "READY"
                            else -> "MANUAL MODE"
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (hcConnected) ApexColors.Emerald else ApexColors.Gold
                    )
                }
                Text(
                    "Auto-imports distance, duration, pace & heart rate recorded in Samsung Health (make sure Samsung Health → Settings → Health Connect sync is ON).",
                    fontSize = 12.sp,
                    color = ApexColors.TextSecondary
                )
                Button(
                    onClick = {
                        when (hcAvailability) {
                            HealthConnectAvailability.AVAILABLE -> {
                                scope.launch {
                                    if (HealthConnectManager.hasAllPermissions(context)) {
                                        hcConnected = true
                                        vm.syncRunsFromHealthConnect()
                                    } else {
                                        hcPermissionLauncher.launch(HealthConnectManager.REQUIRED_PERMISSIONS)
                                    }
                                }
                            }
                            else -> {
                                Toast.makeText(
                                    context,
                                    "Health Connect is unavailable on this device — use the manual logger below.",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Emerald)
                ) {
                    Text(
                        if (hcConnected) "↻ Sync Recent Runs from Samsung Health" else "Connect Samsung Health (Health Connect)",
                        color = ApexColors.Obsidian,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Manual Entry Prompt (Incline Walk, Cycling, Elliptical w/ kcal->run eq., or Run/Walk)
        item {
            RpgHudFrame(accentColor = ApexColors.Gold) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SystemTagPill(if (isMachineCardio) "GYM CARDIO LOG" else "MANUAL RUN / WALK LOG", ApexColors.Gold)
                    Text(
                        if (isMachineCardio) "~$machineEstKcal kcal · ≈${"%.1f".format(machineRunEqKm)} km run" else "Pace: $livePaceStr",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = ApexColors.Amber
                    )
                }
                ApexSegmentedBar(
                    labels = runTypes.map { it.second },
                    selectedIndex = selectedTypeIdx,
                    onSelect = { selectedTypeIdx = it },
                    accentColor = ApexColors.Bone
                )
                if (isMachineCardio) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Intensity (distance optional — auto-converts to kcal & run eq.)", fontSize = 11.sp, color = ApexColors.TextSecondary)
                        ApexSegmentedBar(
                            labels = intensities.map { it.second },
                            selectedIndex = selectedIntensityIdx,
                            onSelect = { selectedIntensityIdx = it },
                            accentColor = ApexColors.Amber
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = distStr,
                        onValueChange = { distStr = it },
                        label = { Text(if (isMachineCardio) "Dist km (opt.)" else "Distance (km)") },
                        placeholder = { Text(if (isMachineCardio) "optional" else "e.g. 2.5") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(value = durStr, onValueChange = { durStr = it }, label = { Text("Time (min)") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next), shape = RoundedCornerShape(10.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = avgHrStr, onValueChange = { avgHrStr = it }, label = { Text("Avg HR (bpm)") }, placeholder = { Text("e.g. 138") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next), shape = RoundedCornerShape(10.dp))
                    OutlinedTextField(value = maxHrStr, onValueChange = { maxHrStr = it }, label = { Text("Max HR (bpm)") }, placeholder = { Text("e.g. 155") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done), shape = RoundedCornerShape(10.dp))
                }
                ApexSliderRow("Perceived Effort", "${effort.toInt()}/10", effort, 1f..10f, { effort = it }, ApexColors.Amber)
                ApexSliderRow("Calf Discomfort (≥7 triggers pause)", "${calf.toInt()}/10", calf, 0f..10f, { calf = it }, if (calf >= 7f) ApexColors.Coral else ApexColors.Emerald)
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes (e.g. 10% incline @ 5 km/h)") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                Button(
                    onClick = {
                        vm.logRunSession(
                            type = selectedTypeKey,
                            distanceKm = if (isMachineCardio) (distStr.toFloatOrNull() ?: 0f) else (distStr.toFloatOrNull() ?: 2f),
                            durationMin = durStr.toIntOrNull() ?: todayCardio.durationMin,
                            effort = effort.toInt(),
                            calfDiscomfort = calf.toInt(),
                            notes = notes,
                            avgHeartRateBpm = avgHrStr.toIntOrNull(),
                            maxHeartRateBpm = maxHrStr.toIntOrNull(),
                            intensity = selectedIntensityKey
                        )
                        notes = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                ) {
                    Text(
                        if (isMachineCardio) "Log ${runTypes[selectedTypeIdx].second} (~$machineEstKcal kcal)" else "Log Run / Walk Session",
                        color = ApexColors.Obsidian,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        items(runs.take(10)) { r ->
            val isMach = r.sessionType in setOf("cycling", "incline_walk", "elliptical")
            val machLabel = when (r.sessionType) {
                "incline_walk" -> "INCLINE WALK"
                "elliptical" -> "ELLIPTICAL"
                "cycling" -> "CYCLING"
                else -> r.sessionType.uppercase()
            }
            Card(colors = CardDefaults.cardColors(containerColor = ApexColors.CardDark), border = BorderStroke(1.dp, ApexColors.CardBorder), shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.fillMaxWidth().padding(13.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val headline = if (isMach) {
                            if (r.distanceKm > 0.05f) "$machLabel · ${r.durationMinutes}m (${"%.1f".format(r.distanceKm)} km)"
                            else "$machLabel · ${r.durationMinutes}m"
                        } else {
                            "$machLabel · ${"%.2f".format(r.distanceKm)} km in ${r.durationMinutes}m"
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(headline, fontWeight = FontWeight.Bold, color = ApexColors.TextPrimary, fontSize = 13.sp)
                            if (r.source == "health_connect") {
                                Surface(color = ApexColors.EmeraldMuted, shape = RoundedCornerShape(4.dp)) {
                                    Text("SAMSUNG HC", Modifier.padding(horizontal = 5.dp, vertical = 1.dp), fontFamily = FontFamily.Monospace, fontSize = 8.sp, fontWeight = FontWeight.Bold, color = ApexColors.Emerald)
                                }
                            }
                        }
                        val hrLabel = r.avgHeartRateBpm?.let { " · ♥ $it bpm" + (r.maxHeartRateBpm?.let { m -> " (max $m)" } ?: "") } ?: ""
                        val detail = if (isMach) {
                            "${r.dateIso} · ${r.notes.ifBlank { "Effort ${r.perceivedEffort}/10" }}$hrLabel"
                        } else {
                            "${r.dateIso} · Pace ${"%.1f".format(r.paceMinPerKm)} min/km$hrLabel · Calf ${r.calfDiscomfort}/10"
                        }
                        Text(detail, fontSize = 11.sp, color = ApexColors.TextSecondary)
                    }
                    Text("+${r.xpAwarded} XP", color = ApexColors.Emerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun WaterToolScreen(vm: ApexViewModel) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val profile by vm.profile.collectAsState()
    val todayWaterMl by vm.todayWaterMl.collectAsState()
    val waterLogs by vm.todayWaterLogs.collectAsState()

    val prof = profile ?: UserProfileEntity()
    val targetLiters = prof.dailyWaterLiters
    val targetMl = (targetLiters * 1000f).toInt().coerceAtLeast(1500)
    val pct = ((todayWaterMl.toFloat() / targetMl.toFloat()) * 100f).toInt().coerceIn(0, 100)
    var targetSlider by remember(targetLiters) { mutableFloatStateOf(targetLiters) }

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            RpgHudFrame(accentColor = ApexColors.Amber) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SystemTagPill("DAILY HYDRATION", ApexColors.Amber)
                    Text("$pct%", fontFamily = FontFamily.Monospace, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = if (pct >= 100) ApexColors.Emerald else ApexColors.Gold)
                }
                Text(
                    "${"%.2f".format(todayWaterMl / 1000f)} L / ${"%.1f".format(targetLiters)} L",
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 26.sp,
                    color = ApexColors.TextPrimary
                )
                Text(
                    "${(targetMl - todayWaterMl).coerceAtLeast(0)} ml remaining · Hits +20 XP when goal is reached",
                    fontSize = 12.sp,
                    color = ApexColors.TextSecondary
                )
                LinearProgressIndicator(
                    progress = { (todayWaterMl.toFloat() / targetMl.toFloat()).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                    color = if (pct >= 100) ApexColors.Emerald else ApexColors.Amber,
                    trackColor = ApexColors.Obsidian
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vm.addWater(250)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                    ) { Text("+250 ml", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp) }
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vm.addWater(500)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Gold)
                    ) { Text("+500 ml", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vm.addWater(750)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ApexColors.Bone.copy(alpha = 0.6f))
                    ) { Text("+750 ml", color = ApexColors.Bone, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                }
            }
        }

        // Home-Screen Widget Pin Card
        item {
            RpgHudFrame(accentColor = ApexColors.Gold) {
                SystemTagPill("ANDROID HOME-SCREEN WIDGET", ApexColors.Gold)
                Text("Pin Arise Water Tracker to Your Home Screen", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = ApexColors.TextPrimary)
                Text(
                    "Log +250 ml, +500 ml, or undo directly from your home screen without opening the app — syncs live with your database.",
                    fontSize = 12.sp,
                    color = ApexColors.TextSecondary
                )
                Button(
                    onClick = {
                        val awm = AppWidgetManager.getInstance(context)
                        val provider = ComponentName(context, WaterTrackerWidgetProvider::class.java)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && awm.isRequestPinAppWidgetSupported) {
                            awm.requestPinAppWidget(provider, null, null)
                            Toast.makeText(context, "Confirm 'Add' on your home screen prompt (or long-press home screen → Widgets → Arise Water Tracker)", Toast.LENGTH_LONG).show()
                        } else {
                            Toast.makeText(context, "Long-press your home screen → Widgets → Arise Water Tracker", Toast.LENGTH_LONG).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                ) { Text("＋ Pin Water Widget to Home Screen", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold) }
            }
        }

        // Target adjustment
        item {
            RpgHudFrame(accentColor = ApexColors.CardBorder) {
                ApexSliderRow("Daily Water Goal", "${"%.1f".format(targetSlider)} L", targetSlider, 2.0f..4.5f, { targetSlider = (Math.round(it * 2) / 2f) }, ApexColors.Gold)
                OutlinedButton(
                    onClick = { vm.updateWaterTarget(targetSlider) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ApexColors.Gold)
                ) { Text("Save Daily Target (${"%.1f".format(targetSlider)} L)", color = ApexColors.Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        }

        if (waterLogs.isNotEmpty()) {
            item { Text("TODAY'S WATER LOG (${waterLogs.size} entries)", style = MaterialTheme.typography.labelMedium, color = ApexColors.TextSecondary) }
            items(waterLogs, key = { it.id }) { log ->
                Card(colors = CardDefaults.cardColors(containerColor = ApexColors.CardDark), border = BorderStroke(1.dp, ApexColors.CardBorder), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("+${log.amountMl} ml", fontWeight = FontWeight.Bold, color = ApexColors.TextPrimary, fontSize = 14.sp)
                            Text(log.timestampIso.substringAfter("T").take(5), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = ApexColors.TextMuted)
                        }
                        IconButton(onClick = { vm.deleteWaterLog(log.id) }) {
                            Icon(Icons.Default.Delete, "Delete", tint = ApexColors.Coral)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetsGalleryScreen() {
    val context = LocalContext.current

    fun pinWidget(cls: Class<*>, label: String) {
        val awm = AppWidgetManager.getInstance(context)
        val provider = ComponentName(context, cls)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && awm.isRequestPinAppWidgetSupported) {
            awm.requestPinAppWidget(provider, null, null)
            Toast.makeText(context, "Confirm 'Add' to pin $label to your home screen!", Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(context, "Long-press home screen → Widgets → $label", Toast.LENGTH_LONG).show()
        }
    }

    data class WidgetCardSpec(
        val tag: String,
        val title: String,
        val size: String,
        val desc: String,
        val accent: androidx.compose.ui.graphics.Color,
        val cls: Class<*>
    )

    val specs = listOf(
        WidgetCardSpec(
            "COMPACT PORTRAIT",
            "Arise · Character (2×2)",
            "2×2",
            "Full-bleed evolving anime portrait with LVL orange badge, campaign day pill, live streak & bottom XP bar.",
            ApexColors.Amber,
            CharacterSmallWidgetProvider::class.java
        ),
        WidgetCardSpec(
            "CHARACTER + FLAME",
            "Arise · Character & Streak (4×2)",
            "4×2",
            "Framed anime avatar, LVL badge, giant Unified Streak flame, XP progress bar, multiplier & Streak Shields (turns urgent red after 6 PM if unlit).",
            ApexColors.Amber,
            StreakWidgetProvider::class.java
        ),
        WidgetCardSpec(
            "66-DAY CAMPAIGN",
            "Arise · 66-Day Journey (4×2)",
            "4×2",
            "Dark-anime backdrop with giant DAY X / 66 headline, stage progress bar, and 3 crisp stat tiles (Streak, Level, Quests).",
            ApexColors.Gold,
            JourneyWidgetProvider::class.java
        ),
        WidgetCardSpec(
            "INTERACTIVE CHECKLIST",
            "Arise · Daily Quests (4×3)",
            "4×3",
            "Check off your top 4 daily quests directly from your home screen — instantly awards XP, lights your flame & updates all widgets.",
            ApexColors.Emerald,
            QuestsWidgetProvider::class.java
        ),
        WidgetCardSpec(
            "INTERACTIVE HYDRATION",
            "Arise · Water Tracker (4×2)",
            "4×2",
            "Matte obsidian hydration card with +250 ml, +500 ml, and Undo buttons directly on your launcher.",
            ApexColors.Gold,
            WaterTrackerWidgetProvider::class.java
        )
    )

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 28.dp)
    ) {
        item {
            RpgHudFrame(accentColor = ApexColors.Amber) {
                SystemTagPill("5 LIFE RESET-STYLED HOME WIDGETS", ApexColors.Amber)
                Text("Pin Arise to Your Home Screen", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = ApexColors.TextPrimary)
                Text(
                    "All 5 widgets share your live SQLite database and stay 100% private (zero sensitive details ever shown). Tap any card to pin directly — or long-press your home screen → Widgets → Arise.",
                    fontSize = 12.sp,
                    color = ApexColors.TextSecondary,
                    lineHeight = 17.sp
                )
            }
        }
        items(specs) { spec ->
            RpgHudFrame(accentColor = spec.accent) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    SystemTagPill(spec.tag, spec.accent)
                    Surface(color = ApexColors.CardDark, shape = RoundedCornerShape(6.dp), border = BorderStroke(1.dp, ApexColors.CardBorder)) {
                        Text(spec.size, Modifier.padding(horizontal = 7.dp, vertical = 2.dp), fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Bone)
                    }
                }
                Text(spec.title, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = ApexColors.TextPrimary)
                Text(spec.desc, fontSize = 12.sp, color = ApexColors.TextSecondary, lineHeight = 17.sp)
                Button(
                    onClick = { pinWidget(spec.cls, spec.title) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = spec.accent)
                ) {
                    Text("＋ Pin ${spec.size} Widget to Home Screen", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun NutritionToolScreen(vm: ApexViewModel) {
    val profile by vm.profile.collectAsState()
    val pgMenu by vm.pgMenu.collectAsState()
    val foods by vm.foodItems.collectAsState()
    val todayMeals by vm.todayMeals.collectAsState()

    val prof = profile ?: UserProfileEntity()
    val todayDow = LocalDate.now().dayOfWeek.value
    var selectedDow by remember { mutableIntStateOf(todayDow) }
    val pgDay = pgMenu.find { it.dayOfWeek == selectedDow }
    val plan = pgDay?.let { NutritionEngine.buildDailyPlan(prof, it, foods, if (selectedDow == todayDow) todayMeals else emptyList(), selectedDow) }
    val shoppingList = NutritionEngine.generateWeeklyShoppingList(prof)

    var showOutsideDialog by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
        // Crisp 7-Day Segmented Calendar Bar (green dot marks Tue & Sat Veg days!)
        item {
            ApexSegmentedBar(
                labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
                selectedIndex = selectedDow - 1,
                onSelect = { selectedDow = it + 1 },
                highlightDots = setOf(1, 5), // Tue & Sat vegetarian indicators
                accentColor = if (selectedDow == 2 || selectedDow == 6) ApexColors.Emerald else ApexColors.Amber
            )
        }

        if (plan != null && pgDay != null) {
            item {
                RpgHudFrame(accentColor = if (plan.isVegDay) ApexColors.Emerald else ApexColors.Amber) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        SystemTagPill("${plan.dayLabel.uppercase()} EXACT DIET PLAN", if (plan.isVegDay) ApexColors.Emerald else ApexColors.Amber)
                        Text(if (plan.isVegDay) "STRICT VEG" else "NON-VEG OK", fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = if (plan.isVegDay) ApexColors.Emerald else ApexColors.Amber)
                    }
                    Text("Planned Total: ~${plan.plannedTotalProteinG}g Protein · ~${plan.plannedTotalKcal} kcal", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, color = ApexColors.TextPrimary)
                    if (selectedDow == todayDow) {
                        Text("Logged Today: ${plan.consumedProteinG}g / ${plan.targetProteinG}g P · ${plan.consumedKcal} / ${plan.targetKcal} kcal", fontSize = 12.sp, color = ApexColors.Emerald)
                    } else {
                        Text("Previewing ${plan.dayLabel} plan (green dots mark Tue/Sat veg days).", fontSize = 12.sp, color = ApexColors.Gold)
                    }
                    Text(plan.guidanceSummary, fontSize = 12.sp, color = ApexColors.TextSecondary)
                    OutlinedButton(onClick = { showOutsideDialog = true }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                        Text("+ Log Outside Meal (Zero Guilt)", fontSize = 12.sp, color = ApexColors.Amber)
                    }
                }
            }

            item { Text("EXACT 5-MEAL CHECKLIST (${plan.exactChecklist.count { it.isChecked }}/${plan.exactChecklist.size})", style = MaterialTheme.typography.labelMedium, color = ApexColors.Amber) }
            items(plan.exactChecklist, key = { "${selectedDow}_${it.slotId}" }) { slot ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = if (slot.isChecked) ApexColors.EmeraldMuted.copy(alpha = 0.45f) else ApexColors.CardDark),
                    border = BorderStroke(1.dp, if (slot.isChecked) ApexColors.Emerald else ApexColors.CardBorder),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().clickable { if (selectedDow == todayDow) vm.toggleDietPlanSlot(slot) }
                ) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(slot.timeLabel, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = ApexColors.Amber)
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
                                        Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = badgeCol
                                    )
                                }
                            }
                            Text(slot.title, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ApexColors.TextPrimary)
                            Text(slot.exactItems, fontSize = 13.sp, color = ApexColors.TextPrimary)
                            Text("Tip: ${slot.portionTip}", fontSize = 11.sp, color = ApexColors.TextSecondary)
                            Text(
                                "~${slot.proteinG}g P · ~${slot.kcal} kcal · C:${slot.carbsG}g F:${slot.fatG}g" + if (slot.approxExtraCostInr > 0) " · ~₹${slot.approxExtraCostInr}" else " · Included",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                color = ApexColors.Emerald
                            )
                        }
                        if (selectedDow == todayDow) {
                            ApexCheckCircle(checked = slot.isChecked, onToggle = { vm.toggleDietPlanSlot(slot) })
                        }
                    }
                }
            }

            item { Text("EXTRA AFFORDABLE SWAPS & TOP-UPS", style = MaterialTheme.typography.labelMedium, color = ApexColors.TextSecondary) }
            items(plan.smartRecommendations, key = { it.id }) { item ->
                Card(colors = CardDefaults.cardColors(containerColor = ApexColors.CardDark), border = BorderStroke(1.dp, ApexColors.CardBorder), shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(item.name, fontWeight = FontWeight.SemiBold, color = ApexColors.TextPrimary)
                            Text("${item.portionLabel} · ~${item.proteinG}g P · ~${item.kcal} kcal · ~₹${item.approxCostInr}", fontSize = 11.sp, color = ApexColors.Emerald)
                            if (item.digestionNote.isNotBlank()) Text(item.digestionNote, fontSize = 11.sp, color = ApexColors.TextMuted)
                        }
                        Button(onClick = { vm.logMeal("snack", item.name, item.portionLabel, item.kcal, item.proteinG, item.carbsG, item.fatG, false) }, shape = RoundedCornerShape(10.dp)) {
                            Text("+Add", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        if (todayMeals.isNotEmpty()) {
            item { Text("TODAY'S FOOD LOG (${todayMeals.size})", style = MaterialTheme.typography.labelMedium, color = ApexColors.TextSecondary) }
            items(todayMeals, key = { it.id }) { m ->
                Card(colors = CardDefaults.cardColors(containerColor = ApexColors.CardDark), border = BorderStroke(1.dp, ApexColors.CardBorder)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${m.mealSlot.uppercase()}: ${m.foodName}", fontWeight = FontWeight.Medium, color = ApexColors.TextPrimary, fontSize = 13.sp)
                            Text("~${m.kcal} kcal · ~${m.proteinG}g P", fontSize = 11.sp, color = ApexColors.TextSecondary)
                        }
                        IconButton(onClick = { vm.deleteMeal(m.id) }) { Icon(Icons.Default.Delete, "Delete", tint = ApexColors.TextMuted) }
                    }
                }
            }
        }

        item {
            RpgHudFrame(accentColor = ApexColors.Amber) {
                SystemTagPill("WEEKLY PG PROTEIN SHOPPING LIST", ApexColors.Amber)
                shoppingList.forEach { Text("• $it", fontSize = 12.sp, color = ApexColors.TextSecondary) }
            }
        }
    }

    if (showOutsideDialog) {
        var name by remember { mutableStateOf("") }
        var kcal by remember { mutableStateOf("600") }
        var prot by remember { mutableStateOf("20") }
        AlertDialog(
            onDismissRequest = { showOutsideDialog = false },
            containerColor = ApexColors.CardDark,
            title = { Text("Log Outside Meal (Zero Guilt)", color = ApexColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("One outside meal does not ruin progress. Log honestly and resume normal meals.", fontSize = 12.sp, color = ApexColors.TextSecondary)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Meal name") }, singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next))
                    OutlinedTextField(value = kcal, onValueChange = { kcal = it }, label = { Text("Estimated kcal") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next))
                    OutlinedTextField(value = prot, onValueChange = { prot = it }, label = { Text("Estimated protein (g)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done))
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.logMeal("outside", name.ifBlank { "Outside Meal" }, "1 serving", kcal.toIntOrNull() ?: 600, prot.toIntOrNull() ?: 20, 65, 22, true)
                    showOutsideDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showOutsideDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun FocusLockToolScreen() {
    val ctx = LocalContext.current
    val presets = listOf(15, 25, 45)
    var selectedPresetIdx by remember { mutableIntStateOf(1) }
    var remainingSec by remember { mutableIntStateOf(0) }
    var running by remember { mutableStateOf(false) }

    val hasUsagePerm = remember {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        @Suppress("DEPRECATION")
        ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName) == AppOpsManager.MODE_ALLOWED
    }

    LaunchedEffect(running, remainingSec) {
        if (running && remainingSec > 0) {
            delay(1000)
            remainingSec--
            if (remainingSec == 0) running = false
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            IllustratedBannerCard(
                imageRes = R.drawable.banner_discipline,
                tag = "SEALED-INSPIRED FOCUS",
                tagColor = ApexColors.Violet,
                title = if (running) "Focus Lock Armed" else "Deep Focus Session",
                subtitle = "Put your phone face-down and reclaim uninterrupted attention.",
                compact = true,
                onClick = {}
            )
        }
        item {
            RpgHudFrame(accentColor = if (running) ApexColors.Amber else ApexColors.Violet) {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(170.dp)
                            .clip(CircleShape)
                            .background(ApexColors.Obsidian)
                            .border(3.dp, if (running) ApexColors.Amber else ApexColors.Violet.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val dispMin = (if (running) remainingSec else presets[selectedPresetIdx] * 60) / 60
                        val dispSec = (if (running) remainingSec else 0) % 60
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("%02d:%02d".format(dispMin, dispSec), fontFamily = FontFamily.Monospace, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold, color = ApexColors.TextPrimary)
                            Text(if (running) "ARMED" else "READY", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = if (running) ApexColors.Amber else ApexColors.TextMuted)
                        }
                    }
                    ApexSegmentedBar(
                        labels = listOf("15 min", "25 min", "45 min"),
                        selectedIndex = selectedPresetIdx,
                        onSelect = { if (!running) selectedPresetIdx = it },
                        accentColor = ApexColors.Violet
                    )
                    Button(
                        onClick = {
                            if (running) { running = false; remainingSec = 0 }
                            else { remainingSec = presets[selectedPresetIdx] * 60; running = true }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = if (running) ApexColors.Coral else ApexColors.Amber)
                    ) { Text(if (running) "END FOCUS SESSION" else "ARM FOCUS LOCK", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold) }
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = ApexColors.CardDark), border = BorderStroke(1.dp, ApexColors.CardBorder), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("TRANSPARENT ANDROID PERMISSIONS", style = MaterialTheme.typography.labelMedium, color = ApexColors.Gold)
                    Text(
                        if (hasUsagePerm) "Usage Access granted: Android permits foreground distraction awareness during active sessions."
                        else "Usage Access not granted: Running in pure Focus Timer fallback mode (zero hidden monitoring).",
                        fontSize = 12.sp, color = ApexColors.TextSecondary
                    )
                    if (!hasUsagePerm) {
                        OutlinedButton(onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } }, shape = RoundedCornerShape(10.dp)) {
                            Text("Review Android Usage Access (Optional)", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AbstinenceVaultScreen(vm: ApexViewModel) {
    val state by vm.abstinenceState.collectAsState()
    val campaign by vm.campaign.collectAsState()
    val urges by vm.urgeLogs.collectAsState()
    val lapses by vm.lapseLogs.collectAsState()

    var showUrgeDialog by remember { mutableStateOf(false) }
    var showLapseDialog by remember { mutableStateOf(false) }

    val st = state ?: AbstinenceStateEntity(streakStartDateIso = LocalDate.now().toString())
    val unifiedStreak = campaign?.overallStreak ?: 0
    val bestUnified = campaign?.bestOverallStreak ?: st.longestStreakDays
    val topTrigger = (urges.map { it.triggerTag } + lapses.map { it.triggerTag })
        .groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: "None logged yet"

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 28.dp)) {
        item {
            RpgHudFrame(accentColor = ApexColors.Violet) {
                SystemTagPill("UNIFIED STREAK VAULT · 100% PRIVATE", ApexColors.Violet)
                Text("🔥 $unifiedStreak-Day Unified Streak", style = MaterialTheme.typography.headlineLarge, color = ApexColors.TextPrimary)
                Text("Best streak: ${bestUnified}d · Total clean check-ins: ${st.totalCleanDays}d", fontSize = 12.sp, color = ApexColors.TextSecondary)
                Text("Strict rule: Recording a lapse resets your main flame streak to 0. Top trigger: $topTrigger", fontSize = 12.sp, color = ApexColors.Amber)
                Button(
                    onClick = { vm.confirmCleanDay() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Emerald)
                ) { Text("Commit & Confirm Clean Day (+35 XP)", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold) }
            }
        }

        item {
            RpgHudFrame(accentColor = ApexColors.Amber) {
                SystemTagPill("IMMEDIATE URGE PROTOCOL", ApexColors.Amber)
                Text("1. Put phone down & leave your room immediately.", fontSize = 13.sp, color = ApexColors.TextPrimary)
                Text("2. Take a 10-minute brisk walk outside or do 20 push-ups.", fontSize = 13.sp, color = ApexColors.TextPrimary)
                Text("3. Phone-free bedtime: charge phone away from bed.", fontSize = 13.sp, color = ApexColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { showUrgeDialog = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) { Text("Log Urge") }
                    OutlinedButton(onClick = { showLapseDialog = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp), border = BorderStroke(1.dp, ApexColors.Coral)) {
                        Text("Record Lapse", color = ApexColors.Coral)
                    }
                }
            }
        }

        if (lapses.isNotEmpty()) {
            item { Text("PRIVATE LAPSE PATTERNS (SUBJECTIVE OBSERVATIONS)", style = MaterialTheme.typography.labelMedium, color = ApexColors.TextSecondary) }
            items(lapses.take(5)) { l ->
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = ApexColors.CardDark), border = BorderStroke(1.dp, ApexColors.CardBorder)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("${l.dateIso} · Trigger: ${l.triggerTag}", fontWeight = FontWeight.SemiBold, color = ApexColors.Coral, fontSize = 12.sp)
                        Text("Recovery action: ${l.immediateRecoveryAction}", fontSize = 12.sp, color = ApexColors.Emerald)
                        Text("Self-reported: Energy ${l.perceivedEnergy}/5 · Focus ${l.perceivedFocus}/5 · Sleep ${l.perceivedSleep}/5", fontSize = 11.sp, color = ApexColors.TextSecondary)
                    }
                }
            }
        }

        item {
            TextButton(onClick = { vm.deleteAllPrivateAbstinenceData() }) {
                Text("Permanently Delete All Private Abstinence Records", color = ApexColors.Coral, fontSize = 12.sp)
            }
        }
    }

    if (showUrgeDialog) {
        val triggers = listOf("alone_extended" to "Alone", "late_night_phone" to "Late Phone", "weekend" to "Weekend")
        var trigIdx by remember { mutableIntStateOf(0) }
        var action by remember { mutableStateOf("Left room + 10m walk") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showUrgeDialog = false },
            containerColor = ApexColors.CardDark,
            title = { Text("Log Urge & Redirect", color = ApexColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ApexSegmentedBar(triggers.map { it.second }, trigIdx, { trigIdx = it })
                    OutlinedTextField(value = action, onValueChange = { action = it }, label = { Text("Redirect action taken") })
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Private note") })
                }
            },
            confirmButton = {
                Button(onClick = { vm.logUrge(triggers[trigIdx].first, 6, action, true, note); showUrgeDialog = false }) { Text("Save (Resisted)") }
            },
            dismissButton = { TextButton(onClick = { showUrgeDialog = false }) { Text("Cancel") } }
        )
    }

    if (showLapseDialog) {
        var trigger by remember { mutableStateOf("late_night_phone") }
        var whatLed by remember { mutableStateOf("") }
        var recovery by remember { mutableStateOf("Leave room, drink water, phone away from bed tonight") }
        var energy by remember { mutableFloatStateOf(3f) }
        var focus by remember { mutableFloatStateOf(3f) }
        AlertDialog(
            onDismissRequest = { showLapseDialog = false },
            containerColor = ApexColors.CardDark,
            title = { Text("Honest Lapse Review", color = ApexColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("This resets your single unified streak to 0 (including Today's flame & widget). Lifetime Level, XP, and workout history stay intact.", fontSize = 11.sp, color = ApexColors.TextSecondary)
                    OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("Trigger") })
                    OutlinedTextField(value = whatLed, onValueChange = { whatLed = it }, label = { Text("What led to it?") })
                    OutlinedTextField(value = recovery, onValueChange = { recovery = it }, label = { Text("Immediate recovery action") })
                    ApexSliderRow("Subjective Energy", "${energy.toInt()}/5", energy, 1f..5f, { energy = it }, ApexColors.Amber)
                    ApexSliderRow("Subjective Focus", "${focus.toInt()}/5", focus, 1f..5f, { focus = it }, ApexColors.Gold)
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.logLapse(trigger, whatLed, recovery, energy.toInt(), focus.toInt(), 3, 3, 3)
                    showLapseDialog = false
                }, colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Coral)) { Text("Record & Reset Streak", color = ApexColors.Obsidian) }
            },
            dismissButton = { TextButton(onClick = { showLapseDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun CheckInToolScreen(vm: ApexViewModel) {
    val profile by vm.profile.collectAsState()
    var weight by remember(profile) { mutableStateOf(profile?.currentWeightKg?.toString() ?: "78.0") }
    var sleep by remember { mutableStateOf("7.5") }
    var steps by remember { mutableStateOf("8000") }
    var water by remember { mutableStateOf("3.0") }
    var calf by remember { mutableFloatStateOf(2f) }
    var reflection by remember { mutableStateOf("") }

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            RpgHudFrame(accentColor = ApexColors.Amber) {
                SystemTagPill("EVENING CHECK-IN & METRICS", ApexColors.Amber)
                OutlinedTextField(value = weight, onValueChange = { weight = it }, label = { Text("Morning Weight (kg)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next), shape = RoundedCornerShape(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sleep, onValueChange = { sleep = it }, label = { Text("Sleep (hrs)") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next), shape = RoundedCornerShape(10.dp))
                    OutlinedTextField(value = steps, onValueChange = { steps = it }, label = { Text("Steps") }, modifier = Modifier.weight(1f), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next), shape = RoundedCornerShape(10.dp))
                }
                OutlinedTextField(value = water, onValueChange = { water = it }, label = { Text("Water (L)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done), shape = RoundedCornerShape(10.dp))
                ApexSliderRow("Calf / Lower-leg Discomfort", "${calf.toInt()}/10", calf, 0f..10f, { calf = it }, if (calf >= 6f) ApexColors.Coral else ApexColors.Emerald)
                OutlinedTextField(value = reflection, onValueChange = { reflection = it }, label = { Text("Daily Reflection & Tomorrow's Priority") }, modifier = Modifier.fillMaxWidth(), minLines = 3, shape = RoundedCornerShape(10.dp))
                Button(
                    onClick = {
                        vm.logDailyCheckIn(weight.toFloatOrNull(), sleep.toFloatOrNull() ?: 7f, 4, steps.toIntOrNull() ?: 0, water.toFloatOrNull() ?: 2.5f, calf.toInt(), reflection)
                        reflection = ""
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                ) { Text("Save Daily Check-In (+20 XP)", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
}
