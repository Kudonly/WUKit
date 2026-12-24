package com.wyutools.app.ui

/**
 * 转场性能排查用的运行时开关，仅调试用，默认全关（mask = 0）不影响正常行为。
 *
 * 设置后 Activity 会重建，让已组合的玻璃/滤镜节点按新开关重新挂载：
 *
 * ```
 * adb shell am broadcast -a com.wyutools.app.PERF --ei mask 1 -p com.wyutools.app
 * ```
 *
 * mask 是位掩码，可叠加（例如 0b101 = 同时关 bit0 和 bit2）。
 */
object WyuPerfFlags {
    @Volatile
    var mask: Int = 0
        private set

    /** 顶栏渐进模糊带 + 内容渐隐（wyu-top-mask 槽）。 */
    const val TopBarMask = 0

    /** 标题折叠/展开的 blur renderEffect。 */
    const val TitleBlur = 1

    /** 根层 header overlay（顶栏玻璃按钮的固定层）。 */
    const val HeaderOverlay = 2

    /** 顶栏玻璃按钮的 backdrop 采样。 */
    const val TopBarGlass = 3

    /** bodyBackdrop 录制（chrome 玻璃采样的内容源）。 */
    const val BodyBackdrop = 4

    /** 底栏导航栏玻璃的 backdrop。 */
    const val NavBarGlass = 5

    /** 非冻结的滑动期间 chrome 槽仍采含内容的 pageBackdrop（旧的慢行为，用于 A/B）。 */
    const val ChromeBodyBackdrop = 6

    /** 滑动期间仍把整个导航栈录进根层 headerBackdrop（旧的慢行为，用于 A/B）。 */
    const val RootBackdropCapture = 7

    /** 滑动期间页面玻璃强制 reduceTransparency：完全不采 backdrop，直接画纯色。 */
    const val SlideReduceTransparency = 8

    /** 滑动期间首页（离场页）完全不绘制，用来量化离场页的 GPU 占比。 */
    const val SlideSkipHome = 9

    /** 滑动期间非首页页（入场页）完全不绘制，用来量化入场页的 GPU 占比。 */
    const val SlideSkipIncoming = 10

    /** 整页冻结默认用 Offscreen 合成层（GPU 缓存，无 CPU readback）；此位为 A/B 对照：强制走 toImageBitmap() 位图快照。 */
    const val ForceFreezeReadback = 11

    /** 滑动期间窗口壁纸只画纯色，用来量化全屏照片绘制 + backdrop 录制的成本。 */
    const val SkipWallpaperOnSlide = 12

    /** 一镜到底打开期间不绘制被 overlay 完全盖住的 live 首页。 */
    const val MorphSkipHome = 13

    /** 一镜到底背景层不用 ClipOp.Difference 反向裁剪（对照用）。 */
    const val MorphSkipHoleClip = 14

    /** 所有卡片强制走纯色玻璃（不采 backdrop），量化卡片玻璃采样的总成本。 */
    const val CardsSolid = 15

    /** 关闭转场期的卡片玻璃冻结（默认开，此位为「关掉」的对照）。 */
    const val CardsFreeze = 16

    /** 打开转场期的底栏玻璃冻结。实测默认关：底栏只冻一块，多花一次 readback，
     *  首帧 GPU 反而从 17.2~17.9ms 变成 16.0~21.3ms 跳动。 */
    const val NavBarFreeze = 17

    /** 关闭转场期整页冻结（所有页面照一镜到底定格成静态位图；默认开，此位为「关掉」的对照）。 */
    const val PageFreeze = 18

    /** 关闭卡片静止态的静态预烘焙壁纸 backdrop（默认开，此位为「关掉」的对照）。 */
    const val CardsStaticBackdrop = 19

    fun on(bit: Int): Boolean = (mask and (1 shl bit)) != 0

    fun set(value: Int) {
        mask = value
    }
}
