package com.recollect.app.onboarding

/**
 * 首次打开应用时的复习流程演示（2026-11-26 用户要求）。
 *
 * 演示不是自动翻页：每一段都把黑底蒙层挖到真实控件上，由用户自己填写/点击，
 * 完成当前动作后才进入下一段。表单内容提前填好，扫描页展示一张按示例数据生成、
 * 已填涂的打印稿；演示结束或跳过时用启动前快照还原数据库。
 */
internal enum class DemoTourStage(val number: Int, val label: String) {
    RECORD(1, "录入题目"),
    PLAN(2, "生成并打印计划"),
    PRINT(2, "生成并打印计划"),
    SCAN(3, "扫描回读"),
    CONFIRM(4, "确认识别结果"),

    /** 收尾：确认提交后认识首页左侧抽屉里的常用入口（2026-11-28 用户要求）。 */
    FEATURES(5, "熟悉功能"),
    ;

    val progressLabel: String get() = "第 $number / $TOTAL_STEPS 步"

    companion object {
        /**
         * 演示进度的总步数：手动维护，不再自动取枚举条目数。
         *
         * 增删阶段时，除修改本常量外，还要同步每个阶段的 [number]（1～TOTAL_STEPS）。
         */
        const val TOTAL_STEPS = 5
    }
}

/** 黑底蒙层要挖出的真实控件。 */
internal enum class DemoTarget {
    /** 欢迎卡片：不聚焦任何真实控件，只显示一张居中的说明卡。 */
    WELCOME,
    /** 开始第一步之前的简介卡：核心调度算法与完整复习流程图。 */
    OVERVIEW,
    /** 首页的「数学」错题本卡片：用户从错题本进入录入。 */
    HOME_CATEGORY,
    /** 错题本底部的「录入」按钮。 */
    ENTRY_RECORD,
    FORM_SOURCE,
    FORM_PAGE_CODE,
    FORM_NUMBER,
    FORM_MINUTES,
    FORM_KNOWLEDGE,
    FORM_SAVE,
    HOME_PLAN,
    /** 打印计划页底部悬浮栏的「计划日期」胶囊：说明默认范围规则，禁止点击。 */
    PLAN_DATE,
    PLAN_PRINT,
    HOME_SCAN,
    SCAN_SHEET,
    SCAN_CONFIRM,

    /** 确认页整块内容区：保持可操作，只把顶部说明条与四周压暗。 */
    CONFIRM_CONTENT,

    /** 首页顶栏左侧的三横线按钮：打开左侧抽屉。 */
    HOME_MENU,

    /** 左侧抽屉面板：展示抽屉入口（此时抽屉锁定，只能看不能点）。 */
    DRAWER_PANEL,

    /** 抽屉中的「每日复习时长」条目：收尾重点提示。 */
    DRAWER_DAILY_MINUTES,
}

/** 当前段如何前进。 */
internal enum class DemoStopMode {
    /** 文字说明段：点说明条上的「下一步」移动聚焦。 */
    NEXT,

    /** 操作段：等用户在真实页面点击高亮控件。 */
    WAIT_TAP,

    /** 收尾：说明条上的「开始使用」可用后结束演示。 */
    FINISH,
}

internal enum class DemoTourStop(
    val stage: DemoTourStage,
    val title: String,
    val body: String,
    val mode: DemoStopMode,
    val target: DemoTarget,
    val tip: String? = null,
) {
    WELCOME(
        stage = DemoTourStage.RECORD,
        title = "欢迎使用拾知！",
        body = "现在开始使用引导，带你完整走一遍复习流程。跟着提示操作即可，随时可以跳过演示。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.WELCOME,
    ),
    OVERVIEW(
        stage = DemoTourStage.RECORD,
        title = "拾知如何安排复习",
        body = "拾知以知识点为调度单元：每道题关联 1～4 个知识点，系统依据知识点的掌握度、到期时间和每日复习时长，安排每天复习哪些题，并生成可打印的逐日计划。回读确认后更新掌握度，下一轮计划随之调整。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.OVERVIEW,
    ),
    HOME_NOTEBOOK(
        stage = DemoTourStage.RECORD,
        title = "第 1 步 · 录入题目",
        body = "题目都记录在各自的学科错题本里。点击高亮的「数学」错题本，进入后再开始录入。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.HOME_CATEGORY,
    ),
    ENTRY_RECORD(
        stage = DemoTourStage.RECORD,
        title = "打开录入题目页",
        body = "点击底部的「录入」按钮，开始录入第一道题。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.ENTRY_RECORD,
    ),
    FORM_SOURCE(
        stage = DemoTourStage.RECORD,
        title = "选择题目来源",
        body = "选择来源，以便复习时找到题目在哪本书中或哪张试卷上。示例已选择「数学九年级上册作业本」。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.FORM_SOURCE,
    ),
    FORM_PAGE_CODE(
        stage = DemoTourStage.RECORD,
        title = "填写页码",
        body = "来源为「试卷」时填写这是第几份试卷；来源为其他书籍或教辅时，填写题目所在的页码。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.FORM_PAGE_CODE,
    ),
    FORM_NUMBER(
        stage = DemoTourStage.RECORD,
        title = "填写题号",
        body = "按书本或试卷上的题号填写即可。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.FORM_NUMBER,
    ),
    FORM_MINUTES(
        stage = DemoTourStage.RECORD,
        title = "填写预估复习时长",
        body = "预估复习时长帮助拾知合理规划每日复习的题量。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.FORM_MINUTES,
    ),
    FORM_KNOWLEDGE(
        stage = DemoTourStage.RECORD,
        title = "关联知识点",
        body = "选择导致本题不会做的，掌握度最差的知识点，可选1-4个。拾知依据知识点掌握程度规划待复习的题目。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.FORM_KNOWLEDGE,
    ),
    FORM_SAVE(
        stage = DemoTourStage.RECORD,
        title = "完成新错题录入",
        body = "确认无误后，点击「保存」。保存后会回到首页，我们在那里继续生成并打印计划。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.FORM_SAVE,
    ),
    HOME_PLAN(
        stage = DemoTourStage.PLAN,
        title = "第 2 步 · 生成并打印计划",
        body = "点击底部的「打印计划」按钮，让拾知按知识点到期情况生成一份可打印的逐日计划。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.HOME_PLAN,
    ),
    PLAN_DATES(
        stage = DemoTourStage.PRINT,
        title = "第 2 步 · 生成并打印计划",
        body = "计划日期默认从明天起安排 7 天；\n" + 
               "若已有进行中的计划，则会默认沿用当前计划的日期范围，不会重新生成从明天开始的新计划；\n" + 
               "完成一份复习计划后，默认新计划首日为「上一份计划结束日的次日与明天中较晚的一天」。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.PLAN_DATE,
        tip = "点击底部「计划日期」按钮可手动更改起止范围（最多 7 天）。",
    ),
    PLAN_PRINT(
        stage = DemoTourStage.PRINT,
        title = "第 2 步 · 生成并打印计划",
        body = "在此页预览生成的 PDF 打印稿，点击「分享 PDF」按钮，可把PDF文件分享到微信、QQ 等社交平台。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.PLAN_PRINT,
        tip = "演示中将跳过分享、打印过程。",
    ),
    HOME_SCAN(
        stage = DemoTourStage.SCAN,
        title = "第 3 步 · 扫描回读",
        body = "分享成功后将自动回到首页。假设你已经按照打印稿完成了复习与填涂，现在点击底部的「扫描回读」按钮进入扫描页。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.HOME_SCAN,
    ),
    SCAN_SHEET(
        stage = DemoTourStage.SCAN,
        title = "扫描演示稿",
        body = "演示打印稿已经放进取景框，点击下方快门按钮，拍摄并识别这张打印稿。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.SCAN_SHEET,
        tip = "真实使用时，可在此页面逐页拍摄并识别多张打印稿。务必将整张打印稿完整拍入，包括四角的标识！",
    ),
    SCAN_CONFIRM(
        stage = DemoTourStage.SCAN,
        title = "识别完成",
        body = "在识别完成后，点击右下角「完成」按钮，进入确认页，逐题校对识别结果是否正确。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.SCAN_CONFIRM,
    ),
    CONFIRM(
        stage = DemoTourStage.CONFIRM,
        title = "第 4 步 · 确认识别结果",
        body = "逐行校对复习反馈与笔记识别结果是否正确，完成后点击“确认”按钮；全部完成后，点击界面右下角的「完成」按钮，系统保存后会自动回到主页。",
        mode = DemoStopMode.FINISH,
        target = DemoTarget.CONFIRM_CONTENT,
    ),
    HOME_DRAWER(
        stage = DemoTourStage.FEATURES,
        title = "补充 · 认识主页左侧抽屉",
        body = "一次完整的复习流程就是这样，接下来拾知会按照反馈的知识点掌握度生成下一份复习计划。\n" + 
                "最后我们来认识一下主页左侧的抽屉栏！\n点击左上角的菜单按钮打开左侧抽屉，复习进度查看、每日复习时长设置、数据备份与恢复等功能都收在这里。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.HOME_MENU,
    ),
    DRAWER_MENU(
        stage = DemoTourStage.FEATURES,
        title = "抽屉里的常用入口",
        body = "点击“复习进度”查看每道题的到期时间与掌握度；点击“每日复习时长”来设置每天的复习时间；导入 / 导出数据库用于备份与换机；点击“使用引导”可随时重看演示。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.DRAWER_PANEL,
        tip = "其中最关键的是「每日复习时长」，它决定打印计划中每天排多少题，建议按自己的节奏设置。",
    ),
    DRAWER_DAILY_MINUTES(
        stage = DemoTourStage.FEATURES,
        title = "使用引导结束",
        body = "现在你已经了解了拾知APP的使用方法，点击「开始使用」完成引导。",
        mode = DemoStopMode.FINISH,
        target = DemoTarget.DRAWER_DAILY_MINUTES,
        tip = "别忘了稍后按照自己的节奏设置「每日复习时长」哦！", 
    ),
    ;

    fun next(): DemoTourStop? = entries.getOrNull(ordinal + 1)
}

/** 首次演示的界面状态。 */
internal sealed interface DemoTourState {
    /** 未在演示（首次已看过、或准备失败后跳过）。 */
    data object Inactive : DemoTourState

    /** 正在导出原库快照并载入最小演示种子。 */
    data object Preparing : DemoTourState

    /** 正在根据计划生成扫描用的演示打印稿。 */
    data object PreparingScanSheet : DemoTourState

    /** 正在逐段引导用户操作。 */
    data class Running(val stop: DemoTourStop) : DemoTourState

    /** 正在还原启动前的数据库快照。 */
    data object Restoring : DemoTourState

    /** 还原失败：保留快照，下次启动会再次尝试。 */
    data class RestoreFailed(val message: String) : DemoTourState

    /** 示例数据准备失败：没有写入任何演示数据，直接跳过演示。 */
    data class PrepareFailed(val message: String) : DemoTourState

    /** 演示打印稿生成失败：可重试或跳过演示。 */
    data class SheetFailed(val message: String) : DemoTourState
}

/** 演示是否占据屏幕（用于拦截返回键与内容区留白）。 */
internal val DemoTourState.blocksInteraction: Boolean
    get() = this !is DemoTourState.Inactive
