package com.recollect.data.room.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * 来源标签（如「作业本」「同步练习」），供录入页单选填写题目来源。
 *
 * 来源不是调度实体：题目只保存标签名称（`Question.sourcePage`），
 * 标签库负责候选值与增删改查。名称唯一，重命名时由 Repository 同步题目引用。
 * `categoryId` 为来源所属学科（复用知识点分类），schema v18 新增（2026-11-28 用户要求）；
 * 旧来源在 v18 迁移时统一归入「语文」。名称在同一学科内唯一、不同学科可重名（schema v19）。
 */
@Entity(
    tableName = "source_tag",
    indices = [Index(value = ["categoryId", "name"], unique = true)],
)
data class SourceTag(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Instant,
    @ColumnInfo(defaultValue = KnowledgeCategoryDefaults.DEFAULT_CATEGORY_ID_SQL)
    val categoryId: String = KnowledgeCategoryDefaults.DEFAULT_CATEGORY_ID,
)
