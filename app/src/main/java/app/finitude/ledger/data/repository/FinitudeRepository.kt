package app.finitude.ledger.data.repository

import androidx.room.withTransaction
import app.finitude.ledger.data.local.DoneEntryEntity
import app.finitude.ledger.data.local.DoneSource
import app.finitude.ledger.data.local.FailContractEntity
import app.finitude.ledger.data.local.FinitudeDao
import app.finitude.ledger.data.local.FinitudeDatabase
import app.finitude.ledger.data.local.ProjectCategory
import app.finitude.ledger.data.local.ProjectEntity
import app.finitude.ledger.data.local.ProjectStatus
import app.finitude.ledger.data.local.TaskBucket
import app.finitude.ledger.data.local.TaskEntity
import app.finitude.ledger.data.preferences.SettingsStore
import app.finitude.ledger.data.preferences.UserSettings
import app.finitude.ledger.domain.FinitudeRules
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

sealed interface ClosedListResult {
    data object Added : ClosedListResult
    data object LimitReached : ClosedListResult
    data object InvalidTitle : ClosedListResult
}

interface TransactionRunner {
    suspend fun <T> runInTransaction(block: suspend () -> T): T
}

class RoomTransactionRunner(private val database: FinitudeDatabase) : TransactionRunner {
    override suspend fun <T> runInTransaction(block: suspend () -> T): T {
        return database.withTransaction(block)
    }
}

data class WidgetSnapshot(
    val activeWorkProject: String?,
    val closedTasks: List<TaskEntity>,
    val todayDoneEntries: List<DoneEntryEntity>,
    val settings: UserSettings
)

class FinitudeRepository(
    private val dao: FinitudeDao,
    private val settingsStore: SettingsStore,
    private val transactionRunner: TransactionRunner,
    private val todayProvider: () -> LocalDate = { LocalDate.now() },
    private val nowMillisProvider: () -> Long = { System.currentTimeMillis() },
    private val onExternalSyncRequired: suspend () -> Unit = {}
) {

    val settingsFlow: Flow<UserSettings> = settingsStore.settingsFlow
    val closedTasksFlow: Flow<List<TaskEntity>> = dao.observeTasksByBucket(TaskBucket.CLOSED)
    val openTasksFlow: Flow<List<TaskEntity>> = dao.observeTasksByBucket(TaskBucket.OPEN)
    val waitingTasksFlow: Flow<List<TaskEntity>> = dao.observeTasksByBucket(TaskBucket.WAITING)
    val projectsFlow: Flow<List<ProjectEntity>> = dao.observeAllProjects()
    val failContractsFlow: Flow<List<FailContractEntity>> = dao.observeFailContracts()

    fun observeTodayDone(): Flow<List<DoneEntryEntity>> =
        dao.observeDoneByDate(todayProvider().toString())

    fun observePastDone(): Flow<List<DoneEntryEntity>> =
        dao.observePastDoneEntries(todayProvider().toString())

    suspend fun ensureSeededOnFirstLaunch() {
        val settings = settingsStore.getSettingsOnce()
        if (settings.hasSeededDefaults) return

        val hasAnyClosed = dao.countByBucket(TaskBucket.CLOSED) > 0
        val hasAnyOpen = dao.countByBucket(TaskBucket.OPEN) > 0
        if (!hasAnyClosed && !hasAnyOpen) {
            val now = nowMillisProvider()
            val today = todayProvider()

            dao.insertProjects(
                listOf(
                    ProjectEntity(
                        title = "完成季度核心專題",
                        category = ProjectCategory.WORK,
                        status = ProjectStatus.ACTIVE,
                        createdAtMillis = now
                    ),
                    ProjectEntity(
                        title = "陪家人整理老照片",
                        category = ProjectCategory.LIFE,
                        status = ProjectStatus.ACTIVE,
                        createdAtMillis = now
                    ),
                    ProjectEntity(
                        title = "進修一門新技能",
                        category = ProjectCategory.WORK,
                        status = ProjectStatus.DEFERRED,
                        createdAtMillis = now
                    ),
                    ProjectEntity(
                        title = "規劃明年春季旅行",
                        category = ProjectCategory.LIFE,
                        status = ProjectStatus.DEFERRED,
                        createdAtMillis = now
                    )
                )
            )

            dao.insertTasks(
                listOf(
                    TaskEntity(
                        title = "整理今天真正重要的前三件事",
                        bucket = TaskBucket.CLOSED,
                        createdAtMillis = now
                    ),
                    TaskEntity(
                        title = "回覆那封一直拖著的重要訊息",
                        bucket = TaskBucket.CLOSED,
                        createdAtMillis = now
                    ),
                    TaskEntity(
                        title = "把桌面雜物清出一個工作空間",
                        bucket = TaskBucket.OPEN,
                        createdAtMillis = now
                    ),
                    TaskEntity(
                        title = "整理雲端硬碟舊資料夾",
                        bucket = TaskBucket.OPEN,
                        createdAtMillis = now
                    ),
                    TaskEntity(
                        title = "等合作夥伴回覆確認時間",
                        bucket = TaskBucket.WAITING,
                        createdAtMillis = now
                    )
                )
            )

            dao.insertFailContracts(
                listOf(
                    FailContractEntity(
                        title = "廚房保持完美一塵不染",
                        isLetGo = true,
                        cycleWeeks = 4,
                        nextReviewDateIso = today.plusWeeks(4).toString(),
                        note = "這幾週先接受水槽偶爾有杯盤，不因此感到羞愧"
                    ),
                    FailContractEntity(
                        title = "每週去健身房重訓 4 次",
                        isLetGo = true,
                        cycleWeeks = 4,
                        nextReviewDateIso = today.plusWeeks(4).toString(),
                        note = "先改為日常散步維持基本活動，下個週期再重啟"
                    ),
                    FailContractEntity(
                        title = "收件匣維持 0 封未讀",
                        isLetGo = false,
                        cycleWeeks = 2,
                        nextReviewDateIso = today.plusWeeks(2).toString(),
                        note = "保留基本回覆義務"
                    )
                )
            )
        }

        settingsStore.markDefaultsSeeded()
        onExternalSyncRequired()
    }

    suspend fun addTask(rawTitle: String, bucket: TaskBucket): ClosedListResult {
        val title = FinitudeRules.normalizeTitle(rawTitle) ?: return ClosedListResult.InvalidTitle
        val inserted = transactionRunner.runInTransaction {
            if (bucket == TaskBucket.CLOSED) {
                val count = dao.countByBucket(TaskBucket.CLOSED)
                if (!FinitudeRules.canAddToClosedList(count)) {
                    return@runInTransaction false
                }
            }
            dao.insertTask(
                TaskEntity(
                    title = title,
                    bucket = bucket,
                    createdAtMillis = nowMillisProvider()
                )
            )
            true
        }
        return if (inserted) {
            onExternalSyncRequired()
            ClosedListResult.Added
        } else {
            ClosedListResult.LimitReached
        }
    }

    suspend fun moveTaskToBucket(taskId: Long, targetBucket: TaskBucket): ClosedListResult {
        val moved = transactionRunner.runInTransaction {
            val task = dao.getTaskById(taskId) ?: return@runInTransaction false
            if (task.bucket == targetBucket) return@runInTransaction true
            if (targetBucket == TaskBucket.CLOSED) {
                val count = dao.countByBucket(TaskBucket.CLOSED)
                if (!FinitudeRules.canAddToClosedList(count)) {
                    return@runInTransaction false
                }
            }
            dao.updateTaskBucket(taskId, targetBucket)
            true
        }
        return if (moved) {
            onExternalSyncRequired()
            ClosedListResult.Added
        } else {
            ClosedListResult.LimitReached
        }
    }

    suspend fun deleteTask(taskId: Long) {
        dao.deleteTaskById(taskId)
        onExternalSyncRequired()
    }

    suspend fun completeClosedTask(
        taskId: Long,
        source: DoneSource = DoneSource.FROM_CLOSED_LIST
    ): Boolean {
        val completed = transactionRunner.runInTransaction {
            val task = dao.getTaskById(taskId) ?: return@runInTransaction false
            dao.deleteTaskById(taskId)
            dao.insertDoneEntry(
                DoneEntryEntity(
                    title = task.title,
                    dateIso = todayProvider().toString(),
                    completedAtMillis = nowMillisProvider(),
                    source = source
                )
            )
            true
        }
        if (completed) {
            onExternalSyncRequired()
        }
        return completed
    }

    suspend fun addDoneEntry(
        rawTitle: String,
        source: DoneSource = DoneSource.MANUAL
    ): Boolean {
        val title = FinitudeRules.normalizeTitle(rawTitle) ?: return false
        dao.insertDoneEntry(
            DoneEntryEntity(
                title = title,
                dateIso = todayProvider().toString(),
                completedAtMillis = nowMillisProvider(),
                source = source
            )
        )
        onExternalSyncRequired()
        return true
    }

    suspend fun deleteDoneEntry(entryId: Long) {
        dao.deleteDoneEntryById(entryId)
        onExternalSyncRequired()
    }

    suspend fun addProject(
        rawTitle: String,
        category: ProjectCategory,
        activateImmediately: Boolean = false
    ): Boolean {
        val title = FinitudeRules.normalizeTitle(rawTitle) ?: return false
        transactionRunner.runInTransaction {
            val hasActive = dao.getActiveProjectOnce(category) != null
            val status = when {
                activateImmediately -> {
                    dao.deferActiveProjectsInCategory(category)
                    ProjectStatus.ACTIVE
                }
                !hasActive -> ProjectStatus.ACTIVE
                else -> ProjectStatus.DEFERRED
            }
            dao.insertProject(
                ProjectEntity(
                    title = title,
                    category = category,
                    status = status,
                    createdAtMillis = nowMillisProvider()
                )
            )
        }
        onExternalSyncRequired()
        return true
    }

    suspend fun activateProject(projectId: Long) {
        transactionRunner.runInTransaction {
            val target = dao.getProjectById(projectId) ?: return@runInTransaction
            dao.deferActiveProjectsInCategory(target.category)
            dao.updateProjectStatus(projectId, ProjectStatus.ACTIVE, null)
        }
        onExternalSyncRequired()
    }

    suspend fun completeProject(projectId: Long) {
        transactionRunner.runInTransaction {
            val target = dao.getProjectById(projectId) ?: return@runInTransaction
            val now = nowMillisProvider()
            dao.updateProjectStatus(projectId, ProjectStatus.COMPLETED, now)
            dao.insertDoneEntry(
                DoneEntryEntity(
                    title = "完成大計畫：${target.title}",
                    dateIso = todayProvider().toString(),
                    completedAtMillis = now,
                    source = DoneSource.MANUAL
                )
            )
        }
        onExternalSyncRequired()
    }

    suspend fun deferProject(projectId: Long) {
        dao.updateProjectStatus(projectId, ProjectStatus.DEFERRED, null)
        onExternalSyncRequired()
    }

    suspend fun deleteProject(projectId: Long) {
        dao.deleteProjectById(projectId)
        onExternalSyncRequired()
    }

    suspend fun addFailContract(
        rawTitle: String,
        cycleWeeks: Int = 4,
        rawNote: String = ""
    ): Boolean {
        val title = FinitudeRules.normalizeTitle(rawTitle) ?: return false
        val safeWeeks = cycleWeeks.coerceIn(1, 52)
        val reviewDate = todayProvider().plusWeeks(safeWeeks.toLong()).toString()
        dao.insertFailContract(
            FailContractEntity(
                title = title,
                isLetGo = true,
                cycleWeeks = safeWeeks,
                nextReviewDateIso = reviewDate,
                note = rawNote.trim()
            )
        )
        return true
    }

    suspend fun toggleFailContract(contract: FailContractEntity) {
        val nextLetGo = !contract.isLetGo
        val reviewDate = if (nextLetGo) {
            todayProvider().plusWeeks(contract.cycleWeeks.toLong()).toString()
        } else {
            contract.nextReviewDateIso
        }
        dao.updateFailContract(
            contract.copy(
                isLetGo = nextLetGo,
                nextReviewDateIso = reviewDate
            )
        )
    }

    suspend fun rotateFailContractCycle(contract: FailContractEntity, newWeeks: Int) {
        val safeWeeks = newWeeks.coerceIn(1, 52)
        dao.updateFailContract(
            contract.copy(
                cycleWeeks = safeWeeks,
                nextReviewDateIso = todayProvider().plusWeeks(safeWeeks.toLong()).toString()
            )
        )
    }

    suspend fun deleteFailContract(contractId: Long) {
        dao.deleteFailContractById(contractId)
    }

    suspend fun updateWorkBoundary(startMinutes: Int, endMinutes: Int) {
        settingsStore.updateWorkBoundary(startMinutes, endMinutes)
        onExternalSyncRequired()
    }

    suspend fun setGrayscaleMode(enabled: Boolean) {
        settingsStore.setGrayscaleMode(enabled)
        onExternalSyncRequired()
    }

    suspend fun setPersistentNotificationEnabled(enabled: Boolean) {
        settingsStore.setPersistentNotificationEnabled(enabled)
        onExternalSyncRequired()
    }

    suspend fun setBoundaryReminderEnabled(enabled: Boolean) {
        settingsStore.setBoundaryReminderEnabled(enabled)
        onExternalSyncRequired()
    }

    suspend fun loadWidgetSnapshot(): WidgetSnapshot {
        val work = dao.getActiveProjectOnce(ProjectCategory.WORK)
        val closed = dao.getTasksByBucketOnce(TaskBucket.CLOSED)
        val done = dao.getDoneByDateOnce(todayProvider().toString())
        val settings = settingsStore.getSettingsOnce()
        return WidgetSnapshot(
            activeWorkProject = work?.title,
            closedTasks = closed,
            todayDoneEntries = done,
            settings = settings
        )
    }
}
