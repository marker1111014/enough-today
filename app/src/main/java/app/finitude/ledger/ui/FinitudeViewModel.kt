package app.finitude.ledger.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.finitude.ledger.data.local.DoneEntryEntity
import app.finitude.ledger.data.local.DoneSource
import app.finitude.ledger.data.local.FailContractEntity
import app.finitude.ledger.data.local.ProjectCategory
import app.finitude.ledger.data.local.ProjectEntity
import app.finitude.ledger.data.local.ProjectStatus
import app.finitude.ledger.data.local.TaskBucket
import app.finitude.ledger.data.local.TaskEntity
import app.finitude.ledger.data.preferences.UserSettings
import app.finitude.ledger.data.repository.ClosedListResult
import app.finitude.ledger.data.repository.FinitudeRepository
import app.finitude.ledger.domain.BoundarySnapshot
import app.finitude.ledger.domain.TimeBoundaryCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

enum class MainTab(val label: String) {
    LIMITS("限制與主線"),
    DONE("今日完工"),
    FAIL("砸鍋契約")
}

sealed interface UiEvent {
    data class Message(
        val text: String,
        val overflowOpenListCandidate: String? = null
    ) : UiEvent
}

data class FinitudeUiState(
    val selectedTab: MainTab = MainTab.LIMITS,
    val todayDate: LocalDate = LocalDate.now(),
    val boundarySnapshot: BoundarySnapshot = TimeBoundaryCalculator.calculate(8 * 60 + 30, 17 * 60 + 30, LocalTime.now()),
    val activeWorkProject: ProjectEntity? = null,
    val activeLifeProject: ProjectEntity? = null,
    val deferredProjects: List<ProjectEntity> = emptyList(),
    val completedProjects: List<ProjectEntity> = emptyList(),
    val closedTasks: List<TaskEntity> = emptyList(),
    val openTasks: List<TaskEntity> = emptyList(),
    val waitingTasks: List<TaskEntity> = emptyList(),
    val todayDoneEntries: List<DoneEntryEntity> = emptyList(),
    val pastDoneEntries: List<DoneEntryEntity> = emptyList(),
    val failContracts: List<FailContractEntity> = emptyList(),
    val settings: UserSettings = UserSettings()
)

@OptIn(ExperimentalCoroutinesApi::class)
class FinitudeViewModel(
    private val repository: FinitudeRepository
) : ViewModel() {

    private val selectedTabFlow = MutableStateFlow(MainTab.LIMITS)

    private val clockTickerFlow = flow {
        while (true) {
            emit(LocalDate.now() to LocalTime.now())
            delay(30_000L)
        }
    }

    private val todayDoneFlow = clockTickerFlow
        .map { it.first }
        .distinctUntilChanged()
        .flatMapLatest { repository.observeTodayDone() }

    private val pastDoneFlow = clockTickerFlow
        .map { it.first }
        .distinctUntilChanged()
        .flatMapLatest { repository.observePastDone() }

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val taskGroupFlow = combine(
        repository.closedTasksFlow,
        repository.openTasksFlow,
        repository.waitingTasksFlow,
        repository.projectsFlow
    ) { closed, open, waiting, projects ->
        TaskProjectBundle(closed, open, waiting, projects)
    }

    private val doneAndContractFlow = combine(
        todayDoneFlow,
        pastDoneFlow,
        repository.failContractsFlow,
        repository.settingsFlow
    ) { todayDone, pastDone, contracts, settings ->
        DoneContractBundle(todayDone, pastDone, contracts, settings)
    }

    val uiState: StateFlow<FinitudeUiState> = combine(
        selectedTabFlow,
        clockTickerFlow,
        taskGroupFlow,
        doneAndContractFlow
    ) { tab, (today, nowTime), tasksAndProjects, doneAndContracts ->
        val settings = doneAndContracts.settings
        val projects = tasksAndProjects.projects
        FinitudeUiState(
            selectedTab = tab,
            todayDate = today,
            boundarySnapshot = TimeBoundaryCalculator.calculate(
                startMinutes = settings.workStartMinutes,
                endMinutes = settings.workEndMinutes,
                now = nowTime
            ),
            activeWorkProject = projects.firstOrNull {
                it.category == ProjectCategory.WORK && it.status == ProjectStatus.ACTIVE
            },
            activeLifeProject = projects.firstOrNull {
                it.category == ProjectCategory.LIFE && it.status == ProjectStatus.ACTIVE
            },
            deferredProjects = projects.filter { it.status == ProjectStatus.DEFERRED },
            completedProjects = projects.filter { it.status == ProjectStatus.COMPLETED },
            closedTasks = tasksAndProjects.closed,
            openTasks = tasksAndProjects.open,
            waitingTasks = tasksAndProjects.waiting,
            todayDoneEntries = doneAndContracts.todayDone,
            pastDoneEntries = doneAndContracts.pastDone,
            failContracts = doneAndContracts.contracts,
            settings = settings
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = FinitudeUiState()
    )

    fun selectTab(tab: MainTab) {
        selectedTabFlow.value = tab
    }

    fun addClosedTask(rawTitle: String) {
        viewModelScope.launch {
            when (repository.addTask(rawTitle, TaskBucket.CLOSED)) {
                ClosedListResult.Added -> Unit
                ClosedListResult.InvalidTitle -> Unit
                ClosedListResult.LimitReached -> {
                    _events.emit(
                        UiEvent.Message(
                            text = "限制清單已達 10 項上限。你不必全盤兼顧。",
                            overflowOpenListCandidate = rawTitle.trim()
                        )
                    )
                }
            }
        }
    }

    fun addOpenTask(rawTitle: String) {
        viewModelScope.launch {
            if (repository.addTask(rawTitle, TaskBucket.OPEN) == ClosedListResult.Added) {
                _events.emit(UiEvent.Message("已放入「開放清單」倉庫，不佔用今日定額"))
            }
        }
    }

    fun addWaitingTask(rawTitle: String) {
        viewModelScope.launch {
            repository.addTask(rawTitle, TaskBucket.WAITING)
        }
    }

    fun moveTask(taskId: Long, targetBucket: TaskBucket) {
        viewModelScope.launch {
            when (repository.moveTaskToBucket(taskId, targetBucket)) {
                ClosedListResult.Added -> {
                    if (targetBucket == TaskBucket.CLOSED) {
                        _events.emit(UiEvent.Message("已移入「限制清單」"))
                    }
                }
                ClosedListResult.LimitReached -> {
                    _events.emit(
                        UiEvent.Message("限制清單已達 10 項上限，請先完成或退回一項。")
                    )
                }
                ClosedListResult.InvalidTitle -> Unit
            }
        }
    }

    fun completeClosedTask(taskId: Long) {
        viewModelScope.launch {
            if (repository.completeClosedTask(taskId, DoneSource.FROM_CLOSED_LIST)) {
                _events.emit(UiEvent.Message("已完工！這份成就已寫入「今日完工」"))
            }
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
        }
    }

    fun addDoneEntry(rawTitle: String) {
        viewModelScope.launch {
            if (repository.addDoneEntry(rawTitle, DoneSource.MANUAL)) {
                _events.emit(UiEvent.Message("已記下一筆今日完工"))
            }
        }
    }

    fun deleteDoneEntry(entryId: Long) {
        viewModelScope.launch {
            repository.deleteDoneEntry(entryId)
        }
    }

    fun addProject(rawTitle: String, category: ProjectCategory, activateImmediately: Boolean) {
        viewModelScope.launch {
            repository.addProject(rawTitle, category, activateImmediately)
        }
    }

    fun activateProject(projectId: Long) {
        viewModelScope.launch {
            repository.activateProject(projectId)
            _events.emit(UiEvent.Message("已設為目前專注主線，同類別舊計畫已暫放拖延庫"))
        }
    }

    fun completeProject(projectId: Long) {
        viewModelScope.launch {
            repository.completeProject(projectId)
            _events.emit(UiEvent.Message("恭喜完成大計畫！已自動記入「今日完工」"))
        }
    }

    fun deferProject(projectId: Long) {
        viewModelScope.launch {
            repository.deferProject(projectId)
        }
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
        }
    }

    fun addFailContract(title: String, cycleWeeks: Int, note: String) {
        viewModelScope.launch {
            if (repository.addFailContract(title, cycleWeeks, note)) {
                _events.emit(UiEvent.Message("已建立契約：允許自己在本週期策略性放生此事"))
            }
        }
    }

    fun toggleFailContract(contract: FailContractEntity) {
        viewModelScope.launch {
            repository.toggleFailContract(contract)
        }
    }

    fun rotateFailContractCycle(contract: FailContractEntity, weeks: Int) {
        viewModelScope.launch {
            repository.rotateFailContractCycle(contract, weeks)
        }
    }

    fun deleteFailContract(contractId: Long) {
        viewModelScope.launch {
            repository.deleteFailContract(contractId)
        }
    }

    fun updateWorkBoundary(startMinutes: Int, endMinutes: Int) {
        viewModelScope.launch {
            repository.updateWorkBoundary(startMinutes, endMinutes)
        }
    }

    fun setGrayscaleMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.setGrayscaleMode(enabled)
        }
    }

    fun setPersistentNotificationEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setPersistentNotificationEnabled(enabled)
        }
    }

    fun setBoundaryReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setBoundaryReminderEnabled(enabled)
        }
    }

    private data class TaskProjectBundle(
        val closed: List<TaskEntity>,
        val open: List<TaskEntity>,
        val waiting: List<TaskEntity>,
        val projects: List<ProjectEntity>
    )

    private data class DoneContractBundle(
        val todayDone: List<DoneEntryEntity>,
        val pastDone: List<DoneEntryEntity>,
        val contracts: List<FailContractEntity>,
        val settings: UserSettings
    )

    companion object {
        fun factory(repository: FinitudeRepository): ViewModelProvider.Factory {
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return FinitudeViewModel(repository) as T
                }
            }
        }
    }
}
