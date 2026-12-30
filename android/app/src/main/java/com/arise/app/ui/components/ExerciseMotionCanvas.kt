package com.arise.app.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.talktofit.exerciseplayer.Exercise
import app.talktofit.exerciseplayer.ExerciseLibrary
import app.talktofit.exerciseplayer.ExercisePlayer
import app.talktofit.exerciseplayer.ExercisePlayerView
import app.talktofit.exerciseplayer.ExerciseSex
import app.talktofit.exerciseplayer.ExerciseTheme
import com.arise.app.ui.theme.ApexColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Shared singleton cache of our offline 3D OpenGL ES Exercise Library (assets/exercises3d/).
 * Powered by TalktoFit 3D Exercises (MIT License) with realistic sculpted 3D human body & gym equipment.
 */
object Arise3DExerciseCatalog {
    @Volatile
    private var cachedLibrary: ExerciseLibrary? = null

    @Volatile
    private var cachedMap: Map<String, Exercise>? = null

    fun library(context: Context): ExerciseLibrary {
        return cachedLibrary ?: synchronized(this) {
            cachedLibrary ?: ExerciseLibrary(context.applicationContext.assets, "exercises3d").also {
                cachedLibrary = it
            }
        }
    }

    /** Pre-warms catalog.json and male 3D anatomical skin texture on IO so Workout cards appear with 0ms delay. */
    suspend fun prewarm(context: Context) {
        withContext(Dispatchers.IO) {
            runCatching {
                val lib = library(context)
                if (cachedMap == null) {
                    cachedMap = lib.exercises().associateBy { it.id }
                }
                ExercisePlayerView.prewarmSkin(lib, ExerciseSex.MALE)
            }
        }
    }

    suspend fun exercisesById(context: Context): Map<String, Exercise> {
        cachedMap?.let { return it }
        return withContext(Dispatchers.IO) {
            cachedMap ?: library(context).exercises().associateBy { it.id }.also {
                cachedMap = it
            }
        }
    }
}

private data class Exercise3DSpec(
    val clipSlug: String,
    val alternateSlug: String? = null,
    val alternateLabel: String? = null,
    val primaryLabel: String? = null,
    val defaultSpeed: Float = 1.0f,
    val formHint: String
)

private fun resolve3DSpec(exerciseId: String): Exercise3DSpec = when (exerciseId) {
    "tibialis_raise" -> Exercise3DSpec(
        clipSlug = "tibialis-raise",
        formHint = "WALL TIBIALIS · LIFT TOES HIGH"
    )
    "glute_bridge" -> Exercise3DSpec(
        clipSlug = "single-leg-glute-bridge",
        formHint = "1 LEG EXTENDED · DRIVE THROUGH HEEL"
    )
    "pullup_negatives" -> Exercise3DSpec(
        clipSlug = "pull-ups",
        defaultSpeed = 0.55f,
        formHint = "SLOW 5s NEGATIVE · CONTROL LOWERING"
    )
    "scapular_pullup_hang" -> Exercise3DSpec(
        clipSlug = "scapular-pull-up",
        formHint = "ELBOWS LOCKED · DEPRESS SCAPULAE"
    )
    "bulgarian_split_squat" -> Exercise3DSpec(
        clipSlug = "bulgarian-split-squat",
        formHint = "REAR FOOT ELEVATED · VERTICAL SHIN"
    )
    "goblet_squat" -> Exercise3DSpec(
        clipSlug = "dumbbell-goblet-squat",
        formHint = "BRACE CORE · FULL CONTROLLED DEPTH"
    )
    "rdl_db" -> Exercise3DSpec(
        clipSlug = "deficit-dumbbell-romanian-deadlift",
        formHint = "HIP HINGE · SOFT KNEES · FLAT BACK"
    )
    "incline_db_press" -> Exercise3DSpec(
        clipSlug = "dumbbell-incline-bench-press",
        formHint = "30° BENCH · 2s DESCENT · NO FLARE"
    )
    "push_up" -> Exercise3DSpec(
        clipSlug = "push-up",
        formHint = "RIGID PLANK · 2s LOWER · FULL LOCKOUT"
    )
    "ohp_db" -> Exercise3DSpec(
        clipSlug = "dumbbell-seated-overhead-press",
        formHint = "RIBS DOWN · PRESS STRAIGHT OVERHEAD"
    )
    "pike_push_up" -> Exercise3DSpec(
        clipSlug = "pike-push-up",
        formHint = "HIPS HIGH · CROWN FORWARD OF HANDS"
    )
    "lat_pulldown" -> Exercise3DSpec(
        clipSlug = "lat-pulldown",
        formHint = "PULL TO UPPER CHEST · SQUEEZE LATS"
    )
    "cable_row" -> Exercise3DSpec(
        clipSlug = "machine-seated-cable-row",
        formHint = "PULL TO LOWER RIBS · CHEST PROUD"
    )
    "standing_calf_raise" -> Exercise3DSpec(
        clipSlug = "standing-calf-raise-machine",
        defaultSpeed = 0.8f,
        formHint = "2s STRETCH PAUSE · RISE ONTO BIG TOE"
    )
    "single_leg_calf_raise" -> Exercise3DSpec(
        clipSlug = "single-leg-standing-calf-raise",
        defaultSpeed = 0.8f,
        formHint = "1-LEG SLOW ECCENTRIC · FULL STRETCH"
    )
    else -> Exercise3DSpec(
        clipSlug = "dead-bug",
        alternateSlug = "rkc-plank",
        primaryLabel = "Dead Bug",
        alternateLabel = "RKC Plank",
        formHint = "LOWER BACK GLUED · CONTROLLED BREATH"
    )
}

/**
 * Realistic real-time 3D OpenGL ES 3.0 Anatomical Exercise Demo Player.
 * Renders a sculpted 3D human model + 3D gym equipment live on the phone GPU with
 * Blaze-Orange anatomical muscle activation, 0.5x slow-mo, pause/play, 360° orbit,
 * pinch zoom, and Common Form Mistake vs Good Form comparison!
 */
@Composable
fun ExerciseMotionPlayer(
    exerciseId: String,
    exerciseName: String,
    instructions: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spec = remember(exerciseId) { resolve3DSpec(exerciseId) }
    val library = remember(context) { Arise3DExerciseCatalog.library(context) }

    var useAlternate by remember(exerciseId) { mutableStateOf(false) }
    val activeSlug = if (useAlternate && spec.alternateSlug != null) spec.alternateSlug else spec.clipSlug

    var exercise by remember(activeSlug) { mutableStateOf<Exercise?>(null) }
    var loadError by remember(activeSlug) { mutableStateOf<String?>(null) }
    var playing by remember(exerciseId) { mutableStateOf(true) }
    var slowMo by remember(exerciseId) { mutableStateOf(false) }
    var expanded by remember(exerciseId) { mutableStateOf(false) }

    LaunchedEffect(activeSlug) {
        loadError = null
        try {
            val map = Arise3DExerciseCatalog.exercisesById(context)
            exercise = map[activeSlug] ?: map.values.firstOrNull()
        } catch (e: Exception) {
            loadError = e.message ?: "Unable to load 3D model"
        }
    }

    val effectiveSpeed = if (slowMo) (spec.defaultSpeed * 0.5f) else spec.defaultSpeed
    val primaryMuscleText = remember(exercise) {
        val m = exercise?.muscles?.take(2)?.joinToString(" · ") { it.name.uppercase() }
        if (!m.isNullOrBlank()) m else "3D ANATOMY"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF14110E))
            .border(1.dp, ApexColors.CardBorder, RoundedCornerShape(14.dp))
    ) {
        // Top HUD bar (outside GLSurfaceView for crisp zero-flicker composition)
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF191512))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Color(0xFF221C16),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, ApexColors.Amber.copy(alpha = 0.7f)),
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Text(
                    "✦ $primaryMuscleText",
                    Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = ApexColors.Amber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (spec.alternateSlug != null) {
                    Surface(
                        color = Color(0xFF221C16),
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, ApexColors.Emerald.copy(alpha = 0.65f)),
                        modifier = Modifier.clickable { useAlternate = !useAlternate }
                    ) {
                        Text(
                            if (useAlternate) (spec.primaryLabel ?: "Swap") else (spec.alternateLabel ?: "Swap"),
                            Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            fontFamily = FontFamily.Monospace,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = ApexColors.Emerald
                        )
                    }
                }
                Surface(
                    color = if (slowMo) ApexColors.Gold else Color(0xFF221C16),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, ApexColors.Gold.copy(alpha = 0.6f)),
                    modifier = Modifier.clickable { slowMo = !slowMo }
                ) {
                    Text(
                        if (slowMo) "0.5x" else "1x",
                        Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (slowMo) ApexColors.Obsidian else ApexColors.Gold
                    )
                }
                Surface(
                    color = Color(0xFF221C16),
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, ApexColors.CardBorder),
                    modifier = Modifier.clickable { playing = !playing }
                ) {
                    Text(
                        if (playing) "⏸" else "▶",
                        Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        fontSize = 9.sp,
                        color = ApexColors.TextPrimary
                    )
                }
            }
        }

        // Dedicated real-time 3D OpenGL ES 3.0 Viewport (scroll-safe inline; tap opens 360° studio!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .background(Color(0xFF0E0D0B))
                .clickable { expanded = true },
            contentAlignment = Alignment.Center
        ) {
            val loaded = exercise
            when {
                loadError != null -> {
                    Text("3D model error: $loadError", fontSize = 11.sp, color = ApexColors.Coral)
                }
                loaded != null && !expanded -> {
                    ExercisePlayer(
                        exercise = loaded,
                        library = library,
                        modifier = Modifier.fillMaxSize(),
                        sex = ExerciseSex.MALE,
                        playing = playing,
                        speed = effectiveSpeed,
                        theme = ExerciseTheme.ARISE_OBSIDIAN,
                        accent = ApexColors.Amber,
                        interactiveOrbit = false,
                        onError = { loadError = it.message }
                    )
                }
                else -> {
                    CircularProgressIndicator(
                        color = ApexColors.Amber,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Bottom HUD bar
        Row(
            Modifier
                .fillMaxWidth()
                .background(Color(0xFF191512))
                .clickable { expanded = true }
                .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                spec.formHint,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ApexColors.Bone,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "3D · 360° STUDIO ⤢",
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ApexColors.Gold,
                maxLines = 1
            )
        }
    }

    // Fullscreen Interactive 360° 3D Studio Modal (Drag 360°, Pinch Zoom, Slow-Mo, Mistake vs Good Form!)
    if (expanded && exercise != null) {
        val ex = exercise!!
        var selectedMistake by remember(ex.id) { mutableStateOf<Exercise.Mistake?>(null) }
        var showWrongForm by remember(ex.id) { mutableStateOf(true) }
        var modalPlaying by remember(ex.id) { mutableStateOf(true) }
        var modalSlowMo by remember(ex.id) { mutableStateOf(slowMo) }

        Dialog(
            onDismissRequest = { expanded = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 24.dp),
                shape = RoundedCornerShape(18.dp),
                color = ApexColors.CardDark,
                border = BorderStroke(1.dp, ApexColors.Amber.copy(alpha = 0.55f))
            ) {
                Column(
                    Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(exerciseName, color = ApexColors.TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                            Text("Drag to rotate 360° · Pinch to zoom · Tap muscle to isolate", fontSize = 10.sp, color = ApexColors.TextMuted)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                color = if (modalSlowMo) ApexColors.Gold else Color(0xFF221C16),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, ApexColors.Gold.copy(alpha = 0.6f)),
                                modifier = Modifier.clickable { modalSlowMo = !modalSlowMo }
                            ) {
                                Text(
                                    if (modalSlowMo) "0.5x" else "1x",
                                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (modalSlowMo) ApexColors.Obsidian else ApexColors.Gold
                                )
                            }
                            Surface(
                                color = Color(0xFF221C16),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, ApexColors.CardBorder),
                                modifier = Modifier.clickable { modalPlaying = !modalPlaying }
                            ) {
                                Text(
                                    if (modalPlaying) "⏸" else "▶",
                                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    fontSize = 10.sp,
                                    color = ApexColors.TextPrimary
                                )
                            }
                        }
                    }

                    // Large interactive 360° 3D OpenGL ES viewport
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, ApexColors.Amber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    ) {
                        ExercisePlayer(
                            exercise = ex,
                            library = library,
                            modifier = Modifier.fillMaxSize(),
                            sex = ExerciseSex.MALE,
                            playing = modalPlaying,
                            speed = if (modalSlowMo) (spec.defaultSpeed * 0.5f) else spec.defaultSpeed,
                            mistake = selectedMistake,
                            wrong = showWrongForm,
                            theme = ExerciseTheme.ARISE_OBSIDIAN,
                            accent = if (selectedMistake != null && showWrongForm) ApexColors.Coral else ApexColors.Amber,
                            interactiveOrbit = true
                        )
                    }

                    // Form Mistake vs Correct Form inspector pills!
                    if (ex.mistakes.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("FORM CHECK · COMPARE GOOD VS COMMON MISTAKES", fontFamily = FontFamily.Monospace, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = ApexColors.Gold)
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    color = if (selectedMistake == null) ApexColors.Emerald else Color(0xFF221C16),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, ApexColors.Emerald.copy(alpha = 0.6f)),
                                    modifier = Modifier.clickable { selectedMistake = null }
                                ) {
                                    Text(
                                        "✓ Good Form",
                                        Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selectedMistake == null) ApexColors.Obsidian else ApexColors.Emerald
                                    )
                                }
                                ex.mistakes.forEach { m ->
                                    val isSel = selectedMistake?.id == m.id
                                    Surface(
                                        color = if (isSel) ApexColors.Coral else Color(0xFF221C16),
                                        shape = RoundedCornerShape(8.dp),
                                        border = BorderStroke(1.dp, ApexColors.Coral.copy(alpha = 0.6f)),
                                        modifier = Modifier.clickable {
                                            selectedMistake = m
                                            showWrongForm = true
                                        }
                                    ) {
                                        Text(
                                            "✗ ${m.id.replaceFirstChar { it.uppercase() }}",
                                            Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSel) ApexColors.Obsidian else ApexColors.Coral
                                        )
                                    }
                                }
                            }
                            if (selectedMistake != null) {
                                val m = selectedMistake!!
                                val cardAccent = if (showWrongForm) ApexColors.Coral else ApexColors.Emerald
                                Surface(
                                    color = cardAccent.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                if (showWrongForm) {
                                                    "✗ WHAT'S GOING WRONG · ${m.region.uppercase()}"
                                                } else {
                                                    "✓ GOOD FORM FIX · ${m.region.uppercase()}"
                                                },
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = cardAccent
                                            )
                                            Text(
                                                if (showWrongForm) m.label else "Correcting: ${m.label}",
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = ApexColors.TextPrimary
                                            )
                                        }
                                        TextButton(onClick = { showWrongForm = !showWrongForm }) {
                                            Text(
                                                if (showWrongForm) "Show Good Form" else "Show Mistake",
                                                color = ApexColors.Amber,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                }
                            } else {
                                Text(
                                    "✓ Showing good form · Tap any red mistake pill above to see what goes wrong.",
                                    fontSize = 11.sp,
                                    color = ApexColors.TextMuted
                                )
                            }
                        }
                    }

                    Text(instructions, fontSize = 12.sp, color = ApexColors.TextSecondary, lineHeight = 18.sp)

                    Button(
                        onClick = { expanded = false },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                    ) {
                        Text("Close 3D Studio", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
