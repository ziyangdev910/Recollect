package com.recollect.feature.planning

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * 计划默认日期范围：首次使用时从明天起 7 天；完成确认后从上一段结束日的次日开始。
 *
 * 旧实现用 `TemporalAdjusters.next(MONDAY)`，在周一当天也会跳到下周一，
 * 导致首页“本周计划”永远显示下周，且周一无法生成当周计划。
 */
class PlanWeekSettingsTest {

    private val monday = LocalDate.of(2026, 11, 23)

    @Test
    fun `monday default range starts the next day`() {
        assertEquals(DayOfWeek.MONDAY, monday.dayOfWeek)
        val settings = defaultPlanSettings(monday)
        assertEquals(LocalDate.of(2026, 11, 24), settings.planStartDate)
        assertEquals(LocalDate.of(2026, 11, 30), settings.planEndDate)
    }

    @Test
    fun `midweek default range starts the next day instead of the past`() {
        val wednesday = LocalDate.of(2026, 11, 25)
        val settings = defaultPlanSettings(wednesday)
        assertEquals(wednesday.plusDays(1), settings.planStartDate)
        assertEquals(wednesday.plusDays(7), settings.planEndDate)
    }

    @Test
    fun `sunday first entry starts on monday when new questions become due`() {
        // 2026-11-22 是周日；新建知识点的首次到期日是次日（周一），
        // 首次使用的默认范围就从明天（周一）开始，确保计划不为空。
        val sunday = LocalDate.of(2026, 11, 22)
        assertEquals(DayOfWeek.SUNDAY, sunday.dayOfWeek)
        val settings = defaultPlanSettings(sunday)
        assertEquals(sunday.plusDays(1), settings.planStartDate)
        assertEquals(sunday.plusDays(7), settings.planEndDate)
    }

    @Test
    fun `default range starts tomorrow and is always seven days`() {
        listOf(monday, LocalDate.of(2026, 11, 22), LocalDate.of(2026, 11, 25)).forEach { today ->
            val settings = defaultPlanSettings(today)
            assertEquals(today.plusDays(1), settings.planStartDate, "today=$today")
            assertEquals(7, settings.planEndDate.toEpochDay() - settings.planStartDate.toEpochDay() + 1)
        }
        // 2026-11-27 用户要求：日期范围可选，但最多 7 天，保持周计划的容量语义。
        assertEquals(7L, MAX_PLAN_DAYS)
        assertEquals("重新生成计划", REGENERATE_PLAN_LABEL)
    }
}
