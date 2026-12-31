package com.wyutools.app.plan

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** 学习计划 / 培养方案接口的解析；字段以教务 `xsjxjh` 模块为准。 */
internal object PlanParser {
    private const val UNASSIGNED_TERM = "未安排学期"

    fun parsePlans(raw: String): List<StudyPlan> {
        val rows = rowsOf(raw)
        val plans = ArrayList<StudyPlan>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val code = row.text("jxjhdm") ?: continue
            plans += StudyPlan(
                code = code,
                number = row.text("jxjhbh"),
                grade = row.text("nd"),
                typeCode = row.text("jhlxdm"),
                typeName = row.text("jhlxmc"),
                target = row.text("sydx"),
                majorNames = row.text("syzymc", "zymc", "zym"),
                direction = row.text("jhfxmc"),
                remark = row.text("bz"),
            )
        }
        return plans
    }

    /** 一页 `xsjxjhkcDatas` 的 total，缺省时按行数算。 */
    fun parseTotal(raw: String, rows: Int): Int {
        val json = runCatching { JSONObject(raw.trim()) }.getOrNull() ?: return rows
        return json.optInt("total", rows)
    }

    fun parsePlanCourses(raw: String): List<PlanCourse> {
        val rows = rowsOf(raw)
        val courses = ArrayList<PlanCourse>(rows.length())
        for (i in 0 until rows.length()) {
            val row = rows.optJSONObject(i) ?: continue
            val name = row.text("kcmc", "jkcmc") ?: continue
            val termCode = row.text("xnxqdm1", "xnxqdm")
            val termLabel = row.text("kkxqmc1", "jxnxqmc", "kkxqmc")
            val termName = termCode?.let(::termDisplayName) ?: termLabel ?: UNASSIGNED_TERM
            courses += PlanCourse(
                code = row.text("kcdm", "kcbh", "jkcdm", "jkcbh"),
                name = name,
                credit = row.text("xf", "jxf")?.toDoubleOrNull(),
                termCode = termCode,
                termLabel = termLabel,
                termName = termName,
                category = row.text("kcdlmc", "kcflmc", "jkcdlmc", "jkcflmc"),
                studyMode = row.text("xdfsmc", "jxdfsmc"),
                assessment = row.text("khfsmc", "cjfsmc", "jxfsmc"),
            )
        }
        return courses
    }

    /** 按开课学期分组；有学期代码的按代码升序，未安排学期的放最后。 */
    fun buildTerms(courses: List<PlanCourse>): List<PlanTerm> {
        if (courses.isEmpty()) return emptyList()
        val buckets = LinkedHashMap<String, MutableList<PlanCourse>>()
        for (course in courses) {
            val key = course.termCode ?: course.termLabel ?: UNASSIGNED_TERM
            buckets.getOrPut(key) { mutableListOf() }.add(course)
        }
        return buckets.entries
            .sortedBy { (key, list) ->
                val code = list.first().termCode
                if (code != null) code else "\uFFFF$key"
            }
            .map { (key, list) ->
                PlanTerm(
                    code = key,
                    name = list.first().termName,
                    courses = list,
                )
            }
    }

    /**
     * 按「适用对象」匹配当前专业的那一个培养方案。
     *
     * 只先在培养方案里找（排除公选课计划等其他计划）；适用对象命中专业名时
     * 优先选年级也对得上的。适用对象没写专业时，退回到唯一符合年级的培养方案；
     * 整个列表只有一个培养方案时直接用它，多个无法确定时返回 null。
     */
    fun matchPlan(
        plans: List<StudyPlan>,
        major: String?,
        account: String?,
    ): StudyPlan? {
        if (plans.isEmpty()) return null
        val trainingPlans = plans.filter { it.isTrainingPlan }
        val candidates = trainingPlans.ifEmpty { plans }
        val year = enrollmentYear(account)

        fun gradeMatches(plan: StudyPlan): Boolean {
            if (year == null) return false
            val grade = plan.grade?.trim().orEmpty()
            return grade == year || grade.contains(year)
        }

        val majorKeys = majorMatchKeys(major)
        if (majorKeys.isNotEmpty()) {
            val hits = candidates.filter { plan ->
                val target = normalizeText(
                    listOfNotNull(plan.target, plan.majorNames).joinToString(" "),
                )
                majorKeys.any { target.contains(it) }
            }
            if (hits.isNotEmpty()) {
                return hits.sortedWith(
                    compareByDescending<StudyPlan> { it.isTrainingPlan }
                        .thenByDescending { gradeMatches(it) },
                ).first()
            }
        }

        val gradeHits = candidates.filter(::gradeMatches)
        if (gradeHits.size == 1) return gradeHits.first()
        if (candidates.size == 1) return candidates.first()
        return null
    }

    private val StudyPlan.isTrainingPlan: Boolean
        get() = typeCode == "01" || typeName?.contains("培养方案") == true

    private fun majorMatchKeys(major: String?): List<String> {
        val normalized = normalizeText(major.orEmpty())
        if (normalized.isEmpty()) return emptyList()
        val keys = linkedSetOf(normalized)
        // 专业名可能带方向括号，例如「计算机科学与技术（软件工程）」。
        val base = normalized.replace(Regex("[（(][^（()）]*[）)]"), "")
        if (base.length >= 2) keys += base
        return keys.toList()
    }

    private fun normalizeText(raw: String): String =
        raw.filterNot { it.isWhitespace() }.lowercase(Locale.ROOT)

    /** 学号第 3、4 位是入学年份（与成绩页推导入学学期口径一致）。 */
    private fun enrollmentYear(account: String?): String? {
        val digits = account.orEmpty().filter { it.isDigit() }
        if (digits.length < 4) return null
        val year = digits.substring(2, 4).toIntOrNull() ?: return null
        return (2000 + year).toString()
    }

    /** 教务学期码 "202401" -> "2024-2025-1"；不是这个格式就原样返回。 */
    private fun termDisplayName(code: String): String {
        if (code.length != 6) return code
        val year = code.take(4).toIntOrNull() ?: return code
        return when (code.drop(4)) {
            "01" -> "$year-${year + 1}-1"
            "02" -> "$year-${year + 1}-2"
            else -> code
        }
    }

    private fun rowsOf(raw: String): JSONArray {
        val body = raw.trim()
        if (body.startsWith("[")) {
            return runCatching { JSONArray(body) }.getOrDefault(JSONArray())
        }
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return JSONArray()
        return json.optJSONArray("rows")
            ?: json.optJSONArray("data")
            ?: JSONArray()
    }

    private fun JSONObject.text(vararg names: String): String? {
        for (name in names) {
            val value = optString(name).trim()
            if (value.isEmpty()) continue
            if (value.equals("null", ignoreCase = true)) continue
            if (value.equals("undefined", ignoreCase = true)) continue
            return value
        }
        return null
    }
}
