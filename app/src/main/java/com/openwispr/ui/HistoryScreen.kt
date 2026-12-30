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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.openwispr.R
import com.openwispr.data.HistoryRepository
import com.openwispr.data.TranscriptRecord
import com.openwispr.util.TextInjector
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    historyRepo: HistoryRepository,
    onOpenDrawer: () -> Unit,
    onBackToHome: () -> Unit = onOpenDrawer,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var transcripts by remember { mutableStateOf<List<TranscriptRecord>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    androidx.activity.compose.BackHandler(onBack = onBackToHome)

    fun refresh() {
        scope.launch {
            try {
                transcripts = historyRepo.getAllTranscripts()
            } catch (_: Exception) {
                // Keep the last successfully loaded history visible.
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(historyRepo) {
        refresh()
        historyRepo.dataUpdates.collect { refresh() }
    }

    val grouped = remember(transcripts) { groupTranscriptsByDate(transcripts) }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PremiumPanelTop),
        contentPadding = PaddingValues(
            start = 16.dp,
            top = topInset + 8.dp,
            end = 16.dp,
            bottom = bottomInset + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                Text(
                    text = "History",
                    color = PremiumInk,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (isLoading) "Loading" else "${transcripts.size} dictations",
                    color = PremiumMuted,
                    fontSize = 14.sp
                )
            }
        }

        if (isLoading) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 40.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PremiumAccent)
                }
            }
        } else if (transcripts.isEmpty()) {
            item {
                PremiumPanel(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "No dictations yet",
                        color = PremiumInk,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Your saved dictations will appear here.",
                        color = PremiumMuted,
                        fontSize = 14.sp
                    )
                }
            }
        }

        grouped.forEach { (dateHeader, itemsForDate) ->
            item(key = "date-$dateHeader") {
                Text(
                    text = dateHeader,
                    color = PremiumInk,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(itemsForDate, key = { it.id }) { item ->
                HistoryTranscriptCard(
                    item = item,
                    context = context,
                    onCopy = { TextInjector.copyTranscription(context, item.text) },
                    onDelete = {
                        scope.launch {
                            try {
                                historyRepo.deleteTranscript(item.id)
                                Toast.makeText(context, "Deleted", Toast.LENGTH_SHORT).show()
                            } catch (_: Exception) {
                                Toast.makeText(context, "Delete failed", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun HistoryTranscriptCard(
    item: TranscriptRecord,
    context: Context,
    onCopy: () -> Unit,
    onDelete: () -> Unit
) {
    val timeFormat = remember(context) { android.text.format.DateFormat.getTimeFormat(context) }
    val appName = remember(context, item.appPackage) { resolveHistoryAppName(context, item.appPackage) }

    PremiumPanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = appName,
                color = PremiumInk,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = timeFormat.format(Date(item.timestampMs)),
                color = PremiumMuted,
                fontSize = 13.sp
            )
        }
        Text(
            text = item.text,
            color = PremiumInk,
            fontSize = 16.sp,
            lineHeight = 22.sp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = buildString {
                    if (item.wordCount > 0) append("${item.wordCount} words")
                    if (item.durationMs > 0L) {
                        if (isNotEmpty()) append(" • ")
                        append(HistoryRepository.formatUsageDuration(item.durationMs))
                    }
                },
                color = PremiumMuted,
                fontSize = 13.sp,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onCopy) { Text("Copy") }
            TextButton(onClick = onDelete) { Text("Delete", color = PremiumAccent) }
        }
    }
}

private fun resolveHistoryAppName(context: Context, packageName: String?): String {
    if (packageName.isNullOrBlank() || packageName == "unknown") return "System"
    return try {
        val pm = context.packageManager
        val info = pm.getApplicationInfo(packageName, 0)
        pm.getApplicationLabel(info).toString()
    } catch (_: Exception) {
        packageName.substringAfterLast('.')
    }
}

private fun groupTranscriptsByDate(items: List<TranscriptRecord>): Map<String, List<TranscriptRecord>> {
    val todayStartMs = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val dateFormat = SimpleDateFormat("MMM d, yyyy", Locale.US)
    return items.groupBy {
        if (it.timestampMs >= todayStartMs) "Today" else dateFormat.format(Date(it.timestampMs))
    }
}
