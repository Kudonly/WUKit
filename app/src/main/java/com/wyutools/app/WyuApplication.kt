package com.wyutools.app

import android.app.Application
import com.wyutools.app.academics.AcademicsViewModel
import com.wyutools.app.auth.AuthViewModel
import com.wyutools.app.campus.CampusNetGate
import com.wyutools.app.campus.CampusViewModel
import com.wyutools.app.elec.ElecViewModel
import com.wyutools.app.exam.ExamViewModel
import com.wyutools.app.gym.GymViewModel
import com.wyutools.app.lxt.LxtViewModel
import com.wyutools.app.learning.LearningViewModel
import com.wyutools.app.plan.StudyPlanViewModel
import com.wyutools.app.schedule.ScheduleViewModel
import com.wyutools.app.ui.WyuAppearance
import com.wyutools.app.ui.WyuToolLayoutStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class WyuApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        // Decode the custom wallpaper before the first activity composes, so the
        // saved background is already there instead of popping in after launch.
        WyuAppearance.ensureLoaded(this)
        // The home layout decides which tools are cards and which are icons, so
        // it has to be known before the first frame paints.
        WyuToolLayoutStore.ensureLoaded(this)
        appScope.launch { WyuAppearance.loadCustomWallpaper(this@WyuApplication) }
        // 从校园 WLAN 切到流量时自动解除进程级网络绑定，避免全 app 请求走失效接口。
        CampusNetGate.startWatching(this)
    }

    val authViewModel: AuthViewModel by lazy { AuthViewModel(this) }
    val campusViewModel: CampusViewModel by lazy { CampusViewModel(this) }
    val lxtViewModel: LxtViewModel by lazy { LxtViewModel(this) }
    val elecViewModel: ElecViewModel by lazy { ElecViewModel(this) }
    val gymViewModel: GymViewModel by lazy { GymViewModel(this) }
    val scheduleViewModel: ScheduleViewModel by lazy {
        ScheduleViewModel(this, authViewModel)
    }
    val examViewModel: ExamViewModel by lazy {
        ExamViewModel(this, authViewModel)
    }
    val academicsViewModel: AcademicsViewModel by lazy {
        AcademicsViewModel(this, authViewModel)
    }
    val studyPlanViewModel: StudyPlanViewModel by lazy {
        StudyPlanViewModel(this, authViewModel)
    }
    val learningViewModel: LearningViewModel by lazy {
        LearningViewModel(this, authViewModel)
    }
}
