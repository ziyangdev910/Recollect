package com.recollect.feature.planning

import com.recollect.data.room.repository.PlanRepository
import com.recollect.data.room.repository.StoredPlan
import java.time.LocalDate

/**
 * 计划会话：区分“打开本周已有计划”与“显式重新生成”。
 *
 * - [activePlan]：读取该窗口当前的活动计划（不存在时为 null），供预览页选择默认周、
 *   判断计划生成后题库是否变化；
 * - [activePlanCovering]：读取范围覆盖某天的最新活动计划，供滚动默认范围跨天复用；
 * - [latestCompletedPlan]：读取最近结束的已完成计划，供完成确认后无缝开启下一段；
 * - [open]：本周已有 GENERATED/PRINTED 计划时加载原计划，绝不生成新计划号；
 * - [regenerate]：用户确认后生成新计划，并在保存事务内把旧计划标记为 SUPERSEDED。
 */
interface PlanSession {
    suspend fun activePlan(settings: PlanningSettings): StoredPlan?

    /**
     * 范围覆盖 [date] 的活动计划（GENERATED/PRINTED），不含 COMPLETED。
     *
     * 默认返回 null，方便只生成、不读取计划的测试桩；生产实现见 [DefaultPlanSession]。
     */
    suspend fun activePlanCovering(date: LocalDate): StoredPlan? = null

    /**
     * 最近结束的已完成计划（COMPLETED）；完成确认后从它结束日的次日开启下一段。
     *
     * 默认返回 null，方便只生成、不读取计划的测试桩；生产实现见 [DefaultPlanSession]。
     */
    suspend fun latestCompletedPlan(): StoredPlan? = null

    suspend fun open(settings: PlanningSettings): PlanGenerationOutcome

    suspend fun regenerate(settings: PlanningSettings): PlanGenerationOutcome
}

class DefaultPlanSession(
    private val generator: PlanGenerator,
    private val planRepository: PlanRepository,
    private val loader: LoadPlanUseCase,
) : PlanSession {

    override suspend fun activePlan(settings: PlanningSettings): StoredPlan? =
        planRepository.activePlan(settings.planStartDate, settings.planEndDate)

    override suspend fun activePlanCovering(date: LocalDate): StoredPlan? =
        planRepository.activePlanCovering(date)

    override suspend fun latestCompletedPlan(): StoredPlan? =
        planRepository.latestCompletedPlan()

    override suspend fun open(settings: PlanningSettings): PlanGenerationOutcome {
        val active = activePlan(settings)
        return if (active != null) {
            loader.load(active.planId, settings.template)
        } else {
            generator.execute(settings)
        }
    }

    override suspend fun regenerate(settings: PlanningSettings): PlanGenerationOutcome {
        val active = planRepository.activePlan(settings.planStartDate, settings.planEndDate)
        return generator.regenerate(settings, active?.planId)
    }
}
