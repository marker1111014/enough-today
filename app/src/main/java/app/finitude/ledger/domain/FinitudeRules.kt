package app.finitude.ledger.domain

object FinitudeRules {
    /**
     * 《人生四千個禮拜》附錄工具一：
     * 「限制清單上只能放數量固定的待辦事項，最多十項。」
     */
    const val MAX_CLOSED_LIST_SIZE = 10

    /**
     * 《人生四千個禮拜》附錄工具二：
     * 「一次專心做一個大計畫就好（或者最多同時一個工作計畫、一個非工作計畫）。」
     */
    const val MAX_ACTIVE_WORK_PROJECTS = 1
    const val MAX_ACTIVE_LIFE_PROJECTS = 1

    val MICRO_WIN_PRESETS = listOf(
        "刷牙洗臉",
        "泡一杯咖啡",
        "散步 10 分鐘",
        "喝完一杯水",
        "準時收工"
    )

    fun canAddToClosedList(currentClosedCount: Int): Boolean {
        return currentClosedCount in 0 until MAX_CLOSED_LIST_SIZE
    }

    fun normalizeTitle(raw: String): String? {
        val trimmed = raw.trim()
        return trimmed.takeIf { it.isNotEmpty() }
    }
}
