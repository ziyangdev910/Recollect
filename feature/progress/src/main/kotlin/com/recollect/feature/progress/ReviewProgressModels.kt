package com.recollect.feature.progress

import com.recollect.model.Tier
import java.time.Instant
import java.time.LocalDate

/** 复习进度页的展示内容；由 [ReviewProgressAggregator] 从只读投影生成。 */
data class ReviewProgressContent(
    val today: LocalDate,
    val stats: ReviewProgressStats,
    /** 今天起 [ReviewProgressAggregator.FORECAST_DAYS] 天的到期题数分布。 */
    val forecast: List<DueForecastDay>,
    /** 按到期紧迫度排序的题目进度。 */
    val questions: List<QuestionProgressUi>,
)

data class ReviewProgressStats(
    val totalQuestions: Int,
    val overdueQuestions: Int,
    val dueTodayQuestions: Int,
    /** 今天起 7 天内到期（含今天）的题数。 */
    val dueWithinWeekQuestions: Int,
)

data class DueForecastDay(
    val date: LocalDate,
    val count: Int,
    val isToday: Boolean,
)

data class QuestionProgressUi(
    val questionId: String,
    val questionNumber: String,
    val sourcePage: String,
    val lastReviewedDate: LocalDate?,
    /** 题目最早到期的知识点日期；没有可调度的关联知识点时为 `null`。 */
    val dueDate: LocalDate?,
    val daysUntilDue: Long?,
    /** 用户最近新建/编辑时间；用于按修改时间排序（2026-11-28 用户要求）。 */
    val updatedAt: Instant = Instant.EPOCH,
    val knowledgePoints: List<KnowledgePointProgressUi>,
) {
    /** 卡片副标题：已掌握（MASTERED 档）的知识点数量。 */
    val masterySummary: String
        get() {
            val mastered = knowledgePoints.count { it.tier == Tier.MASTERED }
            return "已掌握 $mastered/${knowledgePoints.size} 个知识点"
        }

    /**
     * 题目所属学科：第一个知识点（按编号顺序）的分类名；用于卡片首行「学科+来源」
     * （2026-11-28 用户要求，与错题本题卡口径一致）。
     */
    val subjectName: String?
        get() = knowledgePoints.minByOrNull { it.number }?.categoryName?.takeIf { it.isNotBlank() }

    /** 题目关联知识点所属的科目（去重、按知识点编号顺序）；用于科目筛选。 */
    val categoryNames: List<String>
        get() = knowledgePoints
            .map { it.categoryName }
            .filter { it.isNotBlank() }
            .distinct()
}

data class KnowledgePointProgressUi(
    val id: String,
    val number: Int,
    val name: String,
    /** 所属知识分类；用于复习进度按科目筛选（2026-11-28 用户要求）。 */
    val categoryId: String = "",
    val categoryName: String = "",
    val tier: Tier,
    val tierLabel: String,
    /** 连续掌握度百分比（0～100）。 */
    val masteryPercent: Int,
    /** 冷启动阶段显示“冷启动 x/3”，切换记忆模型后显示半衰期。 */
    val feedbackLabel: String,
    val nextDueDate: LocalDate,
    val daysUntilDue: Long,
    val dormant: Boolean,
)
