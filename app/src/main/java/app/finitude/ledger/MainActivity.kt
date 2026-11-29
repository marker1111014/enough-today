package app.finitude.ledger

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import app.finitude.ledger.ui.FinitudeApp
import app.finitude.ledger.ui.FinitudeViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FinitudeApplication
        setContent {
            val viewModel: FinitudeViewModel = viewModel(
                factory = FinitudeViewModel.factory(app.container.repository)
            )
            FinitudeApp(viewModel = viewModel)
        }
    }
}
