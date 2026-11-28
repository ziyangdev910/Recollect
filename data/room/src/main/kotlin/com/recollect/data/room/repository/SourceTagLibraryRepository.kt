package com.recollect.data.room.repository

import com.recollect.data.room.dao.KnowledgeCategoryDao
import com.recollect.data.room.dao.KnowledgePointDao
import com.recollect.data.room.dao.QuestionDao
import com.recollect.data.room.dao.QuestionKnowledgeCrossRefDao
import com.recollect.data.room.dao.SourceTagDao
import com.recollect.data.room.entity.KnowledgeCategoryDefaults
import com.recollect.data.room.entity.SourceTag
import java.time.Clock
import java.util.UUID

/**
 * 来源标签库的读写端口（2026-11-22 用户要求；学科分类 2026-11-28 用户要求）。
 *
 * 录入题目时来源以单选标签填写；题目只保存标签名称，因此重命名需要在同一事务内
 * 同步更新题目的 `sourcePage`，删除前校验未被未归档题目引用。
 * 每个来源必须归属一个学科（复用知识点分类），新增/编辑时强制指定。
 * 名称只在同一学科内唯一：不同学科可以有同名来源（2026-11-28 用户要求）；
 * 重命名/删除按题目所属学科（第一个知识点分类）匹配，避免影响其他学科的同名来源。
 */
interface SourceTagLibraryRepository {

    /** 来源标签列表（按名称升序），附带未归档题目的引用数与所属学科。 */
    suspend fun tags(): List<SourceTagItem>

    /** 新建来源标签；名称为空白、同一学科内重复或学科不存在时拒绝。 */
    suspend fun create(name: String, categoryId: String): SourceTagItem

    /** 编辑来源的名称与学科，并同步更新该学科下引用该名称的题目。 */
    suspend fun update(sourceTagId: String, name: String, categoryId: String)

    /** 删除来源标签；该学科下仍有未归档题目引用时拒绝。 */
    suspend fun delete(sourceTagId: String)
}

/** 来源标签投影；[linkedQuestionCount] 只统计未归档题目。 */
data class SourceTagItem(
    val id: String,
    val name: String,
    val linkedQuestionCount: Int,
    /** 所属学科（知识点分类 id）。 */
    val categoryId: String = KnowledgeCategoryDefaults.DEFAULT_CATEGORY_ID,
)

/** 来源标签名称为空白。 */
class InvalidSourceTagNameException(message: String) : Exception(message)

/** 来源标签名称与已有标签重复。 */
class DuplicateSourceTagException(message: String) : Exception(message)

/** 来源标签仍被未归档题目引用，禁止删除。 */
class SourceTagInUseException(message: String) : Exception(message)

/** 来源标签不存在（可能已被删除）。 */
class SourceTagNotFoundException(message: String) : Exception(message)

class RoomSourceTagLibraryRepository(
    private val transactionRunner: TransactionRunner,
    private val sourceTagDao: SourceTagDao,
    private val categoryDao: KnowledgeCategoryDao,
    private val questionDao: QuestionDao,
    private val crossRefDao: QuestionKnowledgeCrossRefDao,
    private val knowledgePointDao: KnowledgePointDao,
    private val clock: Clock,
) : SourceTagLibraryRepository {

    override suspend fun tags(): List<SourceTagItem> {
        val subjectByQuestion = subjectCategoryByQuestion()
        val counts = questionDao.active()
            .filter { it.sourcePage.isNotBlank() }
            .groupingBy { (subjectByQuestion[it.id].orEmpty()) to it.sourcePage.trim() }
            .eachCount()
        return sourceTagDao.all().map {
            SourceTagItem(
                id = it.id,
                name = it.name,
                linkedQuestionCount = counts[it.categoryId to it.name] ?: 0,
                categoryId = it.categoryId,
            )
        }
    }

    override suspend fun create(name: String, categoryId: String): SourceTagItem {
        val trimmed = requireName(name)

        return transactionRunner.inTransaction {
            requireCategory(categoryId)
            if (sourceTagDao.all().any {
                    it.categoryId == categoryId && it.name.equals(trimmed, ignoreCase = true)
                }
            ) {
                throw DuplicateSourceTagException("该学科下已存在来源「$trimmed」。")
            }
            val entity = SourceTag(
                id = UUID.randomUUID().toString(),
                name = trimmed,
                createdAt = clock.instant(),
                categoryId = categoryId,
            )
            sourceTagDao.insert(entity)
            SourceTagItem(
                id = entity.id,
                name = entity.name,
                linkedQuestionCount = 0,
                categoryId = entity.categoryId,
            )
        }
    }

    override suspend fun update(sourceTagId: String, name: String, categoryId: String) {
        val trimmed = requireName(name)

        transactionRunner.inTransaction {
            val existing = sourceTagDao.byId(sourceTagId)
                ?: throw SourceTagNotFoundException("来源标签不存在或已被删除。")
            requireCategory(categoryId)
            if (sourceTagDao.all().any {
                    it.id != sourceTagId &&
                        it.categoryId == categoryId &&
                        it.name.equals(trimmed, ignoreCase = true)
                }
            ) {
                throw DuplicateSourceTagException("该学科下已存在来源「$trimmed」。")
            }
            if (existing.name == trimmed && existing.categoryId == categoryId) {
                return@inTransaction
            }
            val subjectByQuestion = subjectCategoryByQuestion()
            // 已被旧学科题目引用的来源不能直接改到其他学科，否则这些题目的来源会悬空。
            if (existing.categoryId != categoryId &&
                questionDao.active().any {
                    it.sourcePage.trim() == existing.name &&
                        subjectByQuestion[it.id] == existing.categoryId
                }
            ) {
                throw SourceTagInUseException(
                    "该来源仍被题目引用，不能改到其他学科。请先解除这些题目的来源。",
                )
            }
            sourceTagDao.update(existing.copy(name = trimmed, categoryId = categoryId))
            // 题目只保存名称：同一事务内把旧学科下引用旧名称的题目换成新名称。
            if (existing.name != trimmed) {
                questionDao.all()
                    .filter {
                        it.sourcePage.trim() == existing.name &&
                            subjectByQuestion[it.id] == existing.categoryId
                    }
                    .forEach { questionDao.update(it.copy(sourcePage = trimmed)) }
            }
        }
    }

    override suspend fun delete(sourceTagId: String) {
        transactionRunner.inTransaction {
            val existing = sourceTagDao.byId(sourceTagId)
                ?: throw SourceTagNotFoundException("来源标签不存在或已被删除。")
            val subjectByQuestion = subjectCategoryByQuestion()
            val activeReferences = questionDao.active().count {
                it.sourcePage.trim() == existing.name &&
                    subjectByQuestion[it.id] == existing.categoryId
            }
            if (activeReferences > 0) {
                throw SourceTagInUseException(
                    "该来源仍被题目引用，不能删除。请先解除题目的来源。",
                )
            }
            sourceTagDao.delete(existing.id)
        }
    }

    /**
     * 每道题目的学科：取编号最小的关联知识点所属分类。
     *
     * 与题卡/打印稿的学科展示口径一致（2026-11-28 用户要求）；无关联知识点的题目不返回。
     */
    private suspend fun subjectCategoryByQuestion(): Map<String, String> {
        val knowledgePoints = knowledgePointDao.allOrderedByNumber().associateBy { it.id }
        return crossRefDao.all()
            .groupBy { it.questionId }
            .mapNotNull { (questionId, refs) ->
                val categoryId = refs
                    .mapNotNull { knowledgePoints[it.knowledgePointId] }
                    .minByOrNull { it.number }
                    ?.categoryId
                categoryId?.let { questionId to it }
            }
            .toMap()
    }

    /** 学科必须已存在：新增/编辑来源时强制指定有效学科（2026-11-28 用户要求）。 */
    private suspend fun requireCategory(categoryId: String) {
        categoryDao.byId(categoryId)
            ?: throw KnowledgeCategoryNotFoundException("学科不存在或已被删除，请重新选择学科。")
    }

    private fun requireName(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw InvalidSourceTagNameException("来源标签名称不能为空。")
        return trimmed
    }
}
