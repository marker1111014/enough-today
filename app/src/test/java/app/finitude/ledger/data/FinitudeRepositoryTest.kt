package app.finitude.ledger.data

import app.finitude.ledger.data.local.DoneEntryEntity
import app.finitude.ledger.data.local.DoneSource
import app.finitude.ledger.data.local.FailContractEntity
import app.finitude.ledger.data.local.FinitudeDao
import app.finitude.ledger.data.local.ProjectCategory
import app.finitude.ledger.data.local.ProjectEntity
import app.finitude.ledger.data.local.ProjectStatus
import app.finitude.ledger.data.local.TaskBucket
import app.finitude.ledger.data.local.TaskEntity
import app.finitude.ledger.data.preferences.SettingsStore
import app.finitude.ledger.data.preferences.UserSettings
import app.finitude.ledger.data.repository.ClosedListResult
import app.finitude.ledger.data.repository.FinitudeRepository
import app.finitude.ledger.data.repository.TransactionRunner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FinitudeRepositoryTest {

    private var currentDate: LocalDate = LocalDate.of(2026, 11, 29)
    private var fakeMillis: Long = 1_700_000_000_000L

    private fun createRepo(): FinitudeRepository {
        val dao = FakeFinitudeDao()
        val settings = FakeSettingsStore()
        val txRunner = object : TransactionRunner {
            override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
        }
        return FinitudeRepository(
            dao = dao,
            settingsStore = settings,
            transactionRunner = txRunner,
            todayProvider = { currentDate },
            nowMillisProvider = { fakeMillis++ }
        )
    }

    @Test
    fun `closed list enforces strict 10 item cap on add and move`() = runTest {
        val repo = createRepo()

        repeat(10) { idx ->
            val res = repo.addTask("限制項目 ${idx + 1}", TaskBucket.CLOSED)
            assertEquals(ClosedListResult.Added, res)
        }

        // 11th item directly into CLOSED is rejected
        val eleventh = repo.addTask("第 11 項", TaskBucket.CLOSED)
        assertEquals(ClosedListResult.LimitReached, eleventh)
        assertEquals(10, repo.closedTasksFlow.first().size)

        // Adding to OPEN succeeds without cap
        assertEquals(ClosedListResult.Added, repo.addTask("開放想法", TaskBucket.OPEN))
        val openTask = repo.openTasksFlow.first().single()

        // Moving OPEN -> CLOSED fails while CLOSED == 10
        assertEquals(ClosedListResult.LimitReached, repo.moveTaskToBucket(openTask.id, TaskBucket.CLOSED))

        // Completing one CLOSED task frees a slot and moves item to Done List
        val firstClosed = repo.closedTasksFlow.first().first()
        assertTrue(repo.completeClosedTask(firstClosed.id, DoneSource.FROM_CLOSED_LIST))
        assertEquals(9, repo.closedTasksFlow.first().size)
        assertEquals(1, repo.observeTodayDone().first().size)

        // Now moving OPEN -> CLOSED succeeds
        assertEquals(ClosedListResult.Added, repo.moveTaskToBucket(openTask.id, TaskBucket.CLOSED))
        assertEquals(10, repo.closedTasksFlow.first().size)
        assertEquals(0, repo.openTasksFlow.first().size)
    }

    @Test
    fun `serializing projects keeps strictly one active per category`() = runTest {
        val repo = createRepo()

        repo.addProject("工作計畫 A", ProjectCategory.WORK)
        repo.addProject("生活計畫 X", ProjectCategory.LIFE)
        repo.addProject("工作計畫 B", ProjectCategory.WORK, activateImmediately = false)

        var projects = repo.projectsFlow.first()
        val workA = projects.first { it.title == "工作計畫 A" }
        val workB = projects.first { it.title == "工作計畫 B" }
        val lifeX = projects.first { it.title == "生活計畫 X" }

        assertEquals(ProjectStatus.ACTIVE, workA.status)
        assertEquals(ProjectStatus.DEFERRED, workB.status)
        assertEquals(ProjectStatus.ACTIVE, lifeX.status)

        // Activating workB defers workA while leaving lifeX untouched
        repo.activateProject(workB.id)
        projects = repo.projectsFlow.first()
        assertEquals(ProjectStatus.DEFERRED, projects.first { it.id == workA.id }.status)
        assertEquals(ProjectStatus.ACTIVE, projects.first { it.id == workB.id }.status)
        assertEquals(ProjectStatus.ACTIVE, projects.first { it.id == lifeX.id }.status)

        // Completing workB records an accomplishment in Today Done List
        repo.completeProject(workB.id)
        val todayDone = repo.observeTodayDone().first()
        assertTrue(todayDone.any { it.title == "完成大計畫：工作計畫 B" })
    }

    @Test
    fun `done list starts empty on a new calendar day without overdue guilt`() = runTest {
        val repo = createRepo()

        repo.addDoneEntry("泡一杯咖啡", DoneSource.MANUAL)
        assertEquals(1, repo.observeTodayDone().first().size)

        // Advance to next morning
        currentDate = currentDate.plusDays(1)
        assertEquals(0, repo.observeTodayDone().first().size)
        assertEquals(1, repo.observePastDone().first().size)
    }

    @Test
    fun `fail contract toggle and cycle rotation update state cleanly`() = runTest {
        val repo = createRepo()

        assertTrue(repo.addFailContract("整理廚房", cycleWeeks = 4, rawNote = "暫時放生"))
        val created = repo.failContractsFlow.first().single()
        assertTrue(created.isLetGo)
        assertEquals("2026-12-27", created.nextReviewDateIso)

        repo.toggleFailContract(created)
        val toggled = repo.failContractsFlow.first().single()
        assertFalse(toggled.isLetGo)

        repo.rotateFailContractCycle(toggled, newWeeks = 8)
        val rotated = repo.failContractsFlow.first().single()
        assertEquals(8, rotated.cycleWeeks)
        assertEquals("2027-01-24", rotated.nextReviewDateIso)
    }

    @Test
    fun `first launch seeding runs once and respects empty initial done list`() = runTest {
        val repo = createRepo()
        repo.ensureSeededOnFirstLaunch()
        val initialClosed = repo.closedTasksFlow.first().size
        assertTrue(initialClosed in 1..10)
        assertEquals(0, repo.observeTodayDone().first().size)

        // Calling again does not duplicate seeded rows
        repo.ensureSeededOnFirstLaunch()
        assertEquals(initialClosed, repo.closedTasksFlow.first().size)
    }
}

private class FakeSettingsStore : SettingsStore {
    private val state = MutableStateFlow(UserSettings())
    override val settingsFlow: Flow<UserSettings> = state
    override suspend fun getSettingsOnce(): UserSettings = state.value
    override suspend fun updateWorkBoundary(startMinutes: Int, endMinutes: Int) {
        state.value = state.value.copy(workStartMinutes = startMinutes, workEndMinutes = endMinutes)
    }
    override suspend fun setGrayscaleMode(enabled: Boolean) {
        state.value = state.value.copy(grayscaleMode = enabled)
    }
    override suspend fun setPersistentNotificationEnabled(enabled: Boolean) {
        state.value = state.value.copy(persistentNotificationEnabled = enabled)
    }
    override suspend fun setBoundaryReminderEnabled(enabled: Boolean) {
        state.value = state.value.copy(boundaryReminderEnabled = enabled)
    }
    override suspend fun markDefaultsSeeded() {
        state.value = state.value.copy(hasSeededDefaults = true)
    }
}

private class FakeFinitudeDao : FinitudeDao {
    private var nextId = 1L
    private val tasks = MutableStateFlow<List<TaskEntity>>(emptyList())
    private val projects = MutableStateFlow<List<ProjectEntity>>(emptyList())
    private val doneEntries = MutableStateFlow<List<DoneEntryEntity>>(emptyList())
    private val failContracts = MutableStateFlow<List<FailContractEntity>>(emptyList())

    override fun observeTasksByBucket(bucket: TaskBucket): Flow<List<TaskEntity>> =
        tasks.map { list -> list.filter { it.bucket == bucket } }

    override suspend fun getTasksByBucketOnce(bucket: TaskBucket): List<TaskEntity> =
        tasks.value.filter { it.bucket == bucket }

    override suspend fun countByBucket(bucket: TaskBucket): Int =
        tasks.value.count { it.bucket == bucket }

    override suspend fun getTaskById(taskId: Long): TaskEntity? =
        tasks.value.firstOrNull { it.id == taskId }

    override suspend fun insertTask(task: TaskEntity): Long {
        val id = nextId++
        tasks.value = tasks.value + task.copy(id = id)
        return id
    }

    override suspend fun insertTasks(tasks: List<TaskEntity>) {
        tasks.forEach { insertTask(it) }
    }

    override suspend fun updateTaskBucket(taskId: Long, newBucket: TaskBucket) {
        tasks.value = tasks.value.map { if (it.id == taskId) it.copy(bucket = newBucket) else it }
    }

    override suspend fun deleteTaskById(taskId: Long) {
        tasks.value = tasks.value.filterNot { it.id == taskId }
    }

    override fun observeAllProjects(): Flow<List<ProjectEntity>> = projects

    override suspend fun getActiveProjectOnce(category: ProjectCategory): ProjectEntity? =
        projects.value.firstOrNull { it.category == category && it.status == ProjectStatus.ACTIVE }

    override suspend fun getProjectById(projectId: Long): ProjectEntity? =
        projects.value.firstOrNull { it.id == projectId }

    override suspend fun insertProject(project: ProjectEntity): Long {
        val id = nextId++
        projects.value = projects.value + project.copy(id = id)
        return id
    }

    override suspend fun insertProjects(projects: List<ProjectEntity>) {
        projects.forEach { insertProject(it) }
    }

    override suspend fun updateProjectStatus(
        projectId: Long,
        newStatus: ProjectStatus,
        completedAt: Long?
    ) {
        projects.value = projects.value.map {
            if (it.id == projectId) it.copy(status = newStatus, completedAtMillis = completedAt) else it
        }
    }

    override suspend fun deferActiveProjectsInCategory(category: ProjectCategory) {
        projects.value = projects.value.map {
            if (it.category == category && it.status == ProjectStatus.ACTIVE) {
                it.copy(status = ProjectStatus.DEFERRED)
            } else {
                it
            }
        }
    }

    override suspend fun deleteProjectById(projectId: Long) {
        projects.value = projects.value.filterNot { it.id == projectId }
    }

    override fun observeDoneByDate(dateIso: String): Flow<List<DoneEntryEntity>> =
        doneEntries.map { list -> list.filter { it.dateIso == dateIso } }

    override suspend fun getDoneByDateOnce(dateIso: String): List<DoneEntryEntity> =
        doneEntries.value.filter { it.dateIso == dateIso }

    override fun observePastDoneEntries(todayIso: String): Flow<List<DoneEntryEntity>> =
        doneEntries.map { list -> list.filter { it.dateIso != todayIso } }

    override suspend fun insertDoneEntry(entry: DoneEntryEntity): Long {
        val id = nextId++
        doneEntries.value = listOf(entry.copy(id = id)) + doneEntries.value
        return id
    }

    override suspend fun deleteDoneEntryById(entryId: Long) {
        doneEntries.value = doneEntries.value.filterNot { it.id == entryId }
    }

    override fun observeFailContracts(): Flow<List<FailContractEntity>> = failContracts

    override suspend fun insertFailContract(contract: FailContractEntity): Long {
        val id = nextId++
        failContracts.value = failContracts.value + contract.copy(id = id)
        return id
    }

    override suspend fun insertFailContracts(contracts: List<FailContractEntity>) {
        contracts.forEach { insertFailContract(it) }
    }

    override suspend fun updateFailContract(contract: FailContractEntity) {
        failContracts.value = failContracts.value.map { if (it.id == contract.id) contract else it }
    }

    override suspend fun deleteFailContractById(contractId: Long) {
        failContracts.value = failContracts.value.filterNot { it.id == contractId }
    }
}
