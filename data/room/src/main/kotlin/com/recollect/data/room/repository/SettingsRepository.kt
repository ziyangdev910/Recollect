package com.recollect.data.room.repository

import com.recollect.data.room.dao.AppSettingsDao
import com.recollect.data.room.entity.AppSettings

/**
 * 应用设置端口（settings.md，schema v12 / v20）。
 *
 * 持久化「每日复习时长」与「同题复排冷却期」：数据在 Room 单行表 `app_settings`，
 * 随备份导入/导出。取值做范围收敛，避免外部写入非法数据。
 */
interface SettingsRepository {
    /** 每日复习分钟数；无记录时回退默认 60。 */
    suspend fun dailyReviewMinutes(): Int

    /** 保存每日复习分钟数（自动收敛到 1～240）。 */
    suspend fun updateDailyReviewMinutes(minutes: Int)

    /** 同题复排冷却天数；无记录时回退默认 7。 */
    suspend fun coolingPeriodDays(): Int

    /** 保存同题复排冷却天数（自动收敛到 1～30）。 */
    suspend fun updateCoolingPeriodDays(days: Int)
}

class RoomSettingsRepository(
    private val dao: AppSettingsDao,
) : SettingsRepository {

    override suspend fun dailyReviewMinutes(): Int =
        dao.get()?.dailyReviewMinutes
            ?.coerceIn(
                AppSettings.MIN_DAILY_REVIEW_MINUTES,
                AppSettings.MAX_DAILY_REVIEW_MINUTES,
            )
            ?: AppSettings.DEFAULT_DAILY_REVIEW_MINUTES

    override suspend fun updateDailyReviewMinutes(minutes: Int) {
        // 保留既有冷却期设置，避免修改一项时把另一项重置为默认值。
        val current = dao.get()
        dao.upsert(
            (current ?: AppSettings()).copy(
                dailyReviewMinutes = minutes.coerceIn(
                    AppSettings.MIN_DAILY_REVIEW_MINUTES,
                    AppSettings.MAX_DAILY_REVIEW_MINUTES,
                ),
            ),
        )
    }

    override suspend fun coolingPeriodDays(): Int =
        dao.get()?.coolingPeriodDays
            ?.coerceIn(
                AppSettings.MIN_COOLING_PERIOD_DAYS,
                AppSettings.MAX_COOLING_PERIOD_DAYS,
            )
            ?: AppSettings.DEFAULT_COOLING_PERIOD_DAYS

    override suspend fun updateCoolingPeriodDays(days: Int) {
        // 与 updateDailyReviewMinutes 相同：只改目标字段，保留另一项设置。
        val current = dao.get()
        dao.upsert(
            (current ?: AppSettings()).copy(
                coolingPeriodDays = days.coerceIn(
                    AppSettings.MIN_COOLING_PERIOD_DAYS,
                    AppSettings.MAX_COOLING_PERIOD_DAYS,
                ),
            ),
        )
    }
}
