package com.deardecoder.decoderstream.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deardecoder.decoderstream.model.StreamHistoryEntry
import com.deardecoder.decoderstream.ui.FormatUtils
import com.deardecoder.decoderstream.ui.theme.AmoledColors

@Composable
fun HistoryScreen(
    history: List<StreamHistoryEntry>,
    onClearHistory: () -> Unit
) {
    var confirmClear by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledColors.PureBlack)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Streaming History",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AmoledColors.TextPrimary
                )
                Text(
                    text = "${history.size} recorded session${if (history.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmoledColors.TextSecondary
                )
            }
            if (history.isNotEmpty()) {
                OutlinedButton(
                    onClick = { confirmClear = true },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, AmoledColors.BorderSubtle)
                ) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = AmoledColors.TextSecondary, modifier = Modifier.size(18.dp))
                    Text(" Clear", color = AmoledColors.TextSecondary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (history.isEmpty()) {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = AmoledColors.SurfaceCard),
                border = BorderStroke(1.dp, AmoledColors.BorderSubtle)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.History,
                        contentDescription = null,
                        tint = AmoledColors.IndigoBright,
                        modifier = Modifier.size(36.dp)
                    )
                    Text("No Past Streams Yet", style = MaterialTheme.typography.titleMedium, color = AmoledColors.TextPrimary)
                    Text(
                        text = "Completed live broadcast sessions, duration, average upload bitrate, and stop reason will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = AmoledColors.TextSecondary
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(history, key = { it.id }) { entry ->
                    HistoryCard(entry = entry)
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = AmoledColors.SurfaceCard,
            title = { Text("Clear Streaming History?", color = AmoledColors.TextPrimary) },
            text = { Text("All local broadcast session logs will be permanently deleted.", color = AmoledColors.TextSecondary) },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmoledColors.DangerRose)
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text("Cancel", color = AmoledColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun HistoryCard(entry: StreamHistoryEntry) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = AmoledColors.SurfaceCard),
        border = BorderStroke(1.dp, AmoledColors.BorderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.streamName,
                    style = MaterialTheme.typography.titleMedium,
                    color = AmoledColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = FormatUtils.formatTimestamp(entry.startedAtMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = AmoledColors.TextMuted
                )
            }

            Text(
                text = entry.sourceLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = AmoledColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Duration: ${FormatUtils.formatDurationSec(entry.durationSec)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmoledColors.LiveEmerald
                )
                Text(
                    text = "${entry.resolutionLabel} • Avg ${entry.avgBitrateKbps} kbps",
                    style = MaterialTheme.typography.labelMedium,
                    color = AmoledColors.IndigoBright
                )
            }

            Text(
                text = entry.endReason,
                style = MaterialTheme.typography.labelSmall,
                color = AmoledColors.TextMuted
            )
        }
    }
}
