package com.openwispr.ui

import com.openwispr.BuildConfig
import android.os.Build
import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openwispr.R
import com.openwispr.data.AiProvider
import com.openwispr.data.GroqRepository
import com.openwispr.data.GroqResult
import com.openwispr.data.SarvamRepository
import com.openwispr.data.SettingsRepository
import com.openwispr.util.Constants
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

// Deep OLED Pitch Black Palette (Identical to HomeScreen Nothing OS Spec)
private val ColorDarkBg = Color(0xFF121212)
private val ColorCardBg = Color(0xFF1E1E1E)
private val ColorCardElevated = Color(0xFF2A2A2A)
private val ColorSurfaceInput = Color(0xFF1E1E1E)
private val ColorBorder = Color(0xFF3C4043)
private val ColorBorderSubtle = Color(0xFF3C4043)
private val ColorRedAccent = Color(0xFF8AB4F8)
private val ColorMuted = Color(0xFF9AA0A6)
private val ColorSubtle = Color(0xFF70757D)

enum class SettingsSection(val title: String, val sectionIndex: String) {
    HardwarePermissions("Hardware & Permissions", "01 HARDWARE"),
    AiCloudEngines("Cloud AI Engines", "02 AI CLOUD"),
    BubbleAndInterface("Floating Bubble & Timing", "03 INTERFACE"),
    SnoozeSettings("Snooze & Dismissal", "04 SNOOZE"),
    SystemTelemetry("System & Runtime Telemetry", "05 TELEMETRY")
}

data class SearchableSetting(
    val title: String,
    val description: String,
    val keywords: List<String>,
    val section: SettingsSection
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: SettingsRepository,
    groq: GroqRepository,
    onRequestMic: () -> Unit,
    onRequestNotif: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit,
    isAccessibilityEnabled: () -> Boolean,
    hasMicPermission: () -> Boolean,
    canDrawOverlays: () -> Boolean,
    hasNotifPermission: () -> Boolean,
    onOpenDrawer: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current

    var currentSection by remember { mutableStateOf<SettingsSection?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    androidx.activity.compose.BackHandler(enabled = currentSection != null) {
        currentSection = null
    }

    var apiKey by remember { mutableStateOf(settings.apiKey) }
    val apiKeyStorageError = settings.apiKeyStorageError
    var aiProvider by remember { mutableStateOf(settings.aiProvider) }
    var sarvamApiKey by remember { mutableStateOf(settings.sarvamApiKey) }
    val sarvamApiKeyStorageError = settings.sarvamApiKeyStorageError
    var sarvamLlama by remember { mutableStateOf(settings.sarvamLlama) }
    var showSarvamKey by remember { mutableStateOf(false) }
    var sarvamValidating by remember { mutableStateOf(false) }
    var sarvamValidateMsg by remember { mutableStateOf<String?>(null) }
    var sarvamValidateOk by remember { mutableStateOf<Boolean?>(null) }
    val sarvam = remember { SarvamRepository() }
    var whisper by remember { mutableStateOf(settings.whisper) }
    var llama by remember { mutableStateOf(settings.llama) }
    var bubbleDp by remember { mutableIntStateOf(settings.bubbleDp) }
    var bubbleOpacity by remember { mutableIntStateOf(settings.bubbleOpacity) }
    var maxSec by remember { mutableIntStateOf(settings.maxSec) }
    var snoozeMinutes by remember { mutableIntStateOf(settings.snoozeDurationMinutes) }
    var isSnoozed by remember { mutableStateOf(settings.isSnoozed()) }
    var showKey by remember { mutableStateOf(false) }
    var validating by remember { mutableStateOf(false) }
    var validateMsg by remember { mutableStateOf<String?>(null) }
    var validateOk by remember { mutableStateOf<Boolean?>(null) }

    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val textFieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = ColorSurfaceInput,
        unfocusedContainerColor = ColorSurfaceInput,
        disabledContainerColor = ColorSurfaceInput,
        focusedBorderColor = ColorRedAccent,
        unfocusedBorderColor = ColorBorderSubtle,
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = ColorRedAccent,
        unfocusedLabelColor = ColorMuted,
        cursorColor = ColorRedAccent
    )

    val accOk = isAccessibilityEnabled()
    val micOk = hasMicPermission()
    val overlayOk = canDrawOverlays()
    val notifOk = hasNotifPermission()

    val totalPerms = if (Build.VERSION.SDK_INT >= 33) 4 else 3
    val activePerms = listOf(accOk, micOk, overlayOk).count { it } +
        if (Build.VERSION.SDK_INT >= 33 && notifOk) 1 else 0

    val allSearchable = remember {
        listOf(
            SearchableSetting(
                title = "Accessibility Service",
                description = "Window monitoring & automated text injection into target apps",
                keywords = listOf("accessibility", "service", "permission", "inject", "window", "hardware"),
                section = SettingsSection.HardwarePermissions
            ),
            SearchableSetting(
                title = "Microphone Access",
                description = "16kHz hardware voice buffer streaming for live dictation",
                keywords = listOf("microphone", "mic", "audio", "record", "permission", "voice"),
                section = SettingsSection.HardwarePermissions
            ),
            SearchableSetting(
                title = "Display Over Other Apps",
                description = "Tactile floating dictation widget layer on top of apps",
                keywords = listOf("overlay", "display", "floating", "window", "permission", "draw"),
                section = SettingsSection.HardwarePermissions
            ),
            SearchableSetting(
                title = "Foreground Service Keep-Alive",
                description = "Prevents Android OS process eviction during background audio streaming",
                keywords = listOf("foreground", "keep-alive", "notification", "battery", "service"),
                section = SettingsSection.HardwarePermissions
            ),
            SearchableSetting(
                title = "Active AI Provider",
                description = "Switch dictation between Groq and Sarvam intelligence",
                keywords = listOf("groq", "sarvam", "provider", "engine", "dictation"),
                section = SettingsSection.AiCloudEngines
            ),
            SearchableSetting(
                title = "Groq Cloud API Key",
                description = "Encrypted on-device with Android KeyStore AES-GCM (gsk_...)",
                keywords = listOf("groq", "api", "key", "token", "auth", "credentials", "cloud", "keystore"),
                section = SettingsSection.AiCloudEngines
            ),
            SearchableSetting(
                title = "Sarvam API Key",
                description = "Encrypted on-device with Android KeyStore AES-GCM (sk_...)",
                keywords = listOf("sarvam", "api", "key", "token", "auth", "credentials", "cloud", "keystore"),
                section = SettingsSection.AiCloudEngines
            ),
            SearchableSetting(
                title = "Speech-to-Text Model (ASR)",
                description = "Groq Whisper or Sarvam Saaras speech transcription",
                keywords = listOf("whisper", "sarvam", "saaras", "speech", "text", "asr", "transcribe", "model", "stt"),
                section = SettingsSection.AiCloudEngines
            ),
            SearchableSetting(
                title = "Text Refinement Model (LLM)",
                description = "Intelligent grammar & stutter cleanup with Groq or Sarvam models",
                keywords = listOf("groq", "sarvam", "llama", "llm", "refine", "grammar", "cleaner", "model", "post-process"),
                section = SettingsSection.AiCloudEngines
            ),
            SearchableSetting(
                title = "Floating Bubble Diameter",
                description = "Tactile screen footprint of dictation trigger (40 DP to 100 DP)",
                keywords = listOf("bubble", "diameter", "size", "footprint", "widget", "floating", "trigger"),
                section = SettingsSection.BubbleAndInterface
            ),
            SearchableSetting(
                title = "Floating Bubble Opacity",
                description = "Visual transparency of dictation trigger (20% to 100%)",
                keywords = listOf("opacity", "alpha", "transparency", "bubble", "visibility"),
                section = SettingsSection.BubbleAndInterface
            ),
            SearchableSetting(
                title = "Max Recording Duration",
                description = "Hardware audio buffer safety ceiling (15s to 120s)",
                keywords = listOf("recording", "duration", "time", "max", "seconds", "limit", "audio", "buffer"),
                section = SettingsSection.BubbleAndInterface
            ),
            SearchableSetting(
                title = "Snooze Duration",
                description = "Configurable floating bubble snooze timeout (10m default up to 24 hours)",
                keywords = listOf("snooze", "duration", "timer", "minutes", "hours", "dismiss", "hide"),
                section = SettingsSection.SnoozeSettings
            ),
            SearchableSetting(
                title = "Shake to Unsnooze",
                description = "Hardware accelerometer trigger to immediately bring back snoozed bubble",
                keywords = listOf("shake", "accelerometer", "unsnooze", "sensor", "gesture", "wake"),
                section = SettingsSection.SnoozeSettings
            ),
            SearchableSetting(
                title = "System & Runtime Telemetry",
                description = "App kernel version, Jetpack Compose runtime, KeyStore AES-256 specs",
                keywords = listOf("telemetry", "system", "kernel", "build", "runtime", "keystore", "specs", "version"),
                section = SettingsSection.SystemTelemetry
            ),
            SearchableSetting(
                title = "Data Privacy & Purge",
                description = "Permanently purge all voice dictation transcripts from local database",
                keywords = listOf("privacy", "purge", "clear", "delete", "history", "database", "transcripts"),
                section = SettingsSection.SystemTelemetry
            )
        )
    }

    val searchResults = remember(searchQuery) {
        if (searchQuery.isBlank()) emptyList()
        else {
            val q = searchQuery.trim().lowercase()
            allSearchable.filter { item ->
                item.title.lowercase().contains(q) ||
                item.description.lowercase().contains(q) ||
                item.keywords.any { it.contains(q) } ||
                item.section.title.lowercase().contains(q)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ColorDarkBg)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp)
                .padding(top = topInset + 10.dp, bottom = bottomInset + 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Hub Header vs Sub-page Breadcrumb Header
            if (currentSection == null) {
                SettingsTopBarHeader(onOpenDrawer = onOpenDrawer)

                // Search Bar
                SettingsSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    onClear = { searchQuery = "" }
                )
            } else {
                SettingsSubPageHeader(
                    title = currentSection!!.title,
                    onBack = { currentSection = null },
                    onReset = when (currentSection) {
                        SettingsSection.BubbleAndInterface -> {
                            {
                                bubbleDp = Constants.DEFAULT_BUBBLE_DP
                                settings.bubbleDp = Constants.DEFAULT_BUBBLE_DP
                                bubbleOpacity = Constants.DEFAULT_BUBBLE_OPACITY
                                settings.bubbleOpacity = Constants.DEFAULT_BUBBLE_OPACITY
                                maxSec = Constants.DEFAULT_MAX_SEC
                                settings.maxSec = Constants.DEFAULT_MAX_SEC
                            }
                        }
                        else -> null
                    }
                )
            }

            // Main Content Body: Search Results vs Category List vs Sub-Page Detail
            if (currentSection == null) {
                if (searchQuery.isNotBlank()) {
                    // Search Results List
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            Text(
                                text = "// SEARCH RESULTS (${searchResults.size})",
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Default,
                                fontWeight = FontWeight.Bold,
                                color = ColorRedAccent,
                                letterSpacing = 0.5.sp,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        }

                        if (searchResults.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "NO MATCHING SETTINGS FOUND",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Default,
                                        color = ColorSubtle
                                    )
                                }
                            }
                        } else {
                            items(searchResults) { result ->
                                SearchResultCard(
                                    result = result,
                                    onClick = {
                                        currentSection = result.section
                                        searchQuery = ""
                                    }
                                )
                            }
                        }
                    }
                } else {
                    // Hub Category Cards
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Diagnostic Telemetry Strip
                        SettingsTelemetryStrip(
                            whisperModel = if (aiProvider == AiProvider.SARVAM) settings.sarvamStt else whisper,
                            llamaModel = if (aiProvider == AiProvider.SARVAM) sarvamLlama else llama,
                            activePerms = activePerms,
                            totalPerms = totalPerms
                        )

                        // 1. Hardware & System Access
                        SettingsCategoryCard(
                            sectionNumber = "01",
                            title = "HARDWARE & PERMISSIONS",
                            subtitle = "Accessibility, Microphone, Display Overlay",
                            statusTag = "$activePerms/$totalPerms ACTIVE",
                            onClick = { currentSection = SettingsSection.HardwarePermissions }
                        )

                        // 2. Cloud AI Engines
                        SettingsCategoryCard(
                            sectionNumber = "02",
                            title = "CLOUD AI ENGINES",
                            subtitle = "${aiProvider.displayName} active • API keys & refinement models",
                            statusTag = when {
                                aiProvider == AiProvider.GROQ && apiKeyStorageError != null -> "KEY ERROR"
                                aiProvider == AiProvider.SARVAM && sarvamApiKeyStorageError != null -> "KEY ERROR"
                                aiProvider == AiProvider.GROQ && apiKey.isBlank() -> "KEY REQUIRED"
                                aiProvider == AiProvider.SARVAM && sarvamApiKey.isBlank() -> "KEY REQUIRED"
                                else -> "READY"
                            },
                            onClick = { currentSection = SettingsSection.AiCloudEngines }
                        )

                        // 3. Floating Bubble & Timing
                        SettingsCategoryCard(
                            sectionNumber = "03",
                            title = "FLOATING BUBBLE & TIMING",
                            subtitle = "Bubble diameter, opacity, live preview & max record time",
                            statusTag = "${bubbleDp}DP • ${bubbleOpacity}%",
                            onClick = { currentSection = SettingsSection.BubbleAndInterface }
                        )

                        // 4. Snooze & Dismissal
                        SettingsCategoryCard(
                            sectionNumber = "04",
                            title = "SNOOZE & DISMISSAL",
                            subtitle = "Drag bubble to snooze, quick presets (10m-24h) & shake unsnooze",
                            statusTag = SettingsRepository.formatSnoozeDuration(snoozeMinutes).uppercase(),
                            onClick = { currentSection = SettingsSection.SnoozeSettings }
                        )

                        // 5. System Telemetry
                        SettingsCategoryCard(
                            sectionNumber = "05",
                            title = "SYSTEM TELEMETRY",
                            subtitle = "Kernel version, Compose runtime & TLS specs",
                            statusTag = "v${BuildConfig.VERSION_NAME}",
                            onClick = { currentSection = SettingsSection.SystemTelemetry }
                        )
                    }
                }
            } else {
                // Sub-Page Dedicated View
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (currentSection!!) {
                        SettingsSection.HardwarePermissions -> {
                            OledSettingsCard {
                                PermissionRow(
                                    title = "Accessibility Service",
                                    subtitle = "Window monitoring & automated text injection",
                                    isGranted = accOk,
                                    actionText = if (accOk) "Active" else "Enable",
                                    onAction = onOpenAccessibility
                                )

                                HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)

                                PermissionRow(
                                    title = "Microphone Access",
                                    subtitle = "16kHz hardware voice buffer streaming",
                                    isGranted = micOk,
                                    actionText = if (micOk) "Granted" else "Grant",
                                    onAction = onRequestMic
                                )

                                HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)

                                PermissionRow(
                                    title = "Display Over Other Apps",
                                    subtitle = "Tactile floating dictation widget layer",
                                    isGranted = overlayOk,
                                    actionText = if (overlayOk) "Active" else "Allow",
                                    onAction = onOpenOverlay
                                )

                                if (Build.VERSION.SDK_INT >= 33 && !notifOk) {
                                    HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)
                                    PermissionRow(
                                        title = "Foreground Service Keep-Alive",
                                        subtitle = "Prevents Android OS process eviction",
                                        isGranted = false,
                                        actionText = "Allow",
                                        onAction = onRequestNotif
                                    )
                                }
                            }
                        }

                        SettingsSection.AiCloudEngines -> {
                            OledSettingsCard {
                                ModelDropdown(
                                    label = "Active AI Provider",
                                    category = "DICTATION ENGINE",
                                    selectedValue = aiProvider.name,
                                    options = listOf(AiProvider.GROQ.name, AiProvider.SARVAM.name),
                                    textFieldColors = textFieldColors
                                ) { selected ->
                                    aiProvider = AiProvider.valueOf(selected)
                                    settings.aiProvider = aiProvider
                                    validateMsg = null
                                    validateOk = null
                                }

                                HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)

                                // Groq Cloud API Key Input with Auto-Save
                                OutlinedTextField(
                                    value = apiKey,
                                    onValueChange = {
                                        apiKey = it
                                        settings.apiKey = it.trim()
                                        validateMsg = null
                                        validateOk = null
                                    },
                                    label = {
                                        Text(
                                            text = "Groq API Key (gsk_...)",
                                            fontFamily = FontFamily.Default,
                                            fontSize = 11.sp
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = textFieldColors,
                                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(end = 8.dp)
                                        ) {
                                            // One-Tap Clipboard Paste Button
                                            val clipText = clipboardManager.getText()?.text.orEmpty()
                                            val hasGskClip = clipText.trim().startsWith("gsk_")
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(ColorCardElevated)
                                                    .border(
                                                        width = 1.dp,
                                                        color = if (hasGskClip) ColorRedAccent else ColorBorderSubtle,
                                                        shape = RoundedCornerShape(6.dp)
                                                    )
                                                    .clickable {
                                                        val sanitized = clipText.trim()
                                                            .replace("\n", "")
                                                            .replace("\r", "")
                                                            .replace("\"", "")
                                                            .replace("'", "")
                                                        if (sanitized.isNotBlank()) {
                                                            apiKey = sanitized
                                                            settings.apiKey = sanitized
                                                            validateMsg = if (settings.apiKeyStorageError == null) {
                                                                "✓ STORED · TEST TO VERIFY"
                                                            } else {
                                                                settings.apiKeyStorageError
                                                            }
                                                            validateOk = null
                                                        }
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = "PASTE",
                                                    color = if (hasGskClip) ColorRedAccent else Color.White,
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Default,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }

                                            // Show / Hide Toggle
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(ColorCardElevated)
                                                    .border(1.dp, ColorBorderSubtle, RoundedCornerShape(6.dp))
                                                    .clickable { showKey = !showKey }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                            ) {
                                                Text(
                                                    text = if (showKey) "HIDE" else "SHOW",
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontFamily = FontFamily.Default,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    },
                                    textStyle = LocalTextStyle.current.copy(
                                        fontFamily = FontFamily.Default,
                                        fontSize = 12.sp
                                    ),
                                    singleLine = true
                                )

                                Text(
                                    text = apiKeyStorageError
                                        ?: "Android KeyStore AES-GCM · Auto-saved securely",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Default,
                                    color = if (apiKeyStorageError != null) ColorRedAccent else ColorSubtle
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Test Button with Latency Benchmark
                                    Button(
                                        onClick = {
                                            scope.launch {
                                                validating = true
                                                validateMsg = null
                                                validateOk = null
                                                settings.apiKey = apiKey.trim()
                                                if (settings.apiKeyStorageError != null) {
                                                    validating = false
                                                    validateOk = false
                                                    validateMsg = settings.apiKeyStorageError
                                                    return@launch
                                                }
                                                val startMs = SystemClock.elapsedRealtime()
                                                val res = groq.validateKey(settings.baseUrl, apiKey.trim())
                                                val elapsedMs = SystemClock.elapsedRealtime() - startMs
                                                validating = false
                                                when (res) {
                                                    is GroqResult.Success -> {
                                                        validateOk = true
                                                        validateMsg = "✓ VERIFIED (${elapsedMs}ms)"
                                                        if (res.data.isNotEmpty()) {
                                                            settings.availableLlamaModels = res.data
                                                            if (!res.data.contains(settings.llama)) {
                                                                settings.llama = res.data.first()
                                                                llama = res.data.first()
                                                            }
                                                        }
                                                    }
                                                    is GroqResult.Error -> {
                                                        validateOk = false
                                                        val errSnippet = res.message.take(28)
                                                        validateMsg = "✗ (${elapsedMs}ms) $errSnippet"
                                                    }
                                                }
                                            }
                                        },
                                        enabled = !validating && apiKey.isNotBlank(),
                                        shape = RoundedCornerShape(8.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ColorCardElevated,
                                            contentColor = Color.White,
                                            disabledContainerColor = ColorCardElevated.copy(alpha = 0.4f),
                                            disabledContentColor = ColorSubtle
                                        ),
                                        modifier = Modifier.border(1.dp, ColorBorderSubtle, RoundedCornerShape(8.dp)),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                    ) {
                                        if (validating) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(12.dp),
                                                strokeWidth = 1.8.dp,
                                                color = ColorRedAccent
                                            )
                                        } else {
                                            Text(
                                                text = "TEST LATENCY",
                                                fontSize = 10.5.sp,
                                                fontFamily = FontFamily.Default,
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.5.sp
                                            )
                                        }
                                    }

                                    // Real-time Result Pill
                                    validateMsg?.let { msg ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(
                                                    if (validateOk == true) ColorCardElevated else ColorRedAccent.copy(alpha = 0.12f)
                                                )
                                                .border(
                                                    1.dp,
                                                    if (validateOk == true) ColorBorderSubtle else ColorRedAccent.copy(alpha = 0.7f),
                                                    RoundedCornerShape(6.dp)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = msg,
                                                color = if (validateOk == true) Color.White else ColorRedAccent,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Default,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)

                                // Speech-to-Text Model Selection
                                ModelDropdown(
                                    label = "Speech-to-Text Model",
                                    category = "ASR ENGINE",
                                    selectedValue = whisper,
                                    options = Constants.WHISPER_MODELS,
                                    textFieldColors = textFieldColors
                                ) {
                                    whisper = it
                                    settings.whisper = it
                                }

                                HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)

                                // Text Refinement Model Selection
                                ModelDropdown(
                                    label = "Text Refinement Model",
                                    category = "POST-PROCESSOR",
                                    selectedValue = llama,
                                    options = settings.availableLlamaModels.ifEmpty { Constants.LLAMA_MODELS },
                                    textFieldColors = textFieldColors
                                ) {
                                    llama = it
                                    settings.llama = it
                                }

                                HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)

                                Text(
                                    text = "SARVAM AI",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Default,
                                    fontWeight = FontWeight.Bold,
                                    color = ColorRedAccent,
                                    letterSpacing = 0.6.sp
                                )

                                OutlinedTextField(
                                    value = sarvamApiKey,
                                    onValueChange = {
                                        sarvamApiKey = it
                                        settings.sarvamApiKey = it.trim()
                                        sarvamValidateMsg = null
                                        sarvamValidateOk = null
                                    },
                                    label = {
                                        Text(
                                            text = "Sarvam API Key (sk_...)",
                                            fontFamily = FontFamily.Default,
                                            fontSize = 11.sp
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = textFieldColors,
                                    visualTransformation = if (showSarvamKey) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(ColorCardElevated)
                                                .border(1.dp, ColorBorderSubtle, RoundedCornerShape(6.dp))
                                                .clickable { showSarvamKey = !showSarvamKey }
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = if (showSarvamKey) "HIDE" else "SHOW",
                                                color = Color.White,
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Default,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    },
                                    textStyle = LocalTextStyle.current.copy(
                                        fontFamily = FontFamily.Default,
                                        fontSize = 12.sp
                                    ),
                                    singleLine = true
                                )

                                Text(
                                    text = sarvamApiKeyStorageError
                                        ?: "Android KeyStore AES-GCM · Sarvam key auto-saved securely",
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Default,
                                    color = if (sarvamApiKeyStorageError != null) ColorRedAccent else ColorSubtle
                                )

                                Button(
                                    onClick = {
                                        scope.launch {
                                            sarvamValidating = true
                                            sarvamValidateMsg = null
                                            sarvamValidateOk = null
                                            settings.sarvamApiKey = sarvamApiKey.trim()
                                            if (settings.sarvamApiKeyStorageError != null) {
                                                sarvamValidating = false
                                                sarvamValidateOk = false
                                                sarvamValidateMsg = settings.sarvamApiKeyStorageError
                                                return@launch
                                            }
                                            val startMs = SystemClock.elapsedRealtime()
                                            val result = sarvam.validateKey(sarvamApiKey.trim())
                                            val elapsedMs = SystemClock.elapsedRealtime() - startMs
                                            sarvamValidating = false
                                            when (result) {
                                                is GroqResult.Success -> {
                                                    sarvamValidateOk = true
                                                    sarvamValidateMsg = "✓ VERIFIED (${elapsedMs}ms)"
                                                }
                                                is GroqResult.Error -> {
                                                    sarvamValidateOk = false
                                                    sarvamValidateMsg = "✗ (${elapsedMs}ms) ${result.message.take(28)}"
                                                }
                                            }
                                        }
                                    },
                                    enabled = !sarvamValidating && sarvamApiKey.isNotBlank(),
                                    shape = RoundedCornerShape(8.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ColorCardElevated,
                                        contentColor = Color.White,
                                        disabledContainerColor = ColorCardElevated.copy(alpha = 0.4f),
                                        disabledContentColor = ColorSubtle
                                    ),
                                    modifier = Modifier.border(1.dp, ColorBorderSubtle, RoundedCornerShape(8.dp)),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    if (sarvamValidating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(12.dp),
                                            strokeWidth = 1.8.dp,
                                            color = ColorRedAccent
                                        )
                                    } else {
                                        Text(
                                            text = "TEST SARVAM",
                                            fontSize = 10.5.sp,
                                            fontFamily = FontFamily.Default,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                }

                                sarvamValidateMsg?.let { message ->
                                    Text(
                                        text = message,
                                        color = if (sarvamValidateOk == true) Color.White else ColorRedAccent,
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Default
                                    )
                                }

                                ModelDropdown(
                                    label = "Sarvam Refinement Model",
                                    category = "POST-PROCESSOR",
                                    selectedValue = sarvamLlama,
                                    options = Constants.SARVAM_LLM_MODELS,
                                    textFieldColors = textFieldColors
                                ) {
                                    sarvamLlama = it
                                    settings.sarvamLlama = it
                                }

                                Text(
                                    text = "Sarvam STT: saaras:v4 • REST API: 30s max (29s app cap)",
                                    fontSize = 9.sp,
                                    fontFamily = FontFamily.Default,
                                    color = ColorMuted
                                )
                            }
                        }

                        SettingsSection.BubbleAndInterface -> {
                            OledSettingsCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(160.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier.size(96.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(bubbleDp.dp.coerceAtMost(88.dp))
                                                .clip(CircleShape)
                                                .background(
                                                    ColorCardElevated.copy(
                                                        alpha = (bubbleOpacity / 100f).coerceIn(0.2f, 1f)
                                                    )
                                                )
                                                .border(1.dp, ColorRedAccent, CircleShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                painter = painterResource(R.drawable.ic_bubble),
                                                contentDescription = "Bubble preview",
                                                tint = ColorRedAccent,
                                                modifier = Modifier.size((bubbleDp * 0.44f).dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Floating bubble preview",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "$bubbleDp dp • $bubbleOpacity% opacity",
                                        fontSize = 14.sp,
                                        color = ColorMuted
                                    )
                                }
                            }

                            // Sliders Card
                            OledSettingsCard {
                                // Quick Size Presets
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "SIZE PRESETS",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Default,
                                            fontWeight = FontWeight.Bold,
                                            color = ColorMuted,
                                            letterSpacing = 0.6.sp
                                        )
                                        Text(
                                            text = "QUICK SELECT",
                                            fontSize = 8.5.sp,
                                            fontFamily = FontFamily.Default,
                                            color = ColorSubtle
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val presets = listOf(
                                            "COMPACT" to 48,
                                            "BALANCED" to 56,
                                            "LARGE" to 72
                                        )
                                        presets.forEach { (name, size) ->
                                            val isSelected = bubbleDp == size
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (isSelected) ColorCardElevated else ColorDarkBg)
                                                    .border(
                                                        width = 1.dp,
                                                        color = if (isSelected) ColorRedAccent else ColorBorderSubtle,
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .clickable {
                                                        bubbleDp = size
                                                        settings.bubbleDp = size
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    }
                                                    .padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                                    Text(
                                                        text = name,
                                                        fontSize = 9.sp,
                                                        fontFamily = FontFamily.Default,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isSelected) ColorRedAccent else ColorSubtle,
                                                        letterSpacing = 0.5.sp
                                                    )
                                                    Text(
                                                        text = "${size} DP",
                                                        fontSize = 10.5.sp,
                                                        fontFamily = FontFamily.Default,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isSelected) Color.White else ColorMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)

                                // 1. Bubble Diameter Slider
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "FLOATING BUBBLE SIZE",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Default,
                                            fontWeight = FontWeight.Bold,
                                            color = ColorMuted,
                                            letterSpacing = 0.6.sp
                                        )
                                        Text(
                                            text = "${bubbleDp} DP",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Default,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }

                                    StandardSlider(
                                        value = bubbleDp.toFloat(),
                                        onValueChange = {
                                            bubbleDp = it.roundToInt()
                                            settings.bubbleDp = bubbleDp
                                        },
                                        valueRange = Constants.MIN_BUBBLE_DP.toFloat()..Constants.MAX_BUBBLE_DP.toFloat(),
                                        steps = 6,
                                        leftLabel = "A",
                                        rightLabel = "A"
                                    )
                                }

                                HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)

                                // 2. Bubble Opacity Slider
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "BUBBLE OPACITY",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Default,
                                            fontWeight = FontWeight.Bold,
                                            color = ColorMuted,
                                            letterSpacing = 0.6.sp
                                        )
                                        Text(
                                            text = "${bubbleOpacity}%",
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Default,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }

                                    StandardSlider(
                                        value = bubbleOpacity.toFloat(),
                                        onValueChange = {
                                            bubbleOpacity = it.roundToInt()
                                            settings.bubbleOpacity = bubbleOpacity
                                        },
                                        valueRange = Constants.MIN_BUBBLE_OPACITY.toFloat()..Constants.MAX_BUBBLE_OPACITY.toFloat(),
                                        steps = 8,
                                        leftLabel = "20%",
                                        rightLabel = "100%"
                                    )
                                }

                                HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)

                                // 3. Max Recording Duration Slider (Redesigned per Req 8)
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    val durationLabel = if (maxSec < 60) "${maxSec} SEC" else if (maxSec % 60 == 0) "${maxSec / 60} MIN" else "${maxSec / 60}M ${maxSec % 60}S"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "MAX RECORDING DURATION",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Default,
                                            fontWeight = FontWeight.Bold,
                                            color = ColorMuted,
                                            letterSpacing = 0.6.sp
                                        )
                                        Text(
                                            text = durationLabel,
                                            fontSize = 11.sp,
                                            fontFamily = FontFamily.Default,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }

                                    StandardSlider(
                                        value = maxSec.toFloat(),
                                        onValueChange = {
                                            maxSec = it.roundToInt()
                                            settings.maxSec = maxSec
                                        },
                                        valueRange = Constants.MIN_REC_SEC.toFloat()..Constants.MAX_REC_SEC.toFloat(),
                                        steps = 38,
                                        leftLabel = "15s",
                                        rightLabel = "10m"
                                    )
                                }
                            }
                        }

                        SettingsSection.SnoozeSettings -> {
                            var customHours by remember(snoozeMinutes) { mutableIntStateOf(snoozeMinutes / 60) }
                            var customMins by remember(snoozeMinutes) { mutableIntStateOf(snoozeMinutes % 60) }
                            var isCustomExpanded by remember { mutableStateOf(snoozeMinutes !in Constants.PRESET_SNOOZE_MINUTES) }

                            var remainingSeconds by remember(settings.snoozeUntilMs, isSnoozed) {
                                mutableLongStateOf(((settings.snoozeUntilMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L))
                            }
                            LaunchedEffect(settings.snoozeUntilMs, isSnoozed) {
                                if (isSnoozed) {
                                    while (true) {
                                        val rem = ((settings.snoozeUntilMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                                        remainingSeconds = rem
                                        if (rem <= 0L) {
                                            isSnoozed = false
                                            break
                                        }
                                        delay(1000L)
                                    }
                                }
                            }

                            // 1. Current snooze timeout
                            OledSettingsCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "CURRENT SNOOZE TIMEOUT",
                                            fontSize = 9.5.sp,
                                            fontFamily = FontFamily.Default,
                                            fontWeight = FontWeight.Bold,
                                            color = ColorMuted,
                                            letterSpacing = 0.6.sp
                                        )

                                        if (isSnoozed) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color(0x33D71921))
                                                    .border(1.dp, ColorRedAccent, RoundedCornerShape(6.dp))
                                                    .clickable {
                                                        settings.unsnooze()
                                                        isSnoozed = false
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(5.dp)
                                                            .clip(CircleShape)
                                                            .background(ColorRedAccent)
                                                    )
                                                    Text(
                                                        text = "UNSNOOZE",
                                                        fontSize = 8.5.sp,
                                                        fontFamily = FontFamily.Default,
                                                        fontWeight = FontWeight.Bold,
                                                        color = ColorRedAccent,
                                                        letterSpacing = 0.5.sp
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Status Indicator Row
                                    if (isSnoozed) {
                                        val remMins = remainingSeconds / 60
                                        val remSecs = remainingSeconds % 60
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(ColorRedAccent)
                                            )
                                            Text(
                                                text = String.format("STATUS: ACTIVE • %02d:%02d REMAINING", remMins, remSecs),
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Default,
                                                fontWeight = FontWeight.Bold,
                                                color = ColorRedAccent,
                                                letterSpacing = 0.5.sp
                                            )
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(ColorSubtle)
                                            )
                                            Text(
                                                text = "STATUS: INACTIVE • SNOOZE READY",
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Default,
                                                fontWeight = FontWeight.Medium,
                                                color = ColorSubtle,
                                                letterSpacing = 0.5.sp
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = SettingsRepository.formatSnoozeDuration(snoozeMinutes),
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )

                                        SnoozeStatusLabel(isSnoozed = isSnoozed)
                                    }
                                }
                            }

                            // 2. Quick Duration Presets Card
                            OledSettingsCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "QUICK DURATION PRESETS",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Default,
                                        fontWeight = FontWeight.Bold,
                                        color = ColorMuted,
                                        letterSpacing = 0.6.sp
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Constants.PRESET_SNOOZE_MINUTES.forEach { preset ->
                                            val isSelected = snoozeMinutes == preset
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(96.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(if (isSelected) Color(0x22D71921) else ColorDarkBg)
                                                    .border(
                                                        width = if (isSelected) 1.5.dp else 1.dp,
                                                        color = if (isSelected) ColorRedAccent else ColorBorderSubtle,
                                                        shape = RoundedCornerShape(14.dp)
                                                    )
                                                    .clickable {
                                                        snoozeMinutes = preset
                                                        settings.snoozeDurationMinutes = preset
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(
                                                    modifier = Modifier.fillMaxSize(),
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.Center
                                                ) {
                                                    SnoozePresetIcon(isSelected = isSelected)
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = SettingsRepository.formatSnoozeDuration(preset).uppercase(),
                                                        fontSize = 10.sp,
                                                        fontFamily = FontFamily.Default,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isSelected) Color.White else ColorMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            TextButton(
                                onClick = { isCustomExpanded = !isCustomExpanded },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (isCustomExpanded) "Hide custom duration" else "Set custom duration")
                            }

                            // 4. Custom Duration Picker Card (Animated Reveal)
                            if (isCustomExpanded) {
                                OledSettingsCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "CUSTOM DURATION",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Default,
                                            fontWeight = FontWeight.Bold,
                                            color = ColorMuted,
                                            letterSpacing = 0.6.sp
                                        )
                                        Text(
                                            text = "Set snooze time from 1 minute to 24 hours",
                                            fontSize = 9.sp,
                                            fontFamily = FontFamily.Default,
                                            color = ColorSubtle
                                        )
                                    }

                                    // Top Header Labels Row aligned directly above capsules
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Spacer(modifier = Modifier.width(28.dp))
                                        Box(modifier = Modifier.width(84.dp), contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "HOURS",
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Default,
                                                fontWeight = FontWeight.Bold,
                                                color = ColorSubtle
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(24.dp))
                                        Box(modifier = Modifier.width(84.dp), contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "MINUTES",
                                                fontSize = 9.sp,
                                                fontFamily = FontFamily.Default,
                                                fontWeight = FontWeight.Bold,
                                                color = ColorSubtle
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(28.dp))
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        SnoozeDurationDropdown(
                                            label = "Hours",
                                            selectedValue = customHours,
                                            values = remember { (0..24).toList() },
                                            onValueChange = { newHr ->
                                                customHours = newHr
                                                if (customHours == 24) customMins = 0
                                                val total = (customHours * 60 + customMins).coerceIn(1, 1440)
                                                snoozeMinutes = total
                                                settings.snoozeDurationMinutes = total
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                        SnoozeDurationDropdown(
                                            label = "Minutes",
                                            selectedValue = customMins,
                                            values = remember { (0..59).toList() },
                                            onValueChange = { newMin ->
                                                customMins = newMin
                                                if (customHours == 24) customHours = 0
                                                val total = (customHours * 60 + customMins).coerceIn(1, 1440)
                                                snoozeMinutes = total
                                                settings.snoozeDurationMinutes = total
                                            },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }

                                    if (isSnoozed) {
                                        SnoozeActiveProgressTimer(
                                            snoozeUntilMs = settings.snoozeUntilMs,
                                            totalDurationMinutes = snoozeMinutes,
                                            onExpire = { isSnoozed = false }
                                        )
                                    }


                                    Button(
                                        onClick = {
                                            val total = (customHours * 60 + customMins).coerceIn(1, 1440)
                                            snoozeMinutes = total
                                            settings.snoozeDurationMinutes = total
                                            settings.snooze(total)
                                            isSnoozed = true
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Set snooze duration")
                                    }
                                }
                            }
                            }
                            Spacer(modifier = Modifier.height(56.dp))
                        }

                        SettingsSection.SystemTelemetry -> {
                            OledSettingsCard {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TelemetryRow(label = "APP KERNEL", value = "OpenWispr v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})")
                                    HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)
                                    TelemetryRow(label = "UI RUNTIME", value = "Jetpack Compose + RenderThread")
                                    HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)
                                    TelemetryRow(label = "KEY STORAGE", value = "Android KeyStore AES-256-GCM")
                                    HorizontalDivider(color = ColorBorderSubtle.copy(alpha = 0.5f), thickness = 0.5.dp)
                                    TelemetryRow(label = "CLOUD ROUTE", value = "${aiProvider.displayName} Cloud API (TLS 1.3)")
                                }
                            }

                            // Data Privacy & Purge Card
                            OledSettingsCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "DATA PRIVACY & STORAGE",
                                            fontSize = 10.sp,
                                            fontFamily = FontFamily.Default,
                                            fontWeight = FontWeight.Bold,
                                            color = ColorMuted,
                                            letterSpacing = 0.6.sp
                                        )
                                        Text(
                                            text = "LOCAL ONLY",
                                            fontSize = 8.5.sp,
                                            fontFamily = FontFamily.Default,
                                            color = ColorSubtle
                                        )
                                    }

                                    Text(
                                        text = "Voice dictations are stored in private on-device SQLite database. Purging permanently removes all transcript records.",
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Default,
                                        color = ColorMuted,
                                        lineHeight = 14.sp
                                    )

                                    var purging by remember { mutableStateOf(false) }
                                    var showPurgeConfirm by remember { mutableStateOf(false) }
                                    var purgeConfirmed by remember { mutableStateOf(false) }
                                    var purgeMessage by remember { mutableStateOf<String?>(null) }
                                    val historyRepo = remember { com.openwispr.data.HistoryRepository(context) }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(ColorRedAccent.copy(alpha = 0.12f))
                                                .border(1.dp, ColorRedAccent.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                                                .clickable(enabled = !purging) {
                                                    purgeMessage = null
                                                    showPurgeConfirm = true
                                                }
                                                .padding(horizontal = 14.dp, vertical = 9.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (purging) "PURGING..." else "PURGE TRANSCRIPT HISTORY",
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Default,
                                                fontWeight = FontWeight.Bold,
                                                color = ColorRedAccent,
                                                letterSpacing = 0.5.sp
                                            )
                                        }

                                        if (purgeMessage != null) {
                                            Text(
                                                text = purgeMessage.orEmpty(),
                                                fontSize = 10.sp,
                                                fontFamily = FontFamily.Default,
                                                fontWeight = FontWeight.Bold,
                                                color = if (purgeConfirmed) Color.White else ColorRedAccent,
                                                maxLines = 2
                                            )
                                        }
                                    }

                                    if (showPurgeConfirm) {
                                        AlertDialog(
                                            onDismissRequest = {
                                                if (!purging) showPurgeConfirm = false
                                            },
                                            containerColor = ColorCardElevated,
                                            title = {
                                                Text(
                                                    text = "Purge transcript history?",
                                                    color = Color.White,
                                                    fontFamily = FontFamily.Default,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            },
                                            text = {
                                                Text(
                                                    text = "This permanently deletes every saved dictation from this device. This cannot be undone.",
                                                    color = ColorMuted,
                                                    fontSize = 12.sp
                                                )
                                            },
                                            confirmButton = {
                                                TextButton(
                                                    enabled = !purging,
                                                    onClick = {
                                                        showPurgeConfirm = false
                                                        purging = true
                                                        purgeConfirmed = false
                                                        purgeMessage = null
                                                        scope.launch {
                                                            val success = try {
                                                                historyRepo.clearAllTranscripts()
                                                            } catch (e: CancellationException) {
                                                                throw e
                                                            } catch (_: Exception) {
                                                                false
                                                            }
                                                            purging = false
                                                            purgeConfirmed = success
                                                            purgeMessage = if (success) {
                                                                "✓ PURGED"
                                                            } else {
                                                                "Purge failed; history was not cleared"
                                                            }
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        }
                                                    }
                                                ) {
                                                    Text(
                                                        text = "PURGE",
                                                        color = ColorRedAccent,
                                                        fontFamily = FontFamily.Default,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            },
                                            dismissButton = {
                                                TextButton(
                                                    enabled = !purging,
                                                    onClick = { showPurgeConfirm = false }
                                                ) {
                                                    Text("CANCEL", color = ColorMuted)
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTopBarHeader(
    onOpenDrawer: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        contentAlignment = Alignment.Center
    ) {
        // Left hamburger button - matching HomeScreen 44dp
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(ColorCardBg)
                .border(1.dp, ColorBorder, RoundedCornerShape(10.dp))
                .clickable { onOpenDrawer() }
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_menu),
                contentDescription = "Menu",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }

        // Center Title: Dot Matrix SETTINGS with safe padding
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 56.dp)
                .align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Settings",
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        // Right Optical Balance Spacer (44dp)
        Spacer(
            modifier = Modifier
                .size(44.dp)
                .align(Alignment.CenterEnd)
        )
    }
}

@Composable
private fun SettingsSubPageHeader(
    title: String,
    onBack: () -> Unit,
    onReset: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        contentAlignment = Alignment.Center
    ) {
        // Left back button - 40dp circular button matching Nothing design
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(ColorCardBg)
                .border(1.dp, ColorBorderSubtle, CircleShape)
                .clickable { onBack() }
                .align(Alignment.CenterStart),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "←",
                fontSize = 18.sp,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }

        // Center: Clean single title (Zero Overlap Guaranteed)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (onReset != null) 74.dp else 52.dp)
                .align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = title.uppercase(),
                fontSize = 12.sp,
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                letterSpacing = 0.8.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Optional Right Action: RESET pill button with red border
        if (onReset != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(ColorDarkBg)
                    .border(1.dp, ColorRedAccent, RoundedCornerShape(20.dp))
                    .clickable { onReset() }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
                    .align(Alignment.CenterEnd),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "RESET",
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.Bold,
                    color = ColorRedAccent,
                    letterSpacing = 0.6.sp
                )
            }
        }
    }
}

@Composable
private fun SettingsSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(ColorCardElevated)
            .border(1.dp, ColorBorderSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "⌕",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (query.isNotBlank()) ColorRedAccent else ColorSubtle
            )

            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search settings, models, bubble...",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Default,
                        color = ColorSubtle
                    )
                }
                androidx.compose.foundation.text.BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = Color.White,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Default
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (query.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(ColorCardBg)
                        .clickable { onClear() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✕",
                        fontSize = 11.sp,
                        color = ColorMuted,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoryCard(
    sectionNumber: String,
    title: String,
    subtitle: String,
    statusTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ColorCardBg)
            .border(1.dp, ColorBorder, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Header Row: Section Number + Category Title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "// $sectionNumber",
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Default,
                        fontWeight = FontWeight.Bold,
                        color = ColorRedAccent,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = title,
                        fontSize = 11.5.sp,
                        fontFamily = FontFamily.Default,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        letterSpacing = 0.6.sp
                    )
                }

                // Subtitle Technical Scope
                Text(
                    text = subtitle,
                    fontSize = 10.5.sp,
                    color = ColorMuted,
                    lineHeight = 14.sp
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            // Right Action Group: Status Pill + Sleek Chevron Squircle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ColorCardElevated)
                        .border(1.dp, ColorBorderSubtle, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = statusTag,
                        fontSize = 8.5.sp,
                        fontFamily = FontFamily.Default,
                        fontWeight = FontWeight.Bold,
                        color = ColorMuted,
                        letterSpacing = 0.5.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(ColorCardElevated)
                        .border(1.dp, ColorBorderSubtle, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "→",
                        fontSize = 12.sp,
                        color = ColorRedAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchResultCard(
    result: SearchableSetting,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ColorCardBg)
            .border(1.dp, ColorBorder, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = result.title,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Default,
                    color = Color.White
                )
                Text(
                    text = "→",
                    fontSize = 13.sp,
                    color = ColorRedAccent,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = result.description,
                fontSize = 10.sp,
                color = ColorMuted
            )

            Text(
                text = "// ${result.section.sectionIndex} › ${result.title.uppercase()}",
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Default,
                color = ColorRedAccent,
                letterSpacing = 0.4.sp
            )
        }
    }
}

/** Standard Material slider used by the bubble and recording settings. */
@Composable
fun StandardSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    leftLabel: String,
    rightLabel: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps.coerceAtLeast(0),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = leftLabel,
                fontSize = 12.sp,
                color = ColorMuted
            )
            Text(
                text = rightLabel,
                fontSize = 12.sp,
                color = ColorMuted
            )
        }
    }
}

@Composable
private fun SettingsTelemetryStrip(
    whisperModel: String,
    llamaModel: String,
    activePerms: Int,
    totalPerms: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ColorCardBg)
            .border(1.dp, ColorBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        TelemetryStripItem(
            label = "ASR PIPELINE",
            value = Constants.formatShortModelName(whisperModel)
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(22.dp)
                .background(ColorBorderSubtle)
        )
        TelemetryStripItem(
            label = "REFINER",
            value = Constants.formatShortModelName(llamaModel)
        )
        Box(
            modifier = Modifier
                .width(1.dp)
                .height(22.dp)
                .background(ColorBorderSubtle)
        )
        TelemetryStripItem(
            label = "HARDWARE",
            value = "$activePerms/$totalPerms ACTIVE",
            isAlert = activePerms < totalPerms
        )
    }
}

@Composable
private fun TelemetryStripItem(
    label: String,
    value: String,
    isAlert: Boolean = false
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            fontSize = 8.sp,
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.SemiBold,
            color = ColorSubtle,
            letterSpacing = 0.6.sp
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Bold,
            color = if (isAlert) ColorRedAccent else Color.White,
            letterSpacing = 0.3.sp
        )
    }
}

@Composable
private fun OledSettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ColorCardBg)
            .border(1.dp, ColorBorder, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            content()
        }
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    isGranted: Boolean,
    actionText: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Minimalist dot indicator (White when active, Red when action required)
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(if (isGranted) Color.White.copy(alpha = 0.85f) else ColorRedAccent)
            )

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    letterSpacing = 0.2.sp
                )
                Text(
                    text = subtitle,
                    fontSize = 9.5.sp,
                    color = ColorMuted,
                    fontFamily = FontFamily.Default,
                    letterSpacing = 0.2.sp
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        // Tactile Action Button Pill (Monochrome white for active, Crimson for grant)
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(
                    if (isGranted) ColorCardElevated else ColorRedAccent.copy(alpha = 0.12f)
                )
                .border(
                    width = 1.dp,
                    color = if (isGranted) ColorBorderSubtle else ColorRedAccent.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(6.dp)
                )
                .clickable { onAction() }
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = actionText.uppercase(),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Default,
                color = if (isGranted) Color.White else ColorRedAccent,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModelDropdown(
    label: String,
    category: String,
    selectedValue: String,
    options: List<String>,
    textFieldColors: TextFieldColors,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label.uppercase(),
                fontSize = 9.5.sp,
                fontFamily = FontFamily.Default,
                color = ColorMuted,
                letterSpacing = 0.6.sp
            )
            Text(
                text = category,
                fontSize = 8.5.sp,
                fontFamily = FontFamily.Default,
                color = ColorSubtle
            )
        }

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded }
        ) {
            OutlinedTextField(
                value = Constants.formatShortModelName(selectedValue),
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(),
                shape = RoundedCornerShape(10.dp),
                colors = textFieldColors,
                textStyle = LocalTextStyle.current.copy(
                    fontFamily = FontFamily.Default,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                ),
                singleLine = true
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier
                    .background(ColorCardElevated)
                    .border(1.dp, ColorBorderSubtle, RoundedCornerShape(8.dp))
            ) {
                options.forEach { model ->
                    val isSelected = model == selectedValue
                    DropdownMenuItem(
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(ColorRedAccent)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = Constants.formatShortModelName(model),
                                        color = if (isSelected) ColorRedAccent else Color.White,
                                        fontFamily = FontFamily.Default,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = model,
                                        color = ColorSubtle,
                                        fontFamily = FontFamily.Default,
                                        fontSize = 9.sp
                                    )
                                }
                            }
                        },
                        onClick = {
                            onSelect(model)
                            expanded = false
                        },
                        modifier = Modifier.background(
                            if (isSelected) ColorCardBg else Color.Transparent
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 9.5.sp,
            fontFamily = FontFamily.Default,
            color = ColorSubtle,
            letterSpacing = 0.5.sp
        )
        Text(
            text = value,
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Default,
            fontWeight = FontWeight.Medium,
            color = Color.White
        )
    }
}

@Composable
private fun SnoozeStatusLabel(
    isSnoozed: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_history),
            contentDescription = null,
            tint = if (isSnoozed) ColorRedAccent else ColorMuted,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = if (isSnoozed) "Snoozed" else "Ready",
            fontSize = 14.sp,
            color = if (isSnoozed) ColorRedAccent else ColorMuted
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SnoozeDurationDropdown(
    selectedValue: Int,
    values: List<Int>,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Value"
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = String.format("%02d", selectedValue),
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            modifier = modifier
                .fillMaxWidth()
                .menuAnchor(),
            colors = OutlinedTextFieldDefaults.colors()
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            values.forEach { value ->
                DropdownMenuItem(
                    text = { Text(String.format("%02d", value)) },
                    onClick = {
                        onValueChange(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun SnoozePresetIcon(
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    Icon(
        painter = painterResource(R.drawable.ic_history),
        contentDescription = null,
        tint = if (isSelected) ColorRedAccent else ColorMuted,
        modifier = modifier.size(24.dp)
    )
}

@Composable
private fun SnoozeActiveProgressTimer(
    snoozeUntilMs: Long,
    totalDurationMinutes: Int,
    onExpire: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalMs = (totalDurationMinutes * 60_000L).coerceAtLeast(1000L)
    var remainingSeconds by remember(snoozeUntilMs) {
        mutableLongStateOf(((snoozeUntilMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L))
    }

    LaunchedEffect(snoozeUntilMs) {
        while (true) {
            val remaining = ((snoozeUntilMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
            remainingSeconds = remaining
            if (remaining <= 0L) {
                onExpire()
                break
            }
            delay(1000L)
        }
    }

    val remMins = remainingSeconds / 60
    val remSecs = remainingSeconds % 60
    val fraction = (remainingSeconds.toFloat() * 1000f / totalMs.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Snooze active",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = String.format("%02d:%02d remaining", remMins, remSecs),
                fontSize = 14.sp,
                color = ColorMuted
            )
        }
        LinearProgressIndicator(
            progress = fraction,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
