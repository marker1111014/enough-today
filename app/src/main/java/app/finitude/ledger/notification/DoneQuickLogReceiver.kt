package app.finitude.ledger.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import app.finitude.ledger.FinitudeApplication
import app.finitude.ledger.data.local.DoneSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class DoneQuickLogReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != FinitudeNotificationManager.ACTION_QUICK_LOG_DONE) return

        val results = RemoteInput.getResultsFromIntent(intent) ?: return
        val rawText = results.getCharSequence(FinitudeNotificationManager.KEY_QUICK_DONE_TEXT)?.toString()
            ?: return

        val pendingResult = goAsync()
        val app = context.applicationContext as FinitudeApplication

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                app.container.repository.addDoneEntry(rawText, DoneSource.NOTIFICATION)
                app.container.syncWidgetsAndNotification()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
