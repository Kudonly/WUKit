# WyuTools iOS 样式重构清单（Glasmio 0.1.7）

分支：`feat/ios-glasmio-ui`（从 `main` 切出，工作区已有未提交改动一并保留）
目标：Android 端 UI 改用 [Glasmio](https://github.com/NEORUAA/Glasmio) 的 iOS 27 风格组件与材质；业务逻辑、ViewModel、网络/解析、缓存不动。
参考：Glasmio `README.zh-CN.md`、`docs/components.md`、`docs/backdrop.md`、`docs/native-materials.md`、`docs/design-reference.md`、`docs/dropdown-motion.md`、`docs/ios-navigation-motion.md`、`docs/ios-sheet-motion.md`；Demo `sample/MainActivity.kt`（Home / Materials / Controls / Indicators / Pickers / Navigation / List / Menus / Sheets / Search / Settings / About）、`LiquidGlassDemo.kt`、`TypographyDemo.kt`、`TextEditingDemo.kt`、`MessageBubblesDemo.kt`。

> 约定：每项迁完即编译 + 真机验证；旧组件先保留，全部页面换完并通过回归后再删，避免半路不可编译。

## 0. 前置与底座

- [ ] 依赖：加入 `io.github.neoruaa.glasmio:glasmio-scaffold:0.1.7`、`glasmio-preference:0.1.7`、`glasmio-icons:0.1.7`（`core/glass/ui` 传递暴露）；确认本地阿里云镜像与 CI（`CI=true` 走 google/mavenCentral）都能拉到；核对 AGP 9.5.0 / Kotlin 2.4.21 / Gradle 9.8.2 兼容性、JDK 21 源码构建要求（CI/本机 JDK 17 是否够用要先验证）。
- [ ] minSdk：当前 26；Glasmio 要求 API 31（完整 AGSL 材质需 API 33，31–32 走简化模糊）。决定并落地：建议 minSdk 升到 31；或做 26–30 降级分支（成本高，不推荐）。同步检查 Manifest / 依赖 AAR `minSdk` 合并。
- [ ] 主题替换：`WyuTheme` 从 `MiuixTheme/ThemeController` 迁到 `GlasmioTheme` + `GlassAppearance`；接入 `adaptiveColorScheme / reduceTransparency / liquidGlassEnabled`。
- [ ] 颜色桥接：把现有 `MiuixTheme.colorScheme` 取值迁到 `GlasmioTheme.colors` / `LocalGlassColors` / `glasmioColorScheme`；保留莫奈取色（`WyuPaletteScheme`、`WyuMonet`、material-color-utilities）并映射成 Glasmio 主题色；核对浅色/深色/系统三态；保留现有卡片主题设置的去留决策。
- [ ] 背景宿主：根部装 `GlasmioBackdropHost`（壁纸放 `sampledContent` 或 `sampledColor`，页面放 `overlayContent`）；`WyuWallpaper` / 自定义壁纸 / 裁剪结果作为采样源；模态层用 `LocalBlurBackdrop` + `rememberCrossWindowBackdrop` 采样，禁止把控件录进自己的 backdrop；`GlasmioBackdropProvider` / `rememberSharedGlassBackdrop` / `rememberRasterizedBackdrop` 按需使用。
- [ ] 字体与字号：`LocalDensity.fontScale` 现有 0/0.9/1.0/1.15/1.3 档位继续生效，接到 `IosDynamicTypeSize` / `GlasmioTextStyles`；决定 SF Pro 是否随包提供（授权与体积）还是用系统字体 + 中文回退；统一 `IosTypography` 标题/正文/脚注/列表行字号；清理散落的自定义 TextStyle。
- [ ] 图标：Material Icons 全量换成 `SfIcon` / `SfSymbolCatalog`，补 `GlasmioIconProvider` / `GlasmioIconResolver`；为 10 个工具、底部标签、顶栏返回/更多/设置/刷新/添加/删除/勾选/箭头等建立 SF Symbols 映射表并逐名核对目录存在；icon-only 按钮补 `contentDescription`；顺带评估启动图标是否改 iOS 风格（可选）。
- [ ] 全局交互/动效：采用 Glasmio 的导航弹簧推拉 + 侧滑返回、Sheet 手势、菜单 morph、Alert 弹簧、控件 lens、标题折叠/渐进模糊；现有 `WyuMotionSpeed`、`WyuButtonMotion` 与自研弹簧曲线只在 Glasmio 未覆盖处保留。
- [ ] 启动页：`WyuLaunchSplash` 与 `WyuWindowBackdrop` 接入新宿主；刘海/挖孔、edge-to-edge、状态栏图标明暗、导航栏透明保持；三键/手势导航高度与底部安全区统一走 Glasmio insets。
- [ ] 字体资源：SF Pro 正体/斜体放入 `res/font`（或 assets）并接入 `glasmioTypography`，记录来源与授权说明。
- [ ] 浮层与 Haptics：统一 `WyuHaptics` 到新按钮/开关/滑块/导航条；`Toast` 尽量换成 Glasmio 内联反馈或保留系统 Toast。

## 1. 全局壳与导航

- [ ] `MainActivity` 根组件与 `WyuApp`：确认 `WyuPageEffects`、子页栈、`openSubpage` 防重入逻辑与新导航共存。
- [ ] 根页面转场：**已定：删除 `CardMorph`、`SharedViewTransition`、`WyuMorphPageState`，不用 morph**；全面换 Glasmio 原生导航（`GlasmioNavDisplay` + `GlasmioNavigationScaffold`，侧滑返回），首页标签用 Demo 的 `SampleNavigation` 过渡样式，且**首页三标签禁止左右滑动切换**（只点按切换）。
- [ ] 底部导航：`WyuNavigatorBar`（常用 / 更多 / 我）换 `GlasmioNavigationBar` + `GlasmioTabItem`；迁移 lens 指示器、滚动收起/展开态（`rememberGlasmioNavigationScrollState`、`compactProgress`、`Modifier.glasmioNavigationScrollHint`）；`WyuFloatingTabs`（考试/成绩/教评/体育馆）换 `GlasmioSegmentedControl` 或顶部 tab 方案。
- [ ] 顶栏：`WyuPageScaffold` / `WyuActionBar` / `WyuTopBarIconButton` / `WyuGlassPillButton` / `WyuTopBarMenu` 换成 `GlasmioNavigationScaffold` / `GlasmioPinnedListPage` / `GlasmioTopBar` / `GlasmioToolbarActionGroup` / `GlasmioPageTitle` / `GlasmioSheetTopToolbar`；保留大标题折叠、返回、右侧菜单、渐显模糊；透明顶栏按钮玻璃样式对齐 Glasmio 导航材质。
- [ ] 页面骨架：`WyuPageScaffold` 的滚动/下拉刷新/大标题/圆角内页/底部导航避让统一改 `GlasmioScaffold` / `GlasmioListPage` / `GlasmioPinnedListPage` / `GlasmioPageBody` / `GlasmioPullToRefreshBox` / `GlasmioOverscrollHost`；验证嵌套滚动、滚动条。
- [ ] 菜单：`WyuDropdownMenu` / `WyuAnchoredMenuPopup` / 顶栏下拉（设置入口、充值周期、学期选择、设置下拉等）改 `GlasmioMenu` / `GlasmioMenuItem` / `GlasmioCascadingMenu` / `GlasmioPopUpButton` / `rememberGlasmioMenuAnchorState`。
- [ ] 弹窗栈：全局 60+ 处 `Dialog(...)` 逐个归位到 `GlasmioAlertDialog`（确认/提示）、`GlasmioBottomSheet`（表单/复杂内容）、`GlasmioActionSheet`（多选项）、`GlasmioPopover`/`GlasmioTooltip`（锚点提示）；保留 `visible` 驱动，不再用自绘 `Dialog` 玻璃；逐页核对下方清单中的每个对话框。
- [ ] 系统返回：预测性返回、抽屉/Sheet/弹窗的 Back 优先级、`BackHandler` 清理，避免与 Glasmio 导航内部 Back 冲突。
- [ ] 文字选择/输入：全局包 `GlasmioTextSelectionHost`；输入框换 `GlasmioTextField` / `GlasmioSearchBar` / `GlasmioEditableText`；IME 与放大镜行为验证。

## 2. 公共组件与旧玻璃清理

- [ ] `WyuGlass.kt`：`Card` / `Button` / `TextButton` / `IconButton` / `GlassTextField` → 分别对齐 `GlasmioCard`、`GlasmioButton`、`GlasmioIconButton`、`GlasmioTextField`；保留品牌按钮尺寸映射。
- [ ] `WyuCardGlass.kt` / `WyuUpstreamCardGlass.kt` / `WyuSoftGlass.kt` / `WyuLiquidGlass.kt` / `WyuButtonMotion.kt`：迁完页面后删除或仅留业务必需的非 UI 部分。
- [ ] `WyuChrome.kt`（约 3000 行）：拆解迁移；旧的 `WyuChromeGlassSurface`、`WyuGlassCapsule`、`WyuGlassPillButton`、`WyuNavigatorBar`、`WyuPageEffects` 按页面迁完后清除。
- [ ] `WyuDropdownMenu.kt`、`WyuTopBarMenu.kt`、`MiuixCompat.kt`、`WyuMiuixBlur.kt`：全部删除。
- [ ] `WyuWallpaper.kt` / `WyuWallpaperCrop.kt`：仅保留资源与裁剪逻辑，渲染挂到 Glasmio 背景宿主；不再自绘玻璃壁纸模糊。
- [ ] `WyuEffects.kt` / `WyuFormats.kt` / `CurrentMinute.kt` 等纯工具文件保留。
- [ ] `AcademicUi.kt`：`AcademicStatePage` / `AcademicLoadingPage` / `AcademicErrorPage` / `AcademicLoginPrompt` 改用 `GlasmioContentUnavailableView` + `GlasmioProgressIndicator` + `GlasmioButton`；`TermChips` 改 `GlasmioSegmentedControl` 或 `GlasmioScrollableTabRow`；`AcademicDetailDialog` 改 Sheet/Alert。
- [ ] 列表类通用样式：所有分组卡片、行、分隔线、右侧详情/箭头/勾选换 `GlasmioGroupedList`、`GlasmioListRow`、`GlasmioCardTitle`、`GlasmioSectionTitle`、`GlasmioGroupedTableFooter`、`GlasmioListValuePill`、`SfIcon` 尾部图标。
- [ ] 控件映射：`Switch` → `GlasmioSwitch`；`Slider` → `GlasmioSlider`（按需 `GlasmioSliderTrackConfiguration` / `Thumbless`）；`Slider` 调参 → `GlasmioSlider` 或 `GlasmioAdaptiveSlider`；`Checkbox` → `GlasmioListRow` 勾选或 `SfIcon` 复选；`CircularProgressIndicator` → `GlasmioProgressIndicator`；开关/分段/轮盘/日期选择 → 对应 Glasmio 控件。
- [ ] 全局圆角/形状：统一 `ContinuousRoundedRectangle` / `Capsule`（卡片 28dp 等现有几何按 iOS 设计参考校准；图标形状可保留现有 squircle 或改连续曲线）。
- [ ] 阴影/边框/高光：全部交给 `GlassSurface` / `GlasmioCard`，删除自绘描边、高光、阴影常量。

## 3. 页面逐项（全部入口与二级页）

### 3.1 首页 / 常用 / 更多 / 我（`home`）
- [ ] `HomeScreen` 顶部大标题、三 Tab 切换（常用/更多/我）、`WyuNavigatorBar`、右上角设置入口与卡片显示编辑入口、下拉/滚动联动。
- [ ] `ToolsScreen`（常用卡片流）：`ToolCard` / `ToolEntry` / `TodayToolEntry` / `ScheduleToolEntry` 的今日/课表摘要卡、待办数、上课中/接下来状态、空态提示；换 `GlasmioCard` + 列表排版，保留卡片玻璃质感与 press 反馈。
- [ ] `MoreScreen`（更多工具网格）：`MoreContent` / `MoreToolCell` 图标网格、拖拽排序、空态。
- [ ] `MeScreen`：`MeContent` / `LoggedOutContent` / `LoggedInContent` / `InfoRow`、自动登录/恢复/过期重登状态、学号与院系信息、隐私说明、演示模式资料、退出登录确认、教务系统连接/重新连接入口。
- [ ] `CommonCardsScreen`（`settings/common`）：已显示卡片区、更多工具区、分区提示、`ToolCardRow`、`DragHandle`、拖拽重排（建议 `GlasmioReorderableGroup` 或 `GlasmioListSwipeActions` 辅助）、空态与全部已选提示。
- [ ] 卡片 morph 的源卡片共享元素与目标页衔接（按 1 节决策执行）。

### 3.2 今日（`today`）
- [ ] `TodayScreen` 顶栏与日期头（星期/周次/节数）、课程区状态（读取中 / 未登录 / 重试 / 课程列表 / 无课）、`TodayCourseCard`（当前课高亮、节次时间、上课中标记）。
- [ ] 待办区：输入框（占位“写点今天要做的事”）、添加按钮、空态、`TodoRow` 勾选完成/取消/删除；输入法避让；换 `GlasmioTextField` / `GlasmioListRow` / 勾选控件。

### 3.3 课表（`schedule`）
- [ ] `ScheduleScreen` 整体：大标题、左上/右上操作、`ScheduleOverlay`（日期轴胶囊、周切换、本周标签/返回本周）、周视图横向 Pager、纵轴时间轴、星期列、课程块、无课/节假日提示。
- [ ] 课表轴线与玻璃：时间轴/日期轴现状无底直接落壁纸；新方案用 Glasmio 背景宿主或保留轴文字按局部亮度取色；确认与横坐标 Aligned 的列宽/内边距不破。
- [ ] 智能周末逻辑（5/6/7 列与周六周日列权重动画）保留，仅重做外观；`WeekendHintDialog` 改 Alert/Sheet。
- [ ] `ScheduleCourseDialog` 课程详情（时间/地点/教师/班级/周次/学期/单双周/节次）改 `GlasmioBottomSheet` + `GlasmioGroupedList`。
- [ ] `ScheduleSettingsDialog` 设置（智能显示周六日开关、当前周次 Stepper/输入）、`WeekStepperButton` 改 `GlasmioStepper`。
- [ ] 状态页：`ScheduleLoginScreen`、`ScheduleLoadingScreen`、`ScheduleErrorScreen`、`ScheduleStatePage` 改统一不可用/加载/错误组件。
- [ ] 顶栏“刷新课表 / 课表设置 / 返回”、登录后导入引导。

### 3.4 洗澡 / 热水冷水（`lxt` 及绑定流程）
- [ ] `LxtScreen` 全部：`LoginCard`（账号密码、密码可见性、记住密码、验证码输入/图片刷新/点击换图、登录）、`DormTag`、`HotBalanceCard` / `ColdBalanceCard`（余额、`BalanceTitle/Amount`）、`DormCard`（热水/冷水绑定与修改入口、`DormRow`）、`ValveCard`（开阀/长按使用、`ValveUsingCapsule`、使用中分钟、禁用说明）、退出登录确认、刷新状态。
- [ ] 绑定宿舍流程 `LxtBindScreen`（`lxt/bind` 及 `lxt/bind/1`、`/2`、`/3` 四级：校区→楼栋→楼层→宿舍）、`BindCampusCard`、面包屑/已选提示、无数据空态、重新加载、查询设备中/失败提示、确认绑定；校验热水机/冷水表/不支持远程开阀分支。
- [ ] 开阀流程 `lxt/valve`、`lxt/valve/1`、`/2`、`/3`（选择对应宿舍/设备层级）、确认开阀、继续开阀提示。
- [ ] 所有输入、验证码图片、按钮、进度与错误态换 Glasmio 控件与 Alert/Sheet。

### 3.5 电费（`elec`）
- [ ] `ElecScreen` 顶栏、`QueryCard`（剩余电量、低电量告警、上次查询/刷新中/未刷新、抄表时间、折合电费、日均、预计可用天数）、`ElecErrorBanner`、`RechargeEntryCard`、`ResultCard`、`InfoRow`。
- [ ] `DormEditorDialog` 修改宿舍（楼栋/房间号输入、取消、保存并查询、失败信息）改 Sheet/Alert 表单。
- [ ] 充值流程：`RechargeDialog`、`RechargeDialogHeader`、`RechargeAmountContent`（金额输入、快捷金额、1–1000 限制）、支付方式选择、`QrRechargeContent`（生成中/二维码/过期/重新生成/保存二维码/打开支付 App/已完成支付/暂不支付/自动查询状态）、`RechargeSuccessContent`（成功、订单号、刷新说明、完成）。
- [ ] `RechargePeriodMenu` 充值周期菜单（近 N 月）改 `GlasmioMenu`/`PopUpButton`。
- [ ] 充值历史：`HistoryCard`、`RechargeRow`、`RechargeMonthlyBars`、`StatCell`、`RemainingSparkline`（用 `Canvas` 保留）、`RechargeMonthlyBars`、分页/查看全部/收起、空态；历史加载状态。
- [ ] 二维码生成、保存图片权限/分享逻辑不变，仅 UI 外壳替换。

### 3.6 体育馆预约（`gym`）
- [ ] `GymScreen` 顶栏（退出登录/返回）、两级 Tab（场地预约 / 我的预约）改 Glasmio tab/segmented；刷新。
- [ ] 场地预约：`VenueTab`、`DateChip` 日期条（今天/明天/更多日期）、`VenueFilterRow` 项目筛选（全部/可约/筛选清除）、`VenueCard`（项目/场地/时段/时长）、空态、`VenueChipReveal` 动效（可简化或保留业务动画）。
- [ ] `SlotPickerDialog` 时段选择、`BookingDialog`（手机号输入校验、预约时长、确认预约、取消）、取消预约确认对话框。
- [ ] 我的预约：`RecordsTab`、`SemesterDeckCard`、`SemesterHeader`、`RecordCard`、`StatusPill`、`EmptyHint`、学年学期展开/收起、预约时长统计与抵消公里数。
- [ ] 登录/鉴权状态：`GymAuthRequiredScreen`（统一身份认证会话说明、当前账号继续、重新登录、其他账号登录）、`GymLoadingScreen`、退出确认、错误/重试。

### 3.7 考试（`exam`）
- [ ] `ExamScreen` 顶栏、登录提示、`ExamTabsOverlay`（未考/已考）、`ExamContent` 下拉刷新/加载/错误/空态、`ExamOverview`（下一场/总场次/结束提示）、`DayHeader`（日期分组：今天/明天/后天/倒计时/周后）、`ExamCard`（时间、地点、座位、监考）、`ExamInfoRow`、`ExamEmptyCard`、`ExamHeader` 说明文字、`ExamTabEmpty`。
- [ ] Tab 切换动效与新分段控件衔接，解析数据/状态逻辑不动。

### 3.8 成绩与绩点（`grades`、`grades/gpa`）
- [ ] `GradesScreen`：顶栏（返回/刷新）、登录提示、`GradesContent` / `GradesTabsOverlay`（成绩/绩点两个视图，含 Route 与 Tab 的对应）、加载/错误/空态。
- [ ] 成绩总览：`GradesOverview`、`StatTile`（平均绩点/已修学分/课程门数等）、`TermSummary`、`GradeList`、`GradeRow`（课程、学分、成绩、绩点、详情箭头）、`SectionTitle`。
- [ ] `GradeDetailDialog`（`GradeDetailBody`、`GradePartRow`：总评、成绩构成、分项成绩、排名、分项缺失提示）改 Sheet/Alert。
- [ ] 绩点视图/独立 `GpaScreen`：`GpaContent`、`GpaHero`、`GpaTermCard`、`GpaBar`（学期绩点条形图）、`GpaLoadingCard`、`GpaTermList`、空态与教务口径说明。
- [ ] `AcademicUi` 的 `TermChips` 与 `AcademicDetailDialog` 同步迁移。

### 3.9 教评（`eval`）
- [ ] `EvalScreen`：顶栏、登录提示、`EvalTabsOverlay`（本学期 / 往期）、`EvalContent` / `EvalPage` 下拉刷新与加载/错误/空态、`EvalTermHeader`、`EvalTaskCard`（课程、结课日期、已评价/未开放/状态、跳转明细）、`EvalEmptyCard`。
- [ ] `EvalSubmitBlockedDialog`（教务未开放提交入口说明）→ `GlasmioAlertDialog`。
- [ ] `EvalDetailDialog` / `EvalDetailBody`（评价得分、题目、答案、分值、意见）→ `GlasmioBottomSheet` + 列表。

### 3.10 体测（`physical`、`physical/detail`）
- [ ] `PhysicalScreen`：顶栏、登录提示、`PhysicalContent` 加载/错误/空态、学年列表、`PhysicalTestCard`（总分、等级、各学年）、刷新。
- [ ] `PhysicalDetailScreen`：学年详情、`PhysicalSummaryCard`、`PhysicalGroupCard`、`PhysicalDetailRow`、缺失学年提示与刷新、返回列表、说明文字。
- [ ] 待定数据页 `AcademicStatePage` 同步新样式。

### 3.11 校园网（`campus`、`campus/accounts`）
- [ ] `CampusScreen`：顶栏（账号、设置、返回）、`StatusCard`（检测中/认证中/已连接/失败/未连接/需要登录/可直接上网/断开中/连接中、重新检测、连接/断开/重新认证按钮）、`ActionCard`、`LogCard`（运行日志、清空、空态）、错误与加载文案。
- [ ] 账号管理 `CampusAccountsScreen`（`campus/accounts`）：`AccountsSectionHeader`、`AccountCard`（选中状态、宽带账号、未保存/已保存密码、编辑/删除）、`SelectRadio`、`RowIconButton`、添加账号、空态引导、密码库缺失提示。
- [ ] `AccountEditorDialog`（添加/编辑宽带账号、密码输入显示、取消、保存）、`CampusSettingsDialog`（日志记录开关等）。
- [ ] 逻辑（票据、心跳、Cipher 库）不动，仅 UI。

### 3.12 更多 / 我 / 登录 / 教务 Web
- [ ] `MoreScreen` 已完成（见 3.1）；确认“所有工具都在常用页了”空态与拖拽重排跨页状态一致。
- [ ] `MeScreen` 已完成（见 3.1）；退出确认 `Dialog`、登录入口转 `openSubpage("me/login")`、JXGL 链接入口。
- [ ] `AuthLoginScreen`（`me/login`）：统一身份认证登录页、学号/密码输入、密码显隐、记住密码开关、登录按钮、错误提示、返回、说明；`SliderCaptchaDialog`（安全验证说明、滑块拖动、刷新/失败重试）→ Glasmio 表单 + Sheet/Alert，滑块为自定义 Canvas/控件保留但外皮更新。
- [ ] `JxglWebScreen`（`me/jxgl`）：WebView 容器、`JxglAuthOverlay`（会话失效自动重登、重连、重新登录）、顶栏返回/刷新、加载失败处理；`WyuTopBarMenu` 迁移。

### 3.13 设置（`settings`）
- [ ] `SettingsScreen` 顶栏、大标题、滚动分区与卡片分组。
- [ ] 壁纸：`WallpaperPicker` 网格、`WallpaperTile`、系统壁纸选择、自定义相册选取、`WyuWallpaperCropDialog` 裁剪、`CustomBrightnessCard`（自定义壁纸明暗亮度调节）、`SettingDropdown`/`FollowSystemChip` 适配。
- [ ] 外观：深浅色模式下拉（系统/浅色/深色）→ `GlasmioPopUpButton`/菜单；主题卡片主题选项（含不支持提示）；模糊度滑块（如果保留，改 `GlasmioSlider`）；高级模式入口。
- [ ] 字号：滑块 + 跟随系统 Chip + 当前值/说明；对照 Glasmio 动态字号交互。
- [ ] 取色方案：`PaletteSchemePickerDialog` / `PaletteSchemeRow` / `PaletteTile` / `PaletteStripe` 改 Sheet/Alert 选择器；确认莫奈主题色与 Glasmio 主题共存方式。
- [ ] 演示模式开关、隐私/关于区：检查更新（`UpdateResultDialog`：检查中/新版本/已是最新/失败/未发布、前往下载/稍后/重试/取消/知道了）、GitHub 项目链接、致谢、版本号。
- [ ] `SoftGlassAdvancedScreen`（`settings/advanced`）：`TuneSlider` / `TuningSection` 五组参数（折射与边缘、反射、背景与色调、混合与内层、光照与背景）、恢复默认确认与生效提示——Glasmio 参数体系不同：决定下线该页（推荐，改用 `GlassAppearance` 的开关）或保留为调试页并映射到 Glasmio 可调项。

## 4. 构建、验证与收尾

- [ ] `assembleRelease` 通过；R8/资源压缩不误删 Glasmio AGSL 着色器、SF Symbols 目录、字体资源；补 proguard 规则（如有）。
- [ ] 16KB/arm64 产物验证：`readelf -lW` 每个 LOAD 对齐 `0x4000`、`zipalign -c -P 16 -v 4`；确认新增依赖不引入新 `.so`；APK 体积与启动时间记录。
- [ ] 兼容矩阵真机/模拟器：Android 12(31)、12L(32)、13(33)、14、15、16+；浅色/深色、系统壁纸/自定义壁纸、follow system、减少透明度、1.3 字号、中文长文案折行、横竖屏/小屏、单手模式、三键与手势导航、键盘弹出。
- [ ] 功能回归：10 个工具全流程、全部二级页、全部对话框/Sheet 打开关闭与旋转/返回、登录态过期/自动重登、下拉刷新、后台恢复、通知/提醒入口直达、Deep link/Widget（如有）。
- [ ] 性能：玻璃层密集页（课表时间轴、首页卡片、电费图表、成绩页）帧率/1% Low；避免 `GlasmioBackdropHost` 录制根包含控件导致自引用；长列表用稳定 key；扫描重复/无用重组。
- [ ] 动效与手势：导航推拉/侧滑返回/预测性返回、Sheet 多档吸附/拖拽、菜单锚点 morph、Alert 缩放、按钮按下高亮/LittleGlow、滚动标题折叠与渐进模糊；快速连续点击不重入、不闪重影。
- [ ] 可访问性：`SfIcon`/纯图标按钮 contentDescription、Switch/Stepper 语义、对比度、TalkBack 焦点顺序、动态字体截断。
- [ ] 清理：删除 Miuix 三个依赖与 `MiuixCompat.kt`、`WyuMiuixBlur.kt`；删除 `material-icons-extended`（若 SF Symbols 全覆盖）；删除废弃自研玻璃/动效文件与无用 import（Kotlin 不报未使用 import，按项目约定扫描）；更新 README/设置项文案；截图留档（打码学号/宿舍）。
- [ ] 同步：仅提交代码到 GitHub，不发布 release/不上传 APK（沿用项目约定）；文档中不引用逆向资料。

## 5. 已拍板（2026-12-18）

1. **minSdk**：升 31（已完成 `app/build.gradle.kts`，AGSL 在 31/32 自动降级）。
2. **页面转场**：删除 `CardMorph / SharedViewTransition` 自研 morph，全部改用 Glasmio 原生导航转场 + 侧滑返回 + 底部标签过渡（Demo `SampleNavigation` 样式）；首页三个标签**取消左右滑动切换**，只用 Demo 的淡入淡出/标签转场。
3. **SF Pro**：随包提供正体/斜体，接 `GlasmioIconProvider` 与 `glasmioTypography`；中文仍回退系统字体。保留原字体体积/授权记录位置。
4. **玻璃**：完全使用 Glasmio 材质；`SoftGlassAdvancedScreen` 与自研调参页、相关设置项先移除，`WyuSoftGlass/WyuLiquidGlass/WyuCardGlass` 等只作迁移过渡，清完页面即删。
5. **莫奈取色**：保留能力，后续再做（先锁定现有 `WyuPaletteScheme` 与 wallpaper seed 数据，不接入首轮 UI；主题色先由 Glasmio 默认 + 壁纸主色映射，二级阶段恢复取色方案入口）。


## 6. 进度快照（2026-12-18 00:50）

已完成（编译通过、release 构建成功、真机启动无崩溃，WIP 包见桌面 `WyuTools-3.6-ios-wip-20261218-0049.apk`）：
- `app/build.gradle.kts`：minSdk 升 31，接入 `glasmio-scaffold/preference/icons:0.1.7`（依赖解析、release 构建已验证）。
- `Theme.kt`：`GlasmioTheme` + `GlasmioBackdropHost` 接入，旧 `MiuixTheme` 暂时内嵌作迁移桥；颜色角色映射到 `GlassColors` / `WyuColorScheme`。
- 27 个 UI 文件：Miuix `Text` / `Icon` / `LocalContentColor` 全部改为 Material3；`MiuixTheme.colorScheme` 与 `MiuixTheme.textStyles` 全部改为 `WyuColorScheme.current` / `WyuType.*`（新增 `WyuDesign.kt`，字体走 `IosTypography`）。
- `WyuGlass.kt`：`Card`、`Button`、`TextButton`、`IconButton` 改为 `GlassSurface` / `GlasmioButton` / `GlasmioIconButton` 实现（旧签名保留，旧调参参数暂为空操作）。
- `HomeScreen.kt`：去掉 `HorizontalPager` 左右滑动，改为点按 + `AnimatedContent` 的 `fadeIn() togetherWith fadeOut()`（对应 Demo 根标签过渡）。

下一步（按依赖顺序）：
1. `WyuChrome.kt` 壳层：顶栏/大标题/页面脚手架/底部导航/页面转场；接 `GlasmioNavigationBar`、`GlasmioPinnedListPage`、`GlasmioNavDisplay`；删除 `CardMorph` / `SharedViewTransition` / `WyuMorphPageState`。
2. `GlassTextField` 换 `GlasmioTextField`（同步改 5 处输入过滤调用），`WyuDropdownMenu`、`MiuixCompat` 弹窗换 Glasmio Alert/Sheet/Menu。
3. 逐页清理剩余 Miuix 直连控件（Switch/Slider/Checkbox/TextField/SmallTitle/CircularProgressIndicator 等）与旧玻璃文件。
4. SF Pro 字体入包、设置页移除高级玻璃调参、莫奈取色回归。


## 7. 进度快照（2026-12-18 01:05）

已完成（编译、release 构建、真机验证通过，WIP 包：`WyuTools-4.0-ios-wip-20261218-0105.apk`）：
- 底部导航：`WyuNavigatorBar` 改为 `GlasmioNavigationBar` + `GlasmioTabItem` + `SfSymbol`（旧自绘拖拽/lens 实现已删）。
- 分段控件：`WyuFloatingTabs` 改为 `GlasmioSegmentedControl`（旧自绘拖拽/thumb 实现已删；`selectionFraction`/`lightThumb` 暂为空参）。
- 顶栏圆钮：`WyuTopBarGlassButton` 用 `GlasmioIconButton`。
- 删除 `CardMorph.kt`、`SharedViewTransition` 的 morph / 厂商共享元素启动逻辑与 `sharedview-kit` AAR 依赖；`WyuMorphPageState` 留作无害空状态，页面里的 morph graphicsLayer 尚未清。
- `MainActivity.WyuApp` 改用 `GlasmioNavDisplay` + 字符串 backStack（27 个 destination 全部迁入 `NavEntry`），iOS 推入/30% 视差/侧滑返回/预测性返回由库接管；首页卡片回调改为直接 `openSubpage(route)`。
- 弹窗兼容层 `WyuOverlayDialog` 内部包一层透明 `GlasmioBackdropHost`，避免 Miuix 弹窗窗口里的 Card/Button 因找不到宿主崩溃（背景仍由弹窗自身压暗）。

下一步：
1. 弹窗全部换 `GlasmioAlertDialog` / `GlasmioBottomSheet` / `GlasmioActionSheet`，菜单换 `GlasmioMenu`/`GlasmioCascadingMenu`/`GlasmioPopUpButton`，删除 `MiuixCompat` 与 `WyuDropdownMenu` 旧实现；移除 `Scaffold`+`MiuixPopupHost` 桥。
2. `WyuPageScaffold`/`WyuActionBar`/`WyuChrome` 旧壳与 `WyuCardGlass`/`WyuSoftGlass`/`WyuLiquidGlass`/`WyuGlass` 旧玻璃、页面里 `WyuMorphPageState` 引用清理。
3. 逐页替换列表/表单控件（Switch/Slider/Checkbox/TextField/Progress）与页面视觉；SF Pro 字体入包（用 SF Pro 文本字体，图标走 SfSymbol 矢量/回退）；设置页移除 `SoftGlassAdvancedScreen`；莫奈取色。


## 8. 进度快照（2026-12-18 02:10，WIP 包 `wyu-contrast-20261218-0210.apk`）

已完成（编译、release、真机逐页截图验证）：
- `WyuPageScaffold`：背景层 (`backgroundBackdrop`) + 内容层 (`bodyBackdrop`) 两路录制，`pageBackdrop = rememberCombinedBackdrop(bg, body)`；顶栏遮罩渐进模糊改采 `pageBackdrop`；顶栏/overlay/popup/snackbar 槽用 `PageGlassBackdrop` provide `LocalGlassBackdrop` + `LocalBlurBackdrop`（内容仍采窗级壁纸，避免卡片自引用）。顶栏圆钮、悬浮切换条现在都能霜冻页面内容（壁纸 + 滚动内容）。
- `WyuFloatingTabs`：`GlasmioSegmentedControl` 外套 `GlassSurface` 胶囊（Glasmio 控件自带 flat 半透明轨是给栏/表单底衬用的，悬空在壁纸上不成立）；成绩/绩点、考试未考/已考、教评本学期/往期、体育馆两 tab 同步生效。
- `WyuGlass.Button`：接 `size: GlasmioButtonSize?`，并用 `Modifier.heightIn(min = minHeight)` 抵消 GlasmioButton 固定高度（DateChip 54dp 两行不再被压扁）；`GymScreen.DateChip` 用 `Small` 内边距修掉 12/18 换行裁切。
- 删除 `SharedViewTransition` / `SharedCardSnapshot` / `MorphLaunch` / `cropMorphInset` 及 `HomeScreen/ToolsScreen/MoreScreen/MainActivity` 的 snapshot 参数；路由常量与 `featureRouteOrNull` 移到 `WyuTools.kt`。More 格子的死代码（bounds/launching/rememberGraphicsLayer）清掉。
- 图标：`WyuIcons.kt` 把全部 Material 名映射到 SF Symbols；`app/build.gradle.kts` 删除 `material-icons-extended`。
- 字体：`res/font/sf_pro_text_{regular,semibold,bold}.otf` 接 `glasmioTypography`；`FontWeight.Medium` 暂映射 semibold（Medium/Italic 未入包）。
- 文字可读性：`WyuType` 深色下统一叠轻暗影；深色 `onSurfaceVariantSummary` 改 `onSurface.copy(alpha=0.82f)`；`WyuAnchoredMenuPopup` 菜单宽度按 CJK 字宽估算（修“跟随系...”截断）。
- 真机截图通过：首页三 Tab、更多网格、设置（壁纸/亮度/深浅色菜单/通透度）、课表、洗澡（含修改宿舍弹窗）、电费、体育馆、考试、教评、成绩/绩点。

仍待做：`GlassTextField`→`GlasmioTextField`、弹窗内容迁 `GlasmioBottomSheet/ActionSheet`、`AcademicUi` 状态组件与 `TermChips`、列表行用 `GlasmioGroupedList/ListRow`、`WyuTopBarMoreMenu`/`WyuDropdownMenu` 兼容字段收敛、SF Pro 斜体与 Medium、`WyuRoutePage` 空壳与死参数清理、清单其余回归与 16KB 校验。


## 9. 进度快照（2026-12-18 02:08，WIP 包 `wyu-tabs-dialogs-20261218-0208.apk`）

- **悬浮分段切换条**：`WyuFloatingTabs` 不再套 `GlasmioSegmentedControl`（其指示块在深色下是实心灰）。改为自绘玻璃胶囊：底层 `GlassSurface` 霜冻页面内容，选中拇指是带渐变高光、白色描边和柔和投影的半透明玻璃片，弹簧切换 / 跟分页器连续 fraction 滑动；点击有触感反馈。成绩、绩点、考试、教评、体育馆四处共用。
- **弹窗排版**：`WyuOverlayDialog` 自管统一头部（20sp 半粗标题 + 脚注次级说明 + 可选 trailing 图标），正文统一 22dp 左右内边距与 22dp 底部留白（修掉原标题 22dp / 正文 14dp 错位、无标题弹窗顶部空白 54dp、底部贴边）；取消按钮改用 Regular 玻璃胶囊 + 主色文字（不再误用错误红或实心强调底色）；`WyuDialogOption` 回到 17sp。
  - `AcademicDetailDialog` 标题/副标题交给统一头部；`ScheduleCourseDialog` 标题改课程名、副标题日期周次；`WeekendHintDialog` 去掉重复标题；`ScheduleSettingsDialog` 内小节标题降为 17sp 半粗。
  - `ElecScreen` 充值弹窗由状态生成 title/summary（删除 `RechargeDialogHeader`），三种状态正文统一起点；成功态居中排版；`SliderCaptchaDialog` 标题/右上角刷新与关闭图标走统一头部，画布宽度 280→248 适配内容区。
- **我的 / 设置卡片收窄**：两页卡片页边距 16dp→20dp（设置页壁纸横向选择器同步 20dp；`MeScreen` 两处空/登录态容器同步），卡片更接近旧版视觉宽度。
- 编译 + release 构建通过，真机验证：成绩/绩点切换（选中拇指跟随正常）、成绩分析单、学术详情、课表设置、课程详情、洗澡修改宿舍、电费充值、电费宿舍信息、我的、设置。


## 10. 进度快照（2026-12-18 08:15，WIP 包 `wyu-tabs-restore-20261218-0815.apk`）

- **恢复 `GlasmioSegmentedControl` 玻璃胶囊切换条**：`WyuFloatingTabs` 去掉上节的自绘拇指，改回 `GlassSurface` 胶囊包 `GlasmioSegmentedControl`（`backdrop = LocalGlassBackdrop.current`，高 38dp），保留按压拉伸/拖动的玻璃透镜指示器。
- **预约时段弹窗时间按钮去纯色**：`WyuDialogOption` 不再传 `Color.Transparent`（会被 `WyuGlass.Button` 判成 prominent 主色实心），恢复 `ButtonDefaults.buttonColors()` 的 Regular 玻璃底。
- **我的 / 设置卡片压缩纵向高度**：两页卡片内边距由 20dp 统一降为 `horizontal = 20dp, vertical = 12dp`（我的页 14dp、未登录卡片 18/14dp，设置「深浅色模式」行上下 12dp，`CustomBrightnessCard` 上下 12dp）。

### 10.1 补丁：玻璃滑条不再被胶囊裁切（08:25，包 `wyu-tabs-top-20261218-0825.apk`）
- 原因：`GlassSurface` 的 `drawBackdrop` 会把 `drawContent()` 放进 `withForegroundClip`（按胶囊形状 clipPath），嵌套在里面的 `GlasmioSegmentedControl` 抬起/拖动的玻璃透镜会被胶囊轮廓裁掉。
- 修法：`WyuFloatingTabs` 改成 `Box { GlassSurface(matchParentSize) {}; GlasmioSegmentedControl(...) }`，胶囊背景只当底层兄弟节点，控件及其透镜在最上层，不受胶囊裁剪。


## 11. 进度快照（2026-12-18 08:32，产物 `wyu-components-20261218-0832.apk`）

- **剩余控件继续 Glasmio 化**：`WyuControlsShim.CircularProgressIndicator` 改为 `GlasmioProgressIndicator`（iOS 刻度环）；`JxglWebScreen` 的 M3 `LinearProgressIndicator` 换为居中的 Glasmio 环；`AcademicLoadingPage` 用 `GlasmioContentUnavailableView(GlasmioContentUnavailableConfiguration.loading())`。
- **路由空壳清理**：`WyuRoutePage` 去掉 route/currentRoute/stackRoutes/startSharp/reveal/activeOverride 六个空参数，20 处调用同步简化；`LxtBindDestination` 同样去掉四个死参数，删除 MainActivity 中对应死变量。
- **SF Pro 补齐**：新增 `sf_pro_text_medium.otf`、`sf_pro_italic.ttf`、`sf_pro_text_semibolditalic.otf`、`sf_pro_text_bolditalic.otf`，`Theme.kt` 注册 Normal/Italic 及 Medium/SemiBold/Bold 字重（Medium 不再借用 Semibold）。字体来自 sahibjotsaggu/San-Francisco-Pro-Fonts，源为 Apple Developer Fonts。
- **构建校验**：release 通过，APK 86MB；`zipalign -c -P 16 -v 4` 三个 arm64 .so 全部 `(OK)`。设备无线调试仍离线，未装机回归。


## 12. 进度快照（2026-12-18 08:48，产物 `wyu-textfield-20261218-0848.apk`）

- **文本输入框全面 Glasmio 化**：删除 `WyuGlass.kt` 自绘 `GlassTextField`（BasicTextField + 自绘底）与 `WyuPasswordMask`，15 处调用（AuthLogin / Campus / Elec / Lxt / Gym / Today）全部改用 `GlasmioTextField`；`TextFieldState` + `LaunchedEffect` 同步逻辑改为受控 String；密码显隐改 `PasswordVisualTransformation`；删除 `ElecDigitFilter` / `ElecAmountFilter` / `GymPhoneFilter` 三个 `InputTransformation`，过滤逻辑内联到 `onValueChange`（数字剔除 / `normalizeRechargeAmount` 校验 / 11 位纯数字校验）；`onKeyboardAction` 改 `keyboardActions = KeyboardActions(onDone = ...)`。
- **教务状态页统一**：`AcademicUi` 新增 `AcademicUnavailable`（包 `GlasmioContentUnavailableView` + `GlasmioContentUnavailableAction`），`AcademicErrorPage`、未登录引导、绩点加载失败、体测缺失学年四处改用；删除 `AcademicGlyph` / `AcademicTitle` 死代码。
- **菜单兼容层收敛**：删除 `WyuMenuStyle`、`WyuAnchoredMenuPopup` 的 `style` / `backdrop` 死参数及调用点。
- **构建校验**：release 通过，APK 89.6MB，`zipalign -c -P 16 -v 4` 三个 arm64 `.so` 全部 `(OK)`；设备无线调试仍离线，未装机回归（真机需确认输入框视觉、光标/输入法、过滤行为与密码圆点）。

## 13. 进度快照（2026-12-18 09:24，产物 `wyu-lean-20261218-0924.apk`）

- **移除随包字体**：删掉 `res/font/` 下 7 个 SF Pro 字重文件，`Theme.kt` 改回 `glasmioTypography(FontFamily.Default)`，完全用系统字体（Latin 走 Roboto/系统 UI，CJK 正常回退）。
- **Glasmio 字形资源裁剪**：新增 `tools/trim_glasmio_assets.py`，在 `mergeDebugAssets` / `mergeReleaseAssets` 之后自动重打包 `glasmio/sfcompose`：
  - 只保留应用代码引用的 41 个 SF Symbol + Glasmio 0.1.7 内部默认值 115 个（别名经 `names.sfc` 解析）。
  - 目录/字形目录、resource-selection、fill-images 保留；未被引用的 variant 全部丢弃。
  - 复用原始 gzip 分片字节，重写 `index.sfc` 偏移，缩成单个 `0.sfc`；脚本内置 141 个条目逐个 inflate + JSON 解析自检。
- **结果**：`assets/glasmio/sfcompose` 从 71.2 MiB → 1.0 MiB；APK 从 89.6 MB → **6.5 MB**。字体资源清零。
- **验证**：`assembleRelease` 通过；`zipalign -c -P 16 -v 4` 三个 arm64 `.so` 全 OK；重开 APK 检查 catalog 136 项、index 141 项，关键符号（含 `clock.arrow.circlepath` 别名、`progress.indicator`、`magnifyingglass`）均可解析。
- **注意**：裁剪名单是静态的。后续若新增 `WyuGlyph` / `SfIcon` / `SfSymbol` 字面量，必须同步把名字加进 `tools/trim_glasmio_assets.py` 的 `APP_NAMES`，否则图标会缺。设备 adb 仍离线，未做真机回归。

## 14. 进度快照（2026-12-18 09:31，产物 `wyu-monet-20261218-0931.apk`）

- **开关接通莫奈主色**：`WyuControlsShim.Switch` 调 `GlasmioSwitch` 时显式传 `onTintColor = WyuColorScheme.current.primary`。Glasmio 0.1.7 的默认开启轨道是固定系统绿，现在跟随当前壁纸/取色方案生成的莫奈 `primary`；演示模式、课表设置、校园网日志三个开关同时生效。
- **清掉 Miuix 兼容层命名**：`ui/MiuixCompat.kt` 重命名为 `ui/WyuDialogs.kt`，`MiuixConfirmDialog` 重命名为 `WyuConfirmDialog`，6 处调用（Me 1、Lxt 3、Gym 2）同步更新；实现仍是 `WyuOverlayDialog + GlasmioAlertDialog`，视觉无变化。
- **构建校验**：`compileReleaseKotlin` / `assembleRelease` 通过；APK 6.5 MB；`zipalign -c -P 16 -v 4` 三个 arm64 `.so` 全 OK。设备 adb 仍离线，未真机验证开关颜色随壁纸/取色方案变化。


## 15. 进度快照（2026-12-18 09:48，产物 `wyu-morph-20261218-0948.apk`）

- **开关触感反馈**：`WyuControlsShim.Switch` 的 `onCheckedChange` 先调 `WyuHaptics.tap(view)`（系统 `VIRTUAL_KEY` 短震，遵循系统触感设置，无需权限），再回调业务状态；演示模式、课表设置、校园网日志三处开关统一生效。
- **恢复常用卡片 / 更多图标的一镜到底转场**（仅这两类入口，其余页面仍走 Glasmio 原生转场）：
  - 恢复 `ui/CardMorph.kt`（卡片窗口、图标窗口、共享时钟 `MorphBackdropState`、`CardMorphOverlay` / `CardReturnOverlay`、页面遮罩 `pageMask` / `activePageMask`），适配当前 Glasmio 主题：`WyuColorScheme.current.surface` 取底色，`squirclePath` 改用 `ContinuousRoundedRectangle` 连续圆角，快照坐标统一为窗口坐标。
  - 新增 `ui/WyuMorphState.kt`：`SharedCardSnapshot`、`SharedHomeLayers`、`LocalWyuMorphRoute` 与 `WyuMorphPageState`（flyingRoute / contentProgress / suppressPageBackground / 窗口令牌 / homePagerMoving）。
  - `WyuPageScaffold` 接入遮罩缩放与位移、捕获帧透明背景、内容层 `contentProgress` 微缩/下沉。
  - `ToolsScreen.ToolCard` 与 `MoreScreen` 图标格在点击帧用 `GraphicsLayer` 录制自身位图 + 窗口 bounds + 圆角半径；触点隐藏/飞回通过 `flyingRoute` 控制。
  - `MainActivity` 把旧 `NavHost` 编排迁到 navigation3 的 `backStack`：保留开场捕获、幽灵卡片、返回页快照、打断反转、并行退场层；`GlasmioNavDisplay` 的 `transitionSpec` / `popTransitionSpec` / `predictivePopTransitionSpec` 仅在 morph 路由时回 `EnterTransition.None togetherWith ExitTransition.None`，其余继续调 `iosTransitionSpec` 等原生实现。
  - `HomeScreen` 标签切换时上报 `homePagerMoving`，返回中的窗口会立刻让出屏幕。
- **验证**：`compileReleaseKotlin` / `assembleRelease` 通过；APK 6.6 MB；`zipalign -c -P 16 -v 4` 三个 arm64 `.so` 全 OK。设备 adb 仍离线，未真机验证（装机后重点看：常用卡片开合、更多图标开合、快速连点/打断、返回手势）。


## 16. 进度快照（2026-12-18 10:12，产物 `wyu-cleanmorph-20261218-1012.apk`）

- **移除卡片阴影**：删除 `CommonCardsScreen` 拖动卡片上的 `.shadow(elevation = 18.dp * lift, ...)`（连同不再使用的 `shape` 局部变量与 import）；删除 `WyuGlass.kt` 里已无人调用的 `wyuCardShadow` / `WyuCardShadowElevation` 及 `shadow` import。
- **移除一镜到底背景模糊**：`CardMorph.kt` 去掉 `MorphBackdrop` 的 `RenderEffect` 逐帧渐进模糊与 `MorphBackdropState.defocus` 时钟，删除 `MorphBlurStart/End`、`MorphBackdropBlur`、`MorphDefocusStiffness`、`MorphBlurSupported`、`backdropBlurEffect` / 效果缓存；保留壁纸 zoom、内容 shrink、scrim 与全部窗口几何/时序。
- **修复动画过程底栏/顶栏玻璃变黑**：根因是 `recordHomeLayers` 捕获 home 帧时 `suppressPageBackground = true` 让 `backgroundBackdrop` 层为空，而顶栏按钮/底栏玻璃仍采 `pageBackdrop = combined(backgroundBackdrop, bodyBackdrop)`，采到空层直接渲染成黑色，整个 morph 飞行期间显示的静态 home 捕获里都是黑玻璃。`WyuPageScaffold` 现在额外组合根窗口壁纸 backdrop 与 `bodyBackdrop`，在 `suppressPageBackground` 期间把顶栏/overlay/popup/snackbar/顶栏渐进模糊统一切到 `combined(windowBackdrop, bodyBackdrop)`，采集完成后恢复 `pageBackdrop`。
- **验证**：`compileReleaseKotlin` / `assembleRelease` 通过；APK 6.6 MB；`zipalign -c -P 16 -v 4` 三个 arm64 `.so` 全 OK。设备 adb 仍离线，未真机验证（重点看卡片/图标开合背景是否锐利、动画期间底栏及顶栏圆钮玻璃颜色是否正常、常用卡片拖动无阴影）。

## 17. 进度快照（2026-12-18 10:20，产物 `wyu-dialogglass-20261218-1020.apk`）

- **弹窗内按钮玻璃采样改盖弹窗背景**：`GlasmioAlertDialog` 的 `AlertSurface` 会把弹窗表面（`onDrawBehind` + backdrop + surface/front，**不含子内容 `drawContent`**）录进 `alertLensBackdrop`，并通过 `LocalControlLensBackdrop` 提供给弹窗内容。原实现里 `GlasmioButton` 默认 `backdrop = LocalGlassBackdrop.current`，弹窗内容继承的是外层页面的壁纸/页面 backdrop，所以按钮玻璃直接模糊壁纸。
- **修改**：`WyuOverlayDialog` 的 `GlasmioAlertDialog` content 内读取 `LocalControlLensBackdrop.current`（fallback `LocalGlassBackdrop.current`）作为 `dialogBackdrop`，用 `CompositionLocalProvider` 覆盖 `LocalGlassBackdrop` 与 `LocalBlurBackdrop` 后再渲染内容。导出层不含内容，不会自引用递归。覆盖所有弹窗（`WyuConfirmDialog` 与各页面 `WyuOverlayDialog` 调用点统一受益）。
- **验证**：`compileReleaseKotlin` / `assembleRelease` 通过；APK 6.6 MB；真机 `adb install -r` 成功并启动 `com.wyutools.app`。待视觉确认：弹窗内主按钮/取消按钮/选项玻璃应模糊弹窗背景（非壁纸），且在深/浅色与不同壁纸下均有正常玻璃底。

## 18. 进度快照（2026-12-18 10:23，产物 `wyu-cardglass-20261218-1023.apk`）

- **卡片内玻璃控件改采卡片表面**：`WyuGlass.Card` 现在给 `GlassSurface` 传 `exportedBackdrop = rememberLayerBackdrop()`（`cardLensBackdrop`），并在 content 外层 `CompositionLocalProvider(LocalGlassBackdrop / LocalBlurBackdrop provides cardLensBackdrop)`。这样卡片里的按钮/胶囊等不再直接模糊壁纸，而是模糊卡片自己的玻璃表面，视觉上真正叠在卡片上。
- **无自引用**：`exportedBackdrop` 录制的是卡片表面（onDrawBehind + backdrop + surface/front），不含 content；按钮采它不会采到自己。GlassSurface 内部还会把它作为 `LocalControlLensBackdrop` 提供给 content，透镜采样同样落在卡片表面。
- **验证**：`compileReleaseKotlin` / `assembleRelease` 通过；真机 `adb install -r` 成功并启动。待视觉确认：卡片内主按钮/取消/选项玻璃在深浅色与不同壁纸下是否贴合卡片、无重影。

## 19. 进度快照（2026-12-18 10:47，产物 `wyu-mopsheet-20261218-1047.apk`）

- **弹出菜单玻璃恢复 + 顶栏「更多」连贯 morph**：`GlasmioMenu` 的 backdrop 不再继承被 `WyuPageScaffold` 改写过的复合层，统一从根窗口 `LocalWyuWindowLayerBackdrop`（`Theme.kt` 保存的 `LayerBackdrop`）显式传入；跨窗口 popup 因此能拿到真正的壁纸/页面层，玻璃恢复。`WyuTopBarMoreButton` 改接 `rememberGlasmioMenuAnchorState()` + `Modifier.glasmioMenuAnchor(state, onOpenMenu)`，`WyuTopBarIconButton/WyuTopBarGlassButton` 增加 `menuAnchor` 形参；`WyuTopBarMoreMenu` 把 `GlasmioMenu(menuAnchorState = state, expandFromAnchor = Alignment.End)` 接上，demo 里「玻璃圆钮连贯变成菜单再回落」的动画落地。Campus/Elec/Lxt/Schedule/Gym 五个页面的 `rememberGlassPopupAnchor()` 同步换成 `rememberWyuTopBarMenuAnchor()`。
- **卡片内弹出菜单改 `GlasmioPopUpButton`**：删掉 `WyuDropdownTrigger` / `WyuDropdownMenu` / `WyuMenuItem` / `GlassPopupAnchor` 兼容层（137 行）；电费充值周期 `RechargePeriodMenu` 与设置页 `SettingDropdown` 直接用 `GlasmioPopUpButton(selected, items, onSelected, label)`，外观与 demo 一致。
- **电费充值弹窗改 bottom sheet**：`RechargeDialog` 从 `WyuOverlayDialog` 改 `GlasmioBottomSheet`（`skipPartiallyExpanded = true`、`fitContent = true`、`GlasmioSheetTopToolbar` + `GlasmioSheetToolbarButton`、内容滚动走 `GlasmioSheetCardList`）。调用点改成**常驻挂载**、用 `visible = ui.rechargeOpen` 控制，保留退出动画；三个内容分支（金额 / 二维码 / 成功）原样迁入。
- **体测子项改 sheet**：`PhysicalScreen` 点学年卡片不再 `openSubpage(ROUTE_PHYSICAL_DETAIL)`，改为在本页常驻 `PhysicalDetailSheet(visible = selected != null)` 里展示 `PhysicalDetailScreen` 的摘要卡与分组卡；`MainActivity` 删掉 `ROUTE_PHYSICAL_DETAIL` 路由分支与 `openPhysicalDetail` 调用，保留 VM 状态源。
- **设置页 HDR 开关**：`WyuAppearance` 新增 `hdr_effects` 偏好与 `hdrEffects` 状态；设置页按 demo 规则加开关（着色器不支持或降低透明度时禁用），`MainActivity.onCreate` 调 `configureGlassDynamicRange(window, enabled)`；切换时 `recreate()`，按 `isHdr` 与 `desiredHdrHeadroom` 走 demo 同款逻辑。
- **验证**：`compileReleaseKotlin` / `assembleRelease` 通过；真机 `adb install -r` 成功并启动，无 crash 日志。用户已确认这一批效果可用。

## 20. 进度快照（2026-12-18 10:55，产物 `wyu-solidglass-20261218-1055.apk`）

- **预设壁纸下卡片改纯色玻璃**：`WyuWallpaper.glassStateColor(dark, diffusion, tint)` 按 Glasmio `RegularMedium` 的 face 响应（亮度 roll-off → 饱和/黑白端点 → faceFill → tint overlay）算出玻璃态代表色。`WyuGlass.Card` 读 `LocalWyuWallpaper`：非 `Custom` 时 `sampleBackdrop = false`，`navigationSurfaceColor` 用该代表色，卡片不再逐帧采样壁纸；自定义照片仍走原来的实时玻璃。
- **取色拟合玻璃态**：`WyuWallpaper.seedColor` 与 `Theme.kt` 的 Monet seed 改用同一代表色（并把 `glassDiffusion` 加入 `remember` key），主题色与卡片纯色同源，不会因为预设壁纸切换打架。
- **卡片内控件采样链保留**：`exportedBackdrop = cardLensBackdrop` 仍在，纯色卡片表面作为 `LocalGlassBackdrop/LocalBlurBackdrop` 提供给内部按钮，按钮不会退回采壁纸。
- **验证**：`assembleRelease` 通过（修过一次 Compose `Color.lerp` 只能用于 Color 的编译错误，float 插值改成显式算式）；真机 `adb install -r` 成功并启动，crash buffer 为空，首页/体测 sheet 的卡片呈稳定纯色。

## 21. 进度快照（2026-12-18 11:10，产物 `wyu-lightcolor-20261218-1110.apk`）

- **预设壁纸下按钮也改纯色玻璃**：`WyuGlass.Button/TextButton/IconButton` 读 `LocalWyuWallpaper`，非 `Custom` 时用 `wyuSolidButtonColor(tint, strength)`（`glassStateColor` + 当前强调色 tint）作 `navigationSurfaceColor` 并 `sampleBackdrop = false`；因自带 tint 不再走 `GlassEmphasis.Prominent` 的二次染色，destructive 同理。自定义壁纸保留实时玻璃。
- **浅色模式取色贴近壁纸原色**：原 `glassStateColor` / `seedColor` 都取渐变第二色标，浅色分支又做黑白点拉伸（black 0.4 / white 1.03）+ 0.2 白色 faceFill，四套壁纸全被冲成近白、色相丢失。改法：深色链路原样不动；浅色 `glassStateColor` 取渐变首段（最饱和色标）走新增 `wyuLightGlassFaceColor`（轻度提亮 0.16 + 通透度相关白雾 0.06~0.20，不做端点拉伸），`seedColor` 浅色直接用壁纸首段原色——Monet 主题色贴壁纸、卡片色比壁纸亮一档但仍保留色相。晨雾实测由近白 `#F2FDFF` 变为带蓝 `#D7E6F7`。
- **验证**：`assembleRelease` 通过（修过一次 Elvis 作用范围编译错误）；真机 `adb install -r` 成功并启动，crash buffer 为空，浅色晨雾首页卡片呈淡蓝、壁纸色相明显。

## 22. 进度快照（2026-12-18 11:13，产物 `wyu-lightpale-20261218-1113.apk`）

- **浅色玻璃卡片改淡色**：`wyuLightGlassFaceColor` 的提亮从 0.16 提到 0.45、白雾从 0.06~0.20 提到 0.16~0.36，卡片由带明显蓝相的 `#D7E6F7` 变成浅淡玻璃色（只剩一丝壁纸色相）。深色卡片与 `seedColor`（Monet 仍贴壁纸原色）都不动。
- **验证**：`assembleRelease` 通过；真机安装启动、crash buffer 为空，浅色首页卡片呈淡玻璃色。

## 23. 更白固定取色 + sheet 双档 + sheet 内纯色按钮/底线输入框（2026-12-18）

- **固定取色**：`glassStateColor` / `seedColor` 去掉 glassDiffusion 参数，浅色 `wyuLightGlassFaceColor` 提亮 0.68、白雾固定 0.16（颜色不随通透度变化）；卡片/按钮取色处全部 `remember` 缓存并移除 `LocalGlassAppearance` 订阅，调通透度不再触发全页重算（深浅两色同样受益）。浅色卡片更接近白。
- **sheet 双档**：电费充值与体测详情 `GlasmioBottomSheet` 改 `skipPartiallyExpanded = false` + 显式 `rememberGlasmioSheetState(false, Medium)`，打开即停在约 50% 档，上滑可全展开；键盘收起不回缩（保持当前档位）。
- **sheet 内按钮纯色**：新增 `LocalWyuSolidButtons`（CompositionLocal），两个 sheet content 外层置 true；`wyuSolidButtonColor` 在该标记下即使自定义壁纸也返回纯色（`scheme.surfaceContainer` 叠按钮强调色，`sampleBackdrop = false`）。
- **输入框提示线到底部**：新增 `WyuGlass.TextField` 包装——局部 `LocalGlassColors` 把 separator 置透明去掉库画的顶部线，`drawBehind` 在底部补一条 20dp 内缩、0.5dp 线宽的同色线；全部 `GlasmioTextField` 调用点（Campus/Elec/Lxt/Today/AuthLogin/Gym，14 处）换成 `TextField`。
- **曾做又撤销**：自定义壁纸 50% 档 sheet 改莫奈纯色 backdrop（`rememberCanvasBackdrop(surfaceContainer)`），用户放弃，已完整回退。
- **验证**：`assembleRelease` 通过；APK `wyu-sheetbtn-20261218-1137.apk` 装机启动、crash buffer 为空，真机确认 sheet 打开停在 50%。


## 24. 工具一级页屏蔽右滑返回（12:01，提交 `0a0d70a`）

- `WyuRoutePage` 按 `LocalWyuMorphRoute.current` 用 `Modifier.swipeBackExcluded(...)` 包一层；`wyuSwipeBackBlockedRoutes` = 全部 `WyuTool` 一级页 + `ROUTE_COMMON` + `ROUTE_SETTINGS`。二级子页保留库的右滑返回。产物 `wyu-noswipe-20261218-1201.apk`，本次接续时单独提交。

## 25. 玻璃性能优化第一批（12:31，产物 `wyu-perf-20261218-1231.apk`）

- **顶栏渐进模糊零值停用**：`WyuPageScaffold` 新增 `topMaskAlpha` lambda 与 `topMaskActive by remember { derivedStateOf { topMaskAlpha() > 0f } }`；`WyuTopBarMask` 增加 `active` 形参并透传给 `progressiveBlurBackdrop`，不再写死 `active = true`。alpha 连续值仍只在 `graphicsLayer` 绘制期读取；`active=false` 时库把采样源换成 `emptyBackdrop()`，真正断开全宽渐进模糊输入。`maskBaseAlpha=1`（JxglWeb）与 `topBarBlur=false`（Schedule）行为不变。
- **卡片透镜层按需创建**：`WyuGlass.Card` 新增 `glassChildren: Boolean = false`；只有 `wallpaper == Custom || glassChildren` 才 `rememberLayerBackdrop()` 并传 `exportedBackdrop`/覆盖 `LocalGlassBackdrop` + `LocalBlurBackdrop`。预设壁纸下返回 null，库不再每次绘制都 `recordLayer` 整张卡片；自定义照片保留原来的实时路径。审计：预设下 `WyuGlass.Button/TextButton/IconButton` 已 `sampleBackdrop=false`；`GlasmioPopUpButton` 两处显式传根窗口层；`GlasmioSlider` / `GlasmioSwitch` / `GlasmioTextField` 不读卡片透镜；`WyuFloatingTabs` 与 `WyuGlassPillButton` 只在 overlay/底栏，不在 Card 内。后续若在预设 Card 里直接放显式读 `LocalGlassBackdrop/LocalBlurBackdrop` 的控件，要传 `glassChildren = true`。
- **背景录制复用**：`WyuPageScaffold` 背景层从 `.layerBackdrop(backgroundBackdrop)` 改为 `.layerBackdrop(backgroundBackdrop, reuseContent = true)`（与 bodyBackdrop 一致）。默认 `reuseContent=false` 每轮先 `drawContent()` 直绘一次壁纸、再 `recordLayer` 录一次；现在只录一份 display list 再 `drawLayer` 回放。该层只有 gradient/照片绘制、不含玻璃/子级读取；根 `GlasmioBackdropHost` 的采样层仍由库控制，未 fork 库、未移除页面背景层（页面推拉/morph 需要它随页面移动）。
- **电费数值切换双 blur 收敛**：`ElecScreen.BlurredValue` 的新值只做 `alpha(progress)` 淡入，不再挂反向 `blur(8dp*(1-p))`；旧值保留原 `blur(8dp*p)` 淡出与 550ms hold / 420ms fade，过渡期最多一个 RenderEffect；静止时 `blur(0.dp)` 不建效果层。新值观感从「由模糊变清晰」变为「清晰淡入」，旧值曲线不变。
- **验证**：WSL `:app:assembleRelease` 成功；zipalign `-c -P 16 -v 4` 三个 `.so` 全 OK；APK 7,022,215 字节，真机 `adb install -r` 成功（`192.168.x.x`，lastUpdateTime 12:31:39）。已真机查看：晨雾深/浅色设置页卡片、HDR 开关、通透度滑块、主题下拉菜单均正常；自定义壁纸玻璃路径正常；考试页滚动时顶栏渐进模糊正常；考试卡片打开/收回的 morph 中间帧与落定帧无黑玻璃/缺背景；自定义测试后已恢复深色 + 晨雾。crash buffer 为空。`dumpsys gfxinfo` 首页脚本滚动基线/复测均 1 jank 帧（0.04%）、p90 18ms；该粗场景未体现可分辨差异，不等同于 Perfetto 帧级结论。


## 26. 玻璃性能优化第二批：胶囊钮 + 悬浮分段（13:31，产物 `wyu-pilltabs-20261218-1331.apk`）

- **范围**：只改 `WyuGlassPillButton`（唯一调用点是课表底部「本周/返回本周」胶囊）和 `WyuFloatingTabs`（教评/成绩/考试/体育馆四页）；顶栏圆钮、顶栏菜单锚点完全没动。`wyuSolidButtonColor` 从 private 改 internal 供两处复用。
- **`WyuGlassPillButton`**：取 `wyuSolidButtonColor(scheme.surfaceContainer, 0.55f)`；预设壁纸 `navigationSurfaceColor = tint` + `sampleBackdrop = false`，不再持续采 `chromeBackdrop`；`tint == null`（自定义照片，sheet 强制纯色除外）继续原来的实时 `GlassSurface`。禁用/按压缩放、alpha、圆角、高光保留。
- **`WyuFloatingTabs`**：预设壁纸下外胶囊与纯色按钮同源（sampleBackdrop=false）；内层 `GlasmioSegmentedControl` 的 `backdrop` 不再传整页 `combined(background,body)`，改传 `rememberCanvasBackdrop(solidCapsuleTint)`（同色本地填充）。自定义壁纸两者为 null，仍走原实时 backdrop。查库：该分段控件静止时 `useGlass=false` 不采样，只有按压/拖动 `isLifted` 时才用透镜；本批拿掉外胶囊常驻采样，并把交互期透镜输入从整页层降为常数画布，透镜动画本身保留。
- **验证**：WSL `:app:assembleRelease` 成功；zipalign `-c -P 16 -v 4` 三个 `.so` 全 OK；新 APK 7,022,215 字节，`adb install -r` 成功（设备换端口为 `192.168.x.x`，lastUpdateTime 13:32:06）。真机：预设晨雾 深/浅两色下，教评悬浮分段胶囊、选中/未选中文字对比、点按切换（本期↔往期）均正常；考试页悬浮分段切换正常，卡片/背景无黑块；课表滑到第17周后「返回本周」纯色胶囊可点并回到16周，当前周禁用态正常；自定义照片下教评分段仍保留实时玻璃并可切换。测试期间用户已把 App 调成自定义照片+深色+通透档+背景亮度87%，只临时切到晨雾/浅色做回归，测完已逐项恢复成用户的设置并回到系统桌面，未改刷新率/其他应用。crash buffer 为空；本轮未做 Perfetto。


## 27. 顶部胶囊条改回底栏液态玻璃效果（纯文字、更细）+ 弹出菜单实时低采样（13:52，产物 `wyu-toptext-menu-20261218-1352.apk`）

- **顶栏从 GlasmioSegmentedControl 换成底栏同一套 `GlasmioNavigationBar`**：教评/成绩/考试/体育馆四页的 `WyuFloatingTabs` 走底栏相同的玻璃材质、选中胶囊、透镜弹性和横拖手势，backdrop 也恢复为页面的实时 `LocalGlassBackdrop.current`（第二批的预设纯色/CanvasBackdrop 快捷路径不再用于顶栏）。顶栏选项仍是纯文字，调用点只传 `options`，图标相关参数已全部撤回。
- **库强制 GlasmioTabItem 带 symbol、Portrait 布局固定图标+文字**：`WyuFloatingTabs` 不改库、不 fork。内部把 `LocalGlassColors.content` 置透明（隐藏未选中图标/所有内置文字），并用 `LocalGlasmioIconResolver` 返回空 `ImageVector` 隐藏选中图标；外层布局的上层 `Row(matchParentSize)` 重新画 13sp 纯文字标签（选中 `scheme.primary`+SemiBold，未选 `onSurface.copy(alpha=.86)`+Medium，animateColorAsState tween180），`clearAndSetSemantics{}` 防止重复朗读。下层库的点击、拖拽、无障碍语义、选中透镜原样保留。注意这是针对库无 iconless 模式的遮罩式复用；后续库升级要复查 `LocalGlassColors.content`/resolver/布局仍兼容。
- **调细**：`WyuTopTabsDensityScale=0.62f`，只把传给库的局部 `LocalDensity.density×0.62`（58dp→约36dp），fontScale÷0.62让库内隐藏文字不膨胀；可见文字标签在外层正常密度绘制13sp，不随胶囊缩小。标签 Row 的左右 inset = 库内部 4dp×0.62，中心与选中胶囊对齐。实测原型带图标版0.78→45dp被用户要求去图标再细；最终纯文字约36dp，宽度仍按调用页 available width（横向比底栏宽约8dp）。
- **弹出菜单玻璃改实时采上一层页面内容，1/4 栅格缓存**：新增 `LocalWyuPopupMenuBackdrop`（WyuPageScaffold 内）。把页面已录好的 `backgroundBackdrop` / `bodyBackdrop` 分别交给库的 `rememberRasterizedBackdrop(...)`：OnPreDraw 源绘制时刷新、`CrossWindowBackdrop` 栅格化 `renderScale=.25f`（库内固定1/4边长，即1/16像素量）且跨窗口屏幕坐标映射；再 `rememberCombinedBackdrop(rasterBg, rasterBody)` 作为菜单的实时低采样页面源。不重新遍历页面内容，源码中菜单未采样时不绘制缓存层。`LocalWyuWindowLayerBackdrop` 仍保留原根壁纸层作 fallback，bottom sheet 未改仍用根层。
- **接入点**：`WyuTopBarMoreMenu`（五页顶栏更多菜单）与两处 `GlasmioPopUpButton`（设置主题下拉、电费充值周期）改为 `LocalWyuPopupMenuBackdrop.current ?: LocalWyuWindowLayerBackdrop.current ?: LocalBlurBackdrop.current`。ElecScreen.bottomSheet 另一处 root 引用没动。注意菜单的 Dsl 外层在 WyuPageScaffold popupLayer/content 内，subcompose 时能从现有 CompositionLocalProvider 继承新局部；若以后菜单在 Scaffold 外调用自动回落根层。
- **本轮按用户要求只负责安装，最终视觉/弹窗效果由用户自验**：WSL `:app:assembleRelease` 成功；zipalign -P16 三 `.so` OK；APK 7,022,215 字节 sha256 631fe6c7…；真机 `adb install -r` 成功，lastUpdateTime 13:53:01，启动 MainActivity 进程存活、crash buffer 空、焦点在主界面。**没有在最终包上打开菜单或逐页验收**。安装前用户当前状态：晨雾 + 深色 + 通透档最小；测试原型期间短暂切过浅色已恢复深色，其它未动。临时 prototype APK（带图标 `wyu-topliquid-…`）作废，最终交付是 `wyu-toptext-menu-20261218-1352.apk`。


## 28. 体测 sheet 卡片：高斯模糊的实时玻璃叠层（14:00，产物 `wyu-physicalblur-20261218-1400.apk`）

- **需求**：体测 sheet 里的子项卡片回退成叠在 sheet 上的高斯模糊，同时卡片颜色观感接近玻璃。仅改体测详情 sheet 的 `PhysicalSummaryCard` 与 `PhysicalGroupCard`（总分卡也一并统一），体测页面外层卡片、电费 sheet、其它页面保持原样。
- **`WyuGlass.Card` 新增可选 `liveBackdrop: Backdrop? = null`**：非空时预设壁纸也强制实时玻璃（`solidGlass = wallpaper != Custom && liveBackdrop == null`），`GlassSurface` 的 `backdrop = liveBackdrop ?: LocalGlassBackdrop.current`、`sampleBackdrop = !solidGlass`；其余调用不传保持原行为。预设 solidColor/自定义/`glassChildren` 逻辑未改。
- **体测两张子卡**：`sheetBackdrop = LocalControlLensBackdrop.current ?: LocalGlassBackdrop.current`（sheet 的 `lensBackdrop`=solid fallback+materialBackdrop；不取根壁纸层，也不是旧 `LocalBlurBackdrop`）；每张卡内 `rememberSheetBackdropRenderer(sheetBackdrop, PhysicalSheetCardBlur=20.dp)`（库公开类：仅背景做 `RenderEffect` 高斯模糊，在 1/4 `renderScale` 的 GraphicsLayer 里缓存，再交给 `WyuGlass.Card` 的原生 RegularMedium 玻璃材质）。渲染器必须每张卡各自 remember 一个，共享同一个会互相覆盖录制缓存。
- 观感：实时取 sheet 表面底色/刚度/拖动位置，高斯模糊后叠玻璃本色；浅色自定义照片下为带粉/奶油色流动纹理的淡玻璃卡，和 sheet 颜色相关而非固定纯色。若后续觉得颜色偏白，可调 `PhysicalSheetCardBlur` 或改玻璃着色，不动其它页面。
- **验证/安装**：WSL assembleRelease 成功；APK 7,022,215 字节，sha256 `4226f99ab427d11092f10e8a407202001c6a4b6b6458d1fba8957d36a143e281`。真机换回 1440x3200/density600，当前用户设置=Custom 红发照片 + 跟随系统(当时浅色) + 背景亮度100% + 通透档 + 系统 font_scale1.1；没有改这些设置，只返回并打开体测 sheet 截图。真机看到总分卡+身体形态+肺活量等卡片均为淡粉奶油色高斯模糊玻璃，文字可读、sheet 正常半展开，MainActivity 进程存活、crash buffer 空。安装 lastUpdateTime 14:00:30。最终留 sheet 打开给用户验收。


## 29. 二级页面卡片高斯模糊回退 + 模糊度跟随通透度 + 玻璃淡色底（14:18，产物 `wyu-pageblur-20261218-1418.apk`）

- **范围**：仅非首页路由（`LocalWyuMorphRoute.current != null && != "home"`）且自定义壁纸（Custom）的 `WyuGlass.Card` 走回退；首页整个 shell（常用/更多/我三 tab 的 route 都是 home）仍实时玻璃。预设壁纸的纯色卡、`glassChildren=true` 的卡、带 `onLongPress` 的卡不换路径；sheet 内 `LocalWyuSolidButtons=true` 不换（体测 sheet 另有 liveBackdrop 走自己的 sheet 高斯）。`WyuPageScaffold` 通过 `LocalWyuBlurCardBackdrop provides blurCardBackdrop` 下发，`Card` 在 `blurFallback != null && liveBackdrop == null && !glassChildren && onLongPress == null && !LocalWyuSolidButtons.current` 时改用 `WyuBlurGlassCard`（不再创建 cardLens layer，内部 `LocalWyuSolidButtons provides true` 让包装按钮变纯色）。
- **新文件 `ui/WyuGlassFallback.kt`**：`WyuBlurCardBackdrop(image,scaleX,scaleY)`、`LocalWyuBlurCardBackdrop`、`rememberWyuBlurCardBackdrop`、`WyuBlurGlassCard`。壁纸通过 `LocalWyuCustomWallpaper` cover 到 1/8 尺寸（`BlurDownsample=8`，1440x3200→180x400），先叠当前 `customDim` 压暗，再在 ARGB IntArray 上做 3 次可分离盒式模糊（近似高斯）得到静态位图；`BlurCache` 全局复用一份，key=source,dark,dim,width,height,boxRadius。生成在 `Dispatchers.Default`，滑条变化时 `delay(70ms)` 防抖；`produceState` 始终保留旧值直到新图生成，避免掉回实时玻璃。
- **`WyuBlurGlassCard` 绘制**：`onGloballyPositioned { positionInRoot() }` 取卡片在根窗口位置，在 `drawWithCache` 的 `onDrawBehind` 用 `drawImage(src crop = rootPos*scale + size*scale, dst = card size, FilterQuality.Medium)` 取预模糊壁纸对应区域；再叠 `tintColor.copy(alpha=tintAlpha)`、顶部白色柔光渐变、`shape.wyuOutlinePath` 细描边；圆角 `clip(shape)`、内边距、contentColor、haptic click 保留。自定义语义色 `tint!=null` 走对应 tint（dark.66/light.58）；dark 默认 surfaceContainer .46；**浅色默认底色调淡：底色 `Color(0xFFFFFBF8)`、alpha .54（原 .36 会灰粉），顶部 sheen .20**，观感更接近原生玻璃淡粉/奶白。尚无暗色专属提亮。
- **模糊度跟随通透度**：`GlassAppearance.glassDiffusion` 值 d∈[0,1]（0=通透，1=着色）经 `normalizeGlassDiffusion`。统一映射 `wyuDiffusionBlurDp(d) = (8 + 24*d).dp`：通透8dp、默认20dp（正好等于之前体测固定值）、着色32dp。`rememberWyuDiffusionBlurDp()` 用 `WyuAppearance.glassDiffusion.collectAsState()`，滑条变化即时重组但无需重启 Activity。静态预模糊把 dp×density/8 round 成低分辨率盒半径（coerce 1..32）并写进 BlurKey，重算防抖；物理体测 `PhysicalSummaryCard`/`PhysicalGroupCard` 的 `rememberSheetBackdropRenderer(sheetBackdrop, rememberWyuDiffusionBlurDp())` 同样动态，移除了固定 `PhysicalSheetCardBlur=20.dp`。首页 live 卡、预设纯色等不在此映射范围。后续新增高斯回退统一调用这两个 helper。
- **用户明确以后自己验收**，最终没再截图/逐页检查。中间1409包（固定20dp/旧较深底色）曾看到非首页二级页卡片变成大块柔和淡色模糊底，随后仅按用户要求改完通透度映射和浅色淡色底，未对最终观感自行验收。最终构建 assembleRelease 成功；zipalign -P16 OK；最终 `wyu-pageblur-20261218-1418.apk` 7,022,215字节 sha256 `4fabffe635059788e8c7aa7fa03c8eecf0c46b44213152744182c7c6b1e01aeb`；adb install -r 成功 lastUpdateTime14:18:37，pid12674，crash buffer空。中途1409/1417包作废。


## 30. 设置里增加「性能模式」开关，控制卡片高斯模糊回退（14:24，产物 `wyu-perfmode-20261218-1424.apk`）

- **偏好**：`WyuAppearance` 新增 `performanceMode: StateFlow<Boolean>`，prefs key `performance_mode`，`DefaultPerformanceMode=true`（默认开启，保持前两轮的回退优化）；`setPerformanceMode(context, enabled)` 只更新 StateFlow + `apply()`，无需重建 Activity。`ensureLoaded` 读回。
- **设置 UI**：外观区在「通透度」卡下方、「HDR 效果」上方新增卡片：标题「性能模式」，说明「二级页面卡片使用高斯模糊壁纸底，降低实时玻璃开销；关闭后恢复原来的实时玻璃」，尾部 `Switch(checked=performanceMode, onCheckedChange=WyuAppearance.setPerformanceMode)`，复用 WyuControlsShim.Switch 自带触感。
- **开关行为**：`rememberWyuBlurCardBackdrop` 先 `collectAsState` 读 `WyuAppearance.performanceMode`，`!performanceMode` 直接返回 null → `WyuGlass.Card` 不走 `WyuBlurGlassCard`，自定义壁纸二级页恢复原来的实时 `GlassSurface` 液态玻璃（首页一直实时；预设纯色本来就未改）。`PhysicalDetailScreen` 的 `PhysicalSummaryCard`/`PhysicalGroupCard` 也读 performanceMode：开启才创建 `rememberSheetBackdropRenderer(..., rememberWyuDiffusionBlurDp())` 并传 liveBackdrop，关闭 `liveBackdrop=null` 恢复原 Card（Custom→实时玻璃，预设→纯色玻璃）。开关即时生效并持久化，模糊度仍随通透度；开关不控制顶栏/底栏/菜单等其它控件。
- **验证**：仅按用户要求构建/安装/启动检查，未自行截图或操作开关验收。assembleRelease 成功；zipalign -P16 OK；最终 APK `wyu-perfmode-20261218-1424.apk` 7,022,215 字节 sha256 `0e0b1171bd78bc30aa60be246cfca6af4f25da689e552715a10e158562f8f27a`；真机 install -r 成功 lastUpdateTime 14:24:39，pid20370存活，crash buffer空。旧1418为上一轮交付。


## 31. 体测 sheet 展开后卡片跟随背景回退纯色玻璃（14:33，产物 `wyu-sheetsolid-20261218-1433.apk`）

- **背景机制**：查库 `IosSheets.kt`，`GlasmioBottomSheet` 内部 `largeBackground = frame.expansionProgress > 0.5f`，过半后 `targetGlassFraction=0`，把 sheet 背景从液态玻璃渐变为不透明纯色；收回半展开档再变回玻璃。本轮卡片与它用同一个阈值。
- **`WyuGlass.Card` 新参 `forceSolidGlass: Boolean=false`**：`solidGlass = liveBackdrop == null && (forceSolidGlass || wallpaper != Custom)`。强制纯色时即使 Custom 也 `sampleBackdrop=false` 走 solid glass；`navigationSurfaceColor = solidColor ?: customTint ?: baseContainer`（Custom 的 `glassStateColor` 为 null，所以用当前主题的 baseContainer：深色 scheme.surfaceContainer，浅色白；preset 仍取壁纸同源 solidColor）。solidColor 的 remember key 改为 `(dark, wallpaper, customTint, solidGlass)` 确保 liveBackdrop/force 切换时会刷新。`forceSolidGlass` 卡不进页面预览模糊回退分支；`exportCardLens = glassChildren || (wallpaper == Custom && !solidGlass)`，强制纯色不再建 card lens；卡内按钮本就由 sheet 的 `LocalWyuSolidButtons=true` 纯色化。
- **`PhysicalDetailScreen`**：在 rememberGlasmioSheetState 后 `val sheetExpanded by remember(sheetState) { derivedStateOf { sheetState.expansionProgress > 0.5f } }`（只跨阈值重组）。`PhysicalSummaryCard(test, forceSolidGlass=sheetExpanded)` 与 `PhysicalGroupCard(group, forceSolidGlass=sheetExpanded)`；两卡 `cardBackdrop = if (performanceMode && !forceSolidGlass) rememberSheetBackdropRenderer(...) else null`，并传 `forceSolidGlass`。因此：半展开+性能模式开→面板表面高斯玻璃；拖到/动画过展开进度50%→**无论性能模式是否开启**都纯色玻璃（跟随展开后不透明的 sheet 背景）；收回半展开→性能模式开恢复高斯、关恢复原实时玻璃。
- 按用户要求只做构建/安装/启动检查，未截图/未自己滑 sheet 验收。assembleRelease 成功；zipalign -P16 OK；最终 `wyu-sheetsolid-20261218-1433.apk` 7,038,599 字节 sha256 `d9cdac4d62a969f6baa405075369f568814c164656f6f1b22ff1676ab98f028b`；adb install -r 成功 lastUpdateTime14:33:22，pid29266，crash buffer 空。


## 32. 深色模式下展开体测 sheet 的纯色卡片调浅一档（14:38，产物 `wyu-darkcard-20261218-1438.apk`）

- **需求**：深色模式下刚回退的纯色卡片要和深色背景区分。问题在 `WyuGlass.Card` 的深色 `baseContainer = scheme.surfaceContainer`；展开后 sheet 背景是不透明深灰，同档容器色对比太低。
- **改法**：仅 `dark && forceSolidGlass` 时 `baseContainer = scheme.surfaceContainerHigh`（Material 深色 tone 更高一档，fallback 方案中约 #2C2C2E vs #242424；动态取色同样高一级），保持同色系同时拉开与深色 sheet 背景的明度差。普通深色 Card（预设壁纸的壁纸同源 glassStateColor、自定义实时/模糊卡、普通 surfaceContainer 底）不变；浅色仍 Color.White。`customTint` 判定仍排除 `scheme.surfaceContainer`，默认 `CardDefaults.defaultColors()` 的暗色值不会被误判为自定义 tint。
- **验证**：仅 assembleRelease / zipalign -P16 / install -r / 启动检查。最终 `wyu-darkcard-20261218-1438.apk` 7,038,599 字节 sha256 `f7bb2e48946a9878d119d18d46a0fdc2afdb0dfe7f37d9a7061dba162744b66c`，lastUpdateTime14:38:22，pid556，crash buffer 空。用户自验，没有自行切深色截图。


## 33. 路径3：所有 sheet 在 50% 档也取消玻璃（含体测卡片纯色）；路径4：菜单实时采样按需启动（14:47，产物 `wyu-opaque-lazy-20261218-1447.apk`）

### 路径3：sheet 50% 档与完全展开统一为不透明纯色
- 用户明确："做路径 3，取消 sheets 50% 状态下的玻璃效果包括里面的卡片，跟完全展开一致"。查库公开 API 没有 glassFraction 参数；`GlasmioBottomSheet` 依据 `LocalGlassAppearance.reduceTransparency` 决定 `opaqueSheet`。因此只在两个 `GlasmioBottomSheet` 调用的外层局部提供 `LocalGlassAppearance provides original.copy(reduceTransparency=true)`，让库走 `opaqueSheet` 的 systemBackground 实色路径（不采样 backdrop，不透明），**所有档位**生效而非仅 Large。
- 只让 sheet 外壳看到 reduced appearance：`topBar` 和 content 内重新 `LocalGlassAppearance provides originalGlassAppearance`，工具栏按钮/内容控件保持原样（等价于原来完全展开时的外观）。`LocalWyuSolidButtons provides true` 仍保留在 content 内，sheet 内按钮继续纯色。体测和电费充值两个 `GlasmioBottomSheet` 都套用（全工程只有这两处）。电费 sheet 内容用的是半透明 `Surface`（本来就没有模糊），保持和完全展开时一致；未额外改成 `WyuGlass.Card`。
- **体测卡片**：`PhysicalDetailSheet` 删除 `sheetExpanded` derivedState/参数，不再使用 `rememberSheetBackdropRenderer`、`LocalControlLensBackdrop`；`PhysicalSummaryCard`/`PhysicalGroupCard` 固定 `forceSolidGlass=true`、不传 liveBackdrop。即半展开50%与全展开均纯色玻璃，性能模式开关不再影响体测 sheet 卡片（它与之前“性能关=原实时、开=高斯”的旧行为不同，本次需求覆盖旧行为）。深色仍走上一轮 `forceSolidGlass` 的 surfaceContainerHigh 提亮；浅色白底。
- 移除不再用到的 collectAsState/derivedStateOf/remember 等 import。`WyuGlass.Card` 的 `forceSolidGlass` 现用于体测所有档位；其它页面卡片逻辑不变。

### 路径4：弹出菜单实时采样快照按需启动
- 新文件 `ui/WyuPopupCapture.kt`：`WyuPopupCapture`（`activeMenus` mutableIntStateOf、retain/release） + `LocalWyuPopupCapture` + `@Composable WyuPopupCaptureRetention(active)`（DisposableEffect：active=true 时 retain，离场/变 false release）。另有 `WyuPopUpButton<T>`，复制 GlasmioPopUpButton 0.1.7 的相同 UI/交互（强调色文字+chevron+GlasmioMenu+菜单项），但把 `expanded` 状态显式保留并调用 retention，使设置/电费的下拉菜单也能释放缓存。两个 call site 从 GlasmioPopUpButton 换成 WyuPopUpButton，删除旧 import；纯外观逻辑照旧。
- `WyuTopBarMoreMenu` 顶部调用 `WyuPopupCaptureRetention(show)`。
- `WyuPageScaffold`：`val popupCapture = remember { WyuPopupCapture() }; val popupCaptureActive = popupCapture.activeMenus > 0`；`rememberRasterizedBackdrop(backgroundBackdrop, enabled=popupCaptureActive)` 与 body 同理；`LocalWyuPopupCapture provides popupCapture` 加到已有 CompositionLocalProvider。菜单全关时库的 DisposableEffect 不挂 OnPreDraw 监听，两个低分辨率缓存对象仍存在但不逐帧计数/绘制；有菜单展开时 retain→activeMenus>0→重组启用监听；全部关闭或页面销毁后 release→enabled=false 摘监听。仍保留1/4实时低采样源和原菜单视觉；没做1/8降档。
- 注意首次打开菜单时 retain 在组合后触发父级重组，理论上刚开始的极短一帧可能仍用未刷新缓存；以后若用户反馈菜单第一帧不跟手，可考虑提前保留或在 onExpandedChange 回调用。关闭动画期间 show/expanded 立即 false 会停止刷新，关闭动画的短暂帧用最后快照。

### 验证
- 按用户要求只做构建、zipalign、安装、启动检查，未自己开 sheet/菜单截图验收。WSL `:app:assembleRelease` 成功（在仅调整源码注释前编译，之后只改注释未改字节码行为）；`wyu-opaque-lazy-20261218-1447.apk` 7,038,599 字节，sha256 `23a32e6d46ab50845335ccd693c60898cb1774190138c99896ec9fc93d17ba2e`；adb install -r 成功，lastUpdateTime 14:47:34，pid12358，crash buffer 空。


## 34. 通透度改两档（通透/着色）+ 通透档按路由生效（14:59，产物 `wyu-diff2-20261218-1459.apk`）

- **设置模型**：`WyuAppearance` 的 `glassDiffusion` 仍存 Float，但现在只存两档：`GlassDiffusionClear=0f`、`GlassDiffusionTinted=1f`；`0.5` 只是“通透档下二级页”的内部有效值。`_glassDiffusion` 初始从 `DefaultGlassDiffusion(.5)` 改成 `GlassDiffusionTinted`；`ensureLoaded` 用 `snapGlassDiffusion`：旧值 `<0.5` 归通透0，`>=0.5`（含旧“默认”0.5）归着色1；`setGlassDiffusion` 同样吸附到0/1保存。`isGlassTinted(value)` 判定阈值 `>= DefaultGlassDiffusion`。用户原先存0（通透）保持通透。
- **按路由生效**：新增 `WyuAppearance.effectiveGlassDiffusion(selected, isHome)`：
  - 着色档：所有页面 = `1f`（着色）。
  - 通透档：`home` = `0f`（强制通透）；其余二级页面 = `DefaultGlassDiffusion=0.5f`（统一默认）。
  MainActivity `WyuRoutePage` 每个 NavEntry 内 `collectAsState(glassDiffusion)`，算 effective 后 `CompositionLocalProvider(LocalGlassAppearance provides pageGlassAppearance)`；`pageGlassAppearance` 由当前 `LocalGlassAppearance` remember 并 copy 其余字段、仅替换 glassDiffusion。这样推拉转场两页各自值不串，home 内底栏/顶部玻璃/顶栏钮/菜单/弹窗都继承该页值；进入二级页自动 default，回 home 自动 clear（着色档全都1）。全局 GlasmioTheme appearance 仍用原始选中值0/1，路由覆盖负责分档。
- **高斯回退联动**：`WyuGlassFallback.rememberWyuDiffusionBlurDp()` 改读 `LocalGlassAppearance.current.glassDiffusion`（不再直接 collect 全局偏好），所以通透档二级页有效.5→`wyuDiffusionBlurDp`=20dp（静态预模糊盒半径按density算），着色档1→32dp；8dp 下限现在只在直接调用 helper 的其他场景有意义。体测 sheet 已纯色无高斯，不受影响。`performanceMode` 关时仍回原实时玻璃，但原实时的通透度也按路由 effective。
- **设置 UI**：删除三档 `GlasmioSlider`+刻度（依赖 DefaultGlassDiffusion/normalize/GlasmioSlider*/abs 的 import 清理）。卡片标题右侧 `glassDiffusionLabel` 改成只返回“通透/着色”；说明改为“两档调节：通透更清透，着色更接近磨砂玻璃”；选项用 `WyuFloatingTabs(options=listOf("通透","着色"), selectedIndex=isTinted?1:0)`；下方动态说明：着色→“当前：全部页面使用着色玻璃”，通透→“当前：首页强制通透，其余二级页面统一使用默认通透度”。
- **验证**：按用户要求只 assembleRelease / zipalign -P16 / install -r / 启动/pid/crash 检查，未自行切档截图。`wyu-diff2-20261218-1459.apk` 7,038,599 字节 sha256 `9b38628a0a46046de0a564604659de28f9aae3b5e8ec4e4128b28ebbcb894109`；lastUpdateTime14:59:17，pid21495，crash buffer 空。着色档“全页统一1”是对需求中未明说的着色档按自然语义实现；若用户希望 home 永远通透需再调。


## 35. 首页普通左滑转场冻结玻璃 + 着色档大幅降低采样分辨率（15:03，产物 `wyu-freeze-lowres-20261218-1503.apk`）

### 首页普通左滑转场停止动态玻璃（非卡片 morph）
- 首页 tabs 本来已无横向 pager（AnimatedContent 淡入淡出）；这里说的普通左滑是 `GlasmioNavDisplay` 的普通推入/弹出/侧滑转场（例如首页→设置/登录等未走 card morph 的页面）。
- 查库 `GlasmioNavDisplay`：`GlasmioNavDisplay` 给每个 targetScene 的 `sceneLifecycleOwner` 在 `transition.currentState == transition.targetState` 时 RESUMED，转场中设 STARTED。利用公开 `LocalLifecycleOwner.current.lifecycle.currentStateAsState()`：
  - 在 `MainActivity.WyuRoutePage` 计算 `homeGlassFrozen = route == "home" && lifecycleState != Lifecycle.State.RESUMED && !WyuMorphPageState.morphActive`。
  - 新 `WyuMorphState.LocalWyuHomeGlassFrozen` staticCompositionLocalOf{false}，由 WyuRoutePage 与 LocalGlassAppearance 一起下发；普通推/收、预测返回都覆盖，卡片一镜到底 morph 排除，停留首页始终实时。
- 冻结时 `pageGlassAppearance.reduceTransparency = base.reduceTransparency || homeGlassFrozen`：首页玻璃（底栏 GlasmioNavigationBar、顶栏玻璃钮、其它 GlassSurface）走库的 opaque 静态路径，停止实时 backdrop 采样；转场落定（RESUMED）恢复真实 appearance。`WyuPageScaffold` 中 `WyuTopBarMask active = topMaskActive && !homeGlassFrozen`，首页滚动后才出现的全宽渐进模糊在转场时也断开。
- **首页卡片**：`WyuPageScaffold` 现在始终预生成 home 的静态预模糊缓存（仅性能模式开、Custom 壁纸实际生成；预设纯色/性能关时 null）。常态 `blurCardBackdrop` 对 home 强制 null→首页实时玻璃卡；仅 homeGlassFrozen 时提供 raw fallback→首页卡片用静态预模糊位图，不再逐帧采玻璃。冻结时即使性能模式关也允许用缓存（`forceFallback=true`），因为这是转场性能需求。转场结束回 live。Warm cache 让冻结首帧有图可直接用（若首次生成未完成会先用 opaque chrome/纯色卡路径，不回 realtime）。
- 注意：这依赖 lifecycle STARTED 作为转场状态；普通推收已验证 API/编译，用户自验视觉。若某些系统 predictive back 取消瞬间未覆盖可后续补。

### 着色档性能：采样分辨率大幅降低
- **二级页静态高斯预模糊（performance mode on + Custom）**：新增 `wyuIsTintedDiffusion(d)` 阈值 `normalizeGlassDiffusion(d)>=0.85f`（有效档位中只有着色=1 命中；通透0/二级默认0.5不命中）。`wyuDiffusionBlurDownsample(d)`：着色档 `BlurDownsampleTinted=16`（1/16，90x200 @1440x3200），其它 `BlurDownsampleDefault=8`。`BlurKey` 加 `downsample`，`createWyuBlurBackdrop` 输出尺寸、盒半径计算 `(blurDp*density/downsample)` 均按新采样率；着色半径约8低分辨率像素×3 passes，物理模糊量仍≈32dp，但输出像素量从72k→18k（1/4），生成CPU/内存与卡片纹理采样都大幅下降。`rememberWyuBlurCardBackdrop` 新增 `forceFallback=false` 用于首页普通转场冻结绕开性能模式。
- **弹出菜单实时低采样（仅在菜单打开时）**：新 `rememberWyuPopupRasterBackdrop(source, enabled, renderScale)`（在 `WyuPopupCapture.kt`）复制库 `rememberRasterizedBackdrop` 的 OnPreDraw+CrossWindowBackdrop 逻辑，但 renderScale 由调用方定。`WyuPageScaffold` 按本页 `LocalGlassAppearance.current.glassDiffusion`：着色档 `0.125f`（1/8边长，像素量为原1/4），通透档二级0.5/默认仍 `0.25f`。两个 backdrop 各自仍共用 `popupCaptureActive` 的按需租约；缩放改变时重建 CrossWindowBackdrop（共享GraphicsLayer重录）。这替代了库固定0.25的 rememberRasterizedBackdrop 调用，移除其 import。
- 未降低的：原生 Glasmio 0.1.7 的 GlassSurface/GlasmioNavigationBar 内部采样率没有公开参数，首页常态实时玻璃、顶栏钮、悬浮分段/底栏原生管线仍按库规则；本轮降低的是 app 自有的静态预模糊位图和弹出菜单实时快照两个可调采样点。
- 验证：只跑 assembleRelease / zipalign -P16 / install -r / am start / pid/crash。`wyu-freeze-lowres-20261218-1503.apk` 7,038,599字节 sha256 `8d6dbac6e828c4d86ad939222a58323097bd2149b81dc075d2be55db3117c571`；lastUpdateTime15:03:45 pid25462 crash buffer空。用户自验，未截图。


## 36. 首页普通转场冻结改为整页静态位图：保持原玻璃观感（15:11，产物 `wyu-freeze-static-20261218-1511.apk`）

- **修正上一轮**：用户指出“停止动态玻璃，但是要保持玻璃观感，使原来的玻璃静止”。上一轮 `homeGlassFrozen` 时把 `LocalGlassAppearance.reduceTransparency=true`、首页卡切静态模糊、top mask 断开，观感变成纯色/回退玻璃，不符合。本轮完全撤掉这些观感降级路径：删除 `LocalWyuHomeGlassFrozen` 及 provider；`WyuRoutePage` 不再修改 `reduceTransparency`；`WyuPageScaffold` 恢复仅二级页生成/下发 fallback，`WyuTopBarMask active=topMaskActive` 不再因 home 冻结关闭；`WyuGlassFallback.rememberWyuBlurCardBackdrop` 移除刚加未用的 `forceFallback` 参数，只受性能模式门控；首页常态与转场时 appearance/卡片/所有玻璃参数都是原样。保留上一轮着色档低采样优化（1/16 静态预模糊、1/8 菜单快照）。
- **新实现 `MainActivity.WyuFrozenHomeHost(active, modifier, content)`**：普通导航 transition 检测仍用 `homeGlassFrozen = isHome && lifecycle != RESUMED && !WyuMorphPageState.morphActive`（普通 push/pop/predictive back；卡片 morph 排除）。
  - 外层 `Box(fillMaxSize().drawWithContent { ... })` 包含整个 HomeScreen（top bar、bottom GlasmioNavigationBar、首页实时玻璃卡片、top mask 全部在内）。
  - `active=false`：直接 `drawContent()`，首页始终是原来的实时玻璃（包括性能模式开 Custom 仍 live，不再预热 static fallback）。
  - `active` 首次 true：`rememberGraphicsLayer` 正常 `drawContent()` 录进整页 layer（这一帧就是冻结前一刻的原实时玻璃），`recorded=true` 后 `drawLayer(layer)` 重放；同时 `LaunchedEffect(active)` 等第一帧录完后 `layer.toImageBitmap()` → `snapshot: MutableState<ImageBitmap?>`，以后只 `drawImage(snapshot)`。子级 GlassSurface/NavigationBar 的 backdrop 采样、折射、mip/缓存更新完全不再绘制；画面就是原始玻璃的像素，不换材质、不改色、不退纯色。位图就绪前短暂重放同一 DisplayList（内容已是静态录制），最多重试12帧，失败则继续用 layer 重放仍能保持视觉。
  - `active=false` 时 effect 清空 snapshot、recorded；转场落定回实时绘制。`rememberGraphicsLayer`/`ImageBitmap` 随 composition 释放，取消转场自动清理。新增 import `androidx.compose.ui.graphics.ImageBitmap`、`androidx.compose.ui.graphics.layer.drawLayer`（活动已有 rememberGraphicsLayer/drawWithContent/toImageBitmap）。
- **验证/安装**：仅 assembleRelease / zipalign -P16 / install -r / am start / pid/crash；用户自验，没有自行截图/滑动。`wyu-freeze-static-20261218-1511.apk` 7,038,599字节 sha256 `edb9ba470f9c0a85d62bb6cd90cf79ffded95712793fa680591042c7b3d6ad38`；lastUpdateTime15:11:25，pid32319，crash buffer空。上一版 `wyu-freeze-lowres-20261218-1503.apk` 的首页纯色冻结已作废，着色低采样仍在。


## 37. 性能模式卡片高斯模糊去除边缘高光（15:13，产物 `wyu-norim-20261218-1513.apk`）

- 用户："性能模式的卡片高斯模糊去除边缘高光"。
- 只改 `WyuGlassFallback.WyuBlurGlassCard`：删除 `rimColor`、`outline = shape.wyuOutlinePath(...)`、`rimWidth`、`drawPath(outline, color=rimColor, style=Stroke(0.9dp))`，移除不再用的 `Stroke` import；KDoc 更新为无边缘描边高光。保留预模糊底图、`tintColor`淡玻璃底、顶部白色柔光渐变、圆角、点击/内边距。只在性能模式自定义壁纸非首页卡片生效；预设纯色卡、首页实时卡、其它 live 玻璃不变。
- assembleRelease 成功；zipalign -P16 OK；最终 `wyu-norim-20261218-1513.apk` 7,038,599B sha256 `142b3a22c8842063136a3dec7039e9ed8aa5f01b623b22af148fd2f88f8a10f7`；install -r 成功 lastUpdateTime15:13:23 pid4327 crash空。用户自验，只构建安装启动。


## 38. 性能模式改半透明卡、Me/Settings 间距统一、首页三页大卡强制通透（15:20，产物 `wyu-clear3-20261218-1520.apk`）

### 性能模式：高斯模糊卡 → 轻量半透明卡
- `WyuGlassFallback.kt` 从 ~360 行精简重写：彻底删除 `WyuBlurCardBackdrop`、预模糊位图生成/BlurCache/1/8·1/16 采样/dp 映射/高斯盒模糊代码，以及 `LocalWyuBlurCardBackdrop`。仅保留 `wyuIsTintedDiffusion`（弹窗采样降档仍用）和新的布尔 `LocalWyuTranslucentCards`。
- `WyuPageScaffold` 计算 `translucentCards = performanceMode && customWallpaper != null && morphRoute != null && morphRoute != "home"` 并下发 `LocalWyuTranslucentCards`；不再读取/生成任何模糊位图。
- `WyuGlass.Card` 的条件 fallback 改调 `WyuTranslucentGlassCard`（同原 guard：liveBackdrop/forceSolid/glassChildren/onLongPress/solidButtons 排除）。新卡只 `drawBehind { drawRect(tintColor.copy(alpha)) + drawRect(sheen) }`，无 backdrop 采样/无描边：默认浅色近白 alpha0.70，默认深色 surfaceContainer alpha0.60，显式 tint 彩色卡深.62/浅.60；保留圆角、点击语义、内边距、文字色、顶部 sheen、内部按钮纯色。即直接让原始壁纸透过卡片，不再预模糊。
- 设置「性能模式」说明改为“二级页面卡片使用半透明底色，降低实时玻璃开销；关闭后恢复原来的实时玻璃”；`WyuAppearance` setter/flow 注释同步。首页/预设纯色/性能关的实时卡路径不变。

### 通透度间距 / Me 与 Settings 卡片内容留白统一
- Settings：深浅色模式卡与通透度卡之间原来没有 Spacer，现加 `Spacer(Modifier.height(12.dp))`，与其他卡片间隔一致。
- 把 0815 的“我的/设置纵向压缩（12/14dp）”还原为其他页面/CardDefaults 的 **20dp 内边距**：
  - MeScreen：登录卡 h24/v18→`padding(20.dp)`；未登录 Info Column h20/v14→`padding(20.dp)`；已登录个人资料 Row 与教务 Info Column h20/v14→`padding(20.dp)`。分隔线 vertical14保留。
  - SettingsScreen：深浅色模式 Row top/bottom12→20（保留 start20/end14 给右侧下拉）；通透度、字号、取色方案、背景亮度 Column 原 h20/v12→`padding(20.dp)`；性能模式/HDR/演示模式/检查更新/GitHub Row 原 h20/v14→`padding(20.dp)`。页外层仍 h20+Spacer12。
- 同步「通透度」副标题：“…；首页始终保持通透”；着色时状态说明改“当前：首页保持通透，其余二级页面使用着色玻璃”。

### 首页三页大卡片强制通透（覆盖着色档）
- 用户追加：“首页的三个页面全部大卡片强制通透跟小卡片保持一致”。修改 `WyuAppearance.effectiveGlassDiffusion`：**isHome 永远返回 GlassDiffusionClear(0)**，与 selected 无关（常用/更多/我 都走 route=="home"）；其余二级页：selected 着色→1，通透→DefaultGlassDiffusion0.5。即着色档现在只影响着色二级页，Home 的实时玻璃大卡不再变浑，与顶栏钮/底栏/小控件一致。`WyuRoutePage` 的 per-route LocalGlassAppearance 机制沿用，MainActivity 注释更新。着色档弹窗低采样/静态预模糊仍只在二级页（home effective0，不会误判 tinted）；全局 GlasmioTheme 对 home 外的根仍 raw，但 home subtree 覆盖0。

### 验证
- WSL `:app:assembleRelease` 成功；zipalign -P16 OK；install -r 成功。`wyu-clear3-20261218-1520.apk` 7,022,215字节 sha256 `5a319bfe54a578568bbd073eb60593f0a760d9ece586b99437f89d89afa29394`；lastUpdateTime15:20:59 pid13867 crash buffer空。用户自验，未截图/操作设置。


## 39. 修正卡片密度/首页强制通透失效；半透明卡透明度可调并按通透玻璃平均色提亮（15:28，产物 `wyu-density-clear-20261218-1528.apk`）

用户反馈：“卡片排版完全没变，为什么「我」与「设置」的卡片这么大，内容的四周间距大，内容密度低，要改的跟其他界面一样；首页三页大卡片强制通透完全不生效；半透明卡片给出透明度调节，然后取色参考通透玻璃的平均取色浅一点”。上一节理解错了两点，本轮修正：

### 「我」/设置卡片真正变紧凑
- 上轮把内边距从压缩后的12/14反向设成20，导致卡片更大，方向错误。本轮按其他主页面常见尺寸改为：**页面左右卡片外边距/列表 padding 20→16dp**（含 Settings WallpaperPicker 滚动条与 Me 外层 Column），**卡片内容内边距统一 horizontal16dp、vertical14dp**（Me 登录/资料/Info、Settings theme/通透度/性能/HDR/字号/演示/取色/更新/GitHub/亮度全部）。Settings 深浅色 Row start16/end14（保留右侧下拉空间），top/bottom14。卡片之间的 Spacer12 与 Me outer spacedBy14、Me 分隔线vertical14保留。较上轮每边显著收紧，不再用20dp大留白。
- Settings 性能模式卡改为 Column：原 Row（标题+说明+Switch）下方增加“卡片透明度”行、Slider 和解释。Slider 仅性能模式开启时 enabled；取值范围 15%–70%，默认32%（即底色alpha68%）。文字“数值越高，壁纸透出越多；底色参考通透玻璃的平均取色并提亮”。

### 首页三页大卡片强制通透真正生效
- 根因：上轮仅把 `effectiveGlassDiffusion` 设为0，但 `WyuGlass.Card` 仍用 `NavigationGlassMaterial.RegularMedium`，其自带 faceFill/亮度 roll-off/饱和度等仍显得着色/厚；且预设壁纸下 `solidGlass=true` 根本不走玻璃材质，所以“完全不生效”。
- 修正 `WyuGlass.Card`：`homeForceClear = LocalWyuMorphRoute.current == "home"`（常用/更多/我共用 home）；home 且无 liveBackdrop 时 `material = NavigationGlassMaterial.Clear`（真正 Clear 配方：faceFill=0、rollOff=0、仅清透折射/饱和度），其它页仍 RegularMedium。`solidGlass` 对 home 强制 false（除 forceSolid/live 特例），**即使预设壁纸，首页大卡也走实时 Clear 玻璃**，不再被 solidColor 纯色路径截走。`exportCardLens` 对预设 home 且无 glassChildren 仍不导出，保持轻量。非 home 预设仍纯色；性能模式仍不影响 home。
- 颜色/通透度：home 仍 effective diffusion0；无需 clearance 之外的色调整。

### 半透明卡透明度持久化 + 壁纸平均取色提亮
- `WyuAppearance` 新 `translucentCardTransparency: StateFlow<Float>`；prefs key `translucent_card_transparency`，默认0.32，范围 `TranslucentCardTransparencyMin=0.15f .. Max=0.70f`。`ensureLoaded` coerce读回；新 `setTranslucentCardTransparency(context,value)` coerce/存/即时更新 StateFlow，不重建 Activity。`WyuTranslucentGlassCard` collectAsState，`tintAlpha=(1f-transparency).coerceIn(0.10f,0.95f)`，拖动实时生效；显式 tint 的彩色卡也遵循同一透明度。
- **取色**：`WyuGlassFallback.kt` 新增 `wyuAverageWallpaperColor`：对当前自定义壁纸 ImageBitmap 以最多约48×48均匀取点求RGB平均（作为通透玻璃看到的综合平均色近似）；先叠当前主题亮度对应的压暗量 `wyuCustomWallpaperDim`，再 `wyuLightenedGlassTint` 向白提亮：深色 lift=.40、浅色=.55，保留壁纸色相但底色比原通透平均色浅。`computedTint=remember(customWallpaper,dark,brightnessLight,brightnessDark)`，普通卡使用它；显式 `tint` 彩色卡优先保留指定色；自定义图不可读时回退原 light近白/dark surfaceContainer。两个廉价 drawRect保持：半透明提亮底色 + 原顶部柔光；无高斯、无backdrop、无描边。

### 验证
- WSL assembleRelease成功；zipalign -P16 OK；install -r成功。`wyu-density-clear-20261218-1528.apk` 7,022,215B sha256 `dc882ac9f90bb23675121f35248dcc5061919ebfc80dd0dd5760a01bc0386ed2`；lastUpdateTime15:28:33 pid21637 crash空。仅构建/安装/启动，用户自验，未截图。此次明确修正上轮无效项：Clear材质 + 预设壁纸不截断 + 更小边距。


## 40. 首页大卡通透度微调为与底栏同一原生配方（15:31，产物 `wyu-matchbar-20261218-1531.apk`）

- 用户：“微调跟底栏通透度保持一致”。查库：`WyuNavigatorBar`→`GlasmioNavigationBar` 的 `navigationGlassBackground` 没传 `material`（null），`NavigationMaterialRecipe.resolve` 走自动尺寸的原生导航玻璃；home 的有效 `glassDiffusion` 已是0，与底栏同一 LocalGlassAppearance。上轮 home 大卡传 `NavigationGlassMaterial.Clear`，Clear 比底栏自动配方更清（饱和度1.06/白1.08/rolloff0），视觉不完全一致。
- 修正 `WyuGlass.Card`：homeForceClear && liveBackdrop==null 时 `material = null`（不再 Clear，也不 RegularMedium），其余保持 `NavigationGlassMaterial.RegularMedium`。这样大卡与底栏共用自动尺寸原生配方、glassDiffusion0、默认 alpha multiplier1.25；faceFill/roll-off/饱和度/折射一致。home 预设壁纸仍不走 solidGlass、liveBackdrop原样；其它页/半透明卡不变。注释/KDoc同步。
- assembleRelease成功；`wyu-matchbar-20261218-1531.apk` 7,022,215B sha256 `154513ca7150f7dd41561e4ed02c55893715c0da000fafbfb94defc50cbe7ba0`；zipalign OK，install -r成功 lastUpdateTime15:31:03 pid23874 crash空。只构建安装启动，用户自验。


## 41. 回退首页三页大卡强制通透；大卡片原生 GlassSurface 采样分辨率再减半（15:43，产物 `wyu-nativelowres-20261218-1543.apk`）

用户：“回退首页三页大卡片强制通透修改；完成4. 大幅降低采样分辨率”。第4项即上节方案：原生 GlassSurface backdrop 以更低分辨率采样，轮廓/文字/高光保持原生。

### 回退强制通透（恢复 3c2990f 的两档路由行为）
- `WyuAppearance.effectiveGlassDiffusion` 恢复：selected 着色→所有页面1；selected 通透→home0、其它二级页 Default .5。不再让 home 无视着色档。
- `WyuGlass.Card` 删除 `homeForceClear`、material=null/Clear 特判、预设 wallpaper 也 live 的特判；恢复 `solidGlass = liveBackdrop==null && (forceSolidGlass || wallpaper != Custom)`、`material=NavigationGlassMaterial.RegularMedium`。首页Custom在通透档仍 diffusion0，着色档会随 selected 变1；预设仍solidColor；其它二级实时卡行为也恢复。
- Settings 副标题去掉“首页始终保持通透”；着色状态说明恢复“当前：全部页面使用着色玻璃”。MainActivity/WyuGlass KDoc/WyuWallpaper 注释同步。**半透明性能卡、透明度滑条、平均色提亮、紧凑间距、转场静态位图、底栏/小控件均未动。**

### 原生 GlassSurface 低分辨率采样（需要本地补丁 Glasmio）
- 查库现状：`GlassSurface` 的合法采样区间原为 `0.25f..1f`（SamplingPolicy.kt），`navigationGlassCaptureScale(minDimDp)` 对合格形状返回 `(50/minDim).coerceIn(.25,.5)`，所以原来大卡实际已是1/4~1/2；只改 app 的渲染参数无法更低。且原 `GlassSurface`/`navigationGlassBackgroundResolved` 没有对外采样倍率。
- 在 `本地 Glasmio 仓库`（独立仓库，分支 main，补丁提交 `10ccfac`，未推送上游）：
  - 新 `glasmio-glass/.../glass/GlassSamplingQuality.kt`：`val LocalGlassSamplingScaleMultiplier = compositionLocalOf { 1f }`，0.25..1合法乘数，默认1保留原行为。
  - `GlassSurface.kt`：读取/清洗乘数（有限、coerce 0.25..1）；thread 到内部 `navigationGlassBackgroundResolved(samplingScaleMultiplier=1f)` 并加入 remember keys；samplingScale lambda 改为 `navigationGlassCaptureScale(minDim/density)*samplingScaleMultiplier`（eligible 才乘）。这是仅玻璃的局部 CompositionLocal，不改现有 public 方法签名；GlassBottomBar/Button 等未提供该 local 继续乘1。
  - `render/SamplingPolicy.kt`：`resolveBackdropSamplingScale` 下界 `0.25f→0.125f`，允许最终效果纹理采到1/8（注释同步）。其它调用仍请求原比例，不受影响。
- **本地发布**：机器只有JDK17，glasmio-src原要求JDK21且缺NDK/CMake；临时把编译 options 改17、复用官方0.1.7 AAR里未改动的原 `.so`（C++源码未改）放在默认 jniLibs 构建，补全 `licenses/Apache-2.0.txt` 后运行 `:glasmio-glass:publishToMavenLocal` 成功（之后已还原临时 build.gradle/build.gradle.kts/license/jniLibs，glasmio-src只保留 runtime源码3文件提交）。本地 `~/.m2/repository/io/github/neoruaa/glasmio/glasmio-glass/0.1.7/glasmio-glass-0.1.7.aar` 2,082,413B sha256 `4640a4a0f5e53ad08101faf7706eb6cb10a9f5ceb7c95982de50833b0ebd2690`，含新 GlassSamplingQualityKt.class 与原四ABI `.so`；Gradle/app未见冲突。
- Wyutools `settings.gradle.kts` dependencyResolutionManagement.repositories 最前加 `mavenLocal()`，让同坐标0.1.7优先取本机补丁版本（其它 Glasmio 模块仍用官方缓存）。**注意：这依赖本机 mavenLocal 补丁 AAR；换机器/清 ~/.m2 后要重打/发布该补丁，或后续把改动合入Glasmio上游发布新版本。** 本机 app compileReleaseKotlin 成功解析新 `LocalGlassSamplingScaleMultiplier`，确认用的不是官方旧 AAR。
- App `WyuGlass.kt`：新常量 `WyuLargeCardSamplingScaleMultiplier=0.5f`；在 `WyuGlass.Card` 的 `GlassSurface` 外 `CompositionLocalProvider(LocalGlassSamplingScaleMultiplier provides .5f)`（同卡内容也在作用域内）。这样原自适应1/4~1/2 → 最终1/8~1/4；GPU侧效果纹理面积约降到原来的1/4。仅 WyuGlass.Card 的实时玻璃路径（大/中卡片），不改底栏、顶栏按钮等小控件；`solidGlass` 不采样的卡片自然无影响。圆角/轮廓/文字/高光仍按库的原生分辨率输出，不改布局/颜色/交互；性能收益未做Perfetto量化，用户自验观感与流畅度。

### 验证
- `:app:assembleRelease`成功；zipalign -P16 OK；install -r成功；am force-stop/start后pid628存活，crash buffer空。最终 `wyu-nativelowres-20261218-1543.apk` 7,038,831B sha256 `f29d4d6a6ed98e4425cc6c2d8abaed48d034ca24f4529edbc2f7c459677e79cb`；lastUpdateTime15:43:48。仅构建/安装/启动，用户自验视觉与性能。


## 42. 去除性能模式；恢复 main 的卡片主题设置（仅卡片作用域），液态→通透玻璃（15:50，产物 `wyu-cardtheme-20261218-1550.apk`）

### 去除性能模式/半透明回退
- `WyuAppearance` 删除 `performance_mode` key、DefaultPerformanceMode、`_performanceMode/performanceMode/setPerformanceMode`；同时删除性能模式的透明度 `translucent_card_transparency`/默认0.32/范围15–70/StateFlow/setter。旧已存prefs忽略不回读，无迁移副作用。
- SettingsScreen 删除整个「性能模式」卡（Switch+卡片透明度 Slider+说明）；WyuChrome 删除 translucentCards 计算与 `LocalWyuTranslucentCards` provider；WyuGlass.Card 删除 WyuTranslucentGlassCard fallback 分支；`WyuGlassFallback.kt` 的半透明平均色/可调alpha实现全部被下面的 Default 主题实现替换。全工程 grep 无 performanceMode/translucentCardTransparency/WyuTranslucentGlassCard 引用。

### 恢复 main 的主题设置 → 只作用于卡片
- 新 `WyuCardTheme.kt`（main 原文件早已被分支删）：枚举名保留旧存储兼容，`Default` / `Clear` / `SoftGlass`；`Clear` 是原 `Liquid` 改名，UI标签 **通透玻璃**；其余标签 **默认 / 柔光玻璃**。`WyuAppearance` 恢复 `KeyCardTheme="card_theme"`、`_cardTheme = MutableStateFlow(WyuCardTheme.Default)`、`cardTheme`、`setCardTheme(context,theme)`；ensureLoaded 读 main 迁移：存 "Liquid"/"Clear"→Clear，"SoftGlass"→SoftGlass，其余/未存→Default。不重新引入 Miuix 依赖或已删的 SoftGlassAdvanced/Liquid引擎。
- SettingsScreen 深浅色模式卡之后插入「主题」卡（同其他卡16dp gutter/h16v14、SettingDropdown 展示三项）。副标题：`${cardTheme.summary}；仅作用于卡片，其它控件保持原有玻璃`。卡片选项 summary：默认“磨砂壁纸底，柔和耐看”，通透玻璃“清透的原生玻璃卡片”，柔光玻璃“实时的着色玻璃卡片”。
- **`WyuGlass.Card` 是唯一读取 cardTheme 的地方**（仅表面玻璃渲染）：
  - `Default`：恢复 main 默认主题对应的磨砂卡片观感。分支没有 Miuix textureBlur，复用本分支早先的静态高斯壁纸卡实现（2ba7ff0 无描边版本，含静态壁纸预模糊/低采样/BlurCache/tint/sheen；当时为性能模式，现改由主题驱动）。`WyuPageScaffold` 当 cardTheme==Default 且有自定义壁纸时（所有路由，包括 home）提供 `LocalWyuBlurCardBackdrop`，`rememberWyuBlurCardBackdrop(enabled,source,dark,dim,diffusion=DefaultGlassDiffusion)`，去掉performanceMode门控，固定默认强度20dp/1÷8采样。Card在 Default+非liveBackdrop+非forceSolidGlass+非glassChildren+无onLongPress+非solidButtons 时调用 `WyuBlurGlassCard`（无rim）；预设壁纸仍走原来的 solidColor；这些guard外回退到现有原生路径。
  - `Clear`（通透玻璃）：卡内局部 `LocalGlassAppearance` 将 glassDiffusion 固定0，`themedLiveGlass` 时 material=NavigationGlassMaterial.Clear；即使预设壁纸也走实时原生 Clear。只在 `liveBackdrop==null && !forceSolidGlass` 生效；体测sheet forceSolid仍纯色。
  - `SoftGlass`（柔光玻璃）：卡内局部 appearance glassDiffusion固定1，material=RegularMedium；预设壁纸也走实时着色玻璃。
  - 其它控件（顶栏圆钮/底栏/顶栏分段/弹出菜单/对话框/sheet外壳/按钮等）不读 WyuCardTheme，继续走原 route LocalGlassAppearance/全局两档着色-通透与各自材质；本主题不改全局 `_glassDiffusion` 状态。首页普通转场静态位图冻结仍按原逻辑（现在捕获的是各主题下的 home 外观）。
  - 上轮原生大卡采样乘0.5的 `LocalGlassSamplingScaleMultiplier` 仍保留在 WyuGlass.Card 的原生 GlassSurface 外层，作用于 Clear/SoftGlass/Default未被静态回退接管的原生路径；底栏等仍1。

### 验证
- WSL `:app:assembleRelease` 成功（依赖本机 patched glass mavenLocal仍在）；zipalign -P16 OK；install -r成功；冷启后 pid12997存活 crash空。`wyu-cardtheme-20261218-1550.apk` 7,038,831B sha256 `74e753fa896839c463fd4afbcdabd9b81a368be98932f8d272f723c000e0232a`，lastUpdateTime15:50:31。只构建/安装/启动，用户自验主题切换/视觉；没有自行操作设置。


## 44. 去除通透度设置卡；玻璃档位完全由主题（默认/通透/着色）决定（15:55，产物 `wyu-theme-final-20261218-1555.apk`）

用户追加：“通透度设置卡片去除”。第43节已让Clear/SoftGlass主题覆盖整页玻璃，旧两档偏好成了重复状态；本轮删UI并清掉隐藏状态。

- SettingsScreen 删除「通透度」整张 Card（标题/标签/两档 WyuFloatingTabs/状态说明），同时删除其上/下一个重复 Spacer 只保留主题与HDR之间一个12dp间距；删 `glassDiffusionLabel` helper和 `glassDiffusion` collect。
- `WyuAppearance` 删除 `KeyGlassDiffusion="glass_diffusion"`、`_glassDiffusion/glassDiffusion` StateFlow、GlassDiffusionClear/Tinted、snap/isGlassTinted/effectiveGlassDiffusion、ensureLoaded读取与setGlassDiffusion整个setter。旧存prefs忽略。其它设置（主题/深浅/HDR/取色/字号等）不动。
- `Theme.kt` 移除全局glassDiffusion collect，GlasmioTheme根默认 appearance glassDiffusion=1f（tinted）；路由内部由WyuRoutePage提供最终值。
- `MainActivity.WyuRoutePage` 最终直接由 cardTheme 决定全页：
  - `WyuCardTheme.Clear`（通透）：home→0f，其它二级→`DefaultGlassDiffusion=0.5f`；整页卡片、按钮、顶栏、底栏等所有玻璃一起回到旧液态玻璃通透档（RegularMedium，非完全透明Clear材质）。这一路由逻辑接替已删的 effectiveGlassDiffusion 旧偏好算法。
  - `WyuCardTheme.Default`（默认）和 `WyuCardTheme.SoftGlass`（着色）：页面/控件 diffusion=1f（着色）。Default仅卡片额外走main静态高斯磨砂（custom wallpaper fallback），其它玻璃着色；着色主题下卡片和整页其它玻璃都着色。
- `WyuGlass.Card` 无局部appearance覆写，material始终RegularMedium；Default自定义壁纸仍沿用LocalWyuBlurCardBackdrop；Clear/SoftGlass预设壁纸也实时（themedLiveGlass）。原生大卡采样×0.5仍生效。WyuCardTheme KDoc改为最终语义。至此旧「通透度」用户界面/偏好完全移除，不再有隐藏冲突。
- 验证：assembleRelease成功；zipalign -P16 OK；install -r成功 lastUpdateTime15:55:58 pid19187 crash空；`wyu-theme-final-20261218-1555.apk` 7,038,831B sha256 `8eb0bab71a18688d021b14d6941c35e37ab587686ad1f72a960f88b22c4d022b`。只构建安装启动，用户自验。


## 45. 体育馆预约：体育项目改卡片、场馆明细/预约详情改 sheets（16:09，产物 `wyu-gym-sheets-20261218-1609.apk`）

- 新 `GymSheets.kt`：`GymSportGroup(title, venues)`，`groupGymVenuesBySport` 取有可约时段的 venues 按 `sportName`（空则 venueType/name兜底）聚合，slotCount合计，按名称排序。`GymSportProjectCard` 是可点 `WyuGlass.Card`（insideMargin16dp）：篮球图标块 + 项目名 + “N 个场馆 · M 个可约时段” + 右箭头。
- `GymScreen.VenueTab`：删除原体育项目筛选 chips（VenueFilterRow/VenueChipReveal及常量和相关动画）与逐场馆列表，改为日期行 + 每个项目一张卡；保持日期切换刷新入场动画；空态改为“当天暂无可预约的体育项目，试试其它日期”。`GymContent` remember(ui.venues) 分组，点击项目设置 projectSheetTitle/projectSheetVisible，打开 `GymVenueSheet`。
- `GymVenueSheet`：`GlasmioBottomSheet`半展开起，topBar `GlasmioSheetTopToolbar(title=项目名)` + 关闭玻璃钮；`edgeProgress=rememberGlasmioHeaderScrollEdge`驱动topBarBlurProgress；内容LazyColumn 16dp边距，标题行日期/场馆数/可约时段总数，然后每 venue 一张 `VenueCard`（forceSolidGlass=true，insideMargin h16/v14）。点选择时段进入原 SlotPickerDialog → BookingDialog，流程不变。sheet隐藏时保留title以完成退场。滚动到新项目时列表回顶。
- `RecordsTab`：去除原学期 inline 展开动画/deck（AnimatedVisibility、SemesterDeckCard、 rebound 逻辑及大段常量都清理）；每个 `SemesterHeader` 现在是可点卡（箭头→），点击打开 `GymRecordDetailsSheet`，内展示学期标题/总时长/抵消公里/场数，以及该学期所有 `RecordCard`（forceSolidGlass=true，insideMargin h16/v14），每张保留状态pill、时长、申请时间、违约、取消预约按钮。取消仍走原 `WyuConfirmDialog`；sheet留在确认框下方，取消成功记录刷新后自动更新/关闭。
- 保留原 ViewModel sportFilter API未删但页面不再使用；`offsetKm`改internal供GymSheets.kt复用；`SemesterGroup`internal；修正首次编译新增文件缺height import后通过。仅构建/安装/启动验证，用户自验UI。

## 46. sheets恢复顶部渐进模糊+玻璃按钮；选择时段弹窗不关场馆sheet（16:13，产物 `wyu-gym-sheets2-20261218-1613.apk`）

- 原因：之前所有 opaque sheet 都在 GlasmioBottomSheet 外层把 `LocalGlassAppearance.reduceTransparency` 设true。库 `IosSheets` 的 `val appearance=LocalGlassAppearance.current` 因此 usesBackdrop=false：`GlasmioSheetSurface`虽不透明了，但 `if(appearance.usesBackdrop && topBarBlurProgress>...) progressiveBlurBackdrop`整段被跳过，顶部渐进模糊消失；玻璃钮也受降级为纯色观感。外层恢复局部appearance只能救内容，救不了库内对sheet外观的判断。
- 本地 Glasmio 补丁（`本地 Glasmio 仓库`，独立仓库 main 提交 `abd7535`，未推上游）：新 `glasmio-ui/.../GlasmioSheetSurfaceOptions.kt` 公开 `LocalGlasmioSheetOpaqueBackground = staticCompositionLocalOf { false }`；`IosOverlays.GlasmioSheetSurface` 的 opaqueSheet 计算改为 `opaqueBackgroundRequested || !appearance.usesBackdrop || glassFraction<=.001`，opaqueRequested captured/remember key。仅sheet表面读它。这样可强制不透明systemBackground，同时不改变appearance.usesBackdrop（仍true）→ `GlasmioBottomSheet`正确创建chromeBackdrop/captureEnabled，顶部渐进模糊按edgeProgress照常工作，玻璃按钮也走原材质；sheet内卡片仍forceSolidGlass，内容LocalWyuSolidButtons只作用于内容区不污染顶栏。
- 临时恢复JDK17/原.so构建准备 publish `:glasmio-ui:publishToMavenLocal` 成功；随后已还原glasmio-src临时 build.gradle/jniLibs，只留源码两文件提交。本机 `~/.m2/repository/io/github/neoruaa/glasmio/glasmio-ui/0.1.7/glasmio-ui-0.1.7.aar` sha256 `544ce62f232420136210e650bf6546092778b440a39899f15a36aa868df43246`（与之前本地glass补丁共同被 mavenLocal 优先解析）。换机/清m2需重打或上游合入。
- App：PhysicalDetailScreen、ElecScreen RechargeDialog、GymSheets 的 Venue/Record 两个sheet 都把外层 `LocalGlassAppearance provides original.copy(reduceTransparency=true)` 替换为 `LocalGlasmioSheetOpaqueBackground provides true`，恢复 import；topBar/content 原appearance provider保留，body仍 LocalWyuSolidButtons true；物理/电费/体育馆三个sheet统一恢复渐进模糊+玻璃按钮，外壳仍不透明纯色。
- 用户追加“选择预约时间弹窗不要把sheet关掉”：GymContent `GymVenueSheet.onSelectSlots` 删除 `projectSheetVisible=false`，只设 slotPickerTarget=venue；SlotPickerDialog叠加在sheet上，取消/选择后均不先关闭场馆sheet；选择slot后BookingDialog也叠在原sheet上，原流程不变。
- 最终验证：assembleRelease成功；zipalign -P16 OK；install -r成功 lastUpdateTime16:13:12 pid2497 crash空。`wyu-gym-sheets2-20261218-1613.apk` 7,038,831B sha256 `6b894c1537f793655e106b2cdef0e446c1c3123435c3fa27196ecb6e9cb07b9e`。只构建安装启动，用户自验。


## 47. 单一默认壁纸（demo配色/纯色卡）＋默认壁纸固定默认主题且全玻璃通透＋工具首页去横向转场（19:29，产物 `wyu-defaultwall-20261218-1927.apk`）

用户连续要求：①“默认壁纸全部删掉，留一个默认，背景颜色参考demo的，默认壁纸默认主题下卡片为纯色卡片不要玻璃，参考demo的卡片；默认主题的底栏单独开通透档玻璃；完全去除每个工具首页的横向转场动画，防止一镜到底动画过程中意外触发横向转场动画（设置，常用卡片页面除外，并单独恢复这两个页面的右滑退出手势）”；②“默认壁纸取消主题设置，只使用默认主题，并且所有玻璃组件改成通透档”。

### 默认壁纸归一
- `WyuWallpaper` 删除 Mist/Jade/Dusk/Aurora，只剩 `Default("默认")` 与 `Custom("自定义")`（相册自定义仍保留）。旧prefs里的四个旧名字读取找不到→默认；自定义无图也回默认；默认flow/Local初值都改Default。
- `wyuDefaultWallpaperColor(dark)`：**浅色 #F2F2F6，深色黑**，取自 Glasmio demo `LocalGlassColors.groupedBackground`；`backgroundStops` 返回相同颜色的平直梯度，页面背景由 WyuPageScaffold/Home 直接画纯色。`wyuDefaultSolidCardColor(dark)`：**浅色白，深色 #1C1C1E**，取自 demo `elevatedBackground`/GlasmioCard。
- 为了不把旧主题主色/按钮配色一起冲掉，Default 壁纸的 `seedColor/glassStateColor` 继续用原晨雾那组蓝色源作为 palette/纯色按钮代表色（不影响新的背景/普通卡片纯色）；自定义仍用 monetSeed。设置里“莫奈取色方案”等未动。

### 默认主题＋默认壁纸的纯色卡 / 主题设置条件
- `WyuGlass.Card` 在 `cardTheme==Default && wallpaper==Default && liveBackdrop==null && onLongPress==null && !forceSolidGlass` 时走新 `WyuSolidDefaultCard`：普通 Box + clip(shape) + background(color) + clickable，不创建 GlassSurface、不采样、无柔光/描边。高亮色 `customTint` 仍优先，否则 demo 白/#1C1C1E；文字用原 contentColor。仅普通页面卡走纯色，`forceSolidGlass` 的 sheet 内卡片继续保持原先不透明纯色玻璃，避免深色 sheet 白/黑同色失去层级。
- 默认壁纸下**取消主题设置**：SettingsScreen 的主题 Dropdown 卡仅当 `selected == WyuWallpaper.Custom` 才显示；默认壁纸隐藏且间距自动只留一个12dp。渲染层同时强制有效主题=Default（不修改用户已存偏好，切回自定义还能用原选择）：`WyuGlass.Card` 用 effectiveDefault忽略存储主题；`MainActivity.WyuRoutePage` 同样 wallpaper==Default 强制Default。
- **默认壁纸下所有玻璃组件通透档**：MainActivity路由 `pageGlassDiffusion` 当 wallpaper Default → home 0、其它路由 DefaultGlassDiffusion .5（旧液态通透档，RegularMedium非完全Clear）；自定义壁纸仍按存储主题 Clear=`home0/二级.5`，其它=`1`。Theme.kt根 `GlasmioTheme appearance.glassDiffusion` 对默认壁纸=0，否则1，让路由外层也统一。默认壁纸下普通 Card 已纯色不走采样，其余按钮/顶栏/底栏/菜单/弹窗/控件全部随路由旧通透档。WyuNavigatorBar 上一轮“Default主题底栏单独0”的局部覆盖保留（自定义+Default时尤其有效；默认壁纸下本来route就是0）。

### 工具首页横向转场/右滑
- MainActivity新增 `wyuToolHomeRoutes = WyuTool.entries.map{it.route}.toSet()`（所有工具一级首页，不含 settings/common）。`wyuSwipeBackBlockedRoutes = wyuToolHomeRoutes`：从阻塞集合移除 ROUTE_COMMON、ROUTE_SETTINGS，恢复这两页 GlasmioNavDisplay 边缘右滑退出；其它工具首页仍禁用右滑以免和内部横向手势冲突。
- GlasmioNavDisplay 三个transition lambda（transitionSpec推入、popTransitionSpec、predictivePopTransitionSpec）对 `initialState`/`targetState` 任一 route 在 `wyuToolHomeRoutes` 中时直接 `EnterTransition.None togetherWith ExitTransition.None`；原 cardMorph/openPending/returnRunning 条件仍保留。这样工具首页正常push/pop/预测返回都不走横向滑动；防止一镜到底期间状态切换意外进入iOS横向转场。设置/常用卡片不在集合，继续使用原iOS横向转场和predictive/边缘手势；其它二级子页也保留原滑动返回。
- 试图注意：触发设置/常用右滑 -> handleBack 对 common 走 closeTool(return morph)，对 settings 走 navPop；交互式侧滑由库的手势负责，边缘排除已移除。只构建/安装/启动检查，实际转场与滑动由用户自验。

### 验证
- WSL `:app:assembleRelease`多次后最终成功；zipalign -P16 OK；首次安装因无线调试端口从34351变为43823挂在旧端口，终止旧等待并以当前端口安装成功。`lastUpdateTime=2026-12-18 19:29:24`，pid17429，crash buffer空。最终 `wyu-defaultwall-20261218-1927.apk` 7,038,831B sha256 `69d08e50e7fe7db770df0b8000fcabe060be7e6e47ad98f8eb2175fe9ad420d3`。本地mavenLocal补丁glass/ui依赖仍在；仅构建安装启动，用户自验。


## 48. 恢复晨雾预设（同为默认主题、通透档玻璃）；壁纸去掉选中圆形勾（19:34，产物 `wyu-mist-20261218-1934.apk`）

- 用户：“晨雾预设恢复，只能用同样默认主题，玻璃预设也改成通透档”；追加“顺便把壁纸选中圆形勾去掉”。
- `WyuWallpaper` 重新加入 `Mist("晨雾")`，位于 Default 后、Custom 前。恢复原晨雾四段渐变：浅色 C9DDF4→E2EDF9→F4F7FC→surface；深色 24324A→1D2737→181E2A→surface。旧存 `wallpaper=晨雾` 现在会正常解析回 Mist；青岚/晚霞/极光旧值仍落默认。Default 的 demo 纯色背景不变；Custom 不变。
- 晨雾视作与默认同样的内置壁纸族：`WyuGlass.Card` 有效主题 `wallpaper != Custom → Default`；纯色 demo 卡分支同样覆盖 Default+Mist；MainActivity路由与Theme根 `wallpaper != Custom` 都走旧通透档（home0，其它路由DefaultGlassDiffusion.5），Theme根默认壁纸/Mist均0；Settings主题卡仍只对Custom显示（Default/Mist不显示）。所有内置壁纸普通 Card 为 demo纯色，其它玻璃控件通透档。自定义照片+保存主题的原逻辑不变。
- `SettingsScreen.WallpaperTile` 删除选中时右上角叠的圆形主色底+Check图标块；保留选中高亮描边、主色文字和RadioButton语义。未改壁纸选择逻辑。
- 最终 assembleRelease成功，zipalign -P16 OK，install -r成功 lastUpdateTime19:34:50 pid23778 crash空。`wyu-mist-20261218-1934.apk` 7,038,831B sha256 `90294ca32a97c49758e371e8c6f30e99f9f9758e7c751abe95d0a4778c089b0c`。仅构建安装启动，用户自验。前节 e8ab28f 是本次改动基线。


## 49. 晨雾卡片恢复原纯色玻璃，不再套默认壁纸的 demo 纯色卡（19:36，产物 `wyu-mistglass-20261218-1936.apk`）

- 用户：“晨雾的纯色玻璃也要恢复”。上一节把晨雾与默认壁纸都送进 demo纯色 `WyuSolidDefaultCard`，晨雾失去原来的纯色玻璃观感。
- 修改 `WyuGlass.Card` 的纯色 demo 分支条件：`wallpaper != Custom` → **仅 `wallpaper == WyuWallpaper.Default`**。默认壁纸普通卡仍是无 GlassSurface 的 demo 白/#1C1C1E 纯色卡；晨雾则继续走原 `solidGlass` 路径：有效主题仍强制 Default（忽略存的主题、不显示主题设置），`solidColor=wallpaper.glassStateColor(dark,customTint)` 取原晨雾玻璃代表色，`GlassSurface(RegularMedium, sampleBackdrop=false, navigationSurfaceColor=solidColor…)` 呈现原纯色玻璃（无背景采样）。`forceSolidGlass` 的 sheet卡仍走原不透明纯色玻璃。
- 晨雾壁纸渐变、强制默认主题、路由/Theme根通透档（home0/其它.5）和其它控件通透档均不变；自定义照片及 Clear/SoftGlass 的实时玻璃逻辑未动。
- assembleRelease成功；zipalign -P16 OK；install -r成功 lastUpdateTime19:36:20 pid25339 crash空。`wyu-mistglass-20261218-1936.apk` 7,038,831B sha256 `c533903e62eab0207fe8b359a0a37e13c478a9c1eb671296fe9ab0962f61e1ab`。仅构建安装启动，用户自验。基线 db2edae 后只改 WyuGlass.kt。


## 50. 加快一镜到底弹簧收尾，缩短源卡幽灵层存活（19:44，产物 `wyu-morphfast-20261218-1944.apk`）

用户：“加快一镜到底动画的弹簧收尾，减少幽灵层时间”。

### 弹簧收尾调参（CardMorph.kt）
- 打开主弹簧 MorphOpenStiffness **250→360**；关闭主弹簧 MorphCloseStiffness **170→260**，MorphCloseDamping **.82→.84**（仍是欠阻尼小回弹但更快停）。
- 关闭落地 tail：MorphTailStiffness **90→180**、MorphTailDamping **.68→.78**；保留 MorphCloseTailHandoff .16 和 MorphTailVelocityKeep1不变，ring仍有但更快收敛。
- 背景/图标收尾：MorphBackdropExitStiffness **110→190**、Damping **.55→.68**；MorphWallpaperExitStiffness **70→130**（临界阻尼），MorphBackdropOpenStiffness **110→170**、MorphWallpaperOpenStiffness **70→115**。整体仍维持窗口→backdrop→wallpaper依次落定的相对层次，但收尾和返回 overlay 等待 backdrop at-rest 的时间明显缩短；所有仍经 speedUpStiffness×WyuMotion.speed 实时倍率。MorphSettleTimeoutMillis 1400为保险上限未改。顶部旧注释中250等过时数值同步清理。未在真机测毫秒数，用户自验动效手感。

### 幽灵层（ghostSnapshot）时长
- 原来 openJob 在 cardMorph 赋值并启动页面截图后还 `withFrameNanos{}` **两次**才 `ghostSnapshot=null`。现在：
  - 在 `CardMorphOverlay.onCovered`（overlay 真正上屏后的首次回调）中若 `ghostSnapshot === morph.snapshot` 立即清空；
  - 删除 openJob 里的两帧等待与 trailing clear；成功路径幽灵层只覆盖到 overlay 接管的首帧。
  - 取消安全：`interruptOpening()` 对现有 cardMorph 开始反向时立即清相同 snapshot 的 ghost（即使 onCovered 还没运行）；抢占 preemptForInput 原本就清，no-capture else 原本也清，不留下更久的幽灵层/无来源卡片。
- 构建成功、zipalign -P16 OK、install -r成功 lastUpdateTime19:44:02 pid32733 crash空。`wyu-morphfast-20261218-1944.apk` 7,038,831B sha256 `fe09c1b0ad5ea8d41456375968ff2bae913e3569f514279d31532051b1097aa0`。只构建/安装/启动，未自验动效；用户自验。基线943f15c。


## 51. 普通左右转场时内容玻璃改采随页移动的页内壁纸层（19:55，产物 `wyu-slidebackdrop-20261218-1955.apk`）

用户：“玻璃左右运动时，背景壁纸采样应该固定，跟实际壁纸运动逻辑对齐，并节约性能”。

- 定位：普通横向转场（设置/常用卡片/其他二级页的push/pop/predictive slide）里每个 WyuPageScaffold 的**实际壁纸**画在页内 `backgroundBackdrop`，随页面一起左右移动；但内容区（WyuGlass.Card/Button等）在 provider 外层一直继承根窗口 `LocalGlassBackdrop`（`WyuWindowBackdrop` 屏幕固定不移动）。所以玻璃向左/右移动时还在采样固定根壁纸：纹理相对页内实际壁纸错位；且玻璃与源存在相对位移，LayerBackdrop的source-to-consumer matrix每帧变化，库无法命中“源和消费方共同移动 recording签名相同”的复用，重复录/滤波。顶栏/底栏/overlay已用 PageGlassBackdrop(chromeBackdrop)采页内层，问题集中在内容玻璃。
- `WyuMorphState.kt` 新 `LocalWyuPageSliding = staticCompositionLocalOf { false }`；`MainActivity.WyuRoutePage` 已有 lifecycleState，提炼 `pageSliding = lifecycle != RESUMED && !WyuMorphPageState.morphActive`（与home冻结同一判定），通过 CompositionLocalProvider 与LocalGlassAppearance一起下发；`homeGlassFrozen=isHome&&pageSliding`保持原逻辑。普通转场的离场/入场scene各自 true；一镜到底/morphActive排除；驻留页面 false。
- `WyuChrome.WyuPageScaffold` 先保存 `windowBackdrop=LocalGlassBackdrop.current` 和 `windowBlurBackdrop=LocalBlurBackdrop.current`；外层现有 provider追加：
  - `LocalGlassBackdrop provides if(pageSliding) backgroundBackdrop else windowBackdrop`
  - `LocalBlurBackdrop provides if(pageSliding) backgroundBackdrop else windowBlurBackdrop`
  backgroundBackdrop 是本页 `layerBackdrop(backgroundBackdrop,reuseContent=true)` 的壁纸层，仅壁纸不含内容，所以卡片采它不会自引用。玻璃与该层同属一个移动页面父变换，相对位置固定，源纹理和玻璃一起左右移动；库对共同移动且签名一致的LayerBackdrop可保留上次recording/滤镜结果（依据 glasmio docs/backdrop:167），同时显示内容就是页内实际移动的壁纸。驻留后自动回根窗口backdrop，与静止时像素一致。
- 顶栏/顶栏渐进模糊/底栏/overlay/popups/snackbar仍在各自 `PageGlassBackdrop(chromeBackdrop)` 内，继续采页内 background+body；这轮只改内容区继承的默认backdrop。home 的 WyuFrozenHomeHost快照仍保留（pageSliding时其录制也使用移动背景层，仅捕获首帧完再冻结）；morph期间suppressPageBackground逻辑不冲突。
- 验证：assembleRelease成功；zipalign -P16 OK；install -r成功 lastUpdateTime19:55:35 pid21353 crash空。`wyu-slidebackdrop-20261218-1955.apk` 7,038,831B sha256 `74e7da2a2c047f183ece1e53c09fe3575aeaa60aea92f0c12223742f50b5c769`。只构建安装启动，用户自验左右手势的观感/流畅度；无Perfetto量化。基线a791ccb。


## 52. 方案第一阶段：完全移除 ghostSnapshot 幽灵层，改为捕获后擦除源卡区域（20:01，产物 `wyu-noghost-20261218-2001.apk`）

用户先要方案，随后“先做第一阶段”。本轮只实现去幽灵层，不进行第二阶段的 per-session 并行动画重构（现有 cardMorph/returnMorph/retiringLayers 调度保持原样）。

- **删除 Activity 级幽灵层**：MainActivity 删除 `var ghostSnapshot by remember...`、`ghostSnapshot?.let { Box(Image(snapshot.bitmap)) }` 整个绘制分支，以及 openTool 中 ghost 变量/赋值、interruptOpening 的 ghost 清理、preemptForInput 的 `ghostSnapshot=null`、no-capture else 清理、onCovered 清理。grep 全工程无 ghostSnapshot。源卡片从点击到捕获结束一直由 live 页面正常绘制，不再需要位图覆盖假层；因此无幽灵层显示时长。
- **recordHomeLayers(cutout: SharedCardSnapshot?=null)**：不再接收 hideRoute，不再设置/恢复 `WyuMorphPageState.flyingRoute` 隐藏 live源卡，不再有 hiding/previousFlying；仍只临时 `suppressPageBackground=true` 并录 pageLayer+wallpaperLayer（root壁纸从背后可见，画面不变）。录制完成后调用 `cutOutMorphSource(raw, cutout)` 处理 content 位图。openTool 调 `recordHomeLayers(cutout=card)`；捕获期间preempt/cancel仍取消 job、finally恢复suppress/request flags。
- 新 `cutOutMorphSource(capture, snapshot)`：用源卡片 `bounds`（根窗口坐标）外扩3px，在 content 的 ARGB_8888 可变拷贝上用 Android Canvas + PorterDuff CLEAR 将矩形擦透明；若是immutable则先 copy，copy失败返回null使捕获回退为无morph普通navPush。wallpaper层不擦。删除的那一小块原本只在卡片下面，返回/反转时 MorphBackdrop先画wallpaper再画content，透明处露出同一壁纸；等价于原“录制时隐藏源卡”的无卡背景。普通页面 content 保留。因现有布局卡间距足够，3px不会伤及邻近控件。矩形而非圆角：圆角外原本在卡片轮廓之外只有壁纸/阴影，擦掉后由同一壁纸层补齐，能同时清掉抗锯齿边缘；保留卡片阴影外溢的微小风险，用户自验边缘无残影。
- **开合交接**：点击后首页仍画 live 卡；pageLayer捕获含源卡的当帧再局部清除。openJob准备好后同一状态写入 `cardMorph`+导航，下一帧 overlay 的MorphBackdrop不透明盖住live home，窗口起始图在源卡原位盖住live卡；不再需要额外ghost抢首帧。返回仍用原有 flyingRoute 在落地前隐藏live源卡，homeLayers.content已由上述擦除保证无重复原件，overshoot落地不双卡。取消/抢占路径删掉ghost清理但flyingRoute/suppress等仍原有清理。
- **验证**：中途误替换掉 goBack/closeTool/preemptForInput 一段，编译报 unresolved 后从 HEAD 原样恢复（仅移除其中的ghostSnapshot=null），最终 assembleRelease成功；zipalign -P16 OK；install -r成功 lastUpdateTime20:01:44 pid27276 crash空。`wyu-noghost-20261218-2001.apk` 7,038,831B sha256 `df88780d6628bb113ec42cb200419a45e3835e72f6f2a84ec2c838423c85ae56`。只构建安装启动，用户自验打开/返回/打断视觉，特别是源卡边缘/阴影是否干净。基线2250f8d。


## 53. 整体动画略放慢 + 第二阶段第一版：per-session 独立时钟/身份/资源（20:11，产物 `wyu-session2-20261218-2011.apk`）

用户：“把整体动画速率减慢一点，开始per-session 并行独立动画的第二阶段”。

### 整体速率
- 新增 `WyuDefaultMotionSpeed = 0.9f`（`WyuChrome.kt`）：`WyuMotion.speed` 初值改为0.9；`MainActivity.applyMotionSpeed` 的缺省/回退也改为0.9。导航tween、CardMorph 弹簧等仍经 `WyuMotionSpeed`/`speedUpStiffness`，因此默认时长约为原来的 `1/0.9 ≈ 1.111`（慢约11%）。显式 `adb settings put global wyu_motion_speed` 仍覆盖。
- 设备上原来已有持久值 `wyu_motion_speed=1`，会让新默认值不生效；安装后用 adb 将其设为 **0.9**，查询确认为0.9。MorphSettleTimeoutMillis 1400→1800 仅作每session等待/driver回收上限，不决定动画速度。

### 第二阶段（已完成核心迁移；不是重写整个协调器）
**目标**：去掉全局共享的两个 backdrop Animatable；每个视觉 session 自己拥有动画时钟，旧窗口继续自己的动画，新窗口不再 retarget/取消旧窗口；回调按稳定 session id 防陈旧写入；源槽隐藏按会话引用计数。

- `CardMorph.kt`
  - 原 `private object MorphBackdropState`（全局 `travel`/`wallpaper` Animatable、全局 Channel、全局 driver）→ **`internal class MorphBackdropTrack(initialTravel, initialWallpaper)`**：每个实例自己的 `travel/wallpaper Animatable`、Command Channel、`lastCommand`、`driverJob`；`launch(scope)` 在 Activity 的 rememberCoroutineScope 启动该实例私有 driver；`dispose()` 只取消该 driver；`isDisposed()`。`awaitAtRest`、新 `awaitIdle`（等本session自己的 OPEN/CLOSE 目标稳定）都只看本实例。删除 `MorphBackdropDriver` composable 和 MainActivity 全Activity唯一driver调用。旧的 `MorphBackdropState.*` 全部换成本overlay收到的 session 私有 `backdrop`。
  - 新 **`internal class MorphSession(val id: Long, val backdrop: MorphBackdropTrack)`**。`CardMorphOverlay(..., session: MorphSession, ...)`、`CardReturnOverlay(..., session: MorphSession, ...)` 接收 session；内部 raw 窗口 Animatable 仍属 overlay（CardReturn raw remember改按 session.id）。
  - 新session从“最新创建的 track”的当前 travel/wallpaper 值播种，之后完全不读写旧 track；打断/并发时旧track仍按自己的OPEN/CLOSE继续。新开/重开/被抢占转换都保持这一规则。
- `MainActivity.kt`
  - `CardMorph`/`CardReturn` 数据类新增 `session: MorphSession`。`newMorphSession()` 生成单调 id、new `MorphBackdropTrack(seed)`、`track.launch(scope)`，保存最新track只用于为下一新session取当前屏幕值。`retireMorphSession(session)` 等该session自己 `awaitIdle` 后 dispose（正常打开窗口已移除但backdrop仍可能收尾；绝不杀新session）。
  - 创建点：正常open/layer成功后 new session；primary closeTool返回 new session（holdFlying该id）；preempt把未完成 opening 转成 CardReturn 时 **沿用 opening.session/id/track**；mark existing return retiring用copy保留session；retiringLayers各带各session。原生callback：
    * CardMorphOverlay onCovered/onFinished/onCancelled/onHandedOff 都以 `session.id == cardMorph?.session?.id` 守卫；旧overlay不能清掉新cardMorph。onFinished/onCancelled后释放本session资源。
    * CardReturnOverlay onTap/onHandedOff/onSwap/onReopened 读取 returnMorph并比 session.id；captured旧retiring通过live.retiring决定分支，旧回调不能清new。normal swap清理缓存并释放资源；retiring仅清自己；reopen等待后校验id，再正常结束。
    * previews preempt returning：若旧return尚无page被drop，则retire其session；opening尚未有page被drop也retire；`retiringLayers>3` 逐出时 dispose 被逐出者 track。
    * closeTool的 return capture协程在等待后校验session仍存在；capture失败释放flying并retire该session，避免泄漏。
  - overlay渲染均包 `key(session.id)`（retiringLayers原来key(snapshot)改为session.id），相同卡片快照复用也不会串remember状态；旧`retiringLayers` key(snapshot)不能代表独立会话。
  - **单一 backdrop 绘制者**：多session并行时，每个有自己不同相位的track，不能让所有retiring都整屏画backdrop（会叠不同缩放壁纸）。用活跃session id最大者（当下最新=cardMorph，或capture期间最新active returning）作为 `backdropOwnerId`；主return和retiringLayers的 `drawBackdrop = { ownerId == session.id }`；其余retiring保持自己的raw/window/私有clock继续，但只当背景、不重复画整屏。CardMorphOverlay本身仍是top。everCovered sticky继续防旧层重现。
- `WyuMorphState.kt`：单 `var flyingRoute:String?` → snapshot `mutableStateMapOf<Long,String>` by session id；只读兼容 getter `flyingRoute` 返回最新route供ToolsScreen/MoreScreen alpha读取；新增 `holdFlying(id,route)`、`releaseFlying(id)`、`replaceFlying(owners)`、`clearFlying()`。settleMorphState用当前cardMorph+非retiring return列表replace；return create hold；handoff release自己的id；旧session释放不会露出新session仍占用的卡槽。等待/生命周期state未改。
- **仍是协调层共享（有意保留）**：`cardMorph`/`returnMorph`两个入口slot + 有界 `retiringLayers` 列表、`WyuMorphPageState.contentProgress`/`morphWindowProgress`/windowToken（只当前top拥有页面缩放和mask）、openingOnly/returnSettling/morphSettled/capture flags、输入epoch。换句话说：动画时钟、窗口Animatable、身份、资源与backdrop已经per-session独立；协调器还不是统一 sessions list，页面级所有权仍只有一个top，这是正常显示所需。下一增量若要彻底统一可把这些slot合为ordered sessions list。

### 验证
- assembleRelease 多轮成功，最终 `git diff --check`通过；zipalign -P16 OK；install -r成功 lastUpdateTime20:11:17 pid4318 crash空；设备settings值0.9。`wyu-session2-20261218-2011.apk` 7,038,831B sha256 `0cc91c65b675ade088f8a88a947a505c6f53b27781b37b3ec37faaebc53bc2e1`。
- 仅做编译/安装/启动和代码审查，未自行手势验收（按用户此前要求UI由用户自验）。高价值自验场景：开一半Back立刻点另一卡、返回一半再点卡、连续3次以上打断/同卡快速重开、retiring与new同时期间是否无双backdrop/双卡、所有收尾是否自然以及0.9速率手感。基线68df50a。


## 54. 首页右上入口（常用/更多卡片选择器、设置）纳入 per-session 一镜到底（20:14，产物 `wyu-entrymorph-20261218-2014.apk`）

用户：“首页到更多卡片和设置的转场动画也要考虑到并行之中，现在会丢动画”。

- 根因：`HomeScreen` 的 `onOpenCommon`（常用卡片显示/选择更多卡片，路由 `settings/common`）与 `onOpenSettings`（设置，`settings`）回调原本无参，MainActivity 两处硬编码 `openTool(ROUTE_SETTINGS/ROUTE_COMMON, null, WyuMorphStyle.Tile)`。`openTool` 仅 `card != null && activity != null` 才创建 CardMorph session，否则 `else navPush(toolRoute)` 直接普通导航；因此这两个入口永远没有一镜到底，也完全不进第二阶段的 session/退场/打断协调。`WyuTools.kt` 注释本就写常用卡片 picker 应同工具一样 morph，实现漏了。更多tab的图标/常用tab的卡片原本已有 ToolCard/MoreToolCell 快照走 onOpen(card)，本次不改它们。
- `WyuChrome.kt` 新 `WyuMorphTopBarIconButton(icon, contentDescription, onOpen:(SharedCardSnapshot?)->Unit, modifier, enabled)`：包一层 Box(size48dp)，onGloballyPositioned记录 boundsInWindow → android.graphics.Rect，drawWithContent 用 rememberGraphicsLayer `layer.record{drawContent()}`+`drawLayer(layer)` 重放（同 MoreToolCell/ToolCard 模式）；内层复用原 `WyuTopBarGlassButton` 保留原玻璃圆钮外观、点击/可选择语义/水波纹/触感。点击时先 `WyuMorphPageState.interruptMorph()`（输入优先，同工具卡），再用自己的 rememberCoroutineScope 异步 `layer.toImageBitmap().asAndroidBitmap()`，有 bounds 时回调 SharedCardSnapshot(bitmap,bounds,radiusPx=24.dp的px)。有 launching 防同一按钮重复触发；capture失败仍回退null普通navPush（沿原容错）。捕获层只读当前按钮画面，不改按钮状态，也不触碰旧session时钟。
- `HomeScreen.kt`：`onOpenSettings`、`onOpenCommon` 签名改 `(SharedCardSnapshot?) -> Unit`；page0顶部常用卡片按钮和page2 SettingsEntry 改用 `WyuMorphTopBarIconButton(onOpen=...)`。MainActivity HomeScreen调用将收到的snap传 `openTool(route,snap,WyuMorphStyle.Tile)`，不再传null。普通卡片/更多tab图标原有onOpenCard/onOpenIcon路径不变。
- 新入口现在走完整的 `openTool`: source snapshot+cutout、newMorphSession(新id、从latest屏幕值seed私有时钟)、recordHomeLayers、navPush、prime page、CardMorphOverlay Tile；若此时有旧opening/return session在跑，先 `preemptForInput`把旧窗口按其session变retiring继续，new session独立打开；back/返回/快速点击由per-session id和flying引用保护，不再因入口传null直接navPush丢动画。Settings/Common后续返回仍用原 closeTool/CardReturnOverlay/Tile session路径。
- 验证：assembleRelease成功；`git diff --check`通过；zipalign -P16 OK；install -r成功 lastUpdateTime20:14:46 pid10488 crash空；设备speed0.9。`wyu-entrymorph-20261218-2014.apk` 7,038,831B sha256 `3bafe0160d7b26b4c9d4e1a7124a153d305130513f2d8d17a6bcf4453c3aab88`。只编译安装启动/代码审查，用户自验设置、常用卡片两入口的Tile morph及返回中途点另一入口/卡片的并行衔接。基线b6ef76c。


## 55. 撤销 a791ccb 的“加快一镜到底弹簧收尾”（20:16，产物 `wyu-springrevert-20261218-2016.apk`）

用户：“撤销加快一镜到底动画的弹簧收尾这一个改动吧”。

- 仅撤销 a791ccb 中对普通一镜到底窗口/背景弹簧的调快（CardMorph.kt常量及对应说明），恢复该提交前的值：
  - `MorphOpenStiffness 360→250`，`MorphCloseStiffness 260→170`，`MorphCloseDamping .84→.82`；
  - `MorphTailStiffness 180→90`、`MorphTailDamping .78→.68`（handoff .16、TailVelocityKeep1不改）；
  - `MorphBackdropExitStiffness 190→110`、`MorphBackdropExitDamping .68→.55`；`MorphWallpaperExitStiffness 130→70`；
  - `MorphBackdropOpenStiffness 170→110`、`MorphWallpaperOpenStiffness 115→70`；注释中的 window360回到250，顶部英文原始整段说明恢复。
- **没有撤销**：a791ccb同时夹带的ghost释放时机（后续用户已要求彻底去幽灵层，现由阶段一捕获后擦除实现）；后续独立要求并已实现的全局默认减速 `WyuDefaultMotionSpeed=0.9`/设备speed0.9；b6ef76c的per-session独立时钟/身份/资源；4f64293的常用卡片/设置入口morph；四段玻璃/晨雾等更早功能。后续b6ef76c把等待安全上限改1800ms也保留（不是动画刚度）。因此当前最终手感=恢复原弹簧曲线，再叠加0.9全局速率（时长约为a791ccb前的约1/0.9，更慢约11%）。
- 只改CardMorph.kt 38行（24+/14-），assembleRelease成功、git diff --check通过；zipalign -P16 OK；install -r成功 lastUpdateTime20:16:05 pid13124 crash空 speed.9。`wyu-springrevert-20261218-2016.apk` 7,038,831B sha256 `f2dbd600cb77847e1ce7121d0cf3920d5784c2910ed0daf318d0dce682bbab95`。只构建安装启动，用户自验收尾手感。基线4f64293。


## 56. 撤销设置/常用卡片入口的一镜到底，恢复原普通转场（20:18，产物 `wyu-entrystandard-20261218-2018.apk`）

用户：“首页到更多卡片和设置的转场动画不要改成一镜到底动画，保持原来的转场”。

- 完整撤销第54节/提交4f64293对首页右上两入口的morph改造：`MainActivity` 的 `onOpenSettings`/`onOpenCommon` 恢复为无参回调并直接 `openTool(ROUTE_SETTINGS/ROUTE_COMMON, null, WyuMorphStyle.Tile)`；`HomeScreen` 两回调恢复 `() -> Unit`，page0常用卡片按钮与page2 SettingsEntry 恢复用原 `WyuTopBarIconButton(onClick=...)`；删除 `WyuChrome` 新增的 `WyuMorphTopBarIconButton` 与仅为它增加的4个imports。`git diff 4f64293^ -- MainActivity.kt HomeScreen.kt WyuChrome.kt` 为空，确认这三文件精确回到改造前。
- 结果：设置与常用/更多卡片选择器不再捕获glass按钮快照、不创建 CardMorph/MorphSession，继续走原 `openTool(card=null)` → `navPush` → 普通Glasmio/iOS页面转场；它们不参与morph并行（用户明确要求保持原转场）。首页“更多”Tab的工具图标和常用工具卡片原有onOpen(card)一镜到底逻辑不改。
- 保留：去幽灵层、per-session第二阶段、全局0.9/设备0.9、额外等待上限1800、第55节撤销弹簧提速后的原弹簧曲线、晨雾/玻璃等全部先前功能。仅三个UI文件回退共9插入91删除，assembleRelease成功；zipalign -P16 OK；install -r成功 lastUpdateTime20:18:18 pid15298 crash空 speed.9。`wyu-entrystandard-20261218-2018.apk` 7,038,831B sha256 `8b75d6034ec62e187e5178a31bc1d709f249550b4c997b65f06f3e0aca07c174`。只构建安装启动，用户自验两入口恢复的普通转场。基线26668f3。


## 57. 修复一镜到底退场期间设置/常用卡片普通转场不能立即响应（20:23，产物 `wyu-yieldnav-20261218-2023.apk`）

用户：“现在的问题时，一镜到底退场动画过程中，不能马上响应首页到更多卡片和设置的转场动画，请修复”。

- 根因：设置/常用卡片回退到普通 `openTool(card=null)->navPush` 后，`openTool` 的 null 分支原先只 `navPush(toolRoute)`。退场 `returnMorph` 仍作为顶层 overlay 绘制整页 home 捕获，新页面虽已入栈/开始 ios transition，却被旧 overlay 挡住直到退场弹簧/背景 tail 结束；若退场是 opening 的取消反向，`cardMorph != null` 还会让 `transitionSpec` 直接返回 EnterTransition.None，连原转场也被压掉。`returnRunning` 也仍为 true，退出后立即返回的新普通页会被当成 morph pop 禁掉 pop过渡。挂起捕获时点击也可能稍后生成新morph盖住普通页。
- `MainActivity.yieldMorphForLiveNavigation()`（仅普通/home entries card==null 的 `openTool` else 调用，保留普通转场非morph）：
  1. 有活动morph/挂起捕获时先 `preemptForInput()`：现有opening会按原session转retiring（保留自己raw与backdrop时钟继续退场），现有return标retiring；重置栈到home，取消旧的捕获任务/prime，清flying/窗口mask等（沿用已验证的抢占路径）。
  2. 置 `WyuMorphPageState.homePagerMoving=true`，复用 CardReturnOverlay/CardMorphOverlay 已有 yield 监听：旧 overlay 整体 alpha tween110ms淡出→`onSwap/onCancelled`只清理旧session并dispose自己的资源；新普通页面与此同时在底层进行原`iosTransitionSpec`/普通navPush。
  3. 300ms后按 `liveNavigationYieldGen`代次复位该信号；`newMorphSession()`同时递增代次并清false，防止旧定时清除新morph的取消yield判断。仅把该 state 的注释扩为“首页活surface切换（pager或普通入口导航）”，变量名未改减少改动面。
- `preemptForInput`的pending-only分支：`cardMorph/returnMorph`都null但`openPending=true`（纯捕获阶段，live home仍可点）时，现也 `openGen++`、cancel `openJob`、清openPending/openingOnly/suppress等并settle，返回true；之后普通navPush直接走原转场，不会晚到的新morph把新页盖住。
- `settleMorphState`: `returnRunning.value = returnMorph != null` 改为 `liveReturn != null`（即只有非retiring return拥有pop transition）；已yield/被抢占的retiring旧窗口不再压制新普通页的原push/pop转场。其它per-session/时钟/dispose逻辑不改。
- 结果：退场/取消退场途中点设置或常用卡片选择器，旧一镜到底窗口当帧退出所有权并淡出（不瞬移、不再挡住），新页面普通转场同帧开始；opening取消途中同样生效；点击后立即Back也由普通路由/navPop处理，不再被已retiring旧return吞掉。设置/常用卡片入口本身仍保持普通导航，没有重新引入卡片morph/快照。
- 验证：assembleRelease成功，git diff --check通过；zipalign-P16 OK；install-r成功 lastUpdate20:23:19 pid19273 crash空 speed0.9。`wyu-yieldnav-20261218-2023.apk` 7,038,831B sha256 `52c9f4fe1c362e422554f947dfaf70e19a6e0df7c46a0e41a63826262ae99b43`。只构建安装启动/代码审查，用户自验：工具页退场中立刻点设置/常用卡片、再返回；打开Cancel退场中同样点击；捕获阶段点击。基线fc431d6。


## 58. 卡片一镜到底改 live shared element：持久 GraphicsLayer 实时重放，不再导出释放瞬间位图（20:39，产物 `wyu-liveshared-20261218-2039.apk`）

用户：“做 live shared element”。针对第38轮确认的问题：原 ToolCard/MoreToolCell 在松手点击时 `graphicsLayer.toImageBitmap()` 得到静态 `SharedCardSnapshot.bitmap`，打开/返回都用这张旧图铺窗口，返回落地隐藏 live 卡后再交接，像素差异（按压缩放/高光/抗锯齿/内容状态）造成跳变。

### 模型
- `WyuMorphState.kt`: `SharedCardSnapshot(bitmap,bounds,radius)` → **`SharedCardSnapshot(bounds,radius,surface: MorphLiveSurface,fillColors:List<Color>)`**，彻底去掉卡片bitmap。
- 新 **`MorphLiveSurface(layer: GraphicsLayer)`**：`revision` Compose state + `markRecorded()`，让 overlay 的 Canvas draw 读取 revision 后能在真实卡片录制新帧时失效重画。
- 新 **`MorphLiveSurfacePool(layers)`**：Activity根部 `rememberWyuMorphSurfacePool()` 用8个 `rememberGraphicsLayer()`创建持久层池，经 `LocalWyuMorphSurfacePool` 下发到NavEntry各路由。`acquireNew(route)` 为新opening取空闲layer并登记 activeByRoute；`surfaceFor(route)` 供home卡录制/return新卡绑定；`release(route,surface)` 只按精确身份释放，旧session cleanup不会误摘同route的新opening。Activity-owned layer在Home离开NavHost/被dispose后仍有效，这是它能跨打开→返回持续live的关键。
- `ToolsScreen.ToolCard`：删除 `toImageBitmap()`、异步scope/launching采样逻辑、`SharedCardSnapshot.bitmap` 构造；点击同步调用 `surfacePool.acquireNew(route)` + `interruptMorph()` → snapshot带真实 `cardColors.color` 作为foot填色。drawWithContent：pool有active surface时 `live.layer.record { 真 Card 的 drawContent() }` → `live.markRecorded()` → 正常显示drawLayer(live.layer)；无surface时仍用原局部层显示。源 `graphicsLayer` alpha不再因flyingRoute归0（始终1）——返回时源仍在树下执行record保持RenderNode当前帧，但 `if (flyingRoute != route) drawLayer(layer)` 只隐藏本地显示，由overlay显示同一layer；handoff释放flying后本地重新显示同一layer。
- `MoreScreen.MoreToolCell`：同样删除点击时toImageBitmap采样和launching；使用pool layer录制真实渐变圆角图标（含矢量glyph/lift状态）。`fillColors=listOf(lerp(tool.iconColor,White,.22f),tool.iconColor)` 是该图标真实渐变底色。同ToolCard：return时只隐藏本地replay但仍record，供overlay live显示。

### 渲染
- `CardMorph.kt` 删掉overlay内 `filledCardFor/cardImage/footStrip` 的使用；新增：
  - `drawLiveSurface(surface, rect)`：读 `surface.revision`、取 `layer.size`，`withTransform{translate(rect.left,rect.top);scale(rect.width/sw,rect.height/sh,pivot=Zero)}` 内 `drawLayer(layer)`；直接回放真实RenderNode，不生成新卡片位图。
  - `drawMorphSurfaceFill(rect, colors, alpha)`：surface仅用源卡/图标真实主题色/渐变做短命填充，不再从位图采底行/色列。`tileContentRect(window,width,height)` 改为尺寸输入。
- **Opening**：正常/打断取消走同一套 live compositor。窗口内先按 style 画：
  - Card：真实live layer按宽度保持宽高比铺窗口头部；只有其content.bottom以下的foot区域用cardColors.color填色（不垫在卡片背后，保留原卡玻璃透明度）。
  - Tile：真实图标层+ tool.iconColor渐变铺满窗口（背景渐变用同一真实色）；另叠 surface gradient 的 alpha=1-artworkAlpha 代替原先“只淡出glyph”的clock。
  页面快照画在最上层，alpha=Card:1-artworkAlpha / Tile:1-surfaceAlpha，等价于原先opaque page + fading starting-image，但起点是实际live layer。pageImage未到前显示live/fill；到达后照常淡入。取消opening(cancelRequested)不再单独先画opaque page再叠位图，而是同一路径，打断帧连续。
- **Return**：同一live layer反向缩放。按 pageAlpha=Card:(1-artworkAlpha), Tile:(1-surfaceAlpha) 只在其<.999时画live底层/foot或渐变，再画page snapshot on top同alpha。落地progress≈0时page alpha0，hole=原卡bounds，真实layer被1:1绘制；`onHandedOff`让源本地replay重新显示（同一layer同一内容），overlay handingOff停画 → 不再有旧采样帧换实际卡的跳变。
- 背景wallpaper/content、page snapshot、HomeBackdrop仍是捕获层（它们没有交接成单个live card的问题）。

### 生命周期/资源
- MainActivity `pendingOpenSurface`跟踪已acquire但尚未commit的snapshot；新open取消旧pending、interruptOpening取消、preemptForInput pending-only分支、捕获失败都release它。`releaseCachedMorphSurface(route,snapshot)`仅在cache正是该snapshot时移除cardSnapshots/homeLayers，但总会按精确surface归还pool（不误摘新route map）。
- 正常return onSwap / reopening retiring / cancel onCancelled / retiringLayers onSwap/onReopened清理对应pool surface；正常opening onFinished不归还（return仍需同一layer），由snapshot cache继续持有。正常返回落地后return新Home卡在树下record同一persistent layer，overlay回放最新真实帧；不再依赖离开composition的ToolCard局部remember层。
- 保留前序全部阶段：去ghost、per-session、spring回退、全局0.9、yield ordinary nav、普通设置/常用卡片转场（无新morph）。旧 `drawCardSurface/drawFoot/cornerFilled/filledCardFor/footRow` 等纯bitmap辅助函数目前成为未调用的私有代码，运行时路径不调用它们；Tools/More中的toImageBitmap import/调用已移除。
- 验证：assembleRelease多轮成功，git diff --check通过，zipalign -P16 OK，install-r成功 lastUpdate20:39:46 pid7820 crash空 speed.9。`wyu-liveshared-20261218-2039.apk` 7,038,831B sha256 `ab67d5f928146d1ef97cfcb4fb017cc3cd1770ce33e5b063469721c4795248f5`。**仅编译/安装/启动和代码审查，按用户此前要求没有自行点击UI**；live RenderNode跨owner回放/缩放是否无异常、颜色玻璃保留、局部foot和Tile渐变视觉、打断/返回落地需要用户实际触摸验收。若触摸后异常优先看logcat（GraphicsLayer owner/released、ConcurrentModification等）。基线423c51c。


## 59. live shared element 中恢复原有底部填充/表面列算法（20:42，产物 `wyu-livefill-20261218-2042.apk`）

用户：“动画的底部填充算法不要丢了，跟原来保持一致”。

- 第58节初版把 Card 的 foot 简化成 `cardColors.color` 纯色、Tile 表面简化成渐变，丢失了原有像素纹理。现在恢复原算法，只把用途限定为填充颜色来源，绝不作为落地卡面/遮罩：
  - 新 `MorphFillTexture(artwork: ImageBitmap, footStrip: ImageBitmap?)` 挂在各自 `MorphLiveSurface.fillTexture`（Compose state；`updateFillTexture` 写入）。
  - `CardMorph.buildMorphFillTexture(src)` 在点击时调用：`val filled=filledCardFor(src)`（原 `cornerFilled` + `CornerFillCache` 完全保留，透明圆角按该行边缘实色补齐，阈值/逻辑未动）→ `artwork=(filled ?: src).asImageBitmap()` → `footStrip=footRow(artwork)`（仍是底边往上93%那一整行）。即与原 `filledCardFor/footRow` 的来源、坐标、色彩一致。
  - ToolCard 重新用局部 `graphicsLayer.toImageBitmap()`（仅 tap 时一次，在 scope.launch 中；launching 防重复），capture完 `buildMorphFillTexture` → `surface.updateFillTexture` → 才 onClick 开动画，保证首帧就有原 foot。MoreToolCell同样恢复异步取局部图标层纹理再onOpen。两处局部层原本每次draw已录当前卡/图标，故取到的是原实现同一素材。仍同步 `acquireNew(route)`，surface/renderer本身不再是采样卡面。
- CardMorph 渲染：
  - **Opening Card**：真实 live RenderNode 仍按 head 等比缩放；foot区域 `Rect(hole.left, content.bottom, hole.right, hole.bottom)` 用原 `drawFoot(texture.footStrip, footRect, layerFoot)`，`layerFoot=morphCardFootAlpha(progress)` 完全同旧；不再用纯色替代。capture失败才 fallback主题色填充。
  - **Return Card**：同一 foot区域仍用原 `drawFoot(texture.footStrip, footRect, 1f)`（旧实现 return cardAlpha=1），页面快照最后按 pageAlpha 淡出，不透明底行纹理与旧行为一致。
  - **Tile opening/return**：原 `drawCardSurface(texture.artwork,hole.rect,alpha)` 恢复 —— `filledCardFor` 结果，x=12%列、上下各22%内缩，纵向1列低滤波拉伸整窗。Opening base alpha1 做底层、glyph fade overlay alpha=`1-artworkAlpha`，return base1、overlay同；page snapshot互补alpha(top)。capture失败才 fallback真实图标渐变色。
  - 真正的卡片表面/图标glyph始终是 `drawLiveSurface(live.layer)`；foot/色列仅是纹理，不再作为结束时卡面，所以live shared element避免跳变的目标保留。
- 其它保留：pool生命周期（pending/cached/retiring release）、源卡录制但flying时仅隐藏本地上屏、去ghost/per-session/yield/普通入口/i18n等所有前序。`drawFoot/drawCardSurface/cornerFilled/filledCardFor/footRow` 从dead code重新变为实际路径。
- 验证：assembleRelease成功，git diff --check通过；zipalign-P16 OK；install-r成功 lastUpdate20:42:38 pid11549 crash空 speed0.9。`wyu-livefill-20261218-2042.apk` 7,038,831B sha256 `6e44037be623479f522bfb12d934b64122208e4fc26ee411cc1695219f20eee7`。只编译安装启动/代码审查，未自行手势；用户自验返回时live卡面不再跳、底边拉伸和图标表面列观感与旧版一致。基线dd5d44c。


## 60. 动画过程中玻璃卡片改为预载静止玻璃效果，结束后恢复动态（20:47，产物 `wyu-frozen-glass-20261218-2047.apk`）

用户：“在动画过程中，所有玻璃卡片的背景采样改成静止显示预定壁纸位置的玻璃效果，也就是预载好预定位置的背景，可以参考底栏在转场动画过程中的效果，动画结束后恢复动态”。

- 修改 `WyuGlass.Card` 的动态 GlassSurface 路径（晨雾纯色/默认 demo 纯色/WyuBlurGlassCard静态回退不走此动态采样路径，本就不逐帧采）。给 GlassSurface modifier追加 `morphFrozenModifier = Modifier.drawWithContent { ... }`：
  - 读取 `WyuMorphPageState.morphActive`（一镜到底打开/捕获/取消/返回整个阶段；状态在draw scope读取，只触发重绘不重组）。
  - morphActive=true 且本卡尚未录制：立刻 `frozenGlassLayer.record { this@drawWithContent.drawContent() }`，把该卡此刻在它预定位置（layout位置、原页面/壁纸背景上）的**真实动态玻璃结果**录进 `rememberGraphicsLayer`（Activity/卡片生命周期的持久GraphicsLayer，不导出bitmap、不额外预采样）。`frozenGlassValid[0]=true`。
  - 动画全过程只 `drawLayer(frozenGlassLayer)` 回放这一帧预载玻璃；即使外层一镜到底缩放/移动、页面在mask中变形，也不再让内部 GlassSurface 每帧向变化backdrop重新采样/重算高光。与底栏转场时“静止的预渲染玻璃效果”同一思路；外层共享元素/页面仍可正常做transform，冻结纹理随轮廓静态显示。
  - morphActive=false 时置valid false并 `drawContent()`，立即恢复真正的实时 GlassSurface 动态采样/高光。无需改WyuGlass.Card普通状态，下一次进入动画会重新录制当前位置的新玻璃帧。
- 与上轮live shared element关系：ToolCard的真实节点仍record到persistent pool layer；现在它内部的动态玻璃也先由本wrapper预载为静态RenderNode，所以pool/overlay回放的是静止玻璃效果。返回时源卡照常record但不本地绘制；handoff后同一层显示。动画结束恢复动态。底行foot/表面列填充、pool生命周期、去ghost/per-session/普通入口yield等完全不动。
- 只改WyuGlass.kt（新增imports drawWithContent/rememberGraphicsLayer/drawLayer 和 frozen modifier）。assembleRelease成功，git diff --check通过；zipalign -P16 OK；install-r成功 lastUpdate20:47:54 pid18363 crash空 speed0.9。`wyu-frozen-glass-20261218-2047.apk` 7,038,831B sha256 `331486282d77549cf2b11eae29c6d3846dc0ee6d4f7babb128c720ce5e807e06`。仅编译安装启动/代码审查，未自行触摸UI；用户自验动画期间玻璃停下不动/无闪烁、结束瞬间恢复动态是否无跳色，及多个卡/切页/返回取消时的效果。基线46fb088。


## 61. 纠正上一节过度范围：不再冻结容器页玻璃，只有共享元素自身静止预载（20:51，产物 `wyu-sharedpreload-20261218-2051.apk`）

用户：“live shared element不要影响到容器页面，现在容器页面有问题，卡片玻璃背景会跳变，更多图标打开后还会出现容器页面模糊突然变清晰的问题”。

- 根因是第60节把冻结 wrapper 加到了全局 `WyuGlass.Card`：动画期间所有容器页的动态玻璃卡也在 morphActive 首帧录成静态层。容器页的目标玻璃卡首次录制可能还在mask缩放/组合中，纹理偏软；动画结束统一解冻回动态，出现卡片背景跳变、更多图标目标页从模糊突然变清楚。这属于全局冻结对容器页的副作用。
- **撤销全局冻结**：`WyuGlass.kt` 通过 git 恢复到46fb088（仅撤销d806396的frozenGlassLayer/morphFrozenModifier及3个仅它为加的imports）。现在普通 `WyuGlass.Card` 在动画中/结束都按库原来的动态采样路径，不受morphActive开关影响；容器页不再被冻结/解冻，卡片玻璃背景不跳、不会因录像软而突然变清楚。第60节整体方案作废（仅保留其“共享元素本身静态”的意图，改成下一条的source-only实现）。
- **仅源共享元素静止预载**（ToolsScreen.ToolCard / MoreToolScreen.MoreToolCell）：各增加 `liveFrameSealed/liveHiddenSeen` remember布尔数组。drawWithContent仅当 `surfacePool.surfaceFor(route)` 返回本卡共享surface时：
  - 当进入共享阶段（live surface active）尚未sealed，调用 `live.layer.record { 真卡drawContent() }` + markRecorded **一次**，sealed=true；以后这张卡的pool RenderNode动画全程直接drawLayer，不再重采或重录（真正的预载静态玻璃/图标）；容器页的其它WyuGlass.Card完全无关。
  - `hiddenNow = flyingRoute == route` 变化时（open→return、return→handoff）重置sealed，让真正回到home的同一节点录一帧新的实际玻璃状态再冻结，保持live shared element终点一致。
  - 无pool surface（普通状态/池释放后）恢复原局部graphicsLayer录制；sealed/hiddenSeen false。flying时仍不本地drawLayer，overlay画同一layer；handoff后本地显示同一静态帧。
  - ToolCard/More的真实surface内容不再每次draw重录，只共享源自己的RenderNode静止回放；目标容器页其它卡照常动态。
- 保留46fb088所有功能：live shared element pool、原cornerFilled/footRow/drawFoot/drawCardSurface底行&表面列算法、去ghost、per-session、全局0.9、yield普通入口等。
- 验证：assembleRelease成功，git diff --check通过；zipalign -P16 OK；install-r成功 lastUpdate20:51:08 pid22426 crash空 speed0.9。`wyu-sharedpreload-20261218-2051.apk` 7,038,831B sha256 `dbd7e7f7564cb2aa562034adf62ff4c7f97efe1ea4c15e8ea938d4fe6ca86e45`。只编译安装启动/代码审查，未自行手势；用户自验容器页卡片玻璃不跳、More打开页清晰度不突变、共享卡自身仍保持静止玻璃。基线d806396。


## 62. 修复 live shared element 对容器页/退场回弹的三处影响（21:02，产物 `wyu-livefix-20261218-2102.apk`）

用户反馈：① 更多图标打开后工具页面仍模糊→突然清晰；打开工具后卡片玻璃背景采样异常→结束才正常；② 退出回首页卡片缩小回弹时四周背景比壁纸浅一点、像遮罩；③ 退出时卡片背景采样概率性错误、结束跳正常。上一节只撤全局冻结未真正修根因，本轮定位三处：

### A. 正常打开不再把缩放中的页面快照盖在 live 目标页上
- 根因：上一版opening compositor为了给opaque live layer做淡出，在**所有** opening 把 `pageImage`（pagePrimeJob捕获的、带当时mask缩放的页面bitmap）以互补alpha铺在最上层。正常opening的真实目的页本来就在窗口mask下live且清晰；该截图被放大后发软，直到 overaly结束才露出真实页，故 More/Tile/工具页模糊→清晰。也掩盖/扰乱了container真实动态玻璃。
- 修 `CardMorph.CardMorphOverlay` 正常opening回归原策略：**只有 cancelRequested && pageImage!=null** 才在底层铺opaque page snapshot（页面将pop，需它兜底）。正常opening不画pageImage，窗口内透出live destination。
- 新 `drawLiveSurfaceAlpha(surface,rect,alpha)`：`drawContext.canvas.saveLayer(bounds, Paint().apply{this.alpha=alpha})` → drawLiveSurface → restore；用真实layer alpha让live共享卡/图标淡入，不再用opaque live layer+页面快照顶层的替代。Opening恢复原层序/时钟：
  - Card：live RenderNode按 `morphArtworkAlpha(progress)` alpha画在窗口头部；foot原 `drawFoot(footStrip,footRect,morphCardFootAlpha(progress))`；底层是live真实dest（cancel时page snapshot）。
  - Tile：原 `drawCardSurface(texture.artwork,hole.rect,morphSurfaceAlpha(progress))` + live icon RenderNode按 `morphArtworkAlpha(progress)` 叠上。真实页面始终live可见→到p1是GPU按真实mask收束，不再从放大的旧截图切回清晰。

### B. 共享源仅 opening 封帧；返程每帧用真实Home节点更新（修概率性错误采样/跳正常）
- 上一节source-only sealed在return新Home composition首个可见帧就seal，但首帧玻璃可能尚未完成预定位置采样/主题/页面backdrop还没ready，概率性录到错误纹理；动画末尾handoff才恢复动态→跳正常。
- 修 ToolCard/MoreToolCell drawWithContent：
  - opening在pool surface active且`flyingRoute!=route`（本地可见）时只record+mark一次seal，共享源保持静止预载（上一轮目标），容器其它卡无冻结。
  - return当`flyingRoute==route`（hiddenNow，overlay唯一可见时）**每draw都record+mark**真实Home节点最新RenderNode，sealed=false，绝不把首帧封死；handoff hiddenNow变false时再录新帧，然后pool disposed回局部layer。保证落点玻璃就是当前实际采样。
- 仍保留原footRow/cornerFilled/drawFoot/drawCardSurface表面列，不动。

### C. 返程回弹露出真实rest Home，修复卡片四周偏亮的“遮罩圈”
- 根因：旧return整个回弹阶段洞外仍画captured home backdrop（其travel/wallpaper/content独立较软尾部仍在缩放/淡出），而卡片缩到小于原位再弹回时，洞外那圈captured背景比真实壁纸略亮/偏色；同时real home的contentProgress被return动画拉到0（缩小下沉），无法提前揭示真实背景。看起来像一圈遮罩。
- 修 `CardMorph.CardReturnOverlay`：
  - 返回期间不再把真实home内容拉到缩小态：`raw.animateExit(1f){ applyContent(1f) }`，真实Home保持rest（仅非retiring owner且ownership有效时写）。fallback final applyContent(1f)仍在。
  - 新常量 `MorphLiveHomeRevealFrom=0.94f`（raw exit fraction；raw→1即landing，>1是underdamped回弹）。当 `!retiring && raw.value>=0.94f`：
    * captured `MorphBackdrop` 的 drawWithContent 不再绘制洞外背景（只留真实live Home在overlay后可见）；
    * Canvas也不再画洞外black dim；
    * Canvas仍在hole内画live缩回/反弹的RenderNode（page snapshot渐隐完即live layer），源本地副本在flying期间继续隐藏。 因Home已rest且其普通容器玻璃正常动态采样，回弹过程的洞外就是实际壁纸/实际Home，不再有较浅遮罩圈；落地按原handoff同一live layer。
  - raw<.94仍由captured backdrop负责大部分退场；retiring并行旧窗口不进入该路径。
- `WyuChrome.WyuPageScaffold`: morph期间整个page受mask graphicsLayer缩放，container动态玻璃若继续采root（屏幕固定）壁纸会相对变换错位→结束回root时跳正常。新增 `morphPageMoving = WyuMorphPageState.morphActive && !homeCapturePending`，将 `sampledPageMoving=pageSliding||morphPageMoving`，此时内容 LocalGlassBackdrop/LocalBlurBackdrop 改采本页 `backgroundBackdrop`（与page同父变换录制，矩阵相对恒定/可缓存，和stage51普通横滑一致）。结束morphActive=false自动回root；静止同像素。
- `WyuMorphState`新 `homeCapturePending`：openTool openPending=true时同步true，recordHomeLayers完成/取消/preempt挂起取消/新tap取代pending时清false。捕获那一帧page自己的backgroundBackdrop被suppress为空，所以此时must用root而非空的local；用公开的pending state（在composition已先true）而非draw-phase suppress flag，避免捕获帧采样空backdrop发黑。普通container cards在动画其余帧均正常动态，不冻结/不解冻整卡。
- 验证：assembleRelease成功，git diff --check通过；zipalign-P16 OK；install-r成功 lastUpdate21:02:18 pid5566 crash空 speed0.9。`wyu-livefix-20261218-2102.apk` 7,038,836B sha256 `3e22af581a45f5ec6e330969159e0aac007d7713cc812c93647c4677770c78ce`。只编译安装启动/代码审查，无法自行触摸，用户自验三项反馈；若仍有模糊需确认是mask缩放本身还是动态glass。基线7b1f3d4。


## 63. 修复正常退出背景回弹消失（21:07，产物 `wyu-reboundfix-20261218-2107.apk`）

用户：“正常退出动画的背景元素回弹怎么没了，打断启动动画还是有的”。

- 根因：第62节为修回弹时较浅捕获遮罩圈，把 `CardReturnOverlay` 的 `raw.animateExit(1f){ applyContent(1f) }` 固定了真实Home的contentProgress为1。raw>=.94后又隐藏captured MorphBackdrop露出真实Home，而那层Home不再被exit弹簧收缩/回弹，所以正常return的背景元素（图标/内容收缩后的回弹）消失。打断opening的反向走 CardMorphOverlay 的 cancel 分支，使用自己的expand.animateExit+backdrop.close，未被改动，所以仍有回弹。
- 修（仅CardMorph.kt这一行及注释）：恢复 `raw.animateExit(1f){ applyContent((1f-it).coerceIn(0f,1f)) }`。逻辑：return raw从0→1时 contentProgress从1→0，真实Home背景内容收拢；underdamped exit把raw弹过1时contentProgress贴0，随后raw回落到1以下，contentProgress0→1回弹；协程结束仍`applyContent(1f)`确保精确rest。第62节raw>=.94时跳过captured backdrop/dim、露出真实Home的策略保留——现在露出的是被真正exit弹簧驱动的live Home，所以既继续消除较浅的捕获遮罩圈，也恢复背景元素回弹。未动打断opening路径。
- 只修改CardMorph.kt 1行逻辑+注释；assembleRelease成功，git diff --check通过；zipalign -P16 OK；install-r成功 lastUpdate21:07:56 pid15664 crash空。`wyu-reboundfix-20261218-2107.apk` 7,038,836B sha256 `832c3c795ec5f1b0844d0c5f40dc7b051cfc0ed405fe959f0e34ca35050c94f9`。注：设备当前 `wyu_motion_speed` 查询为1（会话早先设过0.9，现可能用户/外部改回；本次未改该设置）。只编译安装启动/代码审查，用户自验normal return背景回弹与打断opening一致，且前一轮较浅ring修复仍在。基线5f9bc74。


## 64. 撤销“揭示真实 Home”实验，恢复完整捕获背景回弹与原位置（21:10，产物 `wyu-returnrestore-20261218-2110.apk`）

用户：“不行，更糟糕了！完全没回弹，并且其他卡片还错位了”。

- 第62/63节C的尝试有根本问题：为了消除较浅的捕获背景圈，在 raw>=.94 把 captured MorphBackdrop+dim 撤掉，改露真实 Home，并让真实 Home 的 `contentProgress` 走 1→0→1。但该全局 `contentProgress` 会缩放/下移真实页面内容，导致落地前露出时其它背景卡片位置错位；同时真正可见的欠阻尼背景回弹来自 captured MorphBackdrop 的 travel/wallpaper 独立弹簧，被阈值提前关掉后正常 return完全无回弹（cancel opening走另一overlay仍正常）。第63节只恢复contentProgress还不够，因为capture已被隐藏，而且更放大了错位。
- 本轮 **完整撤销C实验**（CardMorph.kt）：
  - 删除 `MorphLiveHomeRevealFrom` 常量与 `liveHomeRevealed` 条件；
  - `CardReturnOverlay` 的洞外背景 drawWithContent 恢复始终 `clipPath(Difference){ drawContent() }`，全程显示 captured home backdrop；
  - 洞外 black dim 恢复 `if (!retiring && dim>0f)`；
  - `raw.animateExit(1f){ applyContent((1f-it).coerceIn(0f,1f)) }` 保留（原始逻辑），结束时applyContent(1f)。
  - 这样正常return的可见背景/图标由原 MorphBackdrop(travel underdamped+wallpaper clocks)驱动并完整回弹；真实Home的contentProgress虽按原逻辑更新但始终被overlay捕获层遮住，落地前不再露出，所以不会出现其它卡片错位。raw<结束前不揭示真实home，原handoff序不变。
- **保留**：5f9bc74的A（normal opening不再用缩放page截图叠live destination；真实alpha live layer；原foot/column）、B（opening source seal，return每draw从真实Home record）、morph期间page-local glass源/homeCapturePending、全局去冻结、live surface/pool、原底部填充算法、去ghost/per-session/yield等。只撤C所涉代码，其它没有回退。
- 说明：撤C后，当时用户报告的“回弹时四周略浅于壁纸的captured halo”可能仍存在（这正是C想修但失败的副作用）；这次优先恢复你指出的更严重回归：完整回弹和卡片不错位。若halo仍在，后续需在不改变真实Home contentProgress、不撤掉原捕获回弹的前提下单独调背景匹配，不能再提前露真实缩放中的Home。
- 验证：assembleRelease成功，git diff --check通过；zipalign-P16 OK；install-r成功 lastUpdate21:10:32 pid19534 crash空。`wyu-returnrestore-20261218-2110.apk` 7,038,831B sha256 `828e61041b364593ceaee84aa14bfd3db3170343c710606b224e1b67049036bb`。设备speed当前1（用户侧设置，未改）。只编译安装启动/代码审查，用户自验正常退场回弹恢复且其它卡片位置正常。基线bd7d078。

## 65. 返回改用 live 首页当背景，不画 home capture，根治自动画矩形洞/放大残影与圆角外直角填充（00:40，产物 `wyu-livehome3-20261220-0040.apk`）

用户：先反馈「首页卡片返回时原来位置阴影覆盖不全导致观感异常 / 叠了一层没覆盖阴影的背景遮罩 / 直角变」，又反馈长按放大启动后返回「超出原位的部分被截取残影」，再指定「直接返回时用 live 首页当背景、不画 home capture 根治」；并圈出截图里卡片底部圆角外露出的方形填充块要求修掉。

- 根因统一：返回 `CardReturnOverlay` 画的是捕获的 home 位图（`SharedHomeLayers` wallpaper+content），而 `cutOutMorphSource` 用 `bounds±3px` 的**直角矩形 CLEAR** 把源卡片从 content 里擦掉→返回落地段（或回弹缩过卡片时）洞的直角边/外扩 3px 从卡片圆角外露出=方角填充块/阴影不全；长按放大启动时卡片像素超出 bounds，擦除范围罩不住→残影。只要返回还在画捕获位图，就要靠几何去裁，裁不准。
- 改法（MainActivity.kt + CardMorph.kt）：
  - `CardReturn` 删 `home: SharedHomeLayers?`；`closeTool` 不再 `holdFlying(session.id, toolRoute)`、不传 home；`preemptForInput` 里 abandoned 的 CardReturn 删 `home=opening.home`；`settleMorphState` 的 `replaceFlying` 只保留 `cardMorph`（仅打开飞行时隐藏源卡），返回不再隐藏 live 源卡。
  - `CardReturnOverlay` 删 `home` 参数、`wallpaperImage/contentImage` 以及外层 `clipPath(Difference){ MorphBackdrop(...) }` captured 背景整块；保留 Canvas：`dim` 遮罩、窗口内 live surface/foot、page snapshot 淡出、落地 `onHandedOff()+handingOff=true` 停画。删掉 `backdrop.awaitAtRest()` 等待（只保留 `backdrop.close()` 让本 session 私有 backdrop 时钟走到终态可 dispose），raw 到 1 就落地上 swap。
  - live 首页在返回/重开期间保持 rest：`CardReturnOverlay` 不再用 `raw` 驱动 `contentProgress`（`raw.animateExit(1f)`、reopen `raw.animateOpen(0f)`，前后 `applyContent(1f)`）。若还原第63/64节那样 1→0→1 缩放，live home 真实卡片会缩小4%+下沉16dp，与窗口内 live surface 的 target 几何错位→源卡双影＋所有背景卡片错位（正是第64节回退的原因）。回弹改由窗口自身 exit spring 承担（过冲缩进卡片再回弹），背景真实卡片固定可见。
  - 打断打开反向：`CardMorphOverlay` 新增 `liveBackground = openCancel.value && backStack.lastOrNull() != morph.route`；cancel 已 pop 回 home 后不再画 captured `MorphBackdrop`（pop 前仍画，打开阶段要求 captured 背景）；`CardMorphOverlay` 基础打开路径不变。
- 效果：正常返回、返回途中重开、打断打开三种路径背景都是真实 live home（卡片圆角/阴影/主题玻璃由 home 自己画），矩形洞和直角填充块不再存在；长按放大卡片的 capture 不再用于返回，超界残影消失；打开方向 captured 捕获/算法不变。
- 验证：真机 `wyu_motion_speed=0.3/0.4` 录屏+逐帧抽帧看正常返回、打断打开、长按后启动返回三条路径：cutout 矩形消失、卡片四角无直角块、源卡无双影、背景卡片不偏移；crash buffer 空。`assembleRelease` 成功，`git diff --check` 通过。APK `wyu-livehome3-20261220-0040.apk` 已装机（设备 192.168.x.x）。测完已把 `wyu_motion_speed` 恢复为 0.1。基线 18761f5。

## 66. 修正 65：返回必须保持源槽隐藏（否则双卡），并恢复背景缩放回弹（00:47）

用户对 65 反馈两条：①「相当于卡片下面一层又叠了一层卡片」——65 删了返回的 `holdFlying`/`replaceFlying` 分支，live 首页源槽一直画着源卡，同时窗口内 `drawLiveSurface` 也画同一张卡，两层叠在一起；②「退出动画背景缩放也给搞没了，给我恢复」——65 把 `CardReturnOverlay` 的 `applyContent` 锁死在 1，`contentProgress` 的 1→0→1 缩放回弹没了。

- 修法（均只在返回路径）：
  - `MainActivity.closeTool` 恢复 `WyuMorphPageState.holdFlying(session.id, toolRoute)`；`settleMorphState` 的 `replaceFlying` 恢复 `liveReturn?.let { it.session.id to it.route }`。源槽由 `flyingRoute` 在卡片展示处隐藏，窗口内池化 live surface 是唯一可见的卡片副本，落地 `onHandedOff` 时才 `releaseFlying` 交回源卡。
  - `CardReturnOverlay` 恢复 `raw.animateExit(1f) { applyContent((1f - it).coerceIn(0f, 1f)) }`（尾部 `applyContent(1f)`），背景 live 首页重新跟随 exit 弹簧缩放/下沉回弹。65 担心的双影不成立：源槽是空的，缩放后的 live home 不会和窗口内的卡片叠影。
- 验证：0.1/0.3 倍速录屏逐帧看正常返回（含「常用」首页）、长按放大启动返回、点开后立即打断三条路径：只有窗口内一张卡片、背景卡片随 `contentProgress` 下沉/缩放后回弹、源槽落地瞬间恢复、长按超界残影无、crash 空。`assembleRelease` 成功，install 成功；`wyu_motion_speed` 已恢复 1。APK `wyu-livehome5-20261220-0047.apk`。

## 67. 卡片底部圆角外灰色缺口填充与 live 阴影裁切（01:13，提交 `9be0dde`，产物 `wyu-footfill2-20261220-0113.apk`）

用户：上一版返回时卡片底角圆角外仍有灰色三角缺口（圈出两处）。

- 根因两层：① `drawFoot` 只从 `content.bottom` 起铺底行，卡片底角圆弧外到窗口边界那一小块没铺到；② 即便铺了，live 层录制时把卡片自带阴影烤进圆角外切角区，整层画上去又把填充压成灰色。
- 修（`CardMorph.kt`）：`morphCardFootRect` 填充顶边上移到 `content.bottom - 缩放后卡片圆角 - 1px`，先画填充、后画 live 层（打开/返回 Card 分支同规则）；画 live 层前 `clipPath(squirclePath(content, liveRadius))` 裁掉角外烤入的阴影。
- 验证：0.12 倍速录屏逐帧采样左下角像素，弧线外为填充色（e7f0fb 级）而非灰；无 crash。APK `wyu-footfill2-20261220-0113.apk` 已装机，`wyu_motion_speed` 恢复 1。

## 68. 打断反向补 holdFlying 修双卡；退出背景缩放改由 live 首页消费 homeTravel/homeWallpaper（01:35，产物 `wyu-bgscale-20261220-0135.apk`）

用户：「正常退出已经不会了，但打断动画还是有双卡叠层；两种情况的退出背景缩放还是没修复！」

- 双卡根因：`MainActivity.interruptOpening()` 设 `openCancel` 后没 `holdFlying`，home 已回到 NavHost live 可见，窗口里又画卡片副本 → 两张叠一起。修：`openCancel.value = true` 后 `WyuMorphPageState.holdFlying(current.session.id, current.route)`；落地 `onHandedOff` 释放，中断/接管由 `settleMorphState()` 的 `replaceFlying` 兜底。
- 背景缩放丢失根因：第 66 节让 live 首页当背景后，原驱动捕获位图的 `contentProgress` 没有页面消费者（`WyuChrome` 内容层只剩 `translationY = pull.contentOffset`），`travel/wallpaper` 时钟空转。
- 修（WyuMorphState.kt / WyuChrome.kt / CardMorph.kt / MainActivity.kt）：
  - `WyuMorphPageState` 删 `contentProgress/ContentShrink/ContentLift/inputEpoch/ownsContent/suppressPageSettle`；新增 `homeTravel/homeWallpaper`（`claimHomeBackdrop/publishHomeBackdrop/releaseHomeBackdrop`，按 session.id 单所有权）+ `homeContentAlpha(pull)`（0.55→1 smoothstep）+ `HomeContentShrink=.14f`、`HomeWallpaperZoom=.20f`。
  - `CardReturnOverlay` 与 `CardMorphOverlay`（`cancelRequested` 分支）用 `LaunchedEffect` + `snapshotFlow` 把私有 `backdrop.travel/wallpaper` 发布给首页，离场 `releaseHomeBackdrop`；落地 `backdrop.awaitAtRest(homeBackdropSettleTimeout())`（按 speed 放宽）后再 `onSwap()`，避免回弹未尽就摘层。
  - `WyuPageScaffold`：`isHomeRoute = morphRoute == "home"`；壁纸 `drawBehind` 按 `homeWallpaper` 做 `scale(1 + 0.20*pull, pivot=center)`；整个 SubcomposeLayout 加 `graphicsLayer`（scale = 1 - 0.14*travel、alpha = homeContentAlpha(travel)）。非首页不受影响。
- 验证：0.25 倍速录屏 + logcat 采样：`travel` 1 → 过冲约 -0.10 → 0，`wallpaper` 1 → 0，欠阻尼自然回弹；打断录屏确认窗口内与 home 只有一张卡；最终 `wyu-bgscale-20261220-0135.apk` 在 `wyu_motion_speed=1` 下冒烟：正常返回、0.25s 后 BACK 打断均回「常用」首页，crash 空；`wyu_motion_speed` 已恢复 1，设备 `192.168.x.x`。

## 69. 设置重排 / 我的卡片改读教务学籍卡片 / 头像方形裁切（12:05，产物 `wyu-studentcard-20261220-1202.apk`）

用户：设置排布优化（壁纸/外观收进「个性化」二级页，演示模式几经确认后仍放回个性化，演示模式不单独占设置主页；设置新增「实验性功能」卡片承载 HDR 二级页）；默认主题改晨雾、原默认改叫性能；我的信息卡片头像置顶、竖排学号/学院/专业并新增班级；头像可自选图片并裁切正方形；去掉头像右下角编辑角标与退出登录提示；信息来源改为教务「信息查询 → 学籍卡片」。

- 设置（`SettingsScreen.kt` / `WyuTools.kt` / `MainActivity.kt`）：新增 `ROUTE_SETTINGS_PERSONALIZATION`、`ROUTE_SETTINGS_EXPERIMENTAL`；设置主页只剩「个性化」「实验性功能」「关于」三块。个性化页含壁纸 + 外观（深浅色/主题/字号/取色方案）+「其他 → 演示模式」开关；实验性功能页含 HDR（仍受 `isRuntimeShaderSupported` 门禁，写入后 recreate）。`PersonalizationScreen` 接收 `authVm` 用于演示模式。
- 壁纸默认值（`WyuWallpaper.kt`）：枚举顺序改 `Mist("晨雾") / Default("性能") / Custom("自定义")`，默认与本地缓存回退都改成 Mist；注释中的「默认主题」语义同步改为晨雾。
- 信息卡片（`MeScreen.kt` / `WyuAvatar.kt` / `WyuWallpaperCrop.kt`）：头像 84dp 居中，点整圆选图 → 复用 `WyuWallpaperCropDialog(square=true, title="裁切头像")` 方形视口 → `WyuAvatar.setAvatar(context, source, crop)` 裁方后压到 512px 存私有目录；移除右下角编辑角标与「退出后将清除…」提示。`ProfileDatumRow` 竖排「学号/学院/专业/班级」，左标签右值，值不截断可换行，行间 `dividerLine`。
- 数据来源（`SsoApi.kt` / `AuthViewModel.kt`）：真实接口为教务 `GET new/student/xjkpxx/edit.page?confirmInfo=`，Referer 必须是 `https://jxgl.wyu.edu.cn/new/welcome.page?ui=new`（菜单里「信息查询 → 学籍卡片」）。页面是服务端渲染表格，`SsoApi.fetchStudentCard()` 用正则读 `<td>字段：</td><td><label>值</label>` 的姓名/学号/院系名称/专业/班级（专业末尾带 `-`，需 `trimEnd('-')`），返回 `SsoStudentCard`。`connectJxgl()` 进入 Ready 后自动 `refreshStudentCard()`，结果写 SharedPreferences（`card_*`）并通过 `studentCard: StateFlow` 暴露；失败保留缓存，退出登录清空。MeScreen 优先用学籍卡片，缺字段才回退 ehall `deptName` 的 `collegeAndMajor()`（已过滤本科生/年份/班级噪声）。演示模式改用 `DemoCollege/DemoMajor/DemoClass` 预设。
- 验证：真机确认设置主页无演示模式、个性化底部有演示模式开关且开关后「我」页切换演示数据；「我」页正确显示学籍卡片中的学号、学院、专业与班级（全部来自学籍卡片，非 ehall 拼串）；头像选图后进入方形裁切框，确认后头像更新；crash buffer 空。最终包 `wyu-studentcard-20261220-1202.apk`（sha256 前 16 位 `69de681684740356`）已装机。

## 70. 体育馆/洗澡/电费页布局调整 + 恢复二级页推拉转场（12:24，产物 `wyu-layout-20261220-1224.apk`）

用户：①体育馆预约项目卡片全部合并成一张大卡片，行间用分隔线；②洗澡页热水/冷水余额对调并合并成一张大卡，中间横线分隔，宿舍修改入口改到「冷水余额/热水余额」标题与宿舍号旁的大号「修改」按钮，恢复进入修改宿舍的转场，开阀按钮移到热水余额下方并保留提示，删除「开热水」标题，按钮文字改「热水开阀」；③电费页删除独立充值卡片，在结果卡原「电量正常」位置放「充值」按钮并去掉电量状态胶囊，充值记录移到顶栏「更多 → 充值记录」的圆角玻璃 sheet（遵循既有 sheet 规则）。

- `GymScreen.kt` / `GymSheets.kt`：新增 `GymSportProjectGroup` 单卡 + `GymSportProjectRow`，行间 `HorizontalDivider(dividerLine)`；点击仍打开项目场馆 sheet。
- `LxtScreen.kt`：`MergedBalanceCard` 合并冷水在上、热水在下；`BalanceTitle` 标题放 `WyuType.title3`，`DormTag` 放大到 `WyuType.body2`，右侧独立「修改」胶囊按钮（冷水 → `onBind`，热水 → `onBindValve`）；删除 `DormCard`/`DormRow` 选择弹窗；热水区保留使用中胶囊、提示文案与主按钮，按钮文案「热水开阀」；删除独立 `ValveCard` 标题。
- `ElecScreen.kt`：删除 `RechargeEntryCard` 与 `ElecGoodGreen`/低电量状态胶囊，`ResultCard` 标题行右侧改放「充值」按钮（`info != null` 可点）；顶栏菜单新增「充值记录」，`RechargeRecordSheet` 用 `GlasmioBottomSheet` + `GlasmioSheetTopToolbar` + 不透明外壳 + 恢复原玻璃 appearance 展示 `RechargeRecordCard`（`forceSolidGlass=true`，时间范围菜单保留）。
- `MainActivity.kt`：修复转场屏蔽范围。原来的 `touchesToolHome` 只要 from/to 任一为工具首页就 `None`，把 `lxt → lxt/bind`、`lxt → lxt/valve` 等工具二级页推入和返回动画一并吃掉。改为 `isWyuTopLevelToolSwitch(from, to)`，只屏蔽「首页 ↔ 工具首页」顶层切换；工具首页进入二级页及返回恢复 iOS 推拉（含预测返回），右滑屏蔽集合仍只有工具首页。
- 构建：`:app:assembleRelease` 成功；按用户要求未做真机验证。APK 已复制到桌面 `wyu-layout-20261220-1224.apk`（本轮验证用临时截图已清理）。

## 71. 深色 sheet 取主题色 / 50% 玻璃按钮杂色 / 洗澡改宿舍改 sheet 两列卡片（12:45，产物 `wyu-sheetdark-20261220-1245.apk`）

用户：①深色模式下 sheets 背景不要纯黑，改成很深的主题色；②50% 状态下右上角玻璃按钮渲染一次有杂色，改成跟 sheets 展开时的渲染方式一致；③洗澡卡片数字余额字体再加大；④修改宿舍二级页改用 sheets，选择楼栋及之后改成两列卡片。

- Glasmio 库（`glasmio-src` 提交 `3c3e6a0`）：新增 `LocalGlasmioSheetDarkBackground` / `LocalGlasmioSheetDarkCell`，`IosSheetMaterial.tableColor` 深色分支取注入色；`IosOverlays` 的 sheet 外壳/单元格同色。`IosSheets` 中不透明 sheet 在 50%（partially expanded）时保持展开态的 glass 材质与 `directBackplate`，避免按钮采样到不透明黑底产生的杂色；顶栏按钮恢复原 `LocalGlassAppearance`。已临时关掉 glass native 编译并把 Java 目标降到 17 后 `publishToMavenLocal`，随后还原构建文件。
- 应用 `Theme.kt`：深色时用 `lerp(scheme.background, scheme.primary, 0.12f)` 注入 sheet 深背景，`lerp(scheme.surfaceContainer, scheme.primary, 0.12f)` 注入单元格色，随主题/深浅实时变化。
- `LxtScreen.kt`：`BalanceAmount` 数字 40sp → 48sp / lineHeight 54sp；删除 `onBind`/`onBindValve` 路由回调，改 `showBindSheet` + `bindForValve` + `bindLevel` 三个状态，直接挂 `LxtBindSheet`。
- `LxtBindSheet.kt`（由 `LxtBindScreen.kt` 重命名重写）：四级选择（校区→楼栋→楼层→宿舍）共用一个 `GlasmioBottomSheet`，返回只切 `level` 不关窗；校区单列，楼栋/楼层/宿舍用 `LazyVerticalGrid(GridCells.Fixed(2))` 两列卡片；宿舍页底部固定 `SelectedRoomCard`（水表/热水机查询结果 + 确认绑定）；不透明外壳 + 原玻璃 appearance，符合既有 sheet 规则。
- `MainActivity.kt`：删掉 `lxt/bind`、`lxt/bind/1..3`、`lxt/valve`、`lxt/valve/1..3` 共 8 个路由及 `LxtBindDestination` 壳。
- 编译踩坑：项目用同包 `WyuIcons.Icons`，不是 `androidx.compose.material.icons`；`hapticClick` 具名参数是 `action`，且 `Card` 内部已自动 haptic，直接传 `onClick` 即可；`ui.bindMachine` 是委托属性，判空后需拷到局部 `val` 才能 smart cast。
- 构建 `:app:assembleRelease` 成功，`adb install -r` 自动装机（设备 `192.168.x.x`）。按用户要求未做 UI 验证。


## 72. 默认卡片主题去除磨砂玻璃，改为纯色玻璃（14:13，产物 `wyu-soliddefault-20261220-1413.apk`）

- 用户：“把默认主题的磨砂玻璃去除，改成纯色玻璃”；同时要求本次记忆单独创建，不修改 `.workbuddy`。
- `WyuGlass.Card`：删除 `LocalWyuBlurCardBackdrop` / `WyuBlurGlassCard` 分支。`solidGlass = liveBackdrop == null && (forceSolidGlass || cardTheme == Default || (wallpaper != Custom && !themedLiveGlass))`。因此自定义照片壁纸的「默认」主题现在走 `GlassSurface(RegularMedium, navigationSurfaceColor = glassStateColor ?: customTint ?: baseContainer, sampleBackdrop=false)` 的纯色玻璃，不再做壁纸磨砂。浅色容器底色为 White，深色为 `scheme.surfaceContainer`；预设 Default/Mist 仍用各自纯色代表色；Default 壁纸的 demo plain 纯色卡分支保持原样不创建 GlassSurface。Clear/SoftGlass 的实时玻璃路径不变；sheet 的 solidButtons/liveBackdrop 等优先级不变。
- `WyuChrome.WyuPageScaffold`：删除自定义壁纸偏默认主题时的 `rememberWyuBlurCardBackdrop` 生成调用与 `LocalWyuBlurCardBackdrop` provider（不再后台预模糊壁纸）。`WyuGlassFallback.kt` 旧静态回退实现暂留为未调用代码；`wyuIsTintedDiffusion` / `wyuDiffusionBlurDp` / `wyuDiffusionBlurDownsample` 仍供弹窗采样、顶栏等使用，未删除。`WyuCardTheme.Default` KDoc/summary 更新为“卡片用纯色玻璃，其余玻璃不受影响”。
- 验证：仅改 WyuGlass.kt、WyuChrome.kt、WyuCardTheme.kt，`git diff --check`通过；`:app:assembleRelease`成功；zipalign -P16 OK；cmd adb install-r成功，lastUpdateTime=2026-12-20 14:14:48 pid5530 crash空。`wyu-soliddefault-20261220-1413.apk` 7,055,215B sha256 `4ae469cce58dcd3f86283af995dba9f04ba672ad6d4c8b7051876305562329f8`。用户自验纯色玻璃外观。独立记忆文件在 Windows 工作区 `memory/2026-12-20.md`，未改 `.workbuddy`。


## 73. 往期教评/成绩改为学期卡片入口，BottomSheet 展示子项；成绩科目拆成独立卡片（14:20，产物 `wyu-termsheets-20261220-1420.apk`）

- 用户：“往期教评以卡片形式显示学期，点击后通过sheets展示详细子项；成绩也做一样的修改，但是科目卡片要拆出来不要连成一个大卡片”。
- **EvalScreen.kt 往期**：删除往期页的横向学期 chips + 内联任务卡列表选择逻辑（`selectedCode/selectedTerm`、切学期 scrollToItem、TermChips、selectedTerm block均移除）；`EvalPage` 新增 `onOpenTerm: (EvalTerm)->Unit`，`EvalContent` 以 rememberSaveable `openTermCode` + `termSheetVisible` 控制 sheet。往期页只列 `SectionTitle("往期学期", N 个)` + `items(pastTerms)` 的 `EvalTermCard`：每学期一张 Card（学期名、总课程数、已评价数、全部已评价/N已评价 badge、右箭头）。`EvalTermSheet` 用 GlasmioBottomSheet（Medium半展开、不透明纯色内容、原玻璃工具栏，同体测/LxtBindSheet），toolbar title 学期名 + Close；LazyColumn 顶部统计“共N门课程·已评价M门·点击课程查看评价明细”，下面复用 `EvalTaskCard` 逐门列出该学期任务。点击已评价任务仍走原 `openTask -> EvalScreen onOpen -> vm.loadEvalDetail -> AcademicDetailDialog` 展示逐题得分/意见；未开放任务仍显示原说明dialog。当前学期tab（page0）仍保持原来的任务卡列表+EvalTermHeader，不动。
- **GradesScreen.kt 成绩 tab**：`GradesContent` 新增 openTermCode/termSheetVisible/selected term；`GradesTab` 移除旧 TermChips+selected TermSummary+GradeList；保留概览三栏、footer，改列 `SectionTitle("学期成绩", N 个学期)` + 每个 `GradeTermCard`（学期名、共N门课程、trimNumber(totalCredit)学分、右侧学期绩点加权值+“学期绩点”+右箭头）。点击开 `GradesTermSheet`（GlasmioBottomSheet同eval约定，toolbar title 学期名+Close）；顶部统计学分/学期绩点/课程数。**科目不再一起装进一个 Card**：`GradeEntryCard` 每门课一张独立 Card（courseName、学分/考试性质/修读方式、scoreText、绩点、cjdm可看时右箭头），10dp间隔。点击单科仍调原 `vm.loadGradeDetail` -> GradeDetailDialog 成绩分析单。移除旧 GradeList/GradeRow，GPA tab未改；SectionTitle从private改internal供Eval复用。移除的 TermChips仍由公共AcademicUi保留供其它页面。
- 验证：`:app:assembleRelease`成功（一次误插 right brace 已修），git diff --check通过；zipalign -P16 OK；cmd adb install -r 成功（设备192.168.x.x），lastUpdateTime=2026-12-20 14:20:33 pid12870 crash空。`wyu-termsheets-20261220-1420.apk` 7,055,215B sha256 `c5b66a5ce0ab794100dc613c23d9458520b3fb801abf76d1d14a3dd5e94b17dd`。仅编译安装启动/代码审查，未操作UI；用户自验往期学期卡→sheet→课程明细、成绩学期卡→sheet→独立科目卡→分析单、排序/滚动。基线9ca4cb4。记忆写入独立 `memory/2026-12-20.md`，未改 `.workbuddy`。


## 74. BottomSheet 内所有玻璃统一采用实色玻璃（14:32，产物 `wyu-sheetsolid-20261220-1432.apk`）

- 用户：“sheets里面的玻璃全部采用实色玻璃”。
- `WyuGlass.Card`：`val forceSolid = forceSolidGlass || LocalWyuSolidButtons.current`；dark baseContainer看forceSolid用surfaceContainerHigh，themedLiveGlass取反forceSolid，solidGlass包含forceSolid，Default壁纸plain demo分支也被forceSolid跳过（sheet内即便Default壁纸也走solid GlassSurface）。因此 sheet content 外层已有的 `LocalWyuSolidButtons provides true` 现在不仅让按钮/胶囊纯色，还让所有 WyuGlass.Card 自动强制走 `GlassSurface(RegularMedium, navigationSurfaceColor=...opaque, sampleBackdrop=false)`；即使全局选通透/着色/自定义壁纸也不会在sheet里实时采样。统一局部名沿用 LocalWyuSolidButtons 避免大改调用点，KDoc更新为整个WyoGlass表面。显式 forceSolidGlass 仍兼容。
- 六组 GlasmioBottomSheet（EvalScreen EvalTermSheet、GradesScreen GradesTermSheet、LxtBindSheet、ElecScreen两个、GymSheets两个、PhysicalDetailScreen）：原 `originalGlassAppearance` 用于 outer/topbar/content。现在每个sheet定义 `originalGlassAppearance=LocalGlassAppearance.current` + `sheetGlassAppearance=original.copy(reduceTransparency=true)`；外层 `CompositionLocalProvider(LocalGlasmioSheetOpaqueBackground provides true, LocalGlassAppearance provides sheetGlassAppearance)`，toolbar `GlasmioSheetTopToolbar`/`GlasmioSheetToolbarButton` 继承reduceTransparency=true→按钮/任何库玻璃不采样、走实色。content provider恢复 `LocalGlassAppearance provides originalGlassAppearance` 并保留 `LocalWyuSolidButtons provides true`→WyoGlass Card/Button等走真正的实色玻璃配方(RegularMedium sampleBackdrop=false)，不是整片平色。六文件覆盖全部 GlasmioBottomSheet 调用点（共8个sheet函数）；其它页面/顶栏/底栏/普通dialog未改。
- 验证：`:app:assembleRelease`成功，git diff --check通过；zipalign -P16 OK；cmd adb install-r成功设备192.168.x.x，lastUpdateTime=2026-12-20 14:32:30 pid32628 crash空。`wyu-sheetsolid-20261220-1432.apk` 7,055,215B sha256 `2333e6631f8ff5220c1642545449096dfee3717845561a9dbe9012750cda6920`。只编译安装启动/代码审查，未自行触摸；用户自验各sheet在通透/着色/自定义壁纸下卡片与工具栏按钮均为静态实色、无背景采样。基线545d0d7。独立记忆 `memory/2026-12-20.md`，未改 `.workbuddy`。


## 75. 所有玻璃弹窗采样实际覆盖的页面内容，不再仅采壁纸（14:40，产物 `wyu-dialogbackdrop-20261220-1440.apk`）

- 用户：“把所有玻璃弹窗的背景采样改成实际覆盖的背景，而不是只采样背景”。
- 根因：所有 alert 弹窗都走 `WyuOverlayDialog -> GlasmioAlertDialog`，但调用 GlasmioAlertDialog 未传 `backdrop`，默认 `LocalBlurBackdrop.current` 在弹窗窗口拿到的是根宿主仅壁纸的 backdrop；弹窗表面虽然半透明模糊，只能看到壁纸采样，感知不到实际被盖住的页面内容。菜单早已用 `LocalWyuPopupMenuBackdrop`（background+body 实时栅格）。
- `WyuPopupCapture.kt` 新增 route-scope `WyuPageBackdropRelay`（`backdrop: Backdrop?` + `capture: WyuPopupCapture?` state，`publish(capture,backdrop)` / `clear(capture)` identity-safe）及 `LocalWyuPageBackdropRelay`。`WyuPageScaffold` 在已有 `popupMenuBackdrop`（`popupBackgroundBackdrop`+`popupBodyBackdrop`，即实际页面壁纸和内容层的实时栅格组合）和 `popupCapture` 创建后用 DisposableEffect 发布到 relay；dispose 只清自己仍持有的那份。`MainActivity.WyuRoutePage` 每 NavEntry remember 一个 relay，经 CompositionLocalProvider 下发，所以即使 dialog 调用是 WyuPageScaffold 的兄弟/屏幕顶层(如 Eval/Grades DetailDialog)也能读取。
- `WyuDialogs.WyuOverlayDialog`：`dialogSurfaceBackdrop = LocalWyuPopupMenuBackdrop.current ?: pageRelay?.backdrop ?: LocalWyuWindowLayerBackdrop.current ?: LocalBlurBackdrop.current`，并显式 `backdrop = dialogSurfaceBackdrop` 传给 `GlasmioAlertDialog`。优先直接 local（dialog写在 scaffold content 内时），其次 route relay（顶层dialog），最后才回退只有壁纸的 root backdrop。WyuConfirmDialog/AcademicDetailDialog 和所有其他经 WyuOverlayDialog 的 alert 自动覆盖。Alert内层 controls 继续 sample dialog 自己的 surface (`LocalControlLensBackdrop`) 不变。
- `WyuOverlayDialog` 用 `DisposableEffect(popupCapture, retainingBackdrop)` 在 show/退出260ms期间调用 `popupCapture.retain()/release()`（同样支持 relay capture），让 scaffold 的 `popupCaptureActive>0` 在这些玻璃弹窗显示期间启用/刷新实时栅格；show 当帧即 retain，退出延迟结束才释放，防止弹窗壳在退出动画退化回纯壁纸。没有弹窗/菜单时仍不挂栅格监听，不增加常态负担。原 `LocalWyuPopupMenuBackdrop` 菜单路径不变。
- 范围：所有使用 `WyuOverlayDialog` 的玻璃弹窗（确认框、输入框、学术明细、电费等），不改非玻璃的 `WyuWallpaperCropDialog`（独立全屏图片裁切，不是玻璃弹窗）；sheet 已是实色不采样，未改。
- 验证：`:app:assembleRelease`成功，git diff --check通过；zipalign-P16 OK；cmd adb install-r成功设备192.168.x.x，lastUpdateTime=2026-12-20 14:40:20 pid13384 crash空。`wyu-dialogbackdrop-20261220-1440.apk` 7,055,215B sha256 `06a0c25f12507b43b2ba047e42c24831558758ec9ad9b65ca670a762c6e14c34`。只编译安装启动/代码审查，未自行触摸UI；用户自验各弹窗玻璃里能透出模糊的实际页面内容、打开/关闭期间采样稳定、不再只透壁纸。基线70bf777。记忆写入独立 `memory/2026-12-20.md`，未改 `.workbuddy`。


## 76. 性能优化第一阶段：点击关键路径去主线程重活、填充纹理异步化（14:45，产物 `wyu-perf1-20261220-1445.apk`）

- 用户先要求查明掉帧原因，随后“先做第一阶段”。诊断：gfxinfo 120Hz(8.31ms预算) 最近120帧 Vsync→FrameCompleted med12.23/p90 16.04ms；IssueDrawCommands→SwapBuffers med4.95/p90 7.08ms，UI Draw med1.02ms；累计Slow issue draw commands103、Slow bitmap uploads47、Slow UI thread81、GPU P50 4/P90 8/P99 19ms。结论非GPU满载，是点击前主线程纹理拷贝/像素循环/整页捕获延迟 + RenderThread/GPU/同步长尾；完整第一阶段含A填充纹理后台化、B关键路径整页导出削减、C位图复用等。
- **本轮已实现（第一阶段第一批，安全项）**：
  1. `WyuMorphState.MorphLiveSurfacePool(layers, scope: CoroutineScope)` activity-scoped；`resetForNewOwner()`在acquire时清旧fillTexture并revision++避免复用旧卡残影。新 `captureFillTextureInBackground(surface, recordedBefore,onDone)`：scope.launch等待真实节点首次record到persistent layer（snapshotFlow revision>recordedBefore，1s上限），在Main调用 `surface.layer.toImageBitmap().asAndroidBitmap()`一次，然后 `withContext(Dispatchers.Default)` 执行原 `buildMorphFillTexture(bitmap)`（cornerFilled/footRow原算法），完成后回Main `surface.updateFillTexture(texture)`，overlay draw读取fillTexture状态会自动由fallback主题色切原底行纹理。onDone finally复位UI launching flag。
  2. `ToolsScreen.ToolCard`/`MoreScreen.MoreToolCell`：删除点击scope内联 `toImageBitmap + buildMorphFillTexture`；点击同步 `acquireNew(route)`，立即 `onClick(snapshot)`开morph（不再等待纹理），随后调用 `captureFillTextureInBackground(surface, recordedBefore) { launching=false }`。因此点击同帧进入openTool，纹理准备异步并与首页层捕获重叠。纹理未到时CardMorph已有主题色/gradient fallback，不影响动画启动。
  3. `CardMorph.cornerFilled()`输出算法不变（阈值 maxA-maxA>>4、逐行透明边界、实心左/右色填充一致），但把每行一次getPixels+setPixels（2*h次JNI往返）改成一整块 IntArray `getPixels(0,0,w,h)`→循环→一次性 `setPixels`；内存换速度，并已挪到 Default。
  4. `MainActivity.recordHomeLayers`：pageLayer/toImageBitmap后的 `cutOutMorphSource(raw,cutout)`（全屏ARGB copy + Canvas CLEAR）移入 `withContext(Dispatchers.Default)`，主线程只做渲染层readback并等待结果；bitmap本身仍为非阻塞后台工作，finally/cancel语义不变。pool构造改传scope。
- **第一阶段尚未做/留后续**：pagePrimeJob全屏预抓未删（取消/并行打断依赖它保持首帧与retiring，需要和打断路径一起改）；homeLayer wallpaper/content全屏toImageBitmap仍未彻底替换为RenderNode；没有新增固定位图池/复用（只有清理fill旧纹理防残影）；saveLayer每帧、返回共享源重复record属于第二阶段;未加Trace计时/未做改后Perfetto复测。所以本轮不是第一阶段全部，只落安全高收益第一批，需用户实测点击启动延迟是否改善及纹理fallback是否出现短暂颜色差异。
- 验证：`:app:assembleRelease`成功，git diff --check通过；zipalign-P16 OK；cmd adb install-r成功192.168.x.x，lastUpdateTime=2026-12-20 14:45:48 pid18783 crash空。`wyu-perf1-20261220-1445.apk` 7,055,215B sha256 `eb3641eb7ff39c44cdd12bec31574e758db51050e56cb0b0a6f2320deabbfe6d`。只编译安装启动/代码审查，未自行点击验收。基线fac0117。独立记忆 `memory/2026-12-20.md`，未改 `.workbuddy`。


## 77. 删除 pagePrimeJob：实时遮罩页承接 + 打断时按需抓当前帧（14:54，产物 `wyu-noprime-20261220-1454.apk`）

- 用户：“pagePrimeJob删掉，寻找替代方案，使打断动画连贯运动，而不是直接切到动画首帧，然后看情况继续第一阶段”。
- **删除** `MainActivity.kt` 的 `var pagePrimeJob`、`interruptOpening` 里的取消/等待 sharp、`preemptForInput` 里的取消、`openTool` 成功创建 CardMorph 后整段 `scope.launch { withFrameNanos×3; recordNavHostPage; cardMorph.copy(page=...) }`。正常打开不再为了可能发生的打断预抓整页 bitmap、不再占着 shared pageCapture flags、不再在动画途中做一次全屏 toImageBitmap/内存分配；也让上一节第一阶段“正常open不抓page”真正落地。
- **替代方案（on-demand live handoff）**：
  1. 正常打开期间目的地页始终是 live masked composable，opening compositor 本来就不画 page snapshot（只 `cancelRequested && pageImage != null` 才画），所以不需要 prime。
  2. `interruptOpening` 仍先同步 `openCancel=true`；`CardMorphOverlay` 的 `expand.animateExit(0f)` 从当前 Animatable `expand.value`/`WyuMorphPageState.morphWindowProgress` 直接反向（不重建、不重置）。在按需截图还没到时，目的地仍在 NavHost 栈顶、仍受 activePageMask 实时缩放，窗口内保持透明，用户看到的就是真实 live 页继续随反向进度收拢——不会闪卡片底色/不会跳到“动画第一帧”。
  3. 打断瞬间才 `cancelCaptureJob` 调 `recordNavHostPage(startImmediately=true, expectedRoute=current.route)`：draw hook 在下一实际绘制帧，把当时的画面与 `pageMaskAtCapture=activePageMask(...)` 同一帧成对记录。sharp返回后设置 `cardMorph.page/pageMask`（原卡片/返回布局中的mask差补偿 `drawPageInMask` 仍保留，按 current mask / baked mask 继续缩放）；然后才 navPop 让 home 成为 live 可交互，捕获页快照在 overlay 内无缝接替已离栈的 live 页。返回按钮/系统 BACK 都走 interruptOpening。
  4. 若即时抓帧未得到（draw hook没应答），保留 live page 不 pop，用原来的普通 `recordNavHostPage(expectedRoute)` 再试一次；仍失败才按原逻辑 navPop（onCancelled兜底），异常路径不卡死。
  5. preemptForInput 仍取消正在进行的 on-demand cancelCaptureJob 并清理共享 capture flags；已经获得 page 的被打断 opening 仍可照旧转 retiring CardReturn 从当前 fraction 继续收拢；打开初期的 modal 阶段本就不接受新卡输入，回到 home 中途预占的 page 已由 on-demand 快照提供，因此不再依赖 prime。
- **第一阶段其余**：本轮只做 pagePrime 替代及顺带消掉每次正常打开的一次全屏预抓；homeLayer wallpaper/content toImageBitmap 全面RenderNode化、固定位图池复用暂未动（风险/收益考量留后续），每帧saveLayer与返回时共享源重复record属第二阶段未动。填纹/ cutout后台化、即时onClick等第76节保留。
- 验证：`:app:assembleRelease`成功，`git diff --check`通过；全仓 grep 已无 `pagePrimeJob`。zipalign-P16 OK；cmd adb install-r成功192.168.x.x，lastUpdateTime=2026-12-20 14:54:31 pid24431 crash空。`wyu-noprime-20261220-1454.apk` 7,055,215B sha256 `94bcf88c3abcdcd66643f28f9e4efe2e408649b48ac95a0fbaf471b0050732b8`。只编译安装启动/代码审查，按用户此前要求未自行触摸UI；用户重点自验：打开中途BACK/返回按钮反向是否从当前位置连贯收拢、无闪底/无跳到首帧，快速等片刻后打开另一卡是否连贯并行，恢复落地是否正常。基线faa7855。独立记忆 `memory/2026-12-20.md`，未改 `.workbuddy`。


## 78. 修复删除 prime 后取消打开时卡片瞬间拉长到底部（15:03，产物 `wyu-interruptfix-20261220-1503.apk`）

- 用户反馈：“打断动画出问题了，取消打开时卡片会一瞬间拉长显示到底部然后又恢复正常，请修复”。
- 根因（第77节 lazy page 的竞态）：`interruptOpening` 立即 `openCancel=true` 后，`CardMorphOverlay` 的 `LaunchedEffect` 立刻 `expand.animateExit(0f)` 启动反向。旧 prime 在打断前就让 `pageImage != null`，所以 opening Canvas 始终有 opaque page 垫层；删除 prime 后头一两帧 `pageImage == null`，但 opening Canvas 仍按当前 progress 画 `drawFoot / drawLiveSurfaceAlpha`（progress<0.28 foot/artwork 淡回），下方是 live masked page在缩 —— 没有捕获页垫底时，这段底行拉伸/卡片作品就被单独暴露，读成“卡片拉长到窗口底部又恢复”。等按需 snapshot 到达、或动画落回后即恢复，正是用户看到的一瞬。
- **修 `CardMorph.kt`（仅该文件）**：
  1. `CardMorphOverlay` 反向动画的 `LaunchedEffect` key 增加 `page`；`cancelRequested` 且 `page == null` 时不再立刻 animateExit，而是在当前 progress 保持 live masked page 的静止帧等待 lazy exit snapshot。`page` 一旦被 Main 的 on-demand capture 写入，key 变化取消等待、重启 effect，从同一 `expand.value`/`backdrop` 当前值调用 `expand.animateExit(0f)` + `backdrop.close()`；不重置动画、不切首帧。等待最长 `ExitSnapshotWaitMillis=180ms`（Nanos normally 1 frame）防止抓帧失败卡死。
  2. 为防止 capture 失败/超时路径重现该闪：新增 `waitingWithoutExitPage = cancelRequested && pageImage == null`，此时把 `layerArtwork / layerFoot / layerSurface` 全置0（不把 opening 的拉长填充叠在 live 页上）。正常成功路径 `pageImage != null` 后 α 完全按原公式恢复；失败路径反向仅显示 live masked page 缩小，绝不闪拉长卡面。
- 等价行为核对：旧流程取消时有 prime（可能模糊）先垫底，动画立即启动，sharp 到了再替换；新流程无预抓，打断时捕获最终 sharp（当前 mask 同帧）后才启动反向，之后绘制层序/α/面具补偿与原流程一致。暂停仅发生在打断瞬间抓下一实际绘制帧（约1帧），反向从当前进度，不回到首帧；第77节正常打开不再预抓的全屏性能收益保留。
- 验证：`:app:assembleRelease`成功，git diff --check通过；zipalign -P16 OK；cmd adb install-r 成功设备192.168.x.x，lastUpdateTime=2026-12-20 15:03:09 pid880 crash空。`wyu-interruptfix-20261220-1503.apk` 7,055,215B sha256 `cb0eaf4084e4901c1269582b481afda278604126a2b39167f2717fdc9a6fed1b`。只编译安装启动/代码审查，未自行触控；用户自验打开中途 BACK/返回（早/中/晚阶段）不再出现卡片瞬间拉长到底部，反向从当前位置连贯回卡片。基线12eaf88。独立记忆 `memory/2026-12-20.md`，未改 `.workbuddy`。


## 79. 撤回 lazy 打断实验，恢复 pagePrimeJob（15:16，产物 `wyu-restoreprime-20261220-1516.apk`）

- 用户实测第78节的“等 on-demand exit snapshot 后才反向”仍无效（打断时卡片仍会瞬间展开），最终明确要求：恢复 `pagePrimeJob`，恢复后原 bug 消失。
- 处理：将 `app/src/main/java/com/wyutools/app/MainActivity.kt`、`app/src/main/java/com/wyutools/app/ui/CardMorph.kt` 整体恢复到 `faa7855`（第76节性能第一批完成、尚未删除 prime/加入等待 guard 的版本）；删除仅用于诊断的未跟踪 `ui/WyuTrace.kt`。`git diff faa7855 -- MainActivity.kt CardMorph.kt` 为0行；即第77节(12eaf88)、第78节(db648e3)的 lazy pagePrime 删除/替代与快照等待 guard 全部撤回，`pagePrimeJob` 声明、三帧后抓 page 并写回 cardMorph.page、打断时取消 prime并立即反向的原有逻辑全部回来。保留 faa7855 的异步 fill texture/cornerFilled批量像素/cutout后台拷贝，不保留任何本轮临时日志。
- 调查记录（为何撤回）：在设备上临时记录到快速回退时 `expand` 从约0.228直接到0.049（有一帧间隔约179ms），反向早期落入 artwork/foot 淡入区，卡片拉伸层就暴露；延迟启动反向无济于事，并影响连贯性。按用户决定不再继续此方向，恢复已验证正常的 prime 流程。后续如再优化只宜单独处理性能，不改打断时序/首帧垫底。
- 验证：`:app:assembleRelease`成功（恢复版本命中已有缓存），git diff --check通过；zipalign-P16 OK；cmd adb install-r成功192.168.x.x（从临时debug换回release），lastUpdateTime=2026-12-20 15:16:50 pid19887 crash空。`wyu-restoreprime-20261220-1516.apk` 7,055,215B sha256 `d7f37a38a5832878bff6e859e6ce538af87f3c87e9a6c7d35b3e468da95bdf3b`。已按用户授权用 adb input操作过设备复现快速返回并采集临时日志，临时trace sink已移除；`run-as`临时文件位于debug app私有目录但debug已被release覆盖不可访问。用户可正常操作。基线db648e3（源文件恢复至faa7855）。独立记忆 `memory/2026-12-20.md`，未改 `.workbuddy`。


## 80. 按用户要求回退全部性能优化（第一阶段实验全部撤销）（15:18，产物 `wyu-revertperf-20261220-1518.apk`）

- 用户：“把优化全部回退”。
- 将 faa7855（第76节第一阶段性能优化）改动的5个源码文件全部恢复到其父提交 `fac0117`：`MainActivity.kt`、`ui/CardMorph.kt`、`ui/ToolsScreen.kt`、`ui/MoreScreen.kt`、`ui/WyuMorphState.kt`。`git diff fac0117 -- 这5文件`为0行，即：
  - ToolCard/MoreToolCell 恢复为点击时先 `graphicsLayer.toImageBitmap().asAndroidBitmap()` + 主线程 `buildMorphFillTexture`，完成后才 `onClick`（原来的首帧foot纹理同步保证）。
  - `cornerFilled` 恢复原来逐行 `getPixels/setPixels` 的2*h JNI往返写法。
  - `MorphLiveSurfacePool` 恢复原构造(无 Activity scope)、无 `resetForNewOwner`、无后台 fill capture；`MorphLiveSurface` 仅原 markRecorded/updateFillTexture。
  - `recordHomeLayers` 恢复主线程先pageLayer.toImageBitmap再 `cutOutMorphSource(raw,cutout)`（全屏拷贝/擦洞在主线程）。
  - `pagePrimeJob` 等 morph 打断流程/所有其它功能代码保持恢复后原状（已在 ec2da8b 恢复为 faa 版，当前又随faa整体回退到 fac0117，两版这些morph代码相同）。
- 第76~79节是试验/撤回历史，源码现回到第75节 fac0117 行为；第75节之前的 UI 功能（学期卡片、实色sheet、实际背景dialog等）不在优化范围，保留。诊断临时文件/日志早已删除。未动 `.workbuddy`。
- 验证：`:app:assembleRelease`成功（恢复的源码匹配原构建缓存），git diff --check通过；zipalign-P16 OK；cmd adb install-r成功192.168.x.x，lastUpdateTime=2026-12-20 15:18:04 pid21435 crash空。`wyu-revertperf-20261220-1518.apk` 7,055,215B sha256 `850b2b29cc414f3c95a4c90a05aba90183c82287e64cf57c3136e2e3e00b6674`。用户可正常使用设备。独立记忆 `memory/2026-12-20.md`。


## 81. 动画背景缩放启动/退出统一同一弹簧曲线并保持实时速度（15:28，产物 `wyu-backdropcurve-20261220-1528.apk`）

- 用户：“让动画背景缩放在启动过程中和退出过程中完全连贯，使用同一曲线，做到在动画任意时刻可以连贯地随停随动”。
- 基线：第80节已把源码回退到 fac0117（全部性能优化撤回、pagePrime原流程保留），本轮只改背景时钟，不动卡片/页面窗口的 animateOpen/animateExit，不动性能。
- 根因：`MorphBackdropTrack.retarget(command)` 按方向选不同弹簧：OPEN 用 travel `stiffness=110,damping=1`（临界、无回弹），CLOSE 用同一刚度但 `damping=0.55`（欠阻尼、要回弹）；用户要同一曲线，且旧 `turnedVelocity` 把当前速度大小截到 `3*speed` 后强行反号，造成方向切换时速度跳变；新 session 只复制位置不复制速度，也会在交接时速度归零。
- 修 `CardMorph.kt`：
  1. 背景两个方向共用方向无关的 `MorphBackdropSpring`（travel：stiffness110、damping0.55、欠阻尼保留退出回弹，同时启动用同一spec）和 `MorphWallpaperSpring`（wallpaper：stiffness70、临界阻尼）。删除 `MorphBackdropOpenStiffness/MorphWallpaperOpenStiffness`、方向分支、`turnedVelocity`、`MorphRetargetMaxSpeed`；将旧 Exit 命名改为中性。壁纸本来就同 spec，本轮统一命名/travel opening spec。
  2. `retarget` 直接把 Animatable 的**真实当前速度**（保留符号、不截断、不反向）作为 `animateTo(target, sameSpec, initialVelocity=...)` 的初速。位置/速度连续（C0/C1）；中途停/反向/再打开由同一欠阻尼弹簧自然减速-停-折返，不再瞬切另一条曲线或给速度冲量。正常从静止开始打开/退出同样同一条二阶曲线（镜像目标）。
  3. `MorphBackdropTrack` 构造新增 `initialTravelVelocity/initialWallpaperVelocity`（seed，首次 retarget 消费，之后读实际速度）；`MainActivity.newMorphSession()` 从上一 track 复制 `travel.velocityVector.value`/`wallpaper.velocityVector.value`，使快速换卡/新session接管窗口时背景位置与速度都连续。
  4. `MorphBackdrop` 捕获背景的 wallpaperPull 加 `.coerceAtLeast(0f)`，与 live home WyoChrome 中 `homeWallpaper.coerceAtLeast(0f)` 完全同式；travel 允许负向过冲（scale略放大/alpha clamp）已两边一致；live/captured content均 `scale=1-.14*pull`, `alpha=homeContentAlpha(pull)`。这样任意时刻从捕获背景切到live home公式一致。
- 行为预期：启动的 travel 背景现在也走欠阻尼spec（到1后最多约12%过冲，但过冲阶段背景内容alpha已为0，不可见；只保留曲线一致性），退出仍有原回弹；wallpaper仍独立更慢的70临界曲线（层内方向同曲线，层间保留壁纸最慢的景深）。中途打断时背景保留既存惯性先沿原方向衰减再返回，而不是瞬时倒车；同卡快速重开继续原轨迹。未改窗口的弹簧速度/回弹常数。
- 验证：`:app:assembleRelease`成功，git diff --check通过；zipalign-P16 OK；cmd adb install-r成功192.168.x.x，lastUpdateTime=2026-12-20 15:28:40 pid30188 crash空。`wyu-backdropcurve-20261220-1528.apk` 7,055,215B sha256 `26d1e119707b4a6c1f264eeba4a65c06fe9604ade30a592b9f7dfab5169b1aa3`。只编译安装启动/代码审查，未自行触控；用户自验开/退背景曲线一致、任意时刻BACK/再打开连续（背景有惯性，不瞬变）。基线664753a。独立记忆 `memory/2026-12-20.md`，未改 `.workbuddy`。


## 82. 启动背景改回实时玻璃、快速连续启停去抽搐与底部填充旧色修复（15:55，产物 `wyu-livebg-20261220-1555.apk`）

- 用户：“启动动画的背景玻璃组件也要和退出动画一样实时渲染；然后快速连续启动退出动画会有抽搐的问题，无论是背景还是卡片/图标的动画都有，去修复，可以录屏查看问题”；期间补充：“一镜到底动画的底部拉伸填充很不稳定，老是会填充到其他颜色”。
- 调查：授权后用 adb input 操作真机并 `screenrecord` 录了快速开合序列（临时文件已删）。临时 debug app-private 文本 trace（最终已移除、仓库无 WyuTrace）数值显示：
  - 第81节“保留实际速度原符号”实为缺陷：快速取消时 travel=.108 仍以 +3.94 朝外，16ms 后冲到 .256；wallpaper .064→.148，背景反向膨胀，和窗口/卡片已经回缩相反 = 抽搐。改为临界阻尼并对初速按 ω·剩余距离封顶后，CLOSE 帧 travel .121→.066→.030→.019→…单调到0，无过冲。
  - 取消时原布局需在反向启动后 `navPop()` 才重新组合 home，临时 trace 曾出现约179–216ms帧间隔，expand .132→.045/.015 大跳，卡片/图标随之跳 = 抽搐。将真实 home 在 opening 全程保留后，同样取消的 exit 帧约8–20ms连续（debug有日志时），.132→.117→.106→.094→…，pop不再触发整页重组卡顿。
  - 底部填充错色：`MorphLiveSurfacePool` 8个持久图层复用，`fillTexture` 没随 `acquireNew` 清空；若当前纹理捕获/构建失败，新卡会继续拿上一张卡的底行/表面纹理，颜色自然串到别的卡。fallback fillColors本来正确。
- 改动：
  1. **开启期间真实 home 继续组合绘制**：`MainActivity.transitionSpec` 对 morph push 不再 Enter/Exit 都 None，而是用 `fadeIn(tween(holdMillis=1200/WyuMotion.speed, LinearEasing), initialAlpha=0.999f)` + `ExitTransition.KeepUntilTransitionsFinished`。alpha基本恒为1不可见，仅提供持续时长把 outgoing home 场景保留在 AnimatedContent 中（真实 HomeScreen、真实玻璃/背景采样，非截图/录像）。`WyuRoutePage.pageSliding` 额外排除 `openingOnly/homeCapturePending`，消除 morphActive LaunchedEffect 晚一帧导致 `WyuFrozenHomeHost` 首帧冻结玻璃的竞态。退出路径仍 live home。
  2. **启动窗口改用实时 home 背景**：`CardMorphOverlay` 的 `liveBackground = true`（原先只在 cancel+popped 才不画捕获位图）；效果上 opening/exit 都看真实首页玻璃与壁纸缩放。`SharedHomeLayers` 捕获仍在用于本轮保持兼容，但 opening 不再把它绘制成背景；原 MorphBackdrop 分支现为不执行备用代码。
  3. **Activity 生命周期发布 home 背景**：此前 `CardMorphOverlay`/`CardReturnOverlay` 各自在 effect 中 claim/publish/release，preempt 换 session 导致旧effect finally把 homeTravel/homeWallpaper reset0，出现正常→缩小的跳变。现在 `MorphBackdropTrack` 构造带 `homeOwnerId=id`；`launch(scope)` 立即 `claimHomeBackdrop(id)` 并启动 track 自己的 `snapshotFlow(travel,wallpaper).collect publish`；`dispose()` 才取消发布 job 并按owner身份 release。`newMorphSession()`先分配id并把id传给track。新session claim后旧track dispose的release因owner不同被忽略，背景跨overlay/session无空窗、无归零回跳、正常结束仍会归零。删除两个overlay里的 publisher effect。
  4. **背景弹簧去抽搐**：第81节保留原速度原符号撤销。`MorphBackdropDamping`由.55改1f；travel/wallpaper两向仍共用同一临界阻尼spec。`retarget`新增 `directionalLaunch(target,value,velocity,omega)`：初速朝新目标，magnitude=min(|实际velocity|, omega*|target-value|)，既立即反向随停随动，又保证临界弹簧不越过target产生反向膨胀脉冲。new session seed速度仅作为上界参考不会把旧的朝外高速继续放大。保留 `MorphBackdropSpring`/`MorphWallpaperSpring`方向无关及 wallpaper clamp、live/captured公式一致。窗口 animateOpen/animateExit 的既有弹簧和视觉没改，只通过去掉pop重组停顿改善其帧连续性。
  5. **底部拉伸填充旧色**：`MorphLiveSurface` 新增 `resetForNewOwner(){ fillTexture=null }`，`MorphLiveSurfacePool.acquireNew` 必先调用；即便新一轮纹理捕获失败，回退到当前snapshot.fillColors，绝不拿 reused surface 上一张卡的颜色。未恢复第76节性能优化（仍同步捕获、逐行像素等）。
- 排查中临时对 `WyuMorphState/CardMorph/MainActivity` 添加的 WyuTrace 文件/调用全部移除；最终 `grep -R WyuTrace app/src/main`为空；只留3个源文件修改。录屏设备临时文件 `/sdcard/wyu-rapid*.mp4` 已rm；已恢复 `svc power stayon false`；未改 `.workbuddy`。
- 验证：`:app:assembleRelease`最终成功，git diff --check通过；zipalign-P16 OK；cmd adb install-r成功192.168.x.x，lastUpdateTime=2026-12-20 15:55:26 pid23952 crash空。自动操作真机：正常打开连续截图看到 live home 保留在窗口下并缩放；debug版本数值录到取消反向单调无过冲、exit帧连续；最终release安装后跑开合正常启动。未做逐帧人工慢放验收；用户可自验 opening 背景玻璃实时动态/快速反复开关背景和共享元素是否不再抽搐/不同卡快速连开是否底行颜色始终属于当前卡。`wyu-livebg-20261220-1555.apk` 7,055,215B sha256 `f39d6240f4728ced473942c289be339ad329d40fda196a2bad188d026035ef34`。基线5181c06。独立记忆 `memory/2026-12-20.md`。


## 83. 撤回破坏展开动画的 live-home 场景保留实验，恢复原一镜到底展开（16:01，产物 `wyu-morphrestore-20261220-1600.apk`）

- 用户反馈第82节严重回归：“连续启动动画没了，而且还引进一个bug，动画一开始二级页面直接完全显示，没有展开过程！” 这是上一轮为了让 opening 背景玻璃实时，将 morph push 的 NavDisplay transition 从 `None togetherWith None` 改成 `fadeIn(tween(1200/WyuMotion.speed), initialAlpha=.999f) togetherWith KeepUntilTransitionsFinished`、并保留初始 home 场景的设计导致的。该改动破坏了原 GlasmioNavDisplay(GlasmioNavTransition) 在 morph push 时应保持的即时完成语义，使目标页在动画一开始直接完整显示，原共享窗口展开动画观感消失。**道歉，上轮 live-home 方案撤回。**
- 回退 `MainActivity.kt` 三处：`transitionSpec` 的 morph 分支恢复原来 `if(cardMorph !=null || openPending.value || topLevelToolSwitch) EnterTransition.None togetherWith ExitTransition.None`；`CardMorphOverlay liveBackground`恢复 `openCancel.value && backStack.lastOrNull() != morph.route`；`WyuRoutePage.pageSliding`恢复 `lifecycle != RESUMED && !morphActive`。CardMorph注释同步去掉“opening background live”声明。这样启动再次由原来的窗口/遮罩/共享元素一镜到底驱动，目标页不再直接全显。**“启动背景玻璃实时渲染”该需求当前未实现**（opening 仍用 captured home backdrop）；留待不会干扰导航/遮罩时序的独立方案，勿再用修改 NavDisplay push transition 的办法。
- 保留第82节其余独立修复：背景弹簧同向临界阻尼+有界 directionalLaunch（消除反向膨胀脉冲）、track-owned home publisher（跨session无归零闪跳）、`MorphLiveSurface.resetForNewOwner`（底部拉伸不再串上一张卡颜色）。这些不改窗口的 expand.animateOpen/animateExit 或 NavDisplay 展开流程。保留第81节两向同一 spec；不再保留旧的保符号速度策略。
- 验证：`:app:assembleRelease`成功，git diff --check通过；zipalign-P16 OK；cmd adb install-r成功192.168.x.x，lastUpdateTime=2026-12-20 16:01:00 pid29274 crash空。安装后真机点开页面并返回截图确认已恢复页面正常且进程存活；未再做完整逐帧慢放。APK `wyu-morphrestore-20261220-1600.apk` 7,055,215B sha256 `d41905e25102f20690a2ea3fbf3dab8e369019cc8ac6fac5b03ddfb9abcc4120`。设备临时 `/sdcard/wyu-seq-.png` 已删，无WyuTrace源码，未改 `.workbuddy`。基线75e91cd；独立记忆 `memory/2026-12-20.md`。


## 84. 修复打断启动动画时未展开的二级页面下缘闪现（16:16，产物 `wyu-flickerfix-20261220-1616.apk`）

- 用户提供录屏并要求专门修复：“打断启动动画的时候，二级页面没有被展开的部分突然闪现出来然后消失，导致视觉闪烁”。用授权 adb input + screenrecord 在 0.3 倍速复现同一现象（测完已恢复 speed=1、删设备临时录屏）：窗口遮罩边界还停在旧尺寸时，课表页第9/10节等未展开的下半页内容突然出现在圆角窗口边界之外，被遮罩外的 dim 压暗，几帧后消失，之后窗口继续正常缩回。
- 根因：取消打开时 `navPop()` 后 backStack 顶部已变成 home，`CardMorphOverlay(liveBackground=openCancel && top != route)` 立刻变为 true，overlay 停止绘制原来的 `home.content/home.wallpaper` 捕获底图，改为依赖下方 live home。但 NavDisplay 的 outgoing destination 在 pop 后仍会保留短暂数帧；这几帧里它的页面内容（下半部分未被窗口展开）仍被画在 live home 之上，overlay 没有了不透明 home cover，只剩 dim，因此出现“二级页面未展开部分突然闪现→被移除→消失”。开启正常阶段 liveBackground=false（有捕获 home cover）所以无此漏出。
- 修复只改 `MainActivity.kt` 传给 `CardMorphOverlay` 的 `liveBackground = false`（保留参数兼容）：整个取消反向过程继续用与 opening 相同的不透明 home captured cover 挡住任何 outgoing destination 残帧，直到反向结束 overlay 卸载；live home 的 travel/wallpaper 仍由 track-owned publisher 连续驱动（归位后无缝露出），正常 return 的 `CardReturnOverlay` live-home 路径完全未改。没有改导航 transition/mask/卡片弹簧/性能，没有恢复第82节被撤回的 live-home opening 实验。
- 验证：修复后同一 0.3 倍速录屏逐帧检查（Chrome headless 解码本机 H264录屏，临时 html/png只在Temp）：2.38–2.52s opening遮罩内正常显示；2.555s起窗口缩回时边界下方只出现 home 的洗澡/电费卡与背景，不再出现课表第9/10节或任何越界页面残影；后续缩回连续。测后 `settings put global wyu_motion_speed 1` 已恢复；设备临时 `/sdcard/wyu-userbug*.mp4` 已删；SPlayer仅为查看视频临时恢复后已最小化回托盘。最终 release zip -P16验证，APK `wyu-flickerfix-20261220-1616.apk` 7,055,215B sha256 `16b296dc0ab19f9eaf95a15b89709d74b12bb8d1d914d5c58876d7d071eff7fd`。cmd adb 安装成功（0.3倍速测试版同最终release），当前设备已换回最终 release，crash空；最终截图设备停在教评页面（功能正常，可自行返回home）。提交见 git log 最新 `fix(morph): hide lingering outgoing page during cancel`。基线 a41adcb。独立记忆 `memory/2026-12-20.md`，未改 `.workbuddy`。


## 85. 去掉退出/打断时的缩小回弹；自定义壁纸默认纯色玻璃卡片改用壁纸种子取色（16:26，产物 `wyu-norebound-tint-20261220-1626.apk`）

- 用户：“去除卡片退出动画的缩小回弹，打断启动动画也要同步改上；优化自定义壁纸默认主题的纯色玻璃卡片取色”。
- **退出/打断不再缩小回弹**（`CardMorph.kt`）：原来 `animateExit` 是两段：MorphCloseSpring(damping.82)→MorphCloseTailSpring(stiffness90,damping.68)尾段欠阻尼，raw progress 会越过目标造成窗口/卡片先缩到比卡片更小再弹回。现 `MorphCloseDamping=1f` 临界阻尼；删除全部 `MorphCloseTailHandoff/MorphTailStiffness/MorphTailDamping/MorphTailVelocityKeep/MorphCloseTailSpring` 和两阶段 handoff/cancel逻辑，`animateExit` 变单阶段 `animateTo(target,MorphCloseSpring,initialVelocity=launch*direction)`，launch=`MorphExitVelocity*span²`。对stiffness170 ω=13.04，span≤1时3span²≤ωspan，临界弹簧不会越过target：普通返回/取消打开从当前进度平滑减速到目标即停，无负 progress、无 shrink rebound；打断打开共用同一个 animateExit，因此自动同步。打开 animateOpen 仍临界250，背景 travel/wallpaper此前已临界1，窗口和背景都无过冲。重新开启/重开逻辑不变。
- **自定义壁纸 + Default 纯色玻璃卡片取色**（`WyuWallpaper.kt`/`WyuGlass.kt`）：此前 `glassStateColor(Custom)=null`，Custom 的默认主题 fallback `baseContainer` 在浅色恒为纯白、深色为中性 surfaceContainer，未利用已提取的壁纸色。新增 `wyuCustomWallpaperGlassColor(seedArgb,dark,tint)`：浅色用 `Color(seed).wyuLightGlassFaceColor(tint)`（与预设纯色玻璃相同向白提亮+.16白雾+可选tint，保留壁纸主色相成为淡色玻璃）；深色用 `wyuGlassFaceColor(dark=true,DefaultGlassDiffusion,tint)`（同 RegularMedium face响应）。种子取 `WyuAppearance.monetSeed`（已经由 WyuMonet Celebi+Score 从当前自定义照片提取并持久化，不新增逐帧/逐卡像素采样）。`WyuGlass.Card` collect种子，`solidColor=remember(dark,wallpaper,customTint,solidGlass,customSeed)`：仅当 solidGlass且 wallpaper Custom、cardTheme Default、非forceSolid(sheet)时用新函数；预设壁纸/Mist原有代表色不变，Clear/SoftGlass实时玻璃不变，sheet强制实色仍用中性 baseContainer，种子未就绪/失败回退旧容器色。customTint仍叠加，浅色自定义卡片不再是千篇一律纯白。
- 验证：`:app:assembleRelease`成功，git diff --check通过；zipalign-P16 OK；cmd adb install-r成功192.168.x.x，lastUpdateTime=2026-12-20 16:26:50 pid29150 crash空；安装后真机截图首页卡片正常渲染（浅色壁纸同源淡色，无布局/崩溃）。未做逐帧慢放；用户自验普通退出/开中途BACK无缩小回弹，自定义壁纸Default卡片淡/深色取色效果。`wyu-norebound-tint-20261220-1626.apk` 7,055,215B sha256 `c7884e6cd358174616996f70a12b7734b38daca177dba2b5a2cddd4c817bed9c`。基线68fbc55。临时设备录音/录屏已清理，speed=1；未改 `.workbuddy`，独立记忆 `memory/2026-12-20.md`。


## 86. 删除设置底部 shiyi 感谢；还原深色模式纯色玻璃卡片取色（16:42，产物 `wyu-thanks-darkfix-20261220-1642.apk`）

- 用户：“去掉设置底部的shiyi感谢；深色模式的纯色玻璃卡片取色还原”。
- `SettingsScreen.kt`：删除 GitHub 项目卡下方整段 `Text("部分接口实现来源于 shiyi，在此感谢。")` 及点击打开的 `ShiyiUrl` 私有常量（无其他引用）；保留保留项之后的 `Spacer(32.dp)`、GitHub项目卡和 SsoApi 源码里历史来源注释（非设置UI）。grep `部分接口实现来源于|ShiyiUrl` in SettingsScreen 为空。
- 深色纯色玻璃卡片取色还原：撤销第85节仅在 Custom+Default+非forceSolid+深色使用的 seed染色分支。`wyuCustomWallpaperGlassColor(seed,dark,tint)` 改回浅色专用 `wyuCustomWallpaperLightGlassColor(seed,tint)`，仅 `!dark` 时调用；深色 Custom Default 的 `solidColor` 回到 null → `navigationSurfaceColor = customTint ?: baseContainer`：普通卡 dark=scheme.surfaceContainer，sheet forceSolid dark=scheme.surfaceContainerHigh，和优化前一致的中性主题容器色（有customTint仍优先）；预设壁纸深色玻璃代表色未动，浅色自定义照片种子淡色优化保留，Clear/SoftGlass实时不变。
- 验证：`:app:assembleRelease`成功，git diff --check通过；zipalign-P16 OK；cmd adb install-r成功192.168.x.x，lastUpdateTime=2026-12-20 16:42:56 pid32588 crash空。APK `wyu-thanks-darkfix-20261220-1642.apk` 7,055,215B sha256 `ceb5613556a9ebf013a356671e92f27a06deee14606eb19d6b0b256796f63a73`。未自行逐项操作UI；用户可自验设置底部无感谢文案、深色纯色卡片恢复原取色。基线f87d4f4。独立记忆 `memory/2026-12-20.md`，未改 `.workbuddy`。


## 87. 实施方案 A：动态卡片转场降级、显式 card lens、采样降档（17:10，产物 `wyu-glassplanA-20261220-1710.apk`）

- 用户先要通透/着色玻璃卡片性能方案，确认“先方案A”。A 全部为运行时渲染优化，不动动画时序。
- **A-1 cardLensBackdrop 改为严格 opt-in**（`WyuGlass.kt`）：`exportCardLens = glassChildren && !solidGlass`，删除 Custom+dynamic 自动导出整个卡片表面的分支。卡内有嵌套玻璃 Button/TextButton/IconButton 的调用点显式加 `glassChildren = true`（脚本按括号匹配找出：JxglWebScreen 1、LxtBindSheet1、Campus1、Elec4、Me1、Lxt2、Exam1、Today3、Gym3，共17处）；纯展示/无嵌套玻璃控件卡不再建 layer。已改用纯实色（含临时demotion/sheet）的卡 `exportCardLens=false`，不再产生无用层。
- **A-2 转场采样降档**：`Card` 新读 `LocalWyuPageSliding.current || WyuMorphPageState.morphActive`；`LocalGlassSamplingScaleMultiplier` 静止仍0.5，转场时0.25（仅保留 live 的 hero卡实际采样），落定恢复0.5。**未降低 glassDiffusion/material**以避免颜色/质感阶跃，先只降采样成本。动态新增 `WyuTransitionCardSamplingScaleMultiplier=0.25f`。
- **A-3 主次卡降级**：`WyuGlass.Card` 新增 `keepLiveGlassInTransition:Boolean=false`；`demoteGlass=themedLiveGlass && transitionActive && !keepLive...`，并入 solidGlass。转场期间未被显式指定为主的 Custom Clear/SoftGlass 动态卡走 `RegularMedium,sampleBackdrop=false` 的实色玻璃 fallback（光面/圆角/布局不变），结束自动恢复动态；`LocalWyuSolidButtons provides(parent||force||demote)`让被降级卡的嵌套玻璃按钮也纯色，避免子控件继续采样/导出。浅色 custom 降级 fallback 用已有 wallpaper seed 淡色，深色用原 neutral container（不改上轮深色还原）。hero 当前只在首页 `ToolsContent` 用 `forEachIndexed` 把最前两张 `primaryGlass=index<2` 传入 ScheduleToolEntry/TodayToolEntry/ToolEntry→ToolCard→Card.keepLiveGlassInTransition；首页其余卡及其他页面的动态卡转场阶段默认都降级（每屏无显式hero则该页全降）。`Card` 的 keepLive 默认false，后续可逐步给别的页面 top1–2加。
- 其它：未改 WyoGlass Button正常配色、WyuChrome、导航/动画弹簧、深色取色还原；A3各层恢复依赖既有 pageSliding/morphActive 状态，无新增动画时钟。B 方案未启用，C未动。
- 验证：`:app:assembleRelease`成功，git diff --check通过；zipalign-P16 OK；cmd adb install-r成功192.168.x.x，lastUpdateTime=2026-12-20 17:10:33 pid30990 crash空。本轮仅编译安装启动/代码审查，未专门切Custom Clear/Soft做Perfetto前后量化；需用户在该档下自验转场流畅度、hero实时/其余落定后恢复是否跳色，以及带按钮卡在静止时是否仍显示正常。APK `wyu-glassplanA-20261220-1710.apk` 7,055,215B sha256 `5df602a76765753856184a7a4dc4c6f392c44f24e76e82a51b4c056abb91636c`。基线e5cbc5c。未改 `.workbuddy`，独立记忆 `memory/2026-12-20.md`。


## 88. 去除方案 A-3 主次卡转场降级，仅保留 A-1、A-2（17:15，产物 `wyu-glassplanA12-20261220-1715.apk`）

- 用户：“A-3去除”。
- `ToolsScreen.kt` 恢复 01c43ba^：删除 `forEachIndexed primaryGlass=index<2`、ToolCard/三入口的 `keepLiveGlassInTransition` 参数透传与显式 hero 标记。
- `WyuGlass.kt` 删除 `keepLiveGlassInTransition` 参数、`transitionActive` 驱动的 `demoteGlass`、solidGlass中的demotion条件、向子控件 `LocalWyuSolidButtons provides ...||demoteGlass`、为demoted临时卡定制的浅色seed tint放宽，恢复 01c43ba^ 的取色条件（浅色仅 Custom+Default+非force使用seed淡色，深色保持中性容器）。
- A-1保留：`exportCardLens = glassChildren && !solidGlass`，所有17处显式 glassChildren=true仍在未改。
- A-2保留：`Card` 内部转场检测 `LocalWyuPageSliding.current || WyuMorphPageState.morphActive`，仅用于采样倍率0.25→落定0.5；不再改变任何卡片的 solidGlass/live状态或配色，转场期间所有动态卡仍实时通透/着色，只降低临场采样分辨率。
- 验证：`:app:assembleRelease`成功，git diff --check通过；zipalign-P16 OK；cmd adb install-r成功192.168.x.x，lastUpdateTime=2026-12-20 17:15:14 pid5711 crash空。APK `wyu-glassplanA12-20261220-1715.apk` 7,055,215B sha256 `091399950d860da5722869d102f8a559e41ac85ad45aad2ca8e271e8ef1df265`。基线01c43ba，新提交见git log最新。未做Custom档Perfetto复测。`.workbuddy`未改，独立记忆`memory/2026-12-20.md`。


## 89. 方案 C 仅卡片玻璃：每页一份共享低清采样底图（17:21，产物 `wyu-glassplanC-20261220-1721.apk`）

- 用户：“方案C，只改卡片玻璃”。在已保留 A-1（cardLens显式opt-in）、A-2（转场采样倍率降档），无A-3降级的基础上实施共享采样；所有动态卡片仍实时通透/着色，颜色/动画/深色取色不变。
- `WyuGlass.kt`：新增卡片专用 `LocalWyuCardGlassBackdrop`（`staticCompositionLocalOf<Backdrop?>`）；`Card` 的 `GlassSurface(backdrop=...)` 从 `liveBackdrop ?: LocalGlassBackdrop.current` 改为 `liveBackdrop ?: LocalWyuCardGlassBackdrop.current ?: LocalGlassBackdrop.current`。显式 liveBackdrop 的卡片保持自己的专用源。只有 WyuGlass.Card 读取这个local；Button/TextButton/IconButton/胶囊、顶栏底栏、页面 chrome、弹窗、sheet玻璃全部继续用原LocalGlassBackdrop，不改参数/材质/透明度。卡片内部导出给子玻璃按钮的 cardLensBackdrop 仍走原 `glassChildren` 流程。
- `WyuChrome.kt` WyoPageScaffold：导入/调用库现有 `rememberSharedGlassBackdrop(base, source)`（glasmio-glass：SharedGlassBackdrop 把 source LayerBackdrop 压平成共享的 half-resolution sampled textures/full+bottom band，多个consumer共用层缓存；只采样像素降分辨率，轮廓/高光/文字仍原生）。每 page 取 `cardGlassSource = if(sampledPageMoving) backgroundBackdrop else (windowBackdrop as? LayerBackdrop) ?: backgroundBackdrop`，然后 `val sharedCardGlassBackdrop = rememberSharedGlassBackdrop(cardGlassSource, cardGlassSource)`；在现有 CompositionLocalProvider 内 `LocalWyuCardGlassBackdrop provides sharedCardGlassBackdrop`。静止动态卡采样根壁纸共享纹理；slide/morph采样本页随动壁纸层的同一共享栅格，避免每卡重放源DisplayList和嵌套纪录。
- 预期：一页N张动态玻璃卡由N份各自采样源/图层遍历变为1份共享低清栅格，多张卡只从同一纹理按自身位置/shape执行原生材质；进一步减少A1/A2后的RenderThread/GPU/recordLayer成本。A2倍率仍作用在卡自身材质采样的scale上。未改library源码，使用其0.1.7公开API。
- 验证：`:app:assembleRelease`成功，git diff --check通过；zipalign-P16 OK；cmd adb install-r成功192.168.x.x，lastUpdateTime=2026-12-20 17:21:33 pid13132 crash空。本轮只编译安装启/代码审查，没有切Custom Clear/Soft做逐帧或Perfetto前后量化；用户需实测高占用卡片页滚动/普通转场/一镜到底与返回是否更稳，动态玻璃是否仍实时通透且无明显糊/错位，其它非卡片玻璃观感不变。APK `wyu-glassplanC-20261220-1721.apk` 7,055,215B sha256 `dba5089da78b06b2c80aabf0c301f3b034048549097a8310424f69759c9a05e2`。基线9fc6821，未改`.workbuddy`，独立记忆`memory/2026-12-20.md`。

## 72. 电费充值记录 sheet 布局对齐截图（00:42，产物 `wyu-elecrecord-20261224-0042.apk`）

- `RechargeRecordCard`：标题「充值记录」+ 右侧点击范围改为 `WyuPopUpButton` 蓝色「近3个月」上下 chevron（原「时间范围」行去掉）；顶部说明文案删除。
- 三列统计改 `RechargeStatColumn`（无胶囊底）：合计 / 笔数 / 笔均，标签灰色小字在上，数值 28sp Bold 白色 + 单位灰字基线对齐；合计整数不留小数，笔均四舍五入取整。
- `RechargeMonthlyBars`：实心 `primary` 柱、宽 28dp、四角 8dp 圆角，柱高 `14+86*ratio`，柱顶数值无货币符号、柱底月份，去掉横向 spacedBy。
- `RechargeRow`：左列时间（body2 SemiBold）+ 次行 `record.method`（灰色 footnote2），右侧 `+80.00` 两位小数加号加粗；去掉金额胶囊、订单号与「已充值」；不再折叠前 5 条，全部记录直排。图表与列表之间保留 `dividerLine` 分隔线。
- 删除不再使用的 `formatYuanCompact`。构建成功，自动装机（`Success`）。未做 UI 验证。

## 73. Sheets 纯色底加高斯模糊 / 弹出菜单去分隔线（01:02，产物 `wyu-sheetblur-20261224-0102.apk`）

- Glasmio 库提交 `c9097e8`：新增 `LocalGlasmioSheetBackdropBlur`（0..1，默认 0 保持原样）；`glasmioSheetBlurTintAlpha(f) = 1 - 0.32f * f`。`IosOverlays.GlasmioSheetSurface` 在 `opaqueSheet && reduceTransparency && blur > 0` 时于 `navigationGlassBackground` **之后**接 `drawPlainBackdrop(backdrop = 独立 CrossWindowBackdrop(0.5x raster), shape = shapeProvider, effects = { blur(20.dp.toPx()) }, onDrawSurface = { drawRect(systemBackground.copy(alpha = tintAlpha)) })`；不透明系统底色仍由外壳先画，模糊与半透明主题色覆在其上、sheet 内容之下。`IosSheets`：897 行内容背景在模糊模式改透明（避免二次叠色），908 行顶栏 chrome 层改同 tint alpha。
- 踩坑：最初把 `containerColor` 传 `Color.Transparent` 再经 `drawRect(containerColor.copy(alpha = 1f))` → 变成不透明黑，整块 sheet 纯黑；且先画模糊会被不透明外壳盖住。改为保留原 containerColor、模糊层放到 `navigationGlassBackground` 之后解决。
- 应用 `Theme.kt` 全局 `LocalGlasmioSheetBackdropBlur provides 1f`（所有 sheet 自动生效）。
- 弹出菜单：`WyuTopBarMenu.kt` 去掉 `GlasmioMenuSeparator`、`dividerBefore`、`separatorCount`；所有顶栏「更多」菜单不再画组间横线。
- 构建发布补丁后 `:app:assembleRelease` 自动用 mavenLocal 新 AAR（transform 时间更新即可确认）。真机验证：电费页更多菜单三项无分隔线；充值记录 sheet 在浅色模式自定义壁纸下外壳呈壁纸模糊+主题色、内容卡仍纯色；无 crash。

## 74. Sheets 顶部半透明过渡改渐进模糊（01:14，产物 `wyu-sheetprogblur-20261224-0113.apk`）

- Glasmio 提交 `193bfcb`（应用代码未改，重发布本地 `glasmio-ui:0.1.7` 并清 Gradle 缓存后编译）。
- `IosSheets.kt`：不透明+模糊 sheet（`sheetBackdropBlur > 0f` 且 `reduceTransparency`）原先顶栏随 `topBarBlurProgress` 淡入的 `groupedBackground` 半透明色层，改为与 `appearance.usesBackdrop` 相同的 `Modifier.progressiveBlurBackdrop(chromeBackdrop, progress)`；`conditionalLayerBackdrop` 的捕获开关从仅 `appearance.usesBackdrop` 扩为 `appearance.usesBackdrop || (sheetBackdropBlur > 0f && topBarBlurProgress > 0.001f)`，仍复用 `reuseContent` + 顶带限高；零进度返回 `Modifier` 不画层。
- 保留 `scrollEdgeContentFade`；纯色 opaque（无模糊）分支原有淡入不变。
- 构建 `:app:assembleRelease` 成功并自动装机，启动无 crash。用户回复“可以了”。

## 75. 默认主题玻璃推广：卡片静态壁纸模糊，其它玻璃实时采样，底栏除外（14:09，产物 `wyu-defaultglass-20261224-1409.apk`）

- 用户：“把这种高斯模糊玻璃推广到所有默认主题的玻璃里面，但是要求除了卡片外，其他玻璃要实时渲染后面覆盖的内容而不是卡片只选染背景壁纸”，补充“底栏除外”。承接上一轮自定义壁纸+默认主题卡片的静态预烘焙高斯模糊壁纸（`WyuDefaultCardBlur.kt`），本轮推广到所有壁纸的默认卡片主题（晨雾/性能预设壁纸也强制默认主题）。
- 卡片（仍只染壁纸）：`WyuGlass.Card` 的 `cardBlurBackdrop` 条件从 `wallpaper == Custom && cardTheme == Default` 放宽到 `cardTheme == Default && wallpaper != Default && !forceSolid && solidGlass`。`WyuDefaultCardBlur.kt` 的 `rememberWyuDefaultCardBlurBackdrop` 增加预设壁纸源：用共享缓存 `PresetWallpaperSourceCache` 调 `wyuPresetWallpaperImage(wallpaper, dark, surface, view.width, view.height)` 栅格化同一套渐变（全页共用一份，避免每卡各建位图/缓存失效），再送进 `rememberWyuBlurCardBackdrop` 走 1/8（或着色档 1/16）+ 压暗 + 三次盒式模糊；自定义照片仍取 `LocalWyuCustomWallpaper` + 压暗。晨雾卡片由此变成半透明纯色玻璃面（同现有 `blurTintAlpha` 0.46/0.54，带 tint 0.66/0.58）+ 模糊渐变底；“性能”壁纸的 demo 纯色卡分支（`WyuSolidDefaultCard`）保持纯色不动；sheet 内 `forceSolid` 卡片仍实色。
- 其它玻璃（实时采样）：`wyuSolidButtonColor` 改为只有 `LocalWyuSolidButtons`（sheet 内容）才返回纯色底，其它情况一律 null，于是 `WyuGlass.Button`/`TextButton`/`IconButton`、`WyuChrome.WyuGlassPillButton` 在预设壁纸+默认主题下也 `sampleBackdrop=true` 走原生实时玻璃，实时采样各自背后的页面/壁纸（顶栏按钮、浮动标签、弹窗、菜单、气泡此前已是实时采样同一 `chromeBackdrop`/页面 backdrop）；sheet 内按钮/卡片保持纯色。`wyuSolidButtonColor` 的 forceSolid 取色逻辑保留（自定义壁纸混容器色，预设壁纸用 `glassStateColor`）。
- 档位统一：`MainActivity.WyuRoutePage` 的 `pageGlassDiffusion` 不再按预设壁纸降到 0.5：`cardTheme == Clear -> DefaultGlassDiffusion(0.5)`，其余（默认/着色）统一 `1f`，所以预设壁纸下顶栏按钮、标签栏、按钮胶囊、弹窗/菜单都进入与自定义+默认主题相同的着色磨砂实时玻璃档；`Theme.kt` 根 `GlassAppearance(glassDiffusion = 1f)` 同步。
- 底栏除外：`WyuChrome.WyuNavigatorBar` 仍对 Default 主题 `barAppearance = base.copy(glassDiffusion = 0f)`（通透档）；同时把 `cardTheme` 校正为生效主题（预设壁纸按 `Default` 算，与 Card/RoutePage 一致），避免此前在预设壁纸下若存过 Clear/SoftGlass 导致底栏不降 0f、被本次 1f 页面档带偏。底栏 backdrop/glassDiffusion=0 未动。
- `WyuCardTheme.Default` 摘要改为“卡片用壁纸模糊玻璃，其余玻璃实时采样”并更新 KDoc；`WyuChrome.WyuGlassPillButton` 注释同步。
- 验证：`:app:assembleRelease` 成功；APK 7,104,367B `wyu-defaultglass-20261224-1409.apk`，sha256 `632fa27f5bb62014e19b6a0180483f7d7ba02c4a18118224e4050798006bc8fa`；`adb install -r` 成功，启动无 crash（logcat crash 空，pid 29524）。装前截图确认自定义壁纸+默认主题卡片仍为壁纸模糊玻璃、底栏通透、顶栏按钮实时正常；未切真机到晨雾验证（用户自验预设壁纸卡片/各按钮玻璃实时性、底栏不变）。
- 未提交：工作区仍有此前未提交的右滑返回修复（`WyuPagerSwipe.kt` + 4 屏）、Plan D 静态卡片 backdrop（`WyuChrome`/`WyuGlassFallback`/`WyuPerfFlags` bit19）、`WyuActionBar` 标题居中重构；本轮在 `WyuGlass`/`WyuDefaultCardBlur`/`WyuChrome` 上继续叠加，暂未 commit。基线 `9ce9a62`。

## 76. 静态高斯模糊壁纸采样分辨率降至最低，模糊度略降（14:15，产物 `wyu-blurlowres-20261224-1415.apk`）

- 用户：“把高斯模糊采样分辨率降到最低，模糊度略微降一点”。
- `WyuGlassFallback.kt`：静态预模糊壁纸降采样常量 `BlurDownsampleDefault` 8→16、`BlurDownsampleTinted` 16→32（1/16 与 1/32 输出边长，1440×3200 壁纸约 90×200 → 45×100）；`boxRadius = blurDp*density/downsample` 随采样率按比例缩小，三次盒式模糊的等效模糊量基本保持。
- 模糊度略降：`BlurMinDp` 8f 不变、`BlurMaxDp` 32f→28f；映射 8dp + 20dp*d，默认 0.5 档 20dp→18dp（-10%），着色 1 档 32dp→28dp（-12.5%）。
- 同步更新 `WyuGlassFallback.kt`、`WyuDefaultCardBlur.kt` 的 KDoc/注释（1/8·1/16 → 1/16·1/32）。不改实时玻璃采样（`LocalGlassSamplingScaleMultiplier` 0.5/转场 0.25 已是库下限 1/8 最终倍率）、不改 sheet/顶栏渐进模糊。
- 验证：`:app:assembleRelease` 成功；APK 7,104,367B `wyu-blurlowres-20261224-1415.apk`，sha256 `cc1706013b75dda36bd9824a45aa61f22a4230068ec5ffff0ae1f9e5fc050b53`；`adb install -r` 成功，启动无 crash（pid 9266，crash buffer 空）。未 commit。

## 77. 静态模糊卡片左右转场：页内坐标采样 + 卡片冻结渲染（14:32，产物 `wyu-blurcardfreeze-20261224-1432.apk`）

- 用户：“修改使高斯模糊玻璃卡片在左右转场时背景采样固定成预定位置，跟实际背景的运动逻辑一致，可以通过卡片冻结渲染实现”。
- 根因：`WyuGlass.Card` 的模糊层 `wyuCardBlurLayer` 原用 `onGloballyPositioned { it.positionInRoot() }` 从固定窗口的模糊壁纸裁块；左右转场滑动时卡片根坐标跟着变化，裁取区域跟着卡片走，卡片内透出的模糊底相对屏幕固定，与随页面一起平移的实际壁纸背景不一致（入场页首次组合即处于偏移位）。
- 页内坐标：`WyuDefaultCardBlur.kt` 新增 `WyuPageContentCoordinates`（普通可变 holder，非 snapshot state）与 `LocalWyuPageContentCoordinates`；`MainActivity.WyuRoutePage` 的 `pageContent` Box 上 `.onGloballyPositioned { pageContentCoordinates.value = it }` 并下发。`WyuGlass.Card` 用 `page.localPositionOf(coords, Offset.Zero)` 得到卡片相对页面内容根的坐标；静止时与根坐标一致，滑动时页面根与卡片一起平移、相减恒定。`onGloballyPositioned` 仅当页内坐标变化（滚动/落定）时写 `blurOrigin` state 触发重绘；`wyuCardBlurLayer` 的绘制 lambda 仍然读 `blurOrigin` 注册状态观察，但实际裁块用保存的 `LayoutCoordinates` 在绘制时实时换算，避免回调先后产生一帧错位，转场中坐标恒定不逐帧重绘。
- 卡片冻结：`WyuGlass.Card` 的 `freezing` 原为 `transitionActive && !solidGlass`（跳过纯色/模糊卡）；新增 `blurCardSliding = !captureFrame && blurredSolid && (pageSliding || navSliding || WyuMorphPageState.morphActive)`，其中 `navSliding = LocalWyuNavMotion.current?.slide?.value?.sliding == true`（覆盖首页离场时 `LocalWyuPageSliding=false` 的情况）；`freezing = !CardsFreeze && (blurCardSliding || (transitionActive && !solidGlass))`。转场期模糊卡由 `WyuTransitionFreeze` 录成起始帧位图（含页内坐标裁出的模糊底+玻璃面层），之后只随卡片位移，背景固定在卡片预定位置与实际壁纸运动一致；实时玻璃卡逻辑不变。
- 验证：`:app:assembleRelease` 成功（1m24s）；APK 7,104,367B `wyu-blurcardfreeze-20261224-1432.apk`，sha256 `ef4b63756f6b232b27baa1139623789b79d122d17628539b85a33b4d3a578043`。装机时设备已从无线 adb 断开（`adb devices` 为空，mdns 无设备），未能自动安装验证，待重新连接后 `adb install -r` 验证左右转场/右滑返回。未 commit。


## 78. 新建公开仓库 WUKit、WYUTools 转私有、更新链接迁移 + 自动检查更新（16:18，产物 `wyu-wukitupdate-20261224-1618.apk`）

- 用户：“不删库，新建一个WUKit仓库，把现有的wyutools仓库改成私有，然后把app的更新链接改成新仓库的;顺便添加自动检测更新功能，可在设置关闭”。
- 仓库：GitHub 新建公开仓库 `Kudonly/WUKit`；本地 `main`（`24c4c27`，含全部 iOS+Android 最新代码与本轮提交）与 `old`（`5fee918`）、23 个 tag 全部推上去（旧 `feat/ios-glasmio-ui` 的历史沿 `main` 保留）；`Kudonly/WYUTools` 经 API `PATCH private=true` 改为私有（旧悬空对象与 PR ref 不再公开）。本地 remote：原 `origin` 改名 `wyutools`，新 `origin` = `https://github.com/Kudonly/WUKit.git`，`main`/`old` 上游分别改到 `origin/main`/`origin/old`。
- 更新链接：Android `UpdateChecker.REPO` → `Kudonly/WUKit`（UA `WUKit-Android`），`SettingsScreen.GitHubUrl` 与「GitHub 项目」副标题 → `Kudonly/WUKit`；iOS 设置页 GitHub 链接与 Releases API 抽到 `UpdateCenter`（`repo = "Kudonly/WUKit"`）。
- 自动检测更新（Android）：`WyuAppearance` 新增偏好 `auto_update_check`（默认开）、`auto_update_checked_at`、`auto_update_dismissed_version` 及 setter；`UpdateChecker.autoCheck(context, currentVersion)` 要求开关开 + 距上次自动检查 ≥24h + 新版本不是已点「稍后」的版本才返回 `Available`，其余静默（含网络失败）。`MainActivity.WyuApp` 启动后 `delay(2500)` 调 `autoCheck`，有新版时弹 `UpdateResultDialog`（由 private 改 internal；`appVersionName` 改 internal 复用）。设置页「关于」新增「自动检查更新」开关卡；手动检查里点「前往下载/稍后」也记下 dismissed 版本。
- 自动检测更新（iOS）：`AppSettings.autoUpdateCheck`（`wk.update.autoUpdateCheck`，默认 true）；`SettingsView` 的检查逻辑移到同文件 `enum UpdateCenter`（`check()` / `autoCheck(settings:)` / `dismiss(version:)`，24h 节流 + `wk.update.lastAutoCheck` + `wk.update.dismissedVersion`，`UpdateOutcome` 改 internal）；`RootView` `.task` 启动自动检查，有新版 `.alert`（前往下载/稍后）；`SettingsView` 新增「自动检查更新」Toggle 卡。
- 验证：`:app:assembleRelease` 成功；APK 7,104,367B `wyu-wukitupdate-20261224-1618.apk`，sha256 `4f7619aa38dc18e62c74f77bdd00dfb02548640042747702ed95ba83327f1e18`；无线 adb 设备再次离线（`adb devices` 空、mdns 无设备、connect 192.168.1.190:5555 挂起），**未自动安装**，待重连后 `adb install -r`。iOS 仅本地改动，未在 Mac/CI 上编译验证（最近 CI 需推送后手动触发）。
- 本地提交：`24c4c27 feat: default-theme blur glass, WUKit repo links and auto update check`（含此前未提交的默认主题玻璃/转场冻结/右滑返回/清单 75~77）。推送中直连 git 仍间歇 GnuTLS -110，靠重试成功（main 第 1 次、tags 第 1 次、old 重试多次）。

## 80. 发布 WUKit 4.0：README 开源鸣谢与 Glasmio 标注、原 wyutools 说明（17:00，产物 `WUKit-4.0-release-20261224-1700.apk`）

- 用户：“顺便在readme把使用的开源项目改成开源鸣谢，然后添加标注https://github.com/NEORUAA/Glasmio这个开源项目；然后添加描述，原wyutools；之后发布WUKit4.0”。（注：文中已有 12-20 的旧 78/79 节编号，本次新节顺延为 80。）
- README：Android `README.md` 标题下首段改为“WUKit（原 wyutools）是五邑大学校园服务的一站式 Android / iOS 工具”，构建技术说明由 Miuix/HyperOS 4 改为 Glasmio/iOS 26；`ios/README.md` 首段加“WUKit（原 wyutools）的 iOS 原生 SwiftUI 复刻”；章节“使用的开源项目”改名“开源鸣谢”，首位新增 `[Glasmio](https://github.com/NEORUAA/Glasmio) — Jetpack Compose 液态玻璃与 iOS 风格交互框架（Apache-2.0）`，Miuix 改为“早期 Compose 组件库与视觉语言参考”，末尾 SharedViewKit 说明同步改为“不属于上述开源鸣谢项目”。
- 版本：`app/build.gradle.kts` versionCode 24→25、versionName 3.6→4.0；iOS 版本保持 0.4.0 不动。
- 发布：`git tag -a v4.0`，推 `main` 与 tag 到 `Kudonly/WUKit`，用 GitHub API 建 Release `v4.0`（名称 `WUKit 4.0`），上传资产 `WUKit-4.0-release.apk`；自动检查更新以 `/releases/latest` 的 tag 去 `v` 比较，4.0 与内置版本一致返回 Latest。
- 验证：`:app:assembleRelease` 成功（1m3s，仅既有 GymApi.kt when 非穷尽 warning）；APK 7,104,367B，sha256 `2a7281fde7d58a494794b5f53797ac5880040b44e767c0e270b803147ed30bfd`；桌面副本 `C:\Users\26680\Desktop\wyutools\WUKit-4.0-release-20261224-1700.apk`。设备仍离线（`adb devices` 空），未自动安装。

## 81. README 加入演示图并精简修正描述（17:15）

- 用户：“readme加入演示图，并且标注自定义壁纸通透主题，精简并修正readme的一些描述”。
- `docs/images/demo-home.jpg`、`demo-more.jpg`、`demo-me.jpg`：三张演示模式截图（常用/更多/我），新增「演示图」三列表格，标注「自定义壁纸 + 通透主题（设置 → 个性化：壁纸选「自定义」，外观主题选「通透」）」。
- 精简修正：首段改为 Android 工具 + iOS 同步开发；主界面纠正底部三页为点按切换（旧文误写左右滑动）、更多页改为独立编辑模式（旧文误写同一套 sheet）、移除错误「4 个页面」描述；动画引擎删掉已过时的「同帧捕获」说法改 live 首页；课表滑条去掉「玻璃」修饰；新增「外观与玻璃」章节写清 晨雾/性能/自定义 壁纸、主题仅自定义可选默认/通透/着色、卡片静态预模糊 + 其余实时（底栏除外）；下载要求由 API 26 修正为 API 31（折射 API 33）、约 7 MB；构建补 mavenLocal Glasmio 0.1.7 补丁构件。开源鸣谢与 Glasmio 标注保留。

## 82. 整页冻结生效时 chrome 保留含内容 backdrop，消除转场渐进模糊退化（17:48，产物 `wyu-frozenchrome-20261224-1748.apk`）

- 用户问清「渐进模糊转场突然只模糊壁纸」是 `ChromeBodyBackdrop` 性能分支，确认整页冻结下该优化已过时，要求改并构建验证。
- 新增 `WyuMorphState.LocalWyuPageFrozen`（staticCompositionLocalOf），`MainActivity.WyuRoutePage` 下发 `glassFrozen`（与 `WyuFrozenPageHost(active = glassFrozen)` 完全同一条件：`!morphActive && (pageSliding || navSliding) && !PageFreeze`）。
- `WyuChrome.WyuPageScaffold` 的 `chromeBackdrop` 条件从 `sampledPageMoving && !ChromeBodyBackdrop` 收紧为 `sampledPageMoving && !pageFrozen && !ChromeBodyBackdrop`：冻结生效时起始帧仍用含内容的 `pageBackdrop`（顶栏渐进模糊与静止态一致），冻结后的帧由 `WyuFrozenPageHost` 只 `drawImage` 不 `drawContent`，`layerBackdrop` 等 DrawModifierNode 不逐帧重录；未冻结的滑动/morph 继续走 `backgroundBackdrop` 轻量路径。`ChromeBodyBackdrop` 注释同步改「非冻结的滑动期间」。
- 已知边界：`WyuHeaderActionOverlay` 在根层滑动时强制 `rootBackdrop`，顶栏按钮仍不受本改动影响；横滑时大标题折叠进度不变，渐进模糊 alpha 本来静止。
- 验证：`:app:assembleRelease` 成功（1m1s，无新增 warning）；APK 7,104,367B sha256 `66f5043ebc00d85adf934918907036eddb0fd588668a37e209494f247e6a7b67`，桌面副本 `C:\Users\26680\Desktop\wyutools\wyu-frozenchrome-20261224-1748.apk`。设备仍离线（`adb devices` 空、connect 192.168.1.190:5555 无响应），**未装机做视觉与 framestats A/B 验证**，待重连后 `adb install -r` 并对比冻结开关 `PageFreeze`（mask 262144）的首帧尖峰。

## 90. 2026-12-24 18:13 根层 headerBackdrop 顶部裁剪 + 冻结默认 Offscreen 合成层

- `MainActivity.WyuHeaderBackdropHost`：`conditionalLayerBackdrop` 增加 `maxCaptureHeight = rememberWyuStatusBarTopInset() + 140.dp`。顶栏按钮最远到 `statusTop + 55 + 48 = 103dp`，留 37dp 折射/模糊余量。滑动期每帧从整屏 `NavDisplay` 离屏录制降为只录顶部带；`LayerBackdropNode` 在 `maxCaptureHeight` 有限且 `reuseContent=false` 时直接 `drawContent()` + 顶带 `recordLayer`，不额外增加全屏离屏层。
- `MainActivity.WyuFrozenPageHost`：默认改用 `CompositingStrategy.Offscreen`（`useOffscreen = !WyuPerfFlags.on(ForceFreezeReadback)`），转场首帧不再做 `layer.toImageBitmap()` 整屏 CPU 读回与重新上传；display list 在转场期不变时合成器复用 GPU 缓存纹理。`LaunchedEffect` 在 offscreen 路径直接返回，不再空转 40 帧等待 `recorded`。
- `WyuPerfFlags`：bit 11 由 `HomeOffscreen` 改为 `ForceFreezeReadback`（默认关，即默认 Offscreen；开启则走旧 toImageBitmap 位图快照做 A/B）。
- 验证：`:app:assembleRelease` 成功（55s）；APK 7,104,367B sha256 `78441079ff3c75d75e26b5f432655e7b49f8b0514d3e12515d055142960d886c`，桌面 `wyu-headercap-offscreen-20261224-1813.apk`；设备在线并已 `adb install -r` 成功，视觉与 framestats 由用户自行验证。

## 91. 2K GPU 全屏 pass 削减：回退位图冻结 + 按槽裁剪 bodyBackdrop + 顶栏/底栏降采样（19:05，产物 `wyu-bandbackdrop-2k-20261224-1905.apk`）

- 用户要求落实 1/2/3：
  1. **冻结回位图快照**：`MainActivity.WyuFrozenPageHost` 默认恢复 `toImageBitmap()` 路径，取消常驻两张 1440×3200 GPU render target；`WyuPerfFlags` bit 11 由 `ForceFreezeReadback` 改名为 `OffscreenFreeze`（默认关，开启可切回 Offscreen 做 A/B）。
  2. **按槽拆 `bodyBackdrop`**：Glasmio 本地补丁 `8371e7d` 新增 `LayerBackdropBand` + `Modifier.layerBackdropBands`（一次完整 display list 录制 + 多条裁剪带捕获，`LayerBackdrop.captureOffsetY` 修正坐标映射/签名/snapshotTransformIn），并给 `progressiveBlurBackdrop` 增加可选 `samplingScale`。`WyuChrome.WyuPageScaffold` 把整页 `bodyBackdrop` 换成顶带（`statusTop + 56 + 46 + 34dp`）、底带（底部 180dp）、弹窗整页（仅 `popupCaptureActive`）三份；常驻 chrome 用 `bandChromeBackdrop = combined(background, topBody, bottomBody)`，弹窗层用 `fullChromeBackdrop = combined(background, fullBody)`，弹窗栅格源与 morph capture 接 `fullBodyBackdrop`。
  3. **顶栏/底栏降采样**：`WyuTopBarMask` 渐进模糊采样 0.5→0.25、半径 10→8dp、`maskExtension` 34→24dp；`WyuNavigatorBar` 提供 `LocalGlassSamplingScaleMultiplier = 0.5f`（几何/文字/高光保持原生分辨率）。
- 验证：glasmio-glass mavenLocal AAR 发布成功（临时关 native 编译 + JDK17，构建文件已还原），Wyutools `:app:assembleRelease` 成功（1m10s），APK 6,720,790B sha256 `8923e4e4c80930c05938d11d6ddd7efe99820405e437357ac393aed8b0061dd9`；已 `adb install -r` 装机、启动并截屏确认顶栏/底栏玻璃正常、无崩溃；GPU/framestats 由用户自验。

## 92. 修复底带录制高度：首页上下滚动时底栏/底部玻璃恢复实时内容采样（2026-12-25 10:43，产物 `wyu-bottomband-20261225-1043.apk`）

- 用户反馈：底带在首页上下列表滑动时不要只渲染壁纸部分，要实时采样。
- 根因：`LayerBackdropBandsNode.draw()` 的 `fromBottom` 带计算错误——`captureHeight = (bandHeightPx - topPx)`，2K 屏（full.height≈3200px，180dp≈630px）算出 `topPx≈2570`、`captureHeight` 被 `coerceAtLeast(1)` 压成 1px，且 `clipRect(0, -topPx, w, captureHeight - topPx)` 局部 Y 为负，剪不到 cached 内容。底带纹理几乎全空，`bandChromeBackdrop` 只剩 `backgroundBackdrop` 壁纸，表现为底栏玻璃只模糊壁纸、不折射滚动内容。
- 修复（Glasmio `d42723e`）：`captureHeight = bandHeightPx`；录制用 `clipRect(0, 0, w, captureHeight)` 包 `translate(0, -topPx)` 把源底部带移到层原点；`captureOffsetY = topPx` 保持采样映射/签名不变；顶带 `topPx=0` 不受影响。顺带改 `publish_glass_bands.py`：发布时临时替换为 Wyutools 的 Gradle 9.8.2 `gradle-wrapper.properties`（glasmio-src 原 9.6.0 未缓存，会卡在下载），结束还原。
- 验证：`:glasmio-glass:publishToMavenLocal` 成功（1m7s，native 临时关闭后已还原）；`:app:assembleRelease` 成功（1m56s）；APK 6,720,790B sha256 `faf8e9d836059c3f47a6226ea0416597505afff6eb86af6e0e234bee409f1d7c`，桌面 `wyu-bottomband-20261225-1043.apk`；设备在线，`adb install -r` 成功，启动/上滑截屏无崩溃，底栏玻璃后可见页面内容模糊。
