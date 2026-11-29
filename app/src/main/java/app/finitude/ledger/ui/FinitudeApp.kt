package app.finitude.ledger.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.finitude.ledger.ui.components.SettingsDialog
import app.finitude.ledger.ui.components.applyGrayscaleIf
import app.finitude.ledger.ui.screens.DoneListScreen
import app.finitude.ledger.ui.screens.FailContractScreen
import app.finitude.ledger.ui.screens.LimitsScreen
import app.finitude.ledger.ui.theme.FinitudeLedgerTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinitudeApp(viewModel: FinitudeViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.Message -> {
                    val candidate = event.overflowOpenListCandidate
                    val result = snackbarHostState.showSnackbar(
                        message = event.text,
                        actionLabel = if (candidate != null) "改放開放清單" else null,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed && candidate != null) {
                        viewModel.addOpenTask(candidate)
                    }
                }
            }
        }
    }

    FinitudeLedgerTheme {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .applyGrayscaleIf(uiState.settings.grayscaleMode)
        ) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = "定額與完工日報",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "擁抱有限 · 不求全盤兼顧",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        ),
                        actions = {
                            IconButton(onClick = { showSettings = true }) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "時間界線與無趣設定"
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        MainTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                MainTab.LIMITS -> Icons.Filled.DateRange
                                MainTab.DONE -> Icons.Filled.CheckCircle
                                MainTab.FAIL -> Icons.Filled.Info
                            }
                            NavigationBarItem(
                                selected = uiState.selectedTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(imageVector = icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                when (uiState.selectedTab) {
                    MainTab.LIMITS -> LimitsScreen(
                        uiState = uiState,
                        onOpenSettings = { showSettings = true },
                        onAddClosedTask = viewModel::addClosedTask,
                        onAddOpenTask = viewModel::addOpenTask,
                        onAddWaitingTask = viewModel::addWaitingTask,
                        onCompleteClosedTask = viewModel::completeClosedTask,
                        onMoveTask = viewModel::moveTask,
                        onDeleteTask = viewModel::deleteTask,
                        onAddProject = viewModel::addProject,
                        onActivateProject = viewModel::activateProject,
                        onCompleteProject = viewModel::completeProject,
                        onDeferProject = viewModel::deferProject,
                        onDeleteProject = viewModel::deleteProject,
                        modifier = Modifier.padding(innerPadding)
                    )

                    MainTab.DONE -> DoneListScreen(
                        uiState = uiState,
                        onAddDoneEntry = viewModel::addDoneEntry,
                        onDeleteDoneEntry = viewModel::deleteDoneEntry,
                        modifier = Modifier.padding(innerPadding)
                    )

                    MainTab.FAIL -> FailContractScreen(
                        uiState = uiState,
                        onAddContract = viewModel::addFailContract,
                        onToggleContract = viewModel::toggleFailContract,
                        onRotateCycle = viewModel::rotateFailContractCycle,
                        onDeleteContract = viewModel::deleteFailContract,
                        modifier = Modifier.padding(innerPadding)
                    )
                }
            }

            if (showSettings) {
                SettingsDialog(
                    settings = uiState.settings,
                    onDismiss = { showSettings = false },
                    onSaveBoundary = viewModel::updateWorkBoundary,
                    onToggleGrayscale = viewModel::setGrayscaleMode,
                    onTogglePersistentNotification = viewModel::setPersistentNotificationEnabled,
                    onToggleBoundaryReminder = viewModel::setBoundaryReminderEnabled
                )
            }
        }
    }
}
