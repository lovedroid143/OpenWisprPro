package com.openwispr.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.openwispr.R
import com.openwispr.data.HistoryRepository
import com.openwispr.data.HomeStats
import com.openwispr.data.TranscriptRecord
import com.openwispr.util.TextInjector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Locale
import java.text.NumberFormat

private val HomeBackgroundTop = Color(0xFF080910)
private val HomeBackgroundBottom = Color(0xFF030407)
private val HomeTileBackground = Color(0xFF11131B)
private val HomeTileBorder = Color(0xFF292D38)

@Composable
fun HomeScreen(
    historyRepo: HistoryRepository,
    onOpenDrawer: () -> Unit,
    onNavigateToHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var stats by remember { mutableStateOf(HomeStats.EMPTY) }
    var transcripts by remember { mutableStateOf<List<TranscriptRecord>>(emptyList()) }
    var isAppInFocus by remember { mutableStateOf(false) }
    val refreshMutex = remember { Mutex() }

    suspend fun performRefresh() {
        refreshMutex.withLock {
            try {
                val newStats = historyRepo.getHomeStats()
                val newRecent = historyRepo.getRecentTranscripts(limit = 2)
                stats = newStats
                transcripts = newRecent
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the last successfully loaded dashboard visible after a refresh failure.
            }
        }
    }

    LaunchedEffect(historyRepo) {
        performRefresh()
        historyRepo.dataUpdates.collect { performRefresh() }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isAppInFocus = true
                    scope.launch { performRefresh() }
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isAppInFocus = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val statusBarPadding = WindowInsets.statusBars
        .asPaddingValues().calculateTopPadding()
    val navBarPadding = WindowInsets.navigationBars
        .asPaddingValues().calculateBottomPadding()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(HomeBackgroundTop, HomeBackgroundBottom)
                )
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(PremiumAccent.copy(alpha = 0.075f), Color.Transparent)
                    )
                )
        )
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = statusBarPadding + 8.dp,
                bottom = navBarPadding + 20.dp
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "header") {
                CompactHomeHeader(
                    isLive = isAppInFocus,
                    onOpenDrawer = onOpenDrawer
                )
            }
            item(key = "hero") {
                HeroCommandDeck(stats = stats)
            }
            item(key = "telemetry") {
                TelemetryOrchestration(stats = stats)
            }
            item(key = "recent") {
                RecentDictationsDeck(
                    transcripts = transcripts,
                    onViewAll = onNavigateToHistory,
                    onCopy = { text -> TextInjector.copyTranscription(context, text) },
                    onDelete = { id ->
                        scope.launch {
                            val result = runCatching { historyRepo.deleteTranscript(id) }
                            if (result.getOrDefault(false)) {
                                Toast.makeText(context, "Deleted", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun CompactHomeHeader(
    isLive: Boolean,
    onOpenDrawer: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(40.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PremiumIconButton(
            icon = painterResource(R.drawable.ic_menu),
            contentDescription = "Open navigation",
            onClick = onOpenDrawer
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "OPENWISPR",
                color = PremiumInk,
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                maxLines = 1
            )
            PremiumCaption(
                text = "VOICE COMMAND DECK",
                modifier = Modifier.padding(top = 1.dp)
            )
        }
        PremiumStatusPill(
            text = if (isLive) "LIVE" else "READY",
            active = isLive
        )
    }
}

@Composable
private fun HeroCommandDeck(stats: HomeStats) {
    val animatedWords by animateFloatAsState(
        targetValue = stats.totalWords.toFloat(),
        animationSpec = tween(360),
        label = "totalWords"
    )
    val formattedWords = NumberFormat.getNumberInstance(Locale.US).format(animatedWords.toLong())

    PremiumPanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                PremiumSectionLabel("TOTAL WORDS SPOKEN")
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    PremiumValue(
                        text = formattedWords,
                        fontSize = 30
                    )
                    PremiumCaption(
                        text = "  words",
                        modifier = Modifier.padding(bottom = 5.dp)
                    )
                }
                PremiumCaption(text = "Across every app")
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PremiumStatusPill(text = "24H PEAK")
                PremiumValue(
                    text = stats.peakHourRange,
                    fontSize = 12,
                    color = if (stats.peakHourRange == "--") PremiumMuted else PremiumInk
                )
                PremiumCaption(
                    text = if (stats.peakPercentageVsAvg == "--") {
                        "vs average"
                    } else {
                        "${stats.peakPercentageVsAvg} vs avg"
                    }
                )
            }
        }
        MiniActivityChart(
            hourlyActivityCounts = stats.hourlyActivityCounts,
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .padding(top = 2.dp)
        )
    }
}

@Composable
private fun TelemetryOrchestration(stats: HomeStats) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactStatTile(
                label = "WEEK STREAK",
                value = "${stats.weekStreak}D",
                caption = "active days this week",
                modifier = Modifier
                    .weight(1f)
                    .height(88.dp)
            )
            CompactStatTile(
                label = "TOP APP",
                value = stats.mostUsedAppName,
                caption = if (stats.mostUsedAppPackage == null) {
                    "No app activity yet"
                } else {
                    "${stats.activeAppsCount} apps · ${stats.mostUsedAppPercentage}% of words"
                },
                modifier = Modifier
                    .weight(1f)
                    .height(88.dp),
                accent = true
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CompactStatTile(
                label = "SPEAKING SPEED",
                value = stats.wordsPerMinute.toString(),
                caption = "words per minute",
                modifier = Modifier
                    .weight(1f)
                    .height(88.dp)
            )
            CompactStatTile(
                label = "TOTAL USAGE",
                value = HistoryRepository.formatUsageDuration(stats.totalDurationMs),
                caption = "total dictation time",
                modifier = Modifier
                    .weight(1f)
                    .height(88.dp)
            )
        }
    }
}

@Composable
private fun CompactStatTile(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    accent: Boolean = false
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(HomeTileBackground)
            .border(1.dp, if (accent) PremiumAccent.copy(alpha = 0.38f) else HomeTileBorder, shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        PremiumSectionLabel(text = label)
        PremiumValue(
            text = value,
            fontSize = 20,
            color = if (accent) PremiumAccent else PremiumInk
        )
        PremiumCaption(text = caption)
    }
}

@Composable
private fun MiniActivityChart(
    hourlyActivityCounts: Map<Int, Long>,
    modifier: Modifier = Modifier
) {
    val maxCount = hourlyActivityCounts.values.maxOrNull()?.coerceAtLeast(1L) ?: 1L
    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val gap = 2.dp.toPx()
        val barWidth = ((size.width - gap * 23) / 24).coerceAtLeast(1f)
        for (hour in 0..23) {
            val count = hourlyActivityCounts[hour] ?: 0L
            val fraction = (count.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f)
            val barHeight = if (count > 0L) {
                (size.height * fraction).coerceAtLeast(2.dp.toPx())
            } else {
                1.dp.toPx()
            }
            drawRoundRect(
                color = if (count > 0L) PremiumAccent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.08f),
                topLeft = Offset(hour * (barWidth + gap), size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
private fun RecentDictationsDeck(
    transcripts: List<TranscriptRecord>,
    onViewAll: () -> Unit,
    onCopy: (String) -> Unit,
    onDelete: (Long) -> Unit
) {
    PremiumPanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PremiumSectionLabel(text = "RECENT DICTATIONS")
            PremiumIconButton(
                icon = painterResource(R.drawable.ic_chevron_right),
                contentDescription = "View all dictations",
                onClick = onViewAll,
                accent = true
            )
        }
        if (transcripts.isEmpty()) {
            CompactEmptyState()
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                transcripts.take(2).forEach { item ->
                    CompactTranscriptRow(
                        item = item,
                        onCopy = onCopy,
                        onDelete = onDelete
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactEmptyState() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(PremiumAccent.copy(alpha = 0.12f))
                .border(1.dp, PremiumAccent.copy(alpha = 0.35f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mic),
                contentDescription = null,
                tint = PremiumAccent,
                modifier = Modifier.size(17.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "No dictations yet",
                color = PremiumInk,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            PremiumCaption(text = "Focus a field and tap the bubble to begin")
        }
    }
}

@Composable
private fun CompactTranscriptRow(
    item: TranscriptRecord,
    onCopy: (String) -> Unit,
    onDelete: (Long) -> Unit
) {
    val context = LocalContext.current
    val timeFormat = remember(context) { android.text.format.DateFormat.getTimeFormat(context) }
    val appName = remember(item.appPackage, context) {
        resolveAppDisplayName(context, item.appPackage)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AppAvatar(packageName = item.appPackage, size = 26.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appName,
                    color = PremiumInk,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                PremiumCaption(text = timeFormat.format(Date(item.timestampMs)))
            }
            PremiumCaption(text = "${item.wordCount} words")
        }
        Text(
            text = item.text,
            color = PremiumInk,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Start
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PremiumCaption(
                text = if (item.durationMs > 0L) {
                    HistoryRepository.formatUsageDuration(item.durationMs)
                } else {
                    "Direct inject"
                },
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PremiumIconButton(
                    icon = painterResource(R.drawable.ic_copy),
                    contentDescription = "Copy transcription",
                    onClick = { onCopy(item.text) }
                )
                PremiumIconButton(
                    icon = painterResource(R.drawable.ic_delete),
                    contentDescription = "Delete transcription",
                    onClick = { onDelete(item.id) },
                    accent = true
                )
            }
        }
    }
}

@Composable
private fun AppAvatar(
    packageName: String?,
    size: Dp
) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = withContext(Dispatchers.IO) {
            loadAppIconBitmap(context, packageName)
        }
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF1B1E28))
            .border(1.dp, HomeTileBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        val currentBitmap = bitmap
        if (currentBitmap != null) {
            Image(
                bitmap = currentBitmap,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
            )
        } else {
            Text(
                text = resolveAppDisplayName(context, packageName).take(1).uppercase(),
                color = PremiumMuted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

private fun resolveAppDisplayName(context: Context, packageName: String?): String {
    if (packageName.isNullOrBlank() || packageName == "unknown") return "SYSTEM"
    return try {
        val pm = context.packageManager
        val info = pm.getApplicationInfo(packageName, 0)
        pm.getApplicationLabel(info).toString()
    } catch (_: Exception) {
        packageName.substringAfterLast('.')
    }
}

private fun loadAppIconBitmap(context: Context, packageName: String?): ImageBitmap? {
    if (packageName.isNullOrBlank() || packageName == "unknown") return null
    val pm = context.packageManager
    val drawable = try {
        pm.getApplicationIcon(packageName)
    } catch (_: Exception) {
        try {
            val intent = pm.getLaunchIntentForPackage(packageName)
            if (intent != null) pm.getActivityIcon(intent) else null
        } catch (_: Exception) {
            null
        }
    }
    return drawable?.let { d ->
        try {
            d.toBitmap(96, 96).asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }
}
