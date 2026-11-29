package app.finitude.ledger.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import app.finitude.ledger.MainActivity
import app.finitude.ledger.R

object FinitudeNotificationManager {

    const val CHANNEL_QUICK_LOG = "finitude_quick_log"
    const val CHANNEL_BOUNDARY = "finitude_boundary_reminder"

    const val NOTIFICATION_ID_QUICK_LOG = 1001
    const val NOTIFICATION_ID_BOUNDARY = 1002

    const val ACTION_QUICK_LOG_DONE = "app.finitude.ledger.ACTION_QUICK_LOG_DONE"
    const val KEY_QUICK_DONE_TEXT = "key_quick_done_text"

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val quickChannel = NotificationChannel(
            CHANNEL_QUICK_LOG,
            context.getString(R.string.notification_channel_quick_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notification_channel_quick_desc)
            setShowBadge(false)
        }

        val boundaryChannel = NotificationChannel(
            CHANNEL_BOUNDARY,
            context.getString(R.string.notification_channel_boundary_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_boundary_desc)
            setShowBadge(false)
        }

        manager.createNotificationChannel(quickChannel)
        manager.createNotificationChannel(boundaryChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showOrUpdateQuickLogNotification(
        context: Context,
        todayDoneCount: Int,
        latestDoneTitle: String?
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val remoteInput = RemoteInput.Builder(KEY_QUICK_DONE_TEXT)
            .setLabel("記一件剛完成的小事（例如：泡杯咖啡）")
            .build()

        val replyIntent = Intent(context, DoneQuickLogReceiver::class.java).apply {
            action = ACTION_QUICK_LOG_DONE
        }
        val replyFlags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val replyPendingIntent = PendingIntent.getBroadcast(
            context,
            1,
            replyIntent,
            replyFlags
        )

        val quickAction = NotificationCompat.Action.Builder(
            R.drawable.ic_notification,
            "記一筆完工",
            replyPendingIntent
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(false)
            .build()

        val contentText = if (todayDoneCount == 0) {
            "今日清單從空白開始，隨時記下微小成就"
        } else {
            val latestPart = latestDoneTitle?.let { " · 最新：$it" } ?: ""
            "今日已完工 $todayDoneCount 件$latestPart"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_QUICK_LOG)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("定額與完工日報")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(openAppPendingIntent)
            .addAction(quickAction)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_QUICK_LOG, notification)
        } catch (_: SecurityException) {
            // Ignored when notification permission is revoked asynchronously.
        }
    }

    fun cancelQuickLogNotification(context: Context) {
        NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_QUICK_LOG)
    }

    fun showBoundaryEndReminder(context: Context, todayDoneCount: Int, endLabel: String) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            context,
            2,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val body = if (todayDoneCount > 0) {
            "已達今日時間界線 ($endLabel)。你今天已完成 $todayDoneCount 件事，剩下的交給明天吧。"
        } else {
            "已達今日時間界線 ($endLabel)。工作到一段落就好，去看看「今日完工」為自己留下的小紀錄。"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_BOUNDARY)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("今日時間界線已到")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(openAppPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_BOUNDARY, notification)
        } catch (_: SecurityException) {
            // Ignored when notification permission is revoked asynchronously.
        }
    }
}
