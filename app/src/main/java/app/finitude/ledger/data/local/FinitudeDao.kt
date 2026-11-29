package app.finitude.ledger.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FinitudeDao {
    // Tasks
    @Query("SELECT * FROM tasks WHERE bucket = :bucket ORDER BY sortOrder ASC, id ASC")
    fun observeTasksByBucket(bucket: TaskBucket): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE bucket = :bucket ORDER BY sortOrder ASC, id ASC")
    suspend fun getTasksByBucketOnce(bucket: TaskBucket): List<TaskEntity>

    @Query("SELECT COUNT(*) FROM tasks WHERE bucket = :bucket")
    suspend fun countByBucket(bucket: TaskBucket): Int

    @Query("SELECT * FROM tasks WHERE id = :taskId LIMIT 1")
    suspend fun getTaskById(taskId: Long): TaskEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TaskEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<TaskEntity>)

    @Query("UPDATE tasks SET bucket = :newBucket WHERE id = :taskId")
    suspend fun updateTaskBucket(taskId: Long, newBucket: TaskBucket)

    @Query("DELETE FROM tasks WHERE id = :taskId")
    suspend fun deleteTaskById(taskId: Long)

    // Projects
    @Query("SELECT * FROM projects ORDER BY id ASC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE category = :category AND status = 'ACTIVE' LIMIT 1")
    suspend fun getActiveProjectOnce(category: ProjectCategory): ProjectEntity?

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getProjectById(projectId: Long): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProjects(projects: List<ProjectEntity>)

    @Query("UPDATE projects SET status = :newStatus, completedAtMillis = :completedAt WHERE id = :projectId")
    suspend fun updateProjectStatus(projectId: Long, newStatus: ProjectStatus, completedAt: Long?)

    @Query("UPDATE projects SET status = 'DEFERRED' WHERE category = :category AND status = 'ACTIVE'")
    suspend fun deferActiveProjectsInCategory(category: ProjectCategory)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: Long)

    // Done Entries
    @Query("SELECT * FROM done_entries WHERE dateIso = :dateIso ORDER BY completedAtMillis DESC, id DESC")
    fun observeDoneByDate(dateIso: String): Flow<List<DoneEntryEntity>>

    @Query("SELECT * FROM done_entries WHERE dateIso = :dateIso ORDER BY completedAtMillis DESC, id DESC")
    suspend fun getDoneByDateOnce(dateIso: String): List<DoneEntryEntity>

    @Query("SELECT * FROM done_entries WHERE dateIso != :todayIso ORDER BY dateIso DESC, completedAtMillis DESC LIMIT 60")
    fun observePastDoneEntries(todayIso: String): Flow<List<DoneEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDoneEntry(entry: DoneEntryEntity): Long

    @Query("DELETE FROM done_entries WHERE id = :entryId")
    suspend fun deleteDoneEntryById(entryId: Long)

    // Fail Contracts
    @Query("SELECT * FROM fail_contracts ORDER BY isLetGo DESC, id ASC")
    fun observeFailContracts(): Flow<List<FailContractEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFailContract(contract: FailContractEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFailContracts(contracts: List<FailContractEntity>)

    @Update
    suspend fun updateFailContract(contract: FailContractEntity)

    @Query("DELETE FROM fail_contracts WHERE id = :contractId")
    suspend fun deleteFailContractById(contractId: Long)
}
