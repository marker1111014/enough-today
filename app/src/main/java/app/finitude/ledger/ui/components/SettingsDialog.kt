package app.finitude.ledger.ui.components

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.finitude.ledger.data.preferences.UserSettings
import app.finitude.ledger.domain.TimeBoundaryCalculator
import app.finitude.ledger.notification.FinitudeNotificationManager

@Composable
fun SettingsDialog(
    settings: UserSettings,
    onDismiss: () -> Unit,
    onSaveBoundary: (Int, Int) -> Unit,
    onToggleGrayscale: (Boolean) -> Unit,
    onTogglePersistentNotification: (Boolean) -> Unit,
    onToggleBoundaryReminder: (Boolean) -> Unit
) {
    val context = LocalContext.current
    var draftStart by remember(settings.workStartMinutes) { mutableIntStateOf(settings.workStartMinutes) }
    var draftEnd by remember(settings.workEndMinutes) { mutableIntStateOf(settings.workEndMinutes) }

    var pendingActionAfterPermission by remember { androidx.compose.runtime.mutableStateOf<(() -> Unit)?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            pendingActionAfterPermission?.invoke()
        }
        pendingActionAfterPermission = null
    }

    fun runWithNotificationPermission(onGranted: () -> Unit) {
        if (FinitudeNotificationManager.hasNotificationPermission(context)) {
            onGranted()
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pendingActionAfterPermission = onGranted
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onGranted()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "生活界線與無趣設定",
                style = MaterialTheme.typography.titleMedium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Work boundary editor
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "每日工作時間界線",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "事先決定今天把多少時間用在工作上，到點就停止。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        TimeStepperRow(
                            label = "開工時間",
                            timeText = TimeBoundaryCalculator.formatMinutes(draftStart),
                            onMinus30 = {
                                draftStart = (draftStart - 30).coerceAtLeast(5 * 60)
                            },
                            onPlus30 = {
                                draftStart = (draftStart + 30).coerceAtMost(draftEnd - 30)
                            }
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        TimeStepperRow(
                            label = "收工時間",
                            timeText = TimeBoundaryCalculator.formatMinutes(draftEnd),
                            onMinus30 = {
                                draftEnd = (draftEnd - 30).coerceAtLeast(draftStart + 30)
                            },
                            onPlus30 = {
                                draftEnd = (draftEnd + 30).coerceAtMost(23 * 60 + 30)
                            }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // Grayscale boring tech toggle
                SettingSwitchRow(
                    title = "App 內純灰階無趣模式",
                    subtitle = "移除所有色彩刺激，讓介面看起來更像工具而不是玩具（工具六）。",
                    checked = settings.grayscaleMode,
                    onCheckedChange = onToggleGrayscale
                )

                OutlinedButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }.onFailure {
                            context.startActivity(
                                Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "前往系統無障礙設定開啟全手機灰階",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                // Persistent Quick Log Notification
                SettingSwitchRow(
                    title = "通知列快速記完工",
                    subtitle = "常駐安靜通知，直接從下拉通知列輸入剛剛完成的小事。",
                    checked = settings.persistentNotificationEnabled,
                    onCheckedChange = { enable ->
                        if (enable) {
                            runWithNotificationPermission { onTogglePersistentNotification(true) }
                        } else {
                            onTogglePersistentNotification(false)
                        }
                    }
                )

                // Boundary End Reminder
                SettingSwitchRow(
                    title = "收工時間界線提醒",
                    subtitle = "抵達預定收工時間時發出單次靜音提醒，提醒自己結束今日工作。",
                    checked = settings.boundaryReminderEnabled,
                    onCheckedChange = { enable ->
                        if (enable) {
                            runWithNotificationPermission { onToggleBoundaryReminder(true) }
                        } else {
                            onToggleBoundaryReminder(false)
                        }
                    }
                )

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Android 桌面小工具提示",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "長按手機桌面空白處 → 小工具 → 找到「定額與完工日報」，即可免開 App 直接勾選限制清單並看見今日完工累積。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSaveBoundary(draftStart, draftEnd)
                    onDismiss()
                }
            ) {
                Text("儲存設定")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("關閉")
            }
        }
    )
}

@Composable
private fun TimeStepperRow(
    label: String,
    timeText: String,
    onMinus30: () -> Unit,
    onPlus30: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onMinus30) {
                Text("-30m", style = MaterialTheme.typography.labelMedium)
            }
            Text(
                text = timeText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            OutlinedButton(onClick = onPlus30) {
                Text("+30m", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
