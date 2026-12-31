package com.wyutools.app.learning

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

/**
 * 学习情况：从教务移动端 `/appapi/Studentxxqk/xxqkdatas` 拉取各培养计划的
 * 学分要求与已获得进度，并保存原始响应供下次打开秒出。
 */
class LearningViewModel(
    app: Application,
    private val auth: AuthViewModel,
) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _ui = MutableStateFlow(LearningUiState())
    val ui: StateFlow<LearningUiState> = _ui.asStateFlow()

    private var job: Job? = null

    init {
        restoreCache()
    }

    fun onEnter() {
        if (!auth.ui.value.loggedIn) {
            _ui.update {
                it.copy(loading = false, error = "登录统一身份认证后即可查看学习情况。")
            }
            return
        }
        val currentAccount = auth.studentCard.value?.account ?: auth.ui.value.profile?.account
        val cachedOwner = prefs.getString(KEY_OWNER, null)
        val ownerChanged = !currentAccount.isNullOrBlank() &&
            !cachedOwner.isNullOrBlank() &&
            currentAccount != cachedOwner
        if (ownerChanged) {
            _ui.value = LearningUiState(loading = true)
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
            _ui.update {
                it.copy(loading = false, error = "登录统一身份认证后即可查看学习情况。")
            }
            return
        }
        val hadData = _ui.value.data != null
        _ui.update { it.copy(loading = !hadData, refreshing = true, error = null) }
        job = viewModelScope.launch {
            try {
                val raw = auth.fetchLearningStatus()
                val data = parseAndStore(raw)
                _ui.update {
                    it.copy(data = data, loading = false, refreshing = false, error = null)
                }
            } catch (error: Throwable) {
                _ui.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        error = friendlyMessage(error),
                    )
                }
            }
        }
    }

    /** 请求教务重新计算后重新拉取列表，对应移动端的「重新计算」按钮。 */
    fun recalculate() {
        if (job?.isActive == true) return
        if (!auth.ui.value.loggedIn) {
            _ui.update {
                it.copy(error = "登录统一身份认证后即可重新计算学习情况。")
            }
            return
        }
        _ui.update { it.copy(recalculating = true, error = null) }
        job = viewModelScope.launch {
            try {
                auth.recalculateLearningStatus()
                val raw = auth.fetchLearningStatus()
                val data = parseAndStore(raw)
                _ui.update {
                    it.copy(
                        data = data,
                        loading = false,
                        refreshing = false,
                        recalculating = false,
                        error = null,
                    )
                }
            } catch (error: Throwable) {
                _ui.update {
                    it.copy(recalculating = false, error = friendlyMessage(error))
                }
            }
        }
    }

    private suspend fun parseAndStore(raw: String): LearningData {
        val parsed = withContext(Dispatchers.Default) { LearningParser.parse(raw) }
        val data = parsed.copy(fetchedAt = System.currentTimeMillis())
        prefs.edit()
            .putString(KEY_RAW, raw)
            .putString(
                KEY_OWNER,
                auth.studentCard.value?.account ?: auth.ui.value.profile?.account,
            )
            .apply()
        return data
    }

    private fun restoreCache() {
        val raw = prefs.getString(KEY_RAW, null) ?: return
        runCatching {
            val data = LearningParser.parse(raw)
            _ui.value = LearningUiState(data = data.copy(fetchedAt = 0L))
        }
    }

    private fun friendlyMessage(error: Throwable): String =
        friendlyAccessMessage(error) ?: error.message ?: "加载失败，请稍后重试。"

    companion object {
        private const val PREFS_NAME = "learning_status"
        private const val KEY_RAW = "xxqklist"
        private const val KEY_OWNER = "owner"
        private const val CACHE_TTL_MS = 6 * 60 * 60 * 1000L
    }
}
