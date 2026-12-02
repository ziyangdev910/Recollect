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
        body = "题目都记录在各自的学科错题本里，进入某个错题本后再录入错题。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.HOME_CATEGORY,
    ),
    ENTRY_RECORD(
        stage = DemoTourStage.RECORD,
        title = "打开录入题目页",
        body = "点击底部的「录入」按钮来录入第一道错题。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.ENTRY_RECORD,
    ),
    FORM_SOURCE(
        stage = DemoTourStage.RECORD,
        title = "选择题目来源",
        body = "题目来源记录了题目在哪本书中或哪张试卷上，方便学生复习时快速找到原题。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.FORM_SOURCE,
        tip = "示例已选择「数学九年级上册作业本」。", 
    ),
    FORM_PAGE_CODE(
        stage = DemoTourStage.RECORD,
        title = "填写页码",
        body = "来源为「试卷」时填写这是第几份试卷；来源为其他书籍或教辅时，填写题目所在的页码。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.FORM_PAGE_CODE,
        tip = "“第几份试卷”中的数字编号为「试卷索引号」，学生应在录入错题时把此编号写在试卷醒目的位置以便查找。", 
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
        body = "按实际情形估计填写，该数据将帮助拾知合理规划每日的复习题量。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.FORM_MINUTES,
    ),
    FORM_KNOWLEDGE(
        stage = DemoTourStage.RECORD,
        title = "关联知识点",
        body = "选择「导致本题不会做的、掌握度最差的」1-4个知识点。拾知将据此规划本题的复习时机。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.FORM_KNOWLEDGE,
    ),
    FORM_SAVE(
        stage = DemoTourStage.RECORD,
        title = "完成新错题录入",
        body = "确认填写无误后，点击「保存」按钮。", 
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.FORM_SAVE,
    ),
    HOME_PLAN(
        stage = DemoTourStage.PLAN,
        title = "第 2 步 · 生成并打印计划",
        body = "保存后回到首页，至此「第 1 步 · 录入题目」完成。接下来，我们在主页生成并打印计划。\n" + 
               "点击底部的「打印计划」按钮，拾知将按知识点到期情况生成一份可打印的逐日计划PDF文件。",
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
        body = "分享成功后将自动回到首页，至此「第 2 步 · 生成并打印计划」完成。接下来我们对复习结果进行扫描回读。\n" + 
               "假设你已经按照打印稿完成了复习与填涂，现在点击底部的「扫描回读」按钮进入扫描页。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.HOME_SCAN,
    ),
    SCAN_SHEET(
        stage = DemoTourStage.SCAN,
        title = "扫描演示稿",
        body = "演示打印稿已经放进取景框，现在点击下方快门按钮，拍摄并识别这张打印稿。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.SCAN_SHEET,
        tip = "真实使用时，可在此页面逐页拍摄并识别多页打印稿。务必「将整张打印稿完整拍入，包括四角的标识」！",
    ),
    SCAN_CONFIRM(
        stage = DemoTourStage.SCAN,
        title = "识别完成",
        body = "扫描完全部打印稿后，点击右下角「完成」按钮",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.SCAN_CONFIRM,
    ),
    CONFIRM(
        stage = DemoTourStage.CONFIRM,
        title = "第 4 步 · 确认识别结果",
        body = "进入确认页，至此「第 3 步 · 扫描回读」完成。接下来，你需要逐行校对每道题的识别结果是否准确。\n" + 
               "点击每个知识点右侧的“笔”图标，以修正该知识点的掌握度识别结果；可以在文本框内直接编辑笔记识别结果，下次复习本题时，笔记将显示于打印稿中。\n" + 
               "完成一道题的校对后，请点击该题卡片右下角的“确认”按钮。全部完成后，请点击界面右下角的「完成」按钮。",
        mode = DemoStopMode.FINISH,
        target = DemoTarget.CONFIRM_CONTENT,
        tip = "注：由于计划日晚于今天，目前“掌握度”只能选择“未复习”，这是正常情况。", 
    ),
    HOME_DRAWER(
        stage = DemoTourStage.FEATURES,
        title = "补充 · 认识主页左侧抽屉",
        body = "完成后回到主界面，至此「第 4 步 · 确认识别结果」完成，一次完整的复习流程就是这样！\n" + 
               "接下来，拾知将会根据本次反馈更新各知识点的掌握度，并依此生成下一份复习计划。\n" + 
               "最后我们来认识一下主页左侧的抽屉栏！点击左上角的菜单按钮，展开左侧抽屉。",
        mode = DemoStopMode.WAIT_TAP,
        target = DemoTarget.HOME_MENU,
    ),
    DRAWER_MENU(
        stage = DemoTourStage.FEATURES,
        title = "抽屉里的常用入口",
        body = "1. 点击“复习进度”，查看复习情况一览、每道题的到期时间与其关联的各知识点掌握度；\n" + 
               "2. 点击“每日复习时长”来设置每天可用的复习时间；\n3. 点击“同题复排冷却期”来修改同一道题重复出现的最短间隔天数；\n" + 
               "4. 导入 / 导出数据库用于在新机上继续当前复习计划；\n5. 点击“使用引导”可随时重看使用引导。",
        mode = DemoStopMode.NEXT,
        target = DemoTarget.DRAWER_PANEL,
        tip = "注：其中最关键的是「每日复习时长」，它决定计划中每天安排的体谅，建议按自己的节奏实事求是地设置。",
    ),
    DRAWER_DAILY_MINUTES(
        stage = DemoTourStage.FEATURES,
        title = "使用引导结束",
        body = "现在你已经了解了拾知APP的使用方法。点击「开始使用」结束引导，和拾知一起开启你的个性化复习之旅吧！",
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
