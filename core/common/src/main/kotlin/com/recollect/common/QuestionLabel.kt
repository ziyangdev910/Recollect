package com.recollect.common

/** 缺题号时的占位；预览与打印只展示可读文字，不暴露题目 id。 */
const val UNKNOWN_QUESTION_NUMBER = "未知题号"

/**
 * 题目标识（2026-11-25 / 2026-11-28 用户要求）：`学科来源 第X页 第Y题`。
 *
 * [sourcePage] 为数据层的来源页码展示串 `页码编号-来源说明`（说明为空时只有编号，如 `1`、`2-同步练习`）：
 * - X 取页码编号，来源取说明，Y 取 [questionNumber]；
 * - [subjectName] 为题目所属学科（章节分类名称），有来源时与来源直接拼在第一行（如 `英语全效`）；
 *   若来源名本身已以学科开头（如 `数学同步练习`），不再重复拼接；
 * - 有来源说明时输出 `英语全效 第12页 第T-1题`；
 * - 没有来源说明时按试卷份数展示，输出 `第12份英语试卷 第T-1题`（学科为空时退回 `第12份试卷`）；
 * - 旧稿整串没有页码编号时（如 `P12`）整串作为来源，输出 `英语P12 第T-1题`；
 * - 没有来源时只输出 `第T-1题`；题号缺失时沿用 [UNKNOWN_QUESTION_NUMBER]。
 *
 * 计划预览与打印稿共用本函数，避免两处各写一套展示格式。
 */
fun formatQuestionLabel(
    sourcePage: String,
    questionNumber: String,
    subjectName: String? = null,
): String {
    val lines = formatQuestionLabelLines(sourcePage, questionNumber, subjectName)
    return listOf(lines.first, lines.second)
        .filter { it.isNotBlank() }
        .joinToString(" ")
}

/**
 * 题目标识的分行展示（2026-11-25 / 2026-11-28 用户要求）：
 * - 有来源说明：[first] 为 `学科+来源`，[second] 为 `第X页 第Y题`；
 * - 没有来源说明：[first] 为 `第X份学科试卷`，[second] 为 `第Y题`；
 * - 旧稿整串没有页码编号：[first] 为 `学科+整串`，[second] 为 `第Y题`；
 * - 没有来源：[first] 为 `第Y题`，[second] 为空；题号缺失时 [first] 为 [UNKNOWN_QUESTION_NUMBER]。
 */
data class QuestionLabelLines(val first: String, val second: String)

fun formatQuestionLabelLines(
    sourcePage: String,
    questionNumber: String,
    subjectName: String? = null,
): QuestionLabelLines {
    val number = questionNumber.trim()
    if (number == UNKNOWN_QUESTION_NUMBER) {
        return QuestionLabelLines(first = UNKNOWN_QUESTION_NUMBER, second = "")
    }
    val question = if (number.isBlank()) UNKNOWN_QUESTION_NUMBER else "第${number}题"
    val subject = subjectName?.trim().orEmpty()
    val (pageCode, rawLabel) = splitSourcePage(sourcePage)
    val label = rawLabel.takeIf { it.isNotBlank() }
    // 来源名本身已以学科开头时不再重复拼接（如「数学同步练习」不变成「数学数学同步练习」）。
    val subjectPrefix = if (
        label != null && subject.isNotEmpty() && !label.startsWith(subject)
    ) {
        subject
    } else {
        ""
    }
    return when {
        label != null -> QuestionLabelLines(
            first = subjectPrefix + label,
            second = listOfNotNull(pageCode?.let { "第${it}页" }, question).joinToString(" "),
        )
        pageCode != null -> QuestionLabelLines(
            first = "第${pageCode}份${subject}试卷",
            second = question,
        )
        else -> QuestionLabelLines(first = question, second = "")
    }
}

/** 把 `页码编号-来源说明` 拆成（页码编号, 来源说明）；前缀不是纯数字时视为旧稿，整串作为来源。 */
internal fun splitSourcePage(display: String): Pair<String?, String> {
    val trimmed = display.trim()
    if (trimmed.isEmpty()) return null to ""
    // 说明为空时展示串只有编号（如 `12`），整串即页码编号。
    if (trimmed.all(Char::isDigit)) return trimmed to ""
    val separator = trimmed.indexOf('-')
    if (separator <= 0) return null to trimmed
    val code = trimmed.substring(0, separator)
    return if (code.all(Char::isDigit)) {
        code to trimmed.substring(separator + 1).trim()
    } else {
        null to trimmed
    }
}

/**
 * 来源的展示名：学科 + 来源名称（如 `英语作业本`）。
 *
 * 来源名本身已以学科开头时不重复拼接（`英语全效` 不变成 `英语英语全效`）；
 * 学科或名称为空时只返回名称本身。用于「题目来源」列表卡片与新增/编辑弹窗的显示效果预览。
 */
fun formatSourceDisplayName(subjectName: String?, sourceName: String): String {
    val name = sourceName.trim()
    val subject = subjectName?.trim().orEmpty()
    if (subject.isEmpty() || name.isEmpty() || name.startsWith(subject)) return name
    return subject + name
}
