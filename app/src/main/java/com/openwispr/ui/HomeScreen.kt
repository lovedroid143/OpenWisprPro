package com.openwispr.ui

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.openwispr.R
import com.openwispr.data.HistoryRepository
import com.openwispr.data.HomeStats
import com.openwispr.data.TranscriptRecord
import com.openwispr.util.TextInjector
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.NumberFormat
import java.util.Date
import java.util.Locale

private val ScreenBackground = Color(0xFF121212)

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
                stats = historyRepo.getHomeStats()
                transcripts = historyRepo.getRecentTranscripts(limit = 2)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the last successful dashboard visible after a refresh failure.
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

    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(ScreenBackground),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = statusBarPadding + 8.dp,
            end = 16.dp,
            bottom = navBarPadding + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenDrawer) {
                    Icon(
                        painter = painterResource(R.drawable.ic_menu),
                        contentDescription = "Open navigation",
                        tint = PremiumInk
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "OpenWispr",
                        color = PremiumInk,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Voice dictation",
                        color = PremiumMuted,
                        fontSize = 14.sp
                    )
                }
                PremiumStatusPill(
                    text = if (isAppInFocus) "Active" else "Ready",
                    active = isAppInFocus
                )
            }
        }

        item(key = "summary") {
            PremiumPanel(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Dictation summary",
                    color = PremiumInk,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Total words spoken",
                            color = PremiumMuted,
                            fontSize = 14.sp
                        )
                        Text(
                            text = NumberFormat.getNumberInstance(Locale.US).format(stats.totalWords),
                            color = PremiumInk,
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "Peak hour",
                            color = PremiumMuted,
                            fontSize = 14.sp
                        )
                        Text(
                            text = stats.peakHourRange,
                            color = PremiumInk,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (stats.peakPercentageVsAvg == "--") {
                                "No comparison yet"
                            } else {
                                "${stats.peakPercentageVsAvg} vs average"
                            },
                            color = PremiumMuted,
                            fontSize = 12.sp
                        )
                    }
                }
                TextButton(onClick = onNavigateToHistory) {
                    Text("View dictation history")
                }
            }
        }

        item(key = "stats") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CleanStatCard(
                        label = "Week streak",
                        value = "${stats.weekStreak} days",
                        modifier = Modifier.weight(1f)
                    )
                    CleanStatCard(
                        label = "Top app",
                        value = stats.mostUsedAppName,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CleanStatCard(
                        label = "Speaking speed",
                        value = "${stats.wordsPerMinute} words/min",
                        modifier = Modifier.weight(1f)
                    )
                    CleanStatCard(
                        label = "Total dictation time",
                        value = HistoryRepository.formatUsageDuration(stats.totalDurationMs),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item(key = "recent") {
            PremiumPanel(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent dictations",
                        color = PremiumInk,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    TextButton(onClick = onNavigateToHistory) {
                        Text("View all")
                    }
                }
                if (transcripts.isEmpty()) {
                    EmptyDictations()
                } else {
                    transcripts.take(2).forEachIndexed { index, item ->
                        if (index > 0) HorizontalDivider(color = PremiumBorder)
                        RecentTranscriptRow(
                            item = item,
                            onCopy = { text -> TextInjector.copyTranscription(context, text) },
                            onDelete = { id ->
                                scope.launch {
                                    val deleted = runCatching { historyRepo.deleteTranscript(id) }.getOrDefault(false)
                                    if (deleted) {
                                        Toast.makeText(context, "Deleted", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    PremiumPanel(modifier = modifier) {
        Text(
            text = label,
            color = PremiumMuted,
            fontSize = 13.sp
        )
        Text(
            text = value,
            color = PremiumInk,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyDictations() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_mic),
            contentDescription = null,
            tint = PremiumAccent
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column {
            Text(
                text = "No dictations yet",
                color = PremiumInk,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Focus a text field and tap the floating bubble to begin.",
                color = PremiumMuted,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun RecentTranscriptRow(
    item: TranscriptRecord,
    onCopy: (String) -> Unit,
    onDelete: (Long) -> Unit
) {
    val context = LocalContext.current
    val timeFormat = remember(context) { android.text.format.DateFormat.getTimeFormat(context) }
    val appName = remember(item.appPackage, context) {
        resolveAppDisplayName(context, item.appPackage)
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appName,
                    color = PremiumInk,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = timeFormat.format(Date(item.timestampMs)),
                    color = PremiumMuted,
                    fontSize = 12.sp
                )
            }
            Text(
                text = "${item.wordCount} words",
                color = PremiumMuted,
                fontSize = 12.sp
            )
        }
        Text(
            text = item.text,
            color = PremiumInk,
            fontSize = 16.sp,
            lineHeight = 22.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (item.durationMs > 0L) {
                    HistoryRepository.formatUsageDuration(item.durationMs)
                } else {
                    "Direct inject"
                },
                color = PremiumMuted,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { onCopy(item.text) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_copy),
                    contentDescription = "Copy transcription",
                    tint = PremiumMuted
                )
            }
            IconButton(onClick = { onDelete(item.id) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = "Delete transcription",
                    tint = PremiumAccent
                )
            }
        }
    }
}

private fun resolveAppDisplayName(context: Context, packageName: String?): String {
    if (packageName.isNullOrBlank() || packageName == "unknown") return "System"
    return try {
        val pm = context.packageManager
        val info = pm.getApplicationInfo(packageName, 0)
        pm.getApplicationLabel(info).toString()
    } catch (_: Exception) {
        packageName.substringAfterLast('.')
    }
}
