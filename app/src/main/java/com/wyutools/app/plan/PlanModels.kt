package com.wyutools.app.plan

/**
 * 教务「信息查询 → 学习计划」里的一条计划。
 * 字段对应 `xsjxjh/xsjxjhDatas` 的行：`sydx` 就是页面上的「适用对象」。
 */
data class StudyPlan(
    val code: String,
    val number: String? = null,
    /** 年级，例如 "2023"。 */
    val grade: String? = null,
    /** 计划类型代码；"01" 为主计划（培养方案）。 */
    val typeCode: String? = null,
    /** 计划类型名称，例如「培养方案」「公选课计划」。 */
    val typeName: String? = null,
    /** 适用对象文本，例如「2023级软件工程专业」。 */
    val target: String? = null,
    /** 适用专业名称；部分接口行会带这个字段。 */
    val majorNames: String? = null,
    /** 计划方向，例如专业方向。 */
    val direction: String? = null,
    val remark: String? = null,
)

data class PlanCourse(
    val code: String? = null,
    val name: String,
    val credit: Double? = null,
    /** 开课学期代码，例如 "202401"；没有排学期时为空。 */
    val termCode: String? = null,
    /** 开课学期原始名称，代码缺失时用来分组。 */
    val termLabel: String? = null,
    /** 展示用学期名。 */
    val termName: String,
    /** 课程大类，例如「专业基础课」。 */
    val category: String? = null,
    /** 修读方式：必修 / 选修 … */
    val studyMode: String? = null,
    /** 考核方式：考试 / 考查 / 百分制 … */
    val assessment: String? = null,
)

data class PlanTerm(
    val code: String,
    val name: String,
    val courses: List<PlanCourse>,
) {
    val totalCredit: Double get() = courses.sumOf { it.credit ?: 0.0 }
}

data class StudyPlanData(
    val plan: StudyPlan,
    val terms: List<PlanTerm>,
    val fetchedAt: Long = 0L,
) {
    val allCourses: List<PlanCourse> get() = terms.flatMap { it.courses }
    val totalCredit: Double get() = allCourses.sumOf { it.credit ?: 0.0 }
}

data class StudyPlanUiState(
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val data: StudyPlanData? = null,
    val error: String? = null,
)
