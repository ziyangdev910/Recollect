package com.recollect.data.room.repository

import com.recollect.data.room.dao.AppSettingsDao
import com.recollect.data.room.entity.AppSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/**
 * 应用设置（schema v12 / v20）的读写口径：
 * 无记录回退默认值，写入与读取都对每日复习时长（1～240）和冷却期（1～30）做范围收敛。
 */
class SettingsRepositoryTest {

    @Test
    fun `无记录时回退默认 60 分钟`() = runBlocking {
        val repository = RoomSettingsRepository(FakeSettingsDao())
        assertEquals(60, repository.dailyReviewMinutes())
    }

    @Test
    fun `无记录时回退默认冷却 7 天`() = runBlocking {
        val repository = RoomSettingsRepository(FakeSettingsDao())
        assertEquals(7, repository.coolingPeriodDays())
    }

    @Test
    fun `保存后读取到新值`() = runBlocking {
        val dao = FakeSettingsDao()
        val repository = RoomSettingsRepository(dao)

        repository.updateDailyReviewMinutes(90)

        assertEquals(90, repository.dailyReviewMinutes())
        assertEquals(AppSettings.SINGLE_ROW_ID, dao.row?.id)
    }

    @Test
    fun `写入值收敛到 1 到 240`() = runBlocking {
        val dao = FakeSettingsDao()
        val repository = RoomSettingsRepository(dao)

        repository.updateDailyReviewMinutes(0)
        assertEquals(1, repository.dailyReviewMinutes())

        repository.updateDailyReviewMinutes(999)
        assertEquals(240, repository.dailyReviewMinutes())
    }

    @Test
    fun `读取时收敛外部写入的非法值`() = runBlocking {
        val dao = FakeSettingsDao(row = AppSettings(dailyReviewMinutes = 0))
        assertEquals(1, RoomSettingsRepository(dao).dailyReviewMinutes())
    }

    @Test
    fun `保存后读取到新的冷却天数`() = runBlocking {
        val dao = FakeSettingsDao()
        val repository = RoomSettingsRepository(dao)

        repository.updateCoolingPeriodDays(3)

        assertEquals(3, repository.coolingPeriodDays())
        assertEquals(AppSettings.SINGLE_ROW_ID, dao.row?.id)
    }

    @Test
    fun `冷却天数写入收敛到 1 到 30`() = runBlocking {
        val dao = FakeSettingsDao()
        val repository = RoomSettingsRepository(dao)

        repository.updateCoolingPeriodDays(0)
        assertEquals(1, repository.coolingPeriodDays())

        repository.updateCoolingPeriodDays(99)
        assertEquals(30, repository.coolingPeriodDays())
    }

    @Test
    fun `读取时收敛外部写入的非法冷却天数`() = runBlocking {
        val dao = FakeSettingsDao(row = AppSettings(coolingPeriodDays = 0))
        assertEquals(1, RoomSettingsRepository(dao).coolingPeriodDays())

        dao.row = AppSettings(coolingPeriodDays = 99)
        assertEquals(30, RoomSettingsRepository(dao).coolingPeriodDays())
    }

    @Test
    fun `修改每日时长不会重置冷却天数`() = runBlocking {
        val dao = FakeSettingsDao(row = AppSettings(dailyReviewMinutes = 60, coolingPeriodDays = 3))
        val repository = RoomSettingsRepository(dao)

        repository.updateDailyReviewMinutes(90)

        assertEquals(90, repository.dailyReviewMinutes())
        assertEquals(3, repository.coolingPeriodDays())
    }

    @Test
    fun `修改冷却天数不会重置每日时长`() = runBlocking {
        val dao = FakeSettingsDao(row = AppSettings(dailyReviewMinutes = 90, coolingPeriodDays = 7))
        val repository = RoomSettingsRepository(dao)

        repository.updateCoolingPeriodDays(3)

        assertEquals(90, repository.dailyReviewMinutes())
        assertEquals(3, repository.coolingPeriodDays())
    }
}

private class FakeSettingsDao(var row: AppSettings? = null) : AppSettingsDao {
    override suspend fun get(): AppSettings? = row

    override suspend fun upsert(row: AppSettings) {
        this.row = row
    }
}
