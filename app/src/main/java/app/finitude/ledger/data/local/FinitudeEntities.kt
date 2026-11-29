package app.finitude.ledger.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

enum class TaskBucket {
    CLOSED,   // 限制清單（最多 10 項）
    OPEN,     // 開放清單（全部雜項，平時收合）
    WAITING   // 觀察清單（等待他人進度）
}

enum class ProjectCategory {
    WORK,     // 工作大計畫（同時間最多 1 項）
    LIFE      // 非工作／生活大計畫（同時間最多 1 項）
}

enum class ProjectStatus {
    ACTIVE,
    DEFERRED, // 刻意拖延庫
    COMPLETED
}

enum class DoneSource {
    MANUAL,
    FROM_CLOSED_LIST,
    NOTIFICATION,
    WIDGET
}

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val bucket: TaskBucket,
    val sortOrder: Int = 0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val category: ProjectCategory,
    val status: ProjectStatus,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val completedAtMillis: Long? = null
)

@Entity(tableName = "done_entries")
data class DoneEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val dateIso: String,
    val completedAtMillis: Long = System.currentTimeMillis(),
    val source: DoneSource = DoneSource.MANUAL
)

@Entity(tableName = "fail_contracts")
data class FailContractEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val isLetGo: Boolean = true,
    val cycleWeeks: Int = 4,
    val nextReviewDateIso: String,
    val note: String = ""
)

class FinitudeConverters {
    @TypeConverter fun toTaskBucket(value: String): TaskBucket = TaskBucket.valueOf(value)
    @TypeConverter fun fromTaskBucket(value: TaskBucket): String = value.name

    @TypeConverter fun toProjectCategory(value: String): ProjectCategory = ProjectCategory.valueOf(value)
    @TypeConverter fun fromProjectCategory(value: ProjectCategory): String = value.name

    @TypeConverter fun toProjectStatus(value: String): ProjectStatus = ProjectStatus.valueOf(value)
    @TypeConverter fun fromProjectStatus(value: ProjectStatus): String = value.name

    @TypeConverter fun toDoneSource(value: String): DoneSource = DoneSource.valueOf(value)
    @TypeConverter fun fromDoneSource(value: DoneSource): String = value.name
}
