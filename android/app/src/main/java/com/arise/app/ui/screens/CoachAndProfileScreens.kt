package com.arise.app.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Key
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.arise.app.data.db.UserProfileEntity
import com.arise.app.notifications.AriseIconStyle
import com.arise.app.notifications.DynamicIconManager
import com.arise.app.notifications.NotificationHelper
import com.arise.app.ui.ApexViewModel
import com.arise.app.ui.components.ApexSwitchRow
import com.arise.app.ui.components.RpgHudFrame
import com.arise.app.ui.components.SystemTagPill
import com.arise.app.ui.theme.ApexColors
import com.arise.app.widget.StreakWidgetProvider

@Composable
fun CoachScreen(vm: ApexViewModel) {
    val profile by vm.profile.collectAsState()
    val messages by vm.coachMessages.collectAsState()
    val recs by vm.coachRecs.collectAsState()
    val memories by vm.coachMemory.collectAsState()

    val prof = profile ?: UserProfileEntity()
    var input by remember { mutableStateOf("") }
    var showMemory by remember { mutableStateOf(false) }
    var showApiKeyDialog by remember { mutableStateOf(false) }
    val hasGeminiKey = prof.geminiApiKey.isNotBlank()

    val quickPrompts = listOf(
        "My calves feel weak again — how should I train this week?",
        "Build my exact eating strategy for today's PG menu",
        "I only have 20 minutes today. Give me a concrete plan",
        "Review my logged numbers honestly and tell me what to fix"
    )

    Column(Modifier.fillMaxSize().background(ApexColors.Obsidian)) {
        // Live AI Status HUD Header
        Box(Modifier.padding(12.dp)) {
            RpgHudFrame(accentColor = if (hasGeminiKey) ApexColors.Emerald else ApexColors.Amber) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            Modifier.size(9.dp).clip(CircleShape)
                                .background(if (hasGeminiKey) ApexColors.Emerald else ApexColors.Amber)
                        )
                        Column {
                            Text(
                                if (hasGeminiKey) "LIVE GEMINI 2.5 FLASH" else "CONNECT FREE GEMINI API",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (hasGeminiKey) ApexColors.Emerald else ApexColors.Amber
                            )
                            Text(
                                if (hasGeminiKey) "Reading your workouts, PG meals & memory"
                                else "Free key from aistudio.google.com/apikey",
                                fontSize = 11.sp,
                                color = ApexColors.TextSecondary
                            )
                        }
                    }
                    IconButton(onClick = { showApiKeyDialog = true }) {
                        Icon(Icons.Default.Key, "API Key", tint = if (hasGeminiKey) ApexColors.Emerald else ApexColors.Amber)
                    }
                    TextButton(onClick = { showMemory = !showMemory }) {
                        Text(if (showMemory) "Chat" else "Memory", color = ApexColors.Gold, fontWeight = FontWeight.Bold)
                    }
                }
                if (!hasGeminiKey) {
                    Button(
                        onClick = { showApiKeyDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                    ) {
                        Text("Set Free Gemini API Key", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    }
                }
            }
        }

        if (showMemory) {
            LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Text("INSPECTABLE COACHING MEMORY (${memories.size})", style = MaterialTheme.typography.labelMedium, color = ApexColors.TextSecondary) }
                items(memories, key = { it.id }) { mem ->
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = ApexColors.CardDark), border = BorderStroke(1.dp, ApexColors.CardBorder), shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(mem.category.uppercase(), style = MaterialTheme.typography.labelMedium, color = ApexColors.Amber)
                                Text(mem.factText, fontSize = 13.sp, color = ApexColors.TextPrimary)
                            }
                            IconButton(onClick = { vm.deleteCoachMemory(mem.id) }) { Icon(Icons.Default.Delete, "Delete", tint = ApexColors.TextMuted) }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                val pendingRecs = recs.filter { it.status == "pending" }
                if (pendingRecs.isNotEmpty()) {
                    item { Text("PROPOSED PLAN CHANGES (APPROVAL REQUIRED)", style = MaterialTheme.typography.labelMedium, color = ApexColors.Amber) }
                    items(pendingRecs, key = { it.id }) { rec ->
                        RpgHudFrame(accentColor = ApexColors.Amber) {
                            Text(rec.title, fontWeight = FontWeight.Bold, color = ApexColors.TextPrimary)
                            Text("Change: ${rec.whatToChange}", fontSize = 12.sp, color = ApexColors.TextPrimary)
                            Text("Why: ${rec.whyChange}", fontSize = 12.sp, color = ApexColors.TextSecondary)
                            Text("Data: ${rec.supportingData}", fontSize = 11.sp, color = ApexColors.TextMuted)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { vm.respondToRecommendation(rec, true) }, colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Emerald), shape = RoundedCornerShape(10.dp)) {
                                    Text("Approve", color = ApexColors.Obsidian, fontWeight = FontWeight.Bold)
                                }
                                OutlinedButton(onClick = { vm.respondToRecommendation(rec, false) }, shape = RoundedCornerShape(10.dp)) { Text("Reject", color = ApexColors.Coral) }
                            }
                        }
                    }
                }

                if (messages.isEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("QUICK COACHING PROMPTS", style = MaterialTheme.typography.labelMedium, color = ApexColors.TextSecondary)
                            quickPrompts.forEach { q ->
                                OutlinedButton(
                                    onClick = { vm.sendCoachPrompt(q, "problem_solving") },
                                    modifier = Modifier.fillMaxWidth(),
                                    border = BorderStroke(1.dp, ApexColors.CardBorder),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(q, fontSize = 12.sp, color = ApexColors.TextPrimary)
                                }
                            }
                        }
                    }
                }

                // Proper left/right aligned modern chat bubbles
                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.sender == "user"
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = if (isUser) Alignment.CenterEnd else Alignment.CenterStart
                    ) {
                        Card(
                            modifier = Modifier.fillMaxWidth(if (isUser) 0.84f else 0.94f),
                            colors = CardDefaults.cardColors(containerColor = if (isUser) ApexColors.AmberMuted else ApexColors.CardDark),
                            border = BorderStroke(1.dp, if (isUser) ApexColors.Amber else if (msg.isOfflineFallback) ApexColors.Coral.copy(alpha = 0.5f) else ApexColors.Emerald.copy(alpha = 0.6f)),
                            shape = RoundedCornerShape(
                                topStart = 16.dp,
                                topEnd = 16.dp,
                                bottomStart = if (isUser) 16.dp else 4.dp,
                                bottomEnd = if (isUser) 4.dp else 16.dp
                            )
                        ) {
                            Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    if (isUser) "YOU" else "COACH · ${msg.summary}",
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isUser) ApexColors.Amber else ApexColors.Emerald
                                )
                                Text(msg.fullBody, style = MaterialTheme.typography.bodyMedium, color = ApexColors.TextPrimary)
                                if (msg.observedPatterns.isNotBlank()) Text("Data: ${msg.observedPatterns}", fontSize = 11.sp, color = ApexColors.Gold)
                                if (msg.confidenceNote.isNotBlank()) Text(msg.confidenceNote, fontSize = 10.sp, color = ApexColors.TextMuted)
                            }
                        }
                    }
                }
            }

            // Sleek pill input bar (lifts cleanly above keyboard via imePadding)
            Surface(color = ApexColors.SurfaceDark, tonalElevation = 4.dp, modifier = Modifier.imePadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text("Ask your coach...", fontSize = 13.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        shape = RoundedCornerShape(24.dp)
                    )
                    FilledIconButton(
                        onClick = {
                            if (input.isNotBlank()) {
                                vm.sendCoachPrompt(input)
                                input = ""
                            }
                        },
                        modifier = Modifier.size(46.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = ApexColors.Amber)
                    ) { Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = ApexColors.Obsidian) }
                }
            }
        }
    }

    if (showApiKeyDialog) {
        var keyInput by remember(prof.geminiApiKey) { mutableStateOf(prof.geminiApiKey) }
        AlertDialog(
            onDismissRequest = { showApiKeyDialog = false },
            containerColor = ApexColors.CardDark,
            title = { Text("Live Gemini 2.5 Flash Setup", color = ApexColors.Amber, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Get a free API key at aistudio.google.com/apikey. Stored locally on your phone only. Private health/abstinence logs are NEVER sent unless enabled in Profile.",
                        fontSize = 12.sp,
                        color = ApexColors.TextSecondary
                    )
                    OutlinedTextField(
                        value = keyInput,
                        onValueChange = { keyInput = it },
                        label = { Text("Gemini API Key (AIza...)") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.updateProfile { it.copy(geminiApiKey = keyInput.trim(), aiConsentGranted = keyInput.isNotBlank()) }
                        showApiKeyDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Emerald)
                ) { Text("Save Key", color = ApexColors.Obsidian, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showApiKeyDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ProfileScreen(vm: ApexViewModel) {
    val ctx = LocalContext.current
    val profile by vm.profile.collectAsState()
    val prof = profile ?: UserProfileEntity()

    var weightStr by remember(prof) { mutableStateOf(prof.currentWeightKg.toString()) }
    var proteinStr by remember(prof) { mutableStateOf(prof.gradualProteinTargetG.toString()) }
    var kcalStr by remember(prof) { mutableStateOf(prof.dailyCalorieTarget.toString()) }
    var geminiKey by remember(prof) { mutableStateOf(prof.geminiApiKey) }
    var backendUrl by remember(prof) { mutableStateOf(prof.backendBaseUrl) }
    var token by remember(prof) { mutableStateOf(prof.pairingToken) }
    var exportPreview by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        Modifier.fillMaxSize().background(ApexColors.Obsidian).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 28.dp)
    ) {
        item { Text("PROFILE, AI & PRIVACY", style = MaterialTheme.typography.headlineMedium, color = ApexColors.TextPrimary) }

        item {
            RpgHudFrame(accentColor = ApexColors.Amber) {
                SystemTagPill("BODY, GYM & NUTRITION TARGETS", ApexColors.Amber)
                ApexSwitchRow(
                    title = "Cult Elite Gym Active",
                    subtitle = "Switches workouts between Gym and Home splits",
                    checked = prof.gymConfirmed,
                    onCheckedChange = { c -> vm.updateProfile { it.copy(gymConfirmed = c, onboardingConfirmed = true) } }
                )
                ApexSwitchRow(
                    title = "Whey Protein Available",
                    subtitle = "Adds optional whey scoop to diet checklist",
                    checked = prof.hasWheyProtein,
                    onCheckedChange = { c -> vm.updateProfile { it.copy(hasWheyProtein = c) } }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = weightStr,
                        onValueChange = { weightStr = it },
                        label = { Text("Weight kg") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = proteinStr,
                        onValueChange = { proteinStr = it },
                        label = { Text("Protein g") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = kcalStr,
                        onValueChange = { kcalStr = it },
                        label = { Text("Kcal") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
                Button(
                    onClick = {
                        vm.updateProfile {
                            it.copy(
                                currentWeightKg = weightStr.toFloatOrNull() ?: it.currentWeightKg,
                                gradualProteinTargetG = proteinStr.toIntOrNull() ?: it.gradualProteinTargetG,
                                dailyCalorieTarget = kcalStr.toIntOrNull() ?: it.dailyCalorieTarget
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                ) { Text("Save Targets", color = ApexColors.Obsidian, fontWeight = FontWeight.ExtraBold) }
            }
        }

        item {
            RpgHudFrame(accentColor = ApexColors.Emerald) {
                SystemTagPill("LIVE GEMINI API & PRIVACY CONTROLS", ApexColors.Emerald)
                Text("Private health (${prof.privateMedicationNote}) & abstinence records stay ON-DEVICE by default.", fontSize = 11.sp, color = ApexColors.TextSecondary)
                OutlinedTextField(
                    value = geminiKey,
                    onValueChange = { geminiKey = it },
                    label = { Text("Gemini API Key (Free AI Studio)") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                ApexSwitchRow(
                    title = "Share Health/Medication with AI",
                    subtitle = "OFF by default — stays strictly on phone",
                    checked = prof.syncHealthPrivate,
                    onCheckedChange = { c -> vm.updateProfile { it.copy(syncHealthPrivate = c) } },
                    titleColor = ApexColors.Coral,
                    accentColor = ApexColors.Coral
                )
                ApexSwitchRow(
                    title = "Share Abstinence Logs with AI",
                    subtitle = "OFF by default — stays strictly on phone",
                    checked = prof.syncAbstinencePrivate,
                    onCheckedChange = { c -> vm.updateProfile { it.copy(syncAbstinencePrivate = c) } },
                    titleColor = ApexColors.Coral,
                    accentColor = ApexColors.Coral
                )
                OutlinedTextField(value = backendUrl, onValueChange = { backendUrl = it }, label = { Text("Optional Railway Bridge URL") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = token, onValueChange = { token = it }, label = { Text("Bridge Pairing Token") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.updateProfile { it.copy(geminiApiKey = geminiKey.trim(), backendBaseUrl = backendUrl.trim(), pairingToken = token.trim(), aiConsentGranted = geminiKey.isNotBlank() || it.aiConsentGranted) } },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Emerald)
                    ) { Text("Save AI Config", color = ApexColors.Obsidian, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { vm.syncToCloudBridge() }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp)) { Text("Sync Bridge") }
                }
            }
        }

        item {
            var autoIcon by remember { mutableStateOf(DynamicIconManager.isAutoEnabled(ctx)) }
            var activeStyle by remember { mutableStateOf(DynamicIconManager.getActiveAliasStyle(ctx)) }
            RpgHudFrame(accentColor = ApexColors.Gold) {
                SystemTagPill("DUOLINGO-STYLE DYNAMIC APP ICON", ApexColors.Gold)
                ApexSwitchRow(
                    title = "Auto-Switch App Icon by Streak Mood",
                    subtitle = "Obsidian (default) · Ignited 🔥 (lit) · Rescue 🚨 (after 6 PM unlit) · Apex Gold 🛡️ (Stage 3+)",
                    checked = autoIcon,
                    onCheckedChange = { enabled ->
                        autoIcon = enabled
                        vm.setDynamicIconMode(auto = enabled)
                        if (enabled) activeStyle = DynamicIconManager.getActiveAliasStyle(ctx)
                    },
                    accentColor = ApexColors.Amber
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AriseIconStyle.entries.forEach { style ->
                        val isSel = !autoIcon && activeStyle == style
                        val grad = when (style) {
                            AriseIconStyle.DEFAULT -> Brush.verticalGradient(listOf(Color(0xFF1E1B18), Color(0xFF0A0908)))
                            AriseIconStyle.BLAZE -> Brush.verticalGradient(listOf(Color(0xFFFF6B00), Color(0xFF6B1900)))
                            AriseIconStyle.URGENT -> Brush.verticalGradient(listOf(Color(0xFFE53935), Color(0xFF4A0A0A)))
                            AriseIconStyle.SHIELD -> Brush.verticalGradient(listOf(Color(0xFFF0BC56), Color(0xFF5A3B09)))
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(ApexColors.Obsidian)
                                .border(
                                    width = if (isSel) 2.dp else 1.dp,
                                    color = if (isSel) ApexColors.Amber else ApexColors.CardBorder,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    autoIcon = false
                                    activeStyle = style
                                    vm.setDynamicIconMode(auto = false, style = style)
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(grad),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(style.emoji, fontSize = 18.sp)
                            }
                            Text(
                                style.label,
                                fontSize = 10.sp,
                                fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSel) ApexColors.Amber else ApexColors.TextSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        item {
            RpgHudFrame(accentColor = ApexColors.Amber) {
                SystemTagPill("SMART ALARMS · MOOD NOTIFICATIONS", ApexColors.Amber)
                Text(
                    "07:45 Launch · 09:30 / 13:45 / 20:45 PG Meals · 11:30 / 16:00 Water (+250/+500ml) · 17:45 Workout · 21:30 / 23:15 Arise Daily Streak (all auto-skip once logged!).",
                    fontSize = 12.sp,
                    color = ApexColors.TextSecondary,
                    lineHeight = 17.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(
                        onClick = { vm.triggerTestStreakNotification("workout") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Amber)
                    ) { Text("🏋 Lift", color = ApexColors.Obsidian, fontWeight = FontWeight.Bold, fontSize = 10.sp) }
                    Button(
                        onClick = { vm.triggerTestStreakNotification("meal") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Emerald)
                    ) { Text("🍽 Meal", color = ApexColors.Obsidian, fontWeight = FontWeight.Bold, fontSize = 10.sp) }
                    Button(
                        onClick = { vm.triggerTestStreakNotification("hydration") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Gold)
                    ) { Text("💧 Water", color = ApexColors.Obsidian, fontWeight = FontWeight.Bold, fontSize = 10.sp) }
                    Button(
                        onClick = { vm.triggerTestStreakNotification("rescue") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ApexColors.Coral)
                    ) { Text("🚨 Streak", color = ApexColors.Obsidian, fontWeight = FontWeight.Bold, fontSize = 10.sp) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { vm.rescheduleLocalAlarms() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ApexColors.Gold)
                    ) { Text("Re-Arm 9 Alarms", color = ApexColors.Gold, fontSize = 12.sp) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                ctx.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", ctx.packageName, null)
                                    }
                                )
                            }
                            Toast.makeText(ctx, "Tip for POCO/HyperOS: Battery Saver → No restrictions & Autostart ON", Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ApexColors.CardBorder)
                    ) { Text("POCO Battery Fix", color = ApexColors.TextPrimary, fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = {
                            val awm = AppWidgetManager.getInstance(ctx)
                            val provider = ComponentName(ctx, StreakWidgetProvider::class.java)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && awm.isRequestPinAppWidgetSupported) {
                                awm.requestPinAppWidget(provider, null, null)
                            } else {
                                Toast.makeText(ctx, "Long-press home screen → Widgets → Arise Streak Flame", Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ApexColors.Amber)
                    ) { Text("Pin Streak Widget", color = ApexColors.Amber, fontSize = 11.sp) }
                }
                OutlinedButton(
                    onClick = { exportPreview = vm.exportAllDataJson() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) { Text("Export Local Data JSON", fontSize = 12.sp, color = ApexColors.TextSecondary) }
                exportPreview?.let { Text(it, fontSize = 11.sp, color = ApexColors.TextMuted) }
            }
        }
    }
}
