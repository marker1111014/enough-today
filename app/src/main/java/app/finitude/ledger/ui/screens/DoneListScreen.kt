package app.finitude.ledger.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.finitude.ledger.data.local.DoneEntryEntity
import app.finitude.ledger.data.local.DoneSource
import app.finitude.ledger.domain.FinitudeRules
import app.finitude.ledger.ui.FinitudeUiState
import app.finitude.ledger.ui.theme.WarmAmberContainer
import app.finitude.ledger.ui.theme.WarmAmberInk
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun DoneListScreen(
    uiState: FinitudeUiState,
    onAddDoneEntry: (String) -> Unit,
    onDeleteDoneEntry: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var showPastHistory by rememberSaveable { mutableStateOf(false) }

    val timeFormatter = rememberTimeFormatter()
    val pastGrouped = uiState.pastDoneEntries.groupBy { it.dateIso }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Anti-productivity-debt philosophy header
        item(key = "done_banner") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WarmAmberContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "早上醒來清單是空的",
                            style = MaterialTheme.typography.titleSmall,
                            color = WarmAmberInk,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = uiState.todayDate.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            color = WarmAmberInk
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (uiState.todayDoneEntries.isEmpty()) {
                            "你並沒有欠下一筆「生產力債務」。今天完成的任何小事，都可以填進這張完工事項清單。"
                        } else {
                            "今天已經累積了 ${uiState.todayDoneEntries.size} 件真實發生的成就感——包括微小但具建設性的小事。"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = WarmAmberInk
                    )
                }
            }
        }

        // Quick Add Input + Micro-win suggestion chips
        item(key = "done_input") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = {
                            Text(
                                text = "記一件剛完工的事（哪怕只是泡杯咖啡）",
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (inputText.isNotBlank()) {
                                    onAddDoneEntry(inputText)
                                    inputText = ""
                                }
                            }
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (inputText.isNotBlank()) {
                                onAddDoneEntry(inputText)
                                inputText = ""
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "新增完工項目",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // One-tap Micro-win chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FinitudeRules.MICRO_WIN_PRESETS.forEach { preset ->
                        AssistChip(
                            onClick = { onAddDoneEntry(preset) },
                            label = {
                                Text("+ $preset", style = MaterialTheme.typography.labelMedium)
                            }
                        )
                    }
                }
            }
        }

        // Today's completed items
        if (uiState.todayDoneEntries.isEmpty()) {
            item(key = "done_empty") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "今天還沒有紀錄。點一下上方的微小成就膠囊，或在「限制清單」完成任何一件事吧。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(uiState.todayDoneEntries, key = { "done_${it.id}" }) { entry ->
                DoneEntryCard(
                    entry = entry,
                    formattedTime = timeFormatter.format(
                        Instant.ofEpochMilli(entry.completedAtMillis).atZone(ZoneId.systemDefault())
                    ),
                    onDelete = { onDeleteDoneEntry(entry.id) }
                )
            }
        }

        // Collapsible quiet history
        if (pastGrouped.isNotEmpty()) {
            item(key = "past_done_toggle") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showPastHistory = !showPastHistory }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "過往幾天完成的事",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "僅保留完成過的軌跡，不計算達成率與連續天數",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (showPastHistory) {
                                Icons.Filled.KeyboardArrowUp
                            } else {
                                Icons.Filled.KeyboardArrowDown
                            },
                            contentDescription = null
                        )
                    }
                }
            }

            if (showPastHistory) {
                pastGrouped.forEach { (dateIso, entries) ->
                    item(key = "past_date_$dateIso") {
                        Column(
                            modifier = Modifier.padding(top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "$dateIso（共 ${entries.size} 件）",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            entries.forEach { entry ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.bodySmall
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
private fun DoneEntryCard(
    entry: DoneEntryEntity,
    formattedTime: String,
    onDelete: () -> Unit
) {
    val sourceLabel = when (entry.source) {
        DoneSource.FROM_CLOSED_LIST -> "限制清單"
        DoneSource.WIDGET -> "桌面 Widget"
        DoneSource.NOTIFICATION -> "通知列快記"
        DoneSource.MANUAL -> "日常紀錄"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = sourceLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = "刪除此完工紀錄",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun rememberTimeFormatter(): DateTimeFormatter {
    return androidx.compose.runtime.remember {
        DateTimeFormatter.ofPattern("HH:mm")
    }
}
