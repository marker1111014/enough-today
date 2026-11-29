package app.finitude.ledger.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.finitude.ledger.FinitudeApplication
import app.finitude.ledger.MainActivity
import app.finitude.ledger.data.local.DoneSource
import app.finitude.ledger.data.repository.WidgetSnapshot
import app.finitude.ledger.domain.FinitudeRules

class FinitudeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FinitudeWidget()
}

class CompleteTaskWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val taskId = parameters[KEY_TASK_ID] ?: return
        val app = context.applicationContext as FinitudeApplication
        app.container.repository.completeClosedTask(taskId, DoneSource.WIDGET)
        app.container.syncWidgetsAndNotification()
    }

    companion object {
        val KEY_TASK_ID = ActionParameters.Key<Long>("task_id")
    }
}

class FinitudeWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as FinitudeApplication
        val snapshot = app.container.repository.loadWidgetSnapshot()

        provideContent {
            WidgetContent(snapshot = snapshot)
        }
    }

    @Composable
    private fun WidgetContent(snapshot: WidgetSnapshot) {
        val isGray = snapshot.settings.grayscaleMode
        val paperBg = ColorProvider(Color(0xFFF6F4EE))
        val inkText = ColorProvider(Color(0xFF1C1B18))
        val mutedText = ColorProvider(Color(0xFF6B675E))
        val rowBg = ColorProvider(Color(0xFFFFFFFF))
        val donePanelBg = ColorProvider(if (isGray) Color(0xFF27272A) else Color(0xFF25322A))
        val doneText = ColorProvider(Color(0xFFF6F4EE))
        val accentText = ColorProvider(if (isGray) Color(0xFFD4D4D8) else Color(0xFFA7F3D0))

        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(paperBg)
                .cornerRadius(20.dp)
                .padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            // Top bar: tap to open app
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = "限制清單 (${snapshot.closedTasks.size}/${FinitudeRules.MAX_CLOSED_LIST_SIZE})",
                        style = TextStyle(
                            color = inkText,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    val projectLabel = snapshot.activeWorkProject?.let { "主線：$it" } ?: "今日定額，不求全盤兼顧"
                    Text(
                        text = projectLabel,
                        maxLines = 1,
                        style = TextStyle(color = mutedText, fontSize = 11.sp)
                    )
                }
            }

            Spacer(modifier = GlanceModifier.height(8.dp))

            // Closed list tasks (up to 4 shown cleanly in widget)
            if (snapshot.closedTasks.isEmpty()) {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(rowBg)
                        .cornerRadius(12.dp)
                        .padding(10.dp)
                        .clickable(actionStartActivity<MainActivity>())
                ) {
                    Text(
                        text = "限制清單已空，點此挑選或安心休息",
                        style = TextStyle(color = mutedText, fontSize = 12.sp)
                    )
                }
            } else {
                Column(modifier = GlanceModifier.fillMaxWidth()) {
                    snapshot.closedTasks.take(4).forEach { task ->
                        Row(
                            modifier = GlanceModifier
                                .fillMaxWidth()
                                .padding(bottom = 5.dp)
                                .background(rowBg)
                                .cornerRadius(10.dp)
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .clickable(
                                    actionRunCallback<CompleteTaskWidgetAction>(
                                        actionParametersOf(CompleteTaskWidgetAction.KEY_TASK_ID to task.id)
                                    )
                                ),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = GlanceModifier
                                    .size(15.dp)
                                    .background(ColorProvider(Color(0xFFE7E4DC)))
                                    .cornerRadius(4.dp)
                            ) {}
                            Spacer(modifier = GlanceModifier.width(8.dp))
                            Text(
                                text = task.title,
                                maxLines = 1,
                                style = TextStyle(color = inkText, fontSize = 12.sp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = GlanceModifier.defaultWeight())

            // Bottom Done Ledger Pill
            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(donePanelBg)
                    .cornerRadius(12.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "✓ 今日完工 ${snapshot.todayDoneEntries.size} 件",
                    style = TextStyle(
                        color = accentText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                val latest = snapshot.todayDoneEntries.firstOrNull()?.title ?: "從空白開始累積"
                Text(
                    text = latest,
                    maxLines = 1,
                    style = TextStyle(color = doneText, fontSize = 11.sp)
                )
            }
        }
    }
}
