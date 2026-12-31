package com.wyutools.app.learning

/** 一条学分要求统计项（例如「学分要求：通识必修」）。 */
data class LearningRequirement(
    val name: String,
    /** 教务返回的已获得值，保留原始字符串。 */
    val earned: String,
    /** 教务返回的要求学分，保留原始字符串。 */
    val required: String,
    /** 圆环填充比例 0..100，按 已获得 / 要求 计算。 */
    val percent: Float,
    /** 圆环中间显示的百分比文案。 */
    val percentLabel: String,
)

/** 移动端学习情况里的一份计划（专业 + 计划类型）。 */
data class LearningBlock(
    val statTime: String?,
    val major: String,
    val planType: String?,
    val requirements: List<LearningRequirement>,
)

data class LearningData(
    val blocks: List<LearningBlock>,
    val fetchedAt: Long = 0L,
) {
    /** 统计时间只在第一项上方显示，与移动端一致。 */
    val statTime: String?
        get() = blocks.firstOrNull()?.statTime?.takeIf { it.isNotBlank() }

    val isEmpty: Boolean
        get() = blocks.isEmpty()
}

data class LearningUiState(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val recalculating: Boolean = false,
    val data: LearningData? = null,
    val error: String? = null,
)
