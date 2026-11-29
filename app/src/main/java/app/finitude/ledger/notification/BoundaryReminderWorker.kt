package app.finitude.ledger.notification

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.finitude.ledger.FinitudeApplication
import app.finitude.ledger.domain.TimeBoundaryCalculator
import java.time.LocalTime
import java.util.concurrent.TimeUnit

class BoundaryReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as FinitudeApplication
        val snapshot = app.container.repository.loadWidgetSnapshot()
        if (!snapshot.settings.boundaryReminderEnabled) {
            return Result.success()
        }
        val endLabel = TimeBoundaryCalculator.formatMinutes(snapshot.settings.workEndMinutes)
        FinitudeNotificationManager.showBoundaryEndReminder(
            context = applicationContext,
            todayDoneCount = snapshot.todayDoneEntries.size,
            endLabel = endLabel
        )
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "finitude_boundary_end_reminder"

        fun scheduleOrCancel(context: Context, enabled: Boolean, endMinutes: Int) {
            val workManager = WorkManager.getInstance(context)
            if (!enabled) {
                workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }

            val delayMillis = TimeBoundaryCalculator.millisUntilEnd(endMinutes, LocalTime.now())
            if (delayMillis == null) {
                workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }

            val request = OneTimeWorkRequestBuilder<BoundaryReminderWorker>()
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .build()

            workManager.enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
