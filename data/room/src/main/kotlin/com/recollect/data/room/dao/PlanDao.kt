package com.recollect.data.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.recollect.data.room.entity.Plan
import java.time.Instant
import java.time.LocalDate

@Dao
interface PlanDao {

    @Insert
    suspend fun insert(plan: Plan)

    @Query("SELECT * FROM plan WHERE planId = :planId")
    suspend fun byId(planId: String): Plan?

    /**
     * 本周仍可使用的计划：排除已显式替代的旧计划；多份残留时取最新创建的一份。
     *
     * COMPLETED 也算“可用”：本周复习做完后仍要能查看/重新打印该计划，
     * 首页据此显示“已完成”并引导生成下周计划（C-099）。
     */
    @Query(
        "SELECT * FROM plan " +
            "WHERE weekStart = :weekStart AND weekEnd = :weekEnd " +
            "AND status IN ('GENERATED', 'PRINTED', 'COMPLETED') " +
            "ORDER BY createdAt DESC LIMIT 1",
    )
    suspend fun activeForWeek(weekStart: LocalDate, weekEnd: LocalDate): Plan?

    /**
     * 范围覆盖 [date] 的最新活动计划；用于滚动默认范围下跨天进入时复用同一份计划。
     *
     * 只取 GENERATED/PRINTED：COMPLETED（完成确认）应开启下一段计划，不再复用。
     */
    @Query(
        "SELECT * FROM plan " +
            "WHERE weekStart <= :date AND weekEnd >= :date " +
            "AND status IN ('GENERATED', 'PRINTED') " +
            "ORDER BY createdAt DESC LIMIT 1",
    )
    suspend fun activeCovering(date: LocalDate): Plan?

    /**
     * 最近结束的已完成计划（COMPLETED）；用于完成确认后从它结束日的次日开启下一段。
     *
     * 按 `weekEnd` 降序，同日按 `createdAt` 取最新。
     */
    @Query(
        "SELECT * FROM plan WHERE status = 'COMPLETED' " +
            "ORDER BY weekEnd DESC, createdAt DESC LIMIT 1",
    )
    suspend fun latestCompleted(): Plan?

    /** 只在尚未结束时迁移为 COMPLETED；返回受影响行数（0 表示计划已替代/已完成）。 */
    @Query(
        "UPDATE plan SET status = 'COMPLETED' " +
            "WHERE planId = :planId AND status IN ('GENERATED', 'PRINTED')",
    )
    suspend fun markCompleted(planId: String): Int

    @Query(
        "UPDATE plan SET status = 'SUPERSEDED', supersededBy = :supersededBy " +
            "WHERE planId = :planId",
    )
    suspend fun supersede(planId: String, supersededBy: String)

    /**
     * 确认打印后写 printedAt；只在 GENERATED/PRINTED 时把状态置为 PRINTED。
     *
     * C-099：COMPLETED 的计划允许重印并更新快照，但不得把“已完成”降级回“待打印”。
     */
    @Query(
        "UPDATE plan SET status = 'PRINTED', printedAt = :printedAt " +
            "WHERE planId = :planId AND status IN ('GENERATED', 'PRINTED')",
    )
    suspend fun markPrinted(planId: String, printedAt: Instant)
}
