package app.finitude.ledger

import android.app.Application
import android.content.Context
import androidx.glance.appwidget.updateAll
import app.finitude.ledger.data.local.FinitudeDatabase
import app.finitude.ledger.data.preferences.UserSettingsRepository
import app.finitude.ledger.data.repository.FinitudeRepository
import app.finitude.ledger.data.repository.RoomTransactionRunner
import app.finitude.ledger.notification.BoundaryReminderWorker
import app.finitude.ledger.notification.FinitudeNotificationManager
import app.finitude.ledger.widget.FinitudeWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(private val appContext: Context) {

    private val database: FinitudeDatabase by lazy {
        FinitudeDatabase.getInstance(appContext)
    }

    val settingsStore: UserSettingsRepository by lazy {
        UserSettingsRepository(appContext)
    }

    val repository: FinitudeRepository by lazy {
        FinitudeRepository(
            dao = database.finitudeDao(),
            settingsStore = settingsStore,
            transactionRunner = RoomTransactionRunner(database),
            onExternalSyncRequired = { syncWidgetsAndNotification() }
        )
    }

    suspend fun syncWidgetsAndNotification() {
        runCatching {
            FinitudeWidget().updateAll(appContext)
        }
        runCatching {
            val snapshot = repository.loadWidgetSnapshot()
            if (snapshot.settings.persistentNotificationEnabled) {
                FinitudeNotificationManager.showOrUpdateQuickLogNotification(
                    context = appContext,
                    todayDoneCount = snapshot.todayDoneEntries.size,
                    latestDoneTitle = snapshot.todayDoneEntries.firstOrNull()?.title
                )
            } else {
                FinitudeNotificationManager.cancelQuickLogNotification(appContext)
            }
            BoundaryReminderWorker.scheduleOrCancel(
                context = appContext,
                enabled = snapshot.settings.boundaryReminderEnabled,
                endMinutes = snapshot.settings.workEndMinutes
            )
        }
    }
}

class FinitudeApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        FinitudeNotificationManager.ensureChannels(this)
        appScope.launch {
            container.repository.ensureSeededOnFirstLaunch()
            container.syncWidgetsAndNotification()
        }
    }
}
