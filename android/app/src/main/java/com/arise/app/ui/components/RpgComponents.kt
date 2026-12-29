package com.arise.app.ui.components

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.arise.app.R
import com.arise.app.ui.theme.ApexColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@DrawableRes
fun avatarDrawableForStage(stage: Int): Int = when (stage) {
    1 -> R.drawable.avatar_stage_1
    2 -> R.drawable.avatar_stage_2
    3 -> R.drawable.avatar_stage_3
    else -> R.drawable.avatar_stage_4
}

/**
 * Custom dark-manhwa [SYSTEM] RPG HUD frame with glowing corner brackets.
 */
@Composable
fun RpgHudFrame(
    modifier: Modifier = Modifier,
    accentColor: Color = ApexColors.Amber,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(listOf(Color(0xFF221E1A), Color(0xFF14120F)))
            )
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
    ) {
        Canvas(Modifier.matchParentSize()) {
            val len = 16.dp.toPx()
            val stroke = 2.2.dp.toPx()
            val c = accentColor.copy(alpha = 0.85f)
            drawLine(c, Offset(0f, len), Offset(0f, 0f), stroke)
            drawLine(c, Offset(0f, 0f), Offset(len, 0f), stroke)
            drawLine(c, Offset(size.width - len, 0f), Offset(size.width, 0f), stroke)
            drawLine(c, Offset(size.width, 0f), Offset(size.width, len), stroke)
            drawLine(c, Offset(0f, size.height - len), Offset(0f, size.height), stroke)
            drawLine(c, Offset(0f, size.height), Offset(len, size.height), stroke)
            drawLine(c, Offset(size.width - len, size.height), Offset(size.width, size.height), stroke)
            drawLine(c, Offset(size.width, size.height - len), Offset(size.width, size.height), stroke)
        }
        Column(
            modifier = Modifier.fillMaxWidth().padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
fun SystemTagPill(text: String, color: Color = ApexColors.Amber) {
    Surface(
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = "✦ $text",
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Sleek circular RPG Check button (replaces clunky default Material Checkboxes).
 */
@Composable
fun ApexCheckCircle(
    checked: Boolean,
    onToggle: () -> Unit,
    accentColor: Color = ApexColors.Emerald
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(if (checked) accentColor else Color(0xFF14120F))
            .border(1.5.dp, if (checked) accentColor else ApexColors.CardBorder, CircleShape)
            .clickable(onClick = onToggle),
        contentAlignment = Alignment.Center
    ) {
        if (checked) {
            Icon(Icons.Default.Check, "Done", tint = ApexColors.Obsidian, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * Crisp equal-width segmented pill bar (fixes cramped Material FilterChips).
 */
@Composable
fun ApexSegmentedBar(
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    highlightDots: Set<Int> = emptySet(),
    accentColor: Color = ApexColors.Bone
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF161411))
            .border(1.dp, ApexColors.CardBorder, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) accentColor else Color.Transparent)
                    .clickable { onSelect(index) }
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (selected) ApexColors.Obsidian else ApexColors.TextSecondary,
                        maxLines = 1
                    )
                    if (index in highlightDots) {
                        Spacer(Modifier.height(2.dp))
                        Box(
                            Modifier.size(4.dp).clip(CircleShape)
                                .background(if (selected) ApexColors.Obsidian else ApexColors.Emerald)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean labeled slider with subtle RPG track styling (fixes ugly Material default sliders).
 */
@Composable
fun ApexSliderRow(
    label: String,
    valueText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    accentColor: Color = ApexColors.Amber
) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = ApexColors.TextSecondary)
            Surface(color = accentColor.copy(alpha = 0.16f), shape = RoundedCornerShape(6.dp)) {
                Text(valueText, Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = accentColor)
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = ApexColors.CardBorder
            )
        )
    }
}

/**
 * Properly constrained switch row (never clips or pushes switch off-screen).
 */
@Composable
fun ApexSwitchRow(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    titleColor: Color = ApexColors.TextPrimary,
    accentColor: Color = ApexColors.Amber
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = titleColor)
            if (subtitle != null) Text(subtitle, fontSize = 11.sp, color = ApexColors.TextMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ApexColors.Obsidian,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = ApexColors.TextSecondary,
                uncheckedTrackColor = ApexColors.Obsidian,
                uncheckedBorderColor = ApexColors.CardBorder
            )
        )
    }
}

/**
 * Full-bleed illustrated dark anime Quest / Feature Card.
 */
@Composable
fun IllustratedBannerCard(
    @DrawableRes imageRes: Int,
    tag: String,
    tagColor: Color,
    title: String,
    subtitle: String,
    badgeRight: String? = null,
    progress: Float? = null,
    compact: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    footerContent: (@Composable RowScope.() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, tagColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(imageRes),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize()
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x990E0D0B),
                        0.5f to Color(0xCC14120E),
                        1.0f to Color(0xF50E0D0B)
                    )
                )
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(if (compact) 13.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                SystemTagPill(tag, tagColor)
                if (badgeRight != null) {
                    Surface(color = Color(0xCC171512), shape = RoundedCornerShape(8.dp), border = BorderStroke(1.dp, tagColor.copy(alpha = 0.45f))) {
                        Text(badgeRight, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.TextPrimary)
                    }
                }
            }
            Text(title, fontSize = if (compact) 16.sp else 19.sp, fontWeight = FontWeight.ExtraBold, color = ApexColors.TextPrimary)
            Text(subtitle, fontSize = 12.sp, color = ApexColors.TextSecondary, lineHeight = 17.sp)
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = tagColor,
                    trackColor = Color(0x88000000)
                )
            }
            if (footerContent != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = footerContent
                )
            }
        }
    }
}

/**
 * 6-Axis Hexagon RPG Stat Radar Chart drawn cleanly on Compose Canvas.
 */
@Composable
fun HexagonRadarChart(
    stats: List<Pair<String, Int>>,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.size(230.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(30.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val maxR = size.minDimension / 2f

                listOf(0.35f, 0.68f, 1.0f).forEach { frac ->
                    val path = Path()
                    for (i in 0 until 6) {
                        val angle = (-90.0 + i * 60.0) * PI / 180.0
                        val x = cx + (maxR * frac * cos(angle)).toFloat()
                        val y = cy + (maxR * frac * sin(angle)).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(path, color = ApexColors.CardBorder, style = Stroke(width = 1.5.dp.toPx()))
                }

                for (i in 0 until 6) {
                    val angle = (-90.0 + i * 60.0) * PI / 180.0
                    drawLine(
                        color = ApexColors.CardBorder.copy(alpha = 0.6f),
                        start = Offset(cx, cy),
                        end = Offset(cx + (maxR * cos(angle)).toFloat(), cy + (maxR * sin(angle)).toFloat()),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val statPath = Path()
                stats.take(6).forEachIndexed { i, (_, value) ->
                    val frac = (value.toFloat() / 100f).coerceIn(0.22f, 1f)
                    val angle = (-90.0 + i * 60.0) * PI / 180.0
                    val x = cx + (maxR * frac * cos(angle)).toFloat()
                    val y = cy + (maxR * frac * sin(angle)).toFloat()
                    if (i == 0) statPath.moveTo(x, y) else statPath.lineTo(x, y)
                }
                statPath.close()
                drawPath(statPath, color = ApexColors.Amber.copy(alpha = 0.28f))
                drawPath(statPath, color = ApexColors.Amber, style = Stroke(width = 2.5.dp.toPx()))

                stats.take(6).forEachIndexed { i, (_, value) ->
                    val frac = (value.toFloat() / 100f).coerceIn(0.22f, 1f)
                    val angle = (-90.0 + i * 60.0) * PI / 180.0
                    val x = cx + (maxR * frac * cos(angle)).toFloat()
                    val y = cy + (maxR * frac * sin(angle)).toFloat()
                    drawCircle(color = ApexColors.Amber, radius = 4.dp.toPx(), center = Offset(x, y))
                }
            }
            if (stats.size >= 6) {
                Text("${stats[0].first} ${stats[0].second}", Modifier.align(Alignment.TopCenter), fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Amber)
                Text("${stats[3].first} ${stats[3].second}", Modifier.align(Alignment.BottomCenter), fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Emerald)
                Text("${stats[1].first} ${stats[1].second}", Modifier.align(Alignment.TopEnd).padding(top = 52.dp), fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Gold)
                Text("${stats[2].first} ${stats[2].second}", Modifier.align(Alignment.BottomEnd).padding(bottom = 52.dp), fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Violet)
                Text("${stats[5].first} ${stats[5].second}", Modifier.align(Alignment.TopStart).padding(top = 52.dp), fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Emerald)
                Text("${stats[4].first} ${stats[4].second}", Modifier.align(Alignment.BottomStart).padding(bottom = 52.dp), fontFamily = FontFamily.Monospace, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = ApexColors.Coral)
            }
        }
    }
}

/**
 * Looping animated Exercise Form GIF viewer loaded offline from assets/exercise_gifs/<id>.gif.
 * Tap to open an enlarged view with form instructions.
 */
@Composable
fun ExerciseGifPlayer(
    exerciseId: String,
    exerciseName: String,
    instructions: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }

    val gifLoader = remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }

    val assetUri = remember(exerciseId) { "file:///android_asset/exercise_gifs/$exerciseId.gif" }
    val studioBg = remember(exerciseId) {
        if (exerciseId in setOf("incline_db_press", "ohp_db", "lat_pulldown", "cable_row")) {
            Color(0xFF5D5D5D) // Seamless neutral studio match for 3D gym machine renders
        } else {
            Color(0xFFFDFDFD) // Crisp Hevy/MuscleWiki anatomical white studio backdrop (zero blur, zero cropping!)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(205.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(studioBg)
            .border(1.dp, ApexColors.CardBorder, RoundedCornerShape(14.dp))
            .clickable { expanded = true }
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(assetUri)
                .crossfade(false)
                .build(),
            imageLoader = gifLoader,
            contentDescription = "$exerciseName animated form demo",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize()
        )
        Surface(
            color = Color(0xD912100E),
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, ApexColors.Amber.copy(alpha = 0.6f)),
            modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
        ) {
            Text(
                "HD 3D · TAP TO EXPAND",
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                fontFamily = FontFamily.Monospace,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = ApexColors.TextPrimary
            )
        }
    }

    if (expanded) {
        AlertDialog(
            onDismissRequest = { expanded = false },
            containerColor = ApexColors.CardDark,
            title = {
                Text(exerciseName, color = ApexColors.TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(260.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(studioBg)
                            .border(1.dp, ApexColors.Amber.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(context).data(assetUri).build(),
                            imageLoader = gifLoader,
                            contentDescription = "$exerciseName enlarged GIF",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Text(instructions, fontSize = 13.sp, color = ApexColors.TextSecondary, lineHeight = 19.sp)
                }
            },
            confirmButton = {
                Button(
                    onClick = { expanded = false },
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                ) {
                    Text("Got It", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold)
                }
            }
        )
    }
}
