package app.finitude.ledger.domain

import java.time.Duration
import java.time.LocalTime
import java.util.Locale

enum class BoundaryPhase {
    BEFORE_START,
    WITHIN_BOUNDARY,
    AFTER_END
}

data class BoundarySnapshot(
    val phase: BoundaryPhase,
    val progressFraction: Float,
    val startLabel: String,
    val endLabel: String,
    val statusText: String
)

object TimeBoundaryCalculator {

    fun formatMinutes(totalMinutes: Int): String {
        val clamped = totalMinutes.coerceIn(0, 23 * 60 + 59)
        val hours = clamped / 60
        val mins = clamped % 60
        return String.format(Locale.US, "%02d:%02d", hours, mins)
    }

    fun calculate(
        startMinutes: Int,
        endMinutes: Int,
        now: LocalTime
    ): BoundarySnapshot {
        val start = LocalTime.of((startMinutes.coerceIn(0, 1439)) / 60, (startMinutes.coerceIn(0, 1439)) % 60)
        val safeEndMin = if (endMinutes <= startMinutes) {
            (startMinutes + 60).coerceAtMost(23 * 60 + 59)
        } else {
            endMinutes.coerceIn(1, 23 * 60 + 59)
        }
        val end = LocalTime.of(safeEndMin / 60, safeEndMin % 60)

        val startLabel = formatMinutes(startMinutes)
        val endLabel = formatMinutes(safeEndMin)

        val totalSeconds = Duration.between(start, end).seconds.coerceAtLeast(1L)

        return when {
            now.isBefore(start) -> {
                val minsUntil = Duration.between(now, start).toMinutes().coerceAtLeast(1L)
                BoundarySnapshot(
                    phase = BoundaryPhase.BEFORE_START,
                    progressFraction = 0f,
                    startLabel = startLabel,
                    endLabel = endLabel,
                    statusText = "距離開工界線還有 $minsUntil 分鐘"
                )
            }
            !now.isAfter(end) -> {
                val elapsed = Duration.between(start, now).seconds.coerceIn(0L, totalSeconds)
                val minsLeft = Duration.between(now, end).toMinutes().coerceAtLeast(0L)
                BoundarySnapshot(
                    phase = BoundaryPhase.WITHIN_BOUNDARY,
                    progressFraction = (elapsed.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f),
                    startLabel = startLabel,
                    endLabel = endLabel,
                    statusText = "工作界線內 · 距離收工還剩 ${formatDurationMinutes(minsLeft)}"
                )
            }
            else -> {
                BoundarySnapshot(
                    phase = BoundaryPhase.AFTER_END,
                    progressFraction = 1f,
                    startLabel = startLabel,
                    endLabel = endLabel,
                    statusText = "今日工作界線已結束 · 剩下的交給明天"
                )
            }
        }
    }

    fun millisUntilEnd(endMinutes: Int, now: LocalTime): Long? {
        val safeEndMin = endMinutes.coerceIn(0, 23 * 60 + 59)
        val end = LocalTime.of(safeEndMin / 60, safeEndMin % 60)
        if (!now.isBefore(end)) return null
        return Duration.between(now, end).toMillis()
    }

    private fun formatDurationMinutes(minutes: Long): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h} 小時 ${m} 分"
            h > 0 -> "${h} 小時"
            else -> "${m} 分鐘"
        }
    }
}
