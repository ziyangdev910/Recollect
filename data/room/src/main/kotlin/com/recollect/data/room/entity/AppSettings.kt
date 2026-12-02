package com.recollect.data.room.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 应用设置（单行表，schema v12；v20 增加「同题复排冷却期」）。
 *
 * 持久化「每日复习时长」与「同题复排冷却期」两个字段：它们随备份导出/导入，
 * 保证换机后仍保留用户设置。单行表固定 [SINGLE_ROW_ID]，写入使用 REPLACE 覆盖。
 *
 * 两个字段都只影响“下一份生成的计划”，不回溯已经生成或打印的计划。
 */
@Entity(tableName = "app_settings")
data class AppSettings(
    @PrimaryKey val id: Int = SINGLE_ROW_ID,
    val dailyReviewMinutes: Int = DEFAULT_DAILY_REVIEW_MINUTES,
    /** 同一道题两次排入计划之间至少间隔的天数；默认 7 天，见 D-04。 */
    @ColumnInfo(defaultValue = "7")
    val coolingPeriodDays: Int = DEFAULT_COOLING_PERIOD_DAYS,
) {
    companion object {
        const val SINGLE_ROW_ID = 1

        /** 默认每日复习 60 分钟，与 planning.md 的默认值一致。 */
        const val DEFAULT_DAILY_REVIEW_MINUTES = 60

        /** 允许范围 1～240 分钟；0 会让当天排不进任何题目，界面层不接受。 */
        const val MIN_DAILY_REVIEW_MINUTES = 1
        const val MAX_DAILY_REVIEW_MINUTES = 240

        /** 默认同题复排冷却 7 天，与 D-04 的默认值一致。 */
        const val DEFAULT_COOLING_PERIOD_DAYS = 7

        /**
         * 用户可设置的冷却天数范围。
         *
         * 调度器允许 0 表示关闭冷却（仅内部/测试语义）；设置界面从 1 天起，
         * 避免用户误把“同题当天重复排入”当成正常选项。
         */
        const val MIN_COOLING_PERIOD_DAYS = 1
        const val MAX_COOLING_PERIOD_DAYS = 30
    }
}
