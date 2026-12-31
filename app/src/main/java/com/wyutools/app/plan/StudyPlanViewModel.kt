package com.wyutools.app.plan

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wyutools.app.auth.AuthViewModel
import com.wyutools.app.core.friendlyAccessMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * 培养方案：从教务「学习计划」拉计划列表，用「适用对象」匹配当前专业，
 * 再按学期整理该计划需要学习的课程。
 *
 * 和成绩页一样缓存原始响应：打开页面先显示上次结果，再在后台刷新。
 */
class StudyPlanViewModel(
    app: Application,
    private val auth: AuthViewModel,
) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _ui = MutableStateFlow(StudyPlanUiState())
    val ui: StateFlow<StudyPlanUiState> = _ui.asStateFlow()

    private var job: Job? = null

    init {
        restoreCache()
    }

    fun onEnter() {
        if (!auth.ui.value.loggedIn) {
            _ui.update { it.copy(loading = false, error = "登录统一身份认证后即可查看培养方案。") }
            return
        }
        val currentAccount = auth.studentCard.value?.account ?: auth.ui.value.profile?.account
        val cachedOwner = prefs.getString(KEY_OWNER, null)
        val ownerChanged = !currentAccount.isNullOrBlank() &&
            !cachedOwner.isNullOrBlank() &&
            currentAccount != cachedOwner
        if (ownerChanged) {
            _ui.value = StudyPlanUiState(loading = true)
        }
        val current = _ui.value.data
        if (current == null) _ui.update { it.copy(loading = true, error = null) }
        val stale = current == null ||
            ownerChanged ||
            System.currentTimeMillis() - current.fetchedAt > CACHE_TTL_MS
        if (stale) refresh() else _ui.update { it.copy(loading = false) }
    }

    fun refresh() {
        if (job?.isActive == true) return
        if (!auth.ui.value.loggedIn) {
            _ui.update { it.copy(loading = false, error = "登录统一身份认证后即可查看培养方案。") }
            return
        }
        val hadData = _ui.value.data != null
        _ui.update { it.copy(loading = !hadData, refreshing = true, error = null) }
        job = viewModelScope.launch {
            try {
                val rawPlans = auth.fetchStudyPlans()
                val plans = withContext(Dispatchers.Default) { PlanParser.parsePlans(rawPlans) }
                if (plans.isEmpty()) {
                    throw IllegalStateException("教务学习计划为空，暂时无法读取培养方案。")
                }
                val card = auth.ensureStudentCard() ?: auth.studentCard.value
                val plan = PlanParser.matchPlan(plans, card?.major, card?.account)
                    ?: throw IllegalStateException(
                        card?.major?.takeIf { it.isNotBlank() }
                            ?.let { "教务学习计划中没有找到与「$it」匹配的培养方案。" }
                            ?: "教务学习计划中没有找到匹配的培养方案。",
                    )
                val rawCourses = fetchAllCourses(plan.code)
                val courses = withContext(Dispatchers.Default) {
                    PlanParser.parsePlanCourses(rawCourses)
                }
                if (courses.isEmpty()) {
                    throw IllegalStateException("「${plan.target ?: plan.typeName ?: "培养方案"}」里没有返回课程。")
                }
                val terms = withContext(Dispatchers.Default) { PlanParser.buildTerms(courses) }
                val data = StudyPlanData(
                    plan = plan,
                    terms = terms,
                    fetchedAt = System.currentTimeMillis(),
                )
                prefs.edit()
                    .putString(KEY_PLANS, rawPlans)
                    .putString(KEY_COURSES, rawCourses)
                    .putString(KEY_PLAN_CODE, plan.code)
                    .putString(KEY_OWNER, card?.account ?: auth.ui.value.profile?.account)
                    .apply()
                _ui.update {
                    it.copy(data = data, loading = false, refreshing = false, error = null)
                }
            } catch (error: Throwable) {
                _ui.update {
                    if (hadData) {
                        it.copy(loading = false, refreshing = false)
                    } else {
                        it.copy(
                            loading = false,
                            refreshing = false,
                            error = friendlyMessage(error),
                        )
                    }
                }
            }
        }
    }

    /** 分页拉完一个计划的全部课程，合并成一个 `{ rows: [...] }` 原始响应。 */
    private suspend fun fetchAllCourses(code: String): String {
        val allRows = JSONArray()
        var total = -1
        var page = 1
        while (page <= MAX_PAGES) {
            val raw = auth.fetchStudyPlanCourses(code, page = page, rows = PAGE_ROWS)
            val json = runCatching { JSONObject(raw.trim()) }.getOrNull()
                ?: throw IllegalStateException("培养方案课程格式异常，请稍后重试。")
            val rows = json.optJSONArray("rows") ?: break
            if (total < 0) total = PlanParser.parseTotal(raw, rows.length())
            for (index in 0 until rows.length()) allRows.put(rows.get(index))
            if (rows.length() == 0 || allRows.length() >= total) break
            page += 1
        }
        return JSONObject().put("rows", allRows).toString()
    }

    private fun restoreCache() {
        val rawPlans = prefs.getString(KEY_PLANS, null) ?: return
        val rawCourses = prefs.getString(KEY_COURSES, null) ?: return
        val code = prefs.getString(KEY_PLAN_CODE, null) ?: return
        runCatching {
            val plans = PlanParser.parsePlans(rawPlans)
            val plan = plans.firstOrNull { it.code == code } ?: return
            val courses = PlanParser.parsePlanCourses(rawCourses)
            if (courses.isEmpty()) return
            _ui.value = StudyPlanUiState(
                data = StudyPlanData(
                    plan = plan,
                    terms = PlanParser.buildTerms(courses),
                    fetchedAt = 0L,
                ),
            )
        }
    }

    private fun friendlyMessage(error: Throwable): String =
        friendlyAccessMessage(error) ?: error.message ?: "加载失败，请稍后重试。"

    companion object {
        private const val PREFS_NAME = "study_plan"
        private const val KEY_PLANS = "plans"
        private const val KEY_COURSES = "courses"
        private const val KEY_PLAN_CODE = "plan_code"
        private const val KEY_OWNER = "owner"
        private const val PAGE_ROWS = 200
        private const val MAX_PAGES = 10
        private const val CACHE_TTL_MS = 6 * 60 * 60 * 1000L
    }
}
