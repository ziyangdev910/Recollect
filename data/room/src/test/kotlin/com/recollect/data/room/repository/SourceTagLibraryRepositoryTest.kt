package com.recollect.data.room.repository

import com.recollect.data.room.dao.QuestionKnowledgeCrossRefDao
import com.recollect.data.room.entity.KnowledgeCategory
import com.recollect.data.room.entity.KnowledgePoint
import com.recollect.data.room.entity.Question
import com.recollect.data.room.entity.QuestionKnowledgeCrossRef
import com.recollect.model.Tier
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking
import kotlin.test.assertFailsWith
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * 来源标签库增删改查（2026-11-22 用户要求；学科分类与学科内唯一 2026-11-28 用户要求）。
 *
 * 题目只保存来源名称，因此重命名必须在同一事务内同步同学科题目引用；
 * 删除前只统计同这些题目中未归档的引用。新增/编辑必须指定存在的学科。
 */
class SourceTagLibraryRepositoryTest {

    private val clock = Clock.fixed(Instant.parse("2026-11-22T08:00:00Z"), ZoneOffset.UTC)

    private inner class Fixture {
        val stores = InMemoryStores()
        val sourceTagDao = FakeSourceTagDao(stores)
        val categoryDao = FakeKnowledgeCategoryDao(stores)
        val knowledgePointDao = FakeKnowledgePointDao(stores)
        val questionDao = FakeQuestionDao(stores)
        val crossRefDao = FakeCrossRefDao(stores)
        private var nextKnowledgeNumber = 1

        init {
            stores.knowledgeCategories["cat-chinese"] = KnowledgeCategory(
                id = "cat-chinese",
                name = "语文",
                createdAt = Instant.parse("2026-11-20T00:00:00Z"),
            )
            stores.knowledgeCategories["cat-math"] = KnowledgeCategory(
                id = "cat-math",
                name = "数学",
                createdAt = Instant.parse("2026-11-20T00:00:01Z"),
            )
        }

        fun repository() = RoomSourceTagLibraryRepository(
            transactionRunner = RollbackTransactionRunner(stores),
            sourceTagDao = sourceTagDao,
            categoryDao = categoryDao,
            questionDao = questionDao,
            crossRefDao = crossRefDao,
            knowledgePointDao = knowledgePointDao,
            clock = clock,
        )

        suspend fun addQuestion(
            id: String,
            sourcePage: String,
            archived: Boolean = false,
            categoryId: String = "cat-chinese",
            createdAt: Instant = Instant.parse("2026-11-22T07:00:00Z"),
        ) {
            questionDao.insert(
                Question(
                    id = id,
                    pageId = "",
                    questionNumber = "T-$id",
                    qrPayload = "",
                    archived = archived,
                    lastScheduledDate = null,
                    lastReviewedDate = null,
                    createdAt = createdAt,
                    archivedAt = if (archived) createdAt else null,
                    sourcePage = sourcePage,
                    sourcePageCode = 1,
                ),
            )
            val knowledgePointId = "kp-$id"
            knowledgePointDao.insert(
                KnowledgePoint(
                    id = knowledgePointId,
                    number = nextKnowledgeNumber++,
                    name = "知识点-$id",
                    currentTier = Tier.UNKNOWN,
                    continuousScore = 0.5f,
                    effectiveFeedbackCount = 0f,
                    nextDueDate = LocalDate.of(2026, 11, 23),
                    activeQuestionCount = 1,
                    dormant = false,
                    difficulty = null,
                    halfLifeDays = null,
                    createdAt = createdAt,
                    categoryId = categoryId,
                ),
            )
            crossRefDao.insert(
                QuestionKnowledgeCrossRef(questionId = id, knowledgePointId = knowledgePointId),
            )
        }
    }

    private class FakeCrossRefDao(private val stores: InMemoryStores) : QuestionKnowledgeCrossRefDao {
        override suspend fun insert(entity: QuestionKnowledgeCrossRef) {
            stores.questionLinks.getOrPut(entity.questionId) { mutableSetOf() } += entity.knowledgePointId
        }

        override suspend fun all(): List<QuestionKnowledgeCrossRef> =
            stores.questionLinks.flatMap { (questionId, ids) ->
                ids.map { QuestionKnowledgeCrossRef(questionId = questionId, knowledgePointId = it) }
            }

        override suspend fun forQuestion(questionId: String): List<QuestionKnowledgeCrossRef> =
            stores.questionLinks[questionId].orEmpty().map {
                QuestionKnowledgeCrossRef(questionId = questionId, knowledgePointId = it)
            }

        override suspend fun countForKnowledgePoint(knowledgePointId: String): Int =
            stores.questionLinks.values.count { knowledgePointId in it }

        override suspend fun deleteForQuestion(questionId: String) {
            stores.questionLinks.remove(questionId)
        }

        override suspend fun deleteForKnowledgePoint(knowledgePointId: String) {
            stores.questionLinks.values.forEach { it.remove(knowledgePointId) }
        }
    }

    @Test
    fun `create trims the name and lists tags alphabetically`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()

        repository.create("  作业本 ", "cat-chinese")
        repository.create("同步练习", "cat-chinese")

        val tags = repository.tags()
        assertEquals(setOf("作业本", "同步练习"), tags.map { it.name }.toSet())
        assertTrue(tags.none { it.name != it.name.trim() }, "名称应去除首尾空格")
    }

    @Test
    fun `blank or duplicate names are rejected`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()
        repository.create("作业本", "cat-chinese")

        assertFailsWith<InvalidSourceTagNameException> { repository.create("   ", "cat-chinese") }
        assertFailsWith<DuplicateSourceTagException> { repository.create("作业本", "cat-chinese") }
        assertFailsWith<DuplicateSourceTagException> { repository.create("作业本 ", "cat-chinese") }
        assertEquals(1, repository.tags().size)
    }

    @Test
    fun `duplicate names are allowed across subjects but not within one subject`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()

        repository.create("作业本", "cat-chinese")
        repository.create("作业本", "cat-math")

        assertEquals(2, repository.tags().size)
        assertFailsWith<DuplicateSourceTagException> {
            repository.create("作业本 ", "cat-chinese")
        }
    }

    @Test
    fun `rename only updates questions that belong to the source subject`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()
        fixture.addQuestion("q1", sourcePage = "作业本", categoryId = "cat-chinese")
        fixture.addQuestion("q2", sourcePage = "作业本", categoryId = "cat-math")
        val tag = repository.create("作业本", "cat-chinese")
        repository.create("作业本", "cat-math")

        repository.update(tag.id, "练习册", "cat-chinese")

        assertEquals("练习册", fixture.questionDao.byId("q1")!!.sourcePage)
        assertEquals("作业本", fixture.questionDao.byId("q2")!!.sourcePage)
        assertEquals(
            1,
            repository.tags().single { it.categoryId == "cat-chinese" }.linkedQuestionCount,
        )
        assertEquals(
            1,
            repository.tags().single { it.categoryId == "cat-math" }.linkedQuestionCount,
        )
    }

    @Test
    fun `delete ignores references from another subject with the same name`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()
        fixture.addQuestion("q1", sourcePage = "作业本", categoryId = "cat-math")
        val tag = repository.create("作业本", "cat-chinese")

        repository.delete(tag.id)

        assertEquals(0, repository.tags().count { it.categoryId == "cat-chinese" })
        assertEquals("作业本", fixture.questionDao.byId("q1")!!.sourcePage)
    }

    @Test
    fun `create requires an existing category and exposes it in the list`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()

        val tag = repository.create("数学练习", "cat-math")

        assertEquals("cat-math", tag.categoryId)
        assertEquals("cat-math", repository.tags().single().categoryId)
        assertFailsWith<KnowledgeCategoryNotFoundException> {
            repository.create("无学科", "missing")
        }
        assertEquals(1, repository.tags().size)
    }

    @Test
    fun `update can move an unreferenced tag to another category`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()
        val tag = repository.create("作业本", "cat-chinese")

        repository.update(tag.id, "作业本", "cat-math")

        assertEquals("cat-math", repository.tags().single().categoryId)
        assertFailsWith<KnowledgeCategoryNotFoundException> {
            repository.update(tag.id, "作业本", "missing")
        }
    }

    @Test
    fun `update cannot move a referenced tag to another category`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()
        val tag = repository.create("作业本", "cat-chinese")
        fixture.addQuestion("q1", sourcePage = "作业本")

        assertFailsWith<SourceTagInUseException> {
            repository.update(tag.id, "作业本", "cat-math")
        }

        assertEquals("cat-chinese", repository.tags().single().categoryId)
        assertEquals("作业本", fixture.questionDao.byId("q1")!!.sourcePage)
    }

    @Test
    fun `rename updates question references in the same transaction`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()
        val tag = repository.create("作业本", "cat-chinese")
        fixture.addQuestion("q1", sourcePage = "作业本")
        fixture.addQuestion("q2", sourcePage = "作业本", archived = true)

        repository.update(tag.id, "练习册", "cat-chinese")

        assertEquals("练习册", repository.tags().single().name)
        assertEquals("练习册", fixture.questionDao.byId("q1")!!.sourcePage)
        assertEquals("练习册", fixture.questionDao.byId("q2")!!.sourcePage, "归档题目也同步，取消归档后保持一致")
    }

    @Test
    fun `rename to an existing name is rejected without touching questions`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()
        val first = repository.create("作业本", "cat-chinese")
        repository.create("练习册", "cat-chinese")
        fixture.addQuestion("q1", sourcePage = "作业本")

        assertFailsWith<DuplicateSourceTagException> { repository.update(first.id, "练习册", "cat-chinese") }
        assertEquals("作业本", fixture.questionDao.byId("q1")!!.sourcePage)
        assertEquals(setOf("作业本", "练习册"), repository.tags().map { it.name }.toSet())
    }

    @Test
    fun `delete is rejected while active questions reference the tag`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()
        val tag = repository.create("作业本", "cat-chinese")
        fixture.addQuestion("q1", sourcePage = "作业本")
        fixture.addQuestion("q2", sourcePage = "作业本", archived = true)

        assertEquals(1, repository.tags().single().linkedQuestionCount, "只统计未归档题目")
        assertFailsWith<SourceTagInUseException> { repository.delete(tag.id) }
        assertEquals(1, repository.tags().size)
    }

    @Test
    fun `delete succeeds when only archived questions reference the tag`() = runBlocking {
        val fixture = Fixture()
        val repository = fixture.repository()
        val tag = repository.create("作业本", "cat-chinese")
        fixture.addQuestion("q1", sourcePage = "作业本", archived = true)

        repository.delete(tag.id)

        assertTrue(repository.tags().isEmpty())
        assertEquals("作业本", fixture.questionDao.byId("q1")!!.sourcePage, "历史题目保留来源文本")
    }

    @Test
    fun `deleting or updating a missing tag reports not found`() = runBlocking {
        val repository = Fixture().repository()

        assertFailsWith<SourceTagNotFoundException> { repository.delete("missing") }
        assertFailsWith<SourceTagNotFoundException> { repository.update("missing", "新名称", "cat-chinese") }
    }
}
