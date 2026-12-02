package com.recollect.feature.entry

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.recollect.common.UiState
import com.recollect.common.formatSourceDisplayName
import com.recollect.data.room.repository.EntryDraft
import com.recollect.data.room.repository.EntrySummary
import com.recollect.data.room.repository.KnowledgeCategoryItem
import com.recollect.data.room.repository.KnowledgePointTag
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/**
 * 「录入题目 / 编辑题目」底部抽屉（2026-11-28 用户要求）。
 *
 * 相对于原独立路由，改为吸附在页面底部、盖住悬浮胶囊栏的抽屉：
 * 顶部实时预览题目卡片，下方依次是「来源 / 第X页 · 第Y题 · 复习时长 / 知识点」，
 * 每个选择行被点开时在其下方就地展开选项；「取消 / 保存」胶囊悬浮在底部中间。
 *
 * 题目只在学科错题本内录入，科目固定为当前错题本的学科，抽屉不再提供科目选择
 *（2026-11-29 用户要求）；科目仅用于筛选知识点与来源，不单独持久化。
 * 编辑既有题目复用同一抽屉，回填全部字段并在保存后覆盖原题。
 */
@Composable
fun QuestionEditDrawer(
    viewModel: QuestionEditViewModel,
    sourceTagViewModel: SourceTagLibraryViewModel,
    knowledgePointViewModel: KnowledgePointLibraryViewModel,
    questionId: String?,
    initialSubjectCategoryId: String? = null,
    prefill: QuestionEditPrefill? = null,
    tourFocus: QuestionEditTourTarget? = null,
    onTourTarget: (QuestionEditTourTarget, Rect) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    /** 保存成功后回调题目所属科目；调用方据此刷新列表（演示时回到首页继续）。 */
    onSaved: (QuestionSavedNotebook?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel, questionId, prefill) { viewModel.load(questionId, prefill) }

    val density = LocalDensity.current
    val drawerCornerRadius = 26.dp
    // 记录抽屉面板顶部在根坐标中的位置，用于绘制下方的不透明补底。
    var sheetTopPx by remember { mutableStateOf(-1) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // 键盘弹出、系统整窗平移或 IME inset 在动画中出现短暂偏差时，
        // 抽屉底边与键盘之间可能露出一条缝。这里在抽屉背后、从面板顶部
        // （避开上方圆角）一直铺到窗口底部画一块同色不透明面板，
        // 缝隙处只会看到抽屉颜色，不会露出透明/压暗区域。
        if (sheetTopPx >= 0) {
            val coverTopPx = sheetTopPx +
                with(density) { drawerCornerRadius.toPx() }.roundToInt()
            val coverHeightPx = (constraints.maxHeight - coverTopPx).coerceAtLeast(0)
            if (coverHeightPx > 0) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(with(density) { coverHeightPx.toDp() }),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                ) {}
            }
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                // 整个抽屉随键盘上移，底边贴住键盘顶部。
                .imePadding(),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = maxHeight * 0.92f)
                    .onGloballyPositioned {
                        val top = it.boundsInRoot().top.roundToInt()
                        if (top != sheetTopPx) sheetTopPx = top
                    }
                    // 抽屉自身消费空白处的点击，避免穿透到背后的蒙层把抽屉关掉。
                    .pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(topStart = drawerCornerRadius, topEnd = drawerCornerRadius),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shadowElevation = 20.dp,
            ) {
                when (val state = viewModel.state) {
                    UiState.Loading -> DrawerMessage {
                        CircularProgressIndicator(modifier = Modifier.padding(24.dp))
                    }

                    UiState.Empty -> DrawerMessage {
                        Text("题目不存在或已被删除。")
                        TextButton(onClick = onDismiss) { Text("关闭") }
                    }

                    is UiState.Error -> DrawerMessage {
                        Text(
                            text = state.message,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.retryable) {
                                TextButton(onClick = {
                                    scope.launch { viewModel.load(questionId, prefill) }
                                }) {
                                    Text("重试")
                                }
                            }
                            TextButton(onClick = onDismiss) { Text("关闭") }
                        }
                    }

                    is UiState.Content -> QuestionDrawerForm(
                        viewModel = viewModel,
                        sourceTagViewModel = sourceTagViewModel,
                        knowledgePointViewModel = knowledgePointViewModel,
                        content = state.data,
                        initialSubjectCategoryId = initialSubjectCategoryId,
                        tourFocus = tourFocus,
                        onTourTarget = onTourTarget,
                        onDismiss = onDismiss,
                        onSaved = onSaved,
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerMessage(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp, horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        content()
    }
}

/** 抽屉内当前展开的选择行；同一时刻只展开一个，保持抽屉紧凑。 */
private enum class DrawerSection { NONE, SOURCE, KNOWLEDGE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionDrawerForm(
    viewModel: QuestionEditViewModel,
    sourceTagViewModel: SourceTagLibraryViewModel,
    knowledgePointViewModel: KnowledgePointLibraryViewModel,
    content: QuestionEditContent,
    initialSubjectCategoryId: String?,
    tourFocus: QuestionEditTourTarget?,
    onTourTarget: (QuestionEditTourTarget, Rect) -> Unit,
    onDismiss: () -> Unit,
    onSaved: (QuestionSavedNotebook?) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    val numberRequester = remember { BringIntoViewRequester() }
    val pageCodeRequester = remember { BringIntoViewRequester() }
    val minutesRequester = remember { BringIntoViewRequester() }
    val sourceRequester = remember { BringIntoViewRequester() }
    val knowledgeRequester = remember { BringIntoViewRequester() }
    val saveRequester = remember { BringIntoViewRequester() }

    var questionNumber by remember(content) { mutableStateOf(content.questionNumber) }
    var pageCodeText by remember(content) { mutableStateOf(content.sourcePageCode.toString()) }
    var pageCodeTouched by remember(content) { mutableStateOf(false) }
    var selectedSourceId by remember(content, initialSubjectCategoryId) {
        // 同名来源可能分属不同学科：优先匹配题目初始学科，找不到时退回任意同名标签。
        val initialSubject = resolveInitialSubject(content, initialSubjectCategoryId)
        mutableStateOf(
            content.sourceTags.firstOrNull {
                it.name == content.sourcePageLabel &&
                    (initialSubject == null || it.categoryId == initialSubject)
            }?.id ?: content.sourceTags.firstOrNull {
                it.name == content.sourcePageLabel
            }?.id,
        )
    }
    var legacySourceName by remember(content) {
        mutableStateOf(
            content.sourcePageLabel.takeIf { label ->
                label.isNotBlank() && content.sourceTags.none { it.name == label }
            }.orEmpty(),
        )
    }
    var minutes by remember(content) { mutableStateOf(content.estimatedReviewMinutes.toString()) }
    val selectedIds = remember(content) {
        mutableStateListOf<String>().apply { addAll(content.selectedKnowledgePointIds) }
    }
    var sourceTags by remember(content) { mutableStateOf(content.sourceTags) }
    var knowledgeTags by remember(content) { mutableStateOf(content.tags) }
    var knowledgeCategories by remember(content) { mutableStateOf(content.knowledgeCategories) }
    var selectedSubjectId by remember(content, initialSubjectCategoryId) {
        mutableStateOf(resolveInitialSubject(content, initialSubjectCategoryId))
    }
    var expandedSection by remember(content) { mutableStateOf(DrawerSection.NONE) }
    var selectionLimitReached by remember(content) { mutableStateOf(false) }
    var showSourceManager by remember { mutableStateOf(false) }
    var showKnowledgeManager by remember { mutableStateOf(false) }
    // 编辑已打印过的题目且本次修改了知识点关联时，保存后再用紧凑弹窗提醒重新生成计划。
    var showPlanNotice by remember(content) { mutableStateOf(false) }
    var pendingSavedNotebook by remember(content) { mutableStateOf<QuestionSavedNotebook?>(null) }

    val hasSource = selectedSourceId != null || legacySourceName.isNotBlank()
    val currentPageCode = pageCodeText.toIntOrNull() ?: 0
    val minutesValue = minutes.toIntOrNull()
    val minutesValid = minutesValue != null && minutesValue in 1..EntryDraft.MAX_REVIEW_MINUTES
    val selectedSourceName = sourceTags.firstOrNull { it.id == selectedSourceId }?.name
        ?: legacySourceName
    fun categoryNameOf(categoryId: String): String? =
        knowledgeCategories.firstOrNull { it.id == categoryId }?.name
    // 「来源」卡片与其选项展示「学科+来源」；保存仍只写原始来源名称。
    val selectedSourceTag = sourceTags.firstOrNull { it.id == selectedSourceId }
    val selectedSourceDisplayName = selectedSourceTag?.let {
        formatSourceDisplayName(categoryNameOf(it.categoryId), it.name)
    } ?: legacySourceName
    val selectedKnowledge = knowledgeTags
        .filter { it.id in selectedIds }
        .sortedBy { it.number }
    // 仅在编辑既有题目、且知识点关联确实发生变化时提示旧打印计划失效。
    val knowledgeAssociationChanged =
        selectedIds.toSet() != content.selectedKnowledgePointIds.toSet()
    val showReprintWarning = content.printed &&
        content.questionId != null &&
        knowledgeAssociationChanged
    fun finishPendingSave() {
        showPlanNotice = false
        val savedNotebook = pendingSavedNotebook
        pendingSavedNotebook = null
        onSaved(savedNotebook)
    }
    val filteredKnowledgeTags = knowledgeTags.filter {
        selectedSubjectId == null || it.categoryId == selectedSubjectId
    }
    // 来源只列当前错题本学科下的标签；科目固定，不再随用户切换。
    // 编辑旧题时若已选来源属于其他学科，仍保留在列表中，避免选中项凭空消失。
    val filteredSourceTags = sourceTags.filter {
        selectedSubjectId == null || it.categoryId == selectedSubjectId || it.id == selectedSourceId
    }
    val selectedSubject = knowledgeCategories.firstOrNull { it.id == selectedSubjectId }
    // 「试卷」是固定的虚拟来源：未选任何来源标签时默认选中它，保存时仍写空来源。
    val paperSelected = selectedSourceId == null && legacySourceName.isBlank()
    val selectedSourceChipLabel = selectedSourceDisplayName.ifBlank { "试卷" }

    fun applyDefaultCodeForSource(hasSource: Boolean) {
        if (content.questionId == null && !pageCodeTouched) {
            val target = if (hasSource) {
                content.defaultSourcePageCodeWithSource
            } else {
                content.defaultSourcePageCodeWithoutSource
            }
            pageCodeText = target.toString()
        }
    }

    // 首次演示：聚焦到某个选择行时自动展开它的选项，并滚动到可见位置。
    LaunchedEffect(tourFocus) {
        when (tourFocus) {
            QuestionEditTourTarget.SOURCE -> {
                expandedSection = DrawerSection.SOURCE
                sourceRequester.bringIntoView()
            }
            QuestionEditTourTarget.PAGE_CODE -> pageCodeRequester.bringIntoView()
            QuestionEditTourTarget.NUMBER -> numberRequester.bringIntoView()
            QuestionEditTourTarget.MINUTES -> minutesRequester.bringIntoView()
            QuestionEditTourTarget.KNOWLEDGE -> {
                expandedSection = DrawerSection.KNOWLEDGE
                knowledgeRequester.bringIntoView()
            }
            QuestionEditTourTarget.SAVE -> saveRequester.bringIntoView()
            null -> Unit
        }
    }

    val canSave = questionNumber.isNotBlank() &&
        selectedIds.size in 1..EntryDraft.MAX_KNOWLEDGE_POINTS &&
        currentPageCode >= 1 &&
        minutesValid &&
        !viewModel.saving

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // 抽屉拖拽条。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(colors.outlineVariant),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // 在滚动视口外为底部胶囊预留高度：内容（含演示聚焦的字段与选择行）
                    // 只会滚动到胶囊上方，不会被「取消 / 保存」盖住。
                    .padding(bottom = 84.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (showReprintWarning) {
                    Text(
                        text = "该题已修改知识点关联，保存修改后请重新生成并打印计划。",
                        color = colors.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                // 题目卡片实时预览：与错题本列表使用同一张卡片，无「更多」菜单与序号。
                // 学科优先取当前科目，未选科目时按第一个已选知识点的分类推导。
                val previewSubjectName = selectedSubject?.name
                    ?: selectedKnowledge.firstOrNull()?.let { knowledge ->
                        knowledgeCategories.firstOrNull { it.id == knowledge.categoryId }?.name
                    }
                EntryQuestionCard(
                    row = EntrySummary(
                        questionId = content.questionId.orEmpty(),
                        questionNumber = questionNumber,
                        sourcePageCode = currentPageCode,
                        sourcePageLabel = selectedSourceName,
                        knowledgeNames = selectedKnowledge.map { it.name },
                        knowledgePointIds = selectedIds.toList(),
                        subjectName = previewSubjectName,
                        estimatedReviewMinutes = minutesValue ?: 0,
                    ),
                )

                // 来源：整行卡片；标签下以同字号同颜色提示可填写的来源类型，
                // 当前来源以圆角胶囊显示在标签右侧（2026-11-29 用户要求）。
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(sourceRequester)
                        // 演示时把展开的来源卡片与选项一起纳入高亮区域。
                        .onGloballyPositioned {
                            onTourTarget(QuestionEditTourTarget.SOURCE, it.boundsInRoot())
                        },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SelectorCard(
                        onClick = {
                            expandedSection = if (expandedSection == DrawerSection.SOURCE) {
                                DrawerSection.NONE
                            } else {
                                DrawerSection.SOURCE
                            }
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "选择来源",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurface.copy(alpha = 0.72f),
                                )
                                Text(
                                    text = "(试卷、教辅等)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurface.copy(alpha = 0.72f),
                                )
                            }
                            SelectionChipCard(
                                name = selectedSourceChipLabel,
                                container = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer,
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            ExpandIndicator(expanded = expandedSection == DrawerSection.SOURCE)
                        }
                    }

                    // 来源选项：单选且不允许取消，只允许从一个来源切换到另一个。
                    if (expandedSection == DrawerSection.SOURCE) {
                        val hasLegacyChip = legacySourceName.isNotBlank() &&
                            sourceTags.none { it.name == legacySourceName }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                        ) {
                            FlowRow(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                // 固定来源「试卷」排在所有学科来源首位、默认选中，且不能删除。
                                OptionCard(
                                    label = "试卷",
                                    selected = paperSelected,
                                    container = if (paperSelected) {
                                        colors.primaryContainer
                                    } else {
                                        colors.surfaceContainerLow
                                    },
                                    contentColor = if (paperSelected) {
                                        colors.onPrimaryContainer
                                    } else {
                                        colors.onSurface
                                    },
                                    onClick = {
                                        if (!paperSelected) {
                                            selectedSourceId = null
                                            legacySourceName = ""
                                            applyDefaultCodeForSource(hasSource = false)
                                        }
                                        expandedSection = DrawerSection.NONE
                                    },
                                )
                                filteredSourceTags.forEach { tag ->
                                    val selected = tag.id == selectedSourceId
                                    OptionCard(
                                        label = formatSourceDisplayName(
                                            categoryNameOf(tag.categoryId),
                                            tag.name,
                                        ),
                                        selected = selected,
                                        container = if (selected) {
                                            colors.primaryContainer
                                        } else {
                                            colors.surfaceContainerLow
                                        },
                                        contentColor = if (selected) {
                                            colors.onPrimaryContainer
                                        } else {
                                            colors.onSurface
                                        },
                                        onClick = {
                                            if (!selected) {
                                                selectedSourceId = tag.id
                                                legacySourceName = ""
                                                applyDefaultCodeForSource(hasSource = true)
                                            }
                                            expandedSection = DrawerSection.NONE
                                        },
                                    )
                                }
                                if (hasLegacyChip) {
                                    val legacySelected = selectedSourceId == null &&
                                        legacySourceName.isNotBlank()
                                    OptionCard(
                                        label = legacySourceName,
                                        selected = legacySelected,
                                        container = if (legacySelected) {
                                            colors.primaryContainer
                                        } else {
                                            colors.surfaceContainerLow
                                        },
                                        contentColor = if (legacySelected) {
                                            colors.onPrimaryContainer
                                        } else {
                                            colors.onSurface
                                        },
                                        onClick = {
                                            if (!legacySelected) {
                                                selectedSourceId = null
                                                applyDefaultCodeForSource(hasSource = true)
                                            }
                                            expandedSection = DrawerSection.NONE
                                        },
                                    )
                                }
                            }
                            // 管理按钮只在展开后的列表首行最右侧出现，
                            // 文本右端与选择卡片右缘对齐（2026-11-29 用户要求）。
                            CompactManageButton(
                                label = "管理来源...",
                                onClick = { showSourceManager = true },
                            )
                        }
                    }
                }

                // 页码（无来源时写「份试卷」）、第Y题与复习时长：三个紧凑圆角文本框并排。
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompactField(
                        prefix = "第",
                        // 未选来源时题目按试卷份数定位，字段文案随之切换（2026-11-28 用户要求）。
                        suffix = if (hasSource) "页" else "份试卷",
                        value = pageCodeText,
                        placeholder = if (hasSource) "页码" else "份数",
                        numeric = true,
                        onValueChange = { input ->
                            pageCodeText = input.filter(Char::isDigit).take(5)
                            pageCodeTouched = true
                        },
                        modifier = Modifier
                            // 「份试卷」比「页」宽，未选来源时给页码框略多空间。
                            .weight(if (hasSource) 1f else 1.25f)
                            .bringIntoViewRequester(pageCodeRequester)
                            .onGloballyPositioned {
                                onTourTarget(QuestionEditTourTarget.PAGE_CODE, it.boundsInRoot())
                            },
                    )
                    CompactField(
                        prefix = "第",
                        suffix = "题",
                        value = questionNumber,
                        // 题号不预填示例值，留空等待用户输入。
                        placeholder = "",
                        numeric = false,
                        onValueChange = { questionNumber = it },
                        modifier = Modifier
                            .weight(1f)
                            .bringIntoViewRequester(numberRequester)
                            .onGloballyPositioned {
                                onTourTarget(QuestionEditTourTarget.NUMBER, it.boundsInRoot())
                            },
                    )
                    CompactField(
                        prefix = null,
                        suffix = "分钟",
                        value = minutes,
                        placeholder = "时长",
                        numeric = true,
                        onValueChange = { minutes = it.filter(Char::isDigit).take(3) },
                        modifier = Modifier
                            .weight(1f)
                            .bringIntoViewRequester(minutesRequester)
                            .onGloballyPositioned {
                                onTourTarget(QuestionEditTourTarget.MINUTES, it.boundsInRoot())
                            },
                    )
                }
                if (currentPageCode < 1) {
                    FieldError(if (hasSource) "请填写不小于 1 的页码。" else "请填写不小于 1 的试卷编号。")
                }
                if (!minutesValid) {
                    FieldError("复习时长需在 1～${EntryDraft.MAX_REVIEW_MINUTES} 分钟之间。")
                }


                // 知识点：位于表单最下方；选中项以一个个小卡片排在行内，点开在下方展开完整选项。
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(knowledgeRequester)
                        .onGloballyPositioned {
                            onTourTarget(QuestionEditTourTarget.KNOWLEDGE, it.boundsInRoot())
                        },
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SelectorCard(
                        onClick = {
                            expandedSection = if (expandedSection == DrawerSection.KNOWLEDGE) {
                                DrawerSection.NONE
                            } else {
                                DrawerSection.KNOWLEDGE
                            }
                        },
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "选择知识点",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurface.copy(alpha = 0.72f),
                            )
                            if (selectedKnowledge.isEmpty()) {
                                // 未选择时保留占位文字，位置与原「未选择」标签一致。
                                Text(
                                    text = "未选择",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 10.dp),
                                )
                            } else {
                                // 已选知识点从原先「未选择」的位置开始，横向紧跟在标签后。
                                FlowRow(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    selectedKnowledge.forEach { tag ->
                                        SelectionChipCard(
                                            name = tag.name,
                                            container = colors.secondaryContainer,
                                            contentColor = colors.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                            ExpandIndicator(expanded = expandedSection == DrawerSection.KNOWLEDGE)
                        }
                    }
                    if (expandedSection == DrawerSection.KNOWLEDGE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                when {
                                    knowledgeTags.isEmpty() -> Text(
                                        text = "知识点为空，先点击「管理知识点...」新增知识点，再回来关联。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.error,
                                    )

                                    filteredKnowledgeTags.isEmpty() -> Text(
                                        text = "当前学科下暂无知识点，点击「管理知识点...」新增。",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                    )

                                    else -> FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        filteredKnowledgeTags.forEach { tag ->
                                            val selected = tag.id in selectedIds
                                            OptionCard(
                                                label = tag.name,
                                                selected = selected,
                                                container = if (selected) {
                                                    colors.secondaryContainer
                                                } else {
                                                    colors.surfaceContainerLow
                                                },
                                                contentColor = if (selected) {
                                                    colors.onSecondaryContainer
                                                } else {
                                                    colors.onSurface
                                                },
                                                onClick = {
                                                    if (selected) {
                                                        selectedIds.remove(tag.id)
                                                        selectionLimitReached = false
                                                    } else if (
                                                        selectedIds.size < EntryDraft.MAX_KNOWLEDGE_POINTS
                                                    ) {
                                                        selectedIds.add(tag.id)
                                                        selectionLimitReached = false
                                                    } else {
                                                        selectionLimitReached = true
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                            // 管理按钮只在展开后的列表首行最右侧出现。
                            CompactManageButton(
                                label = "管理知识点...",
                                onClick = { showKnowledgeManager = true },
                            )
                        }
                        Text(
                            text = "已选 ${selectedIds.size} / ${EntryDraft.MAX_KNOWLEDGE_POINTS}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                        if (selectionLimitReached) {
                            FieldError(
                                "单题最多关联 ${EntryDraft.MAX_KNOWLEDGE_POINTS} 个知识点，请拆分为多道题目。",
                            )
                        }
                    }
                }

                viewModel.actionError?.let { message ->
                    Text(message, color = colors.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        // 取消 / 保存胶囊：悬浮在抽屉底部中间，滚动内容为它预留了底部间距。
        DrawerActionPills(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 18.dp),
            canSave = canSave,
            saving = viewModel.saving,
            saveModifier = Modifier
                .bringIntoViewRequester(saveRequester)
                .onGloballyPositioned {
                    onTourTarget(QuestionEditTourTarget.SAVE, it.boundsInRoot())
                },
            onCancel = onDismiss,
            onSave = {
                val knowledgeChangedBeforeSave = knowledgeAssociationChanged
                val savedNotebook = resolveSavedNotebook(
                    selectedSubjectId = selectedSubjectId,
                    selectedKnowledgePointIds = selectedIds.toList(),
                    knowledgeTags = knowledgeTags,
                    knowledgeCategories = knowledgeCategories,
                )
                scope.launch {
                    val saved = viewModel.save(
                        questionNumber = questionNumber,
                        sourcePageCode = currentPageCode,
                        sourcePageLabel = selectedSourceName,
                        knowledgePointIds = selectedIds.toList(),
                        estimatedReviewMinutes = minutesValue ?: EntryDraft.DEFAULT_REVIEW_MINUTES,
                    )
                    if (!saved) return@launch
                    if (content.printed &&
                        content.questionId != null &&
                        knowledgeChangedBeforeSave
                    ) {
                        // 保留抽屉上下文，用户确认提醒后再完成保存后的收起与列表刷新。
                        pendingSavedNotebook = savedNotebook
                        showPlanNotice = true
                    } else {
                        onSaved(savedNotebook)
                    }
                }
            },
        )
    }

    if (showPlanNotice) {
        // 紧凑提醒：保存成功后先告知旧打印计划失效，确认后再收起抽屉并刷新列表。
        RecollectDialog(
            title = "知识点关联已修改",
            onDismissRequest = { finishPendingSave() },
            actions = {
                RecollectDialogAction(text = "知道了", onClick = { finishPendingSave() })
            },
        ) {
            Text(
                text = "该题已修改知识点关联，请重新生成并打印计划。",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }

    if (showSourceManager) {
        SourceTagManagerDialog(
            viewModel = sourceTagViewModel,
            // 管理页固定只显示当前错题本的学科；无法解析当前学科时退回第一个学科。
            categoryId = selectedSubjectId ?: knowledgeCategories.firstOrNull()?.id,
            onDismiss = {
                showSourceManager = false
                // 窗口内可能新增/编辑/删除来源：关闭时同步最新候选，已填表单保持不变。
                val latest = (sourceTagViewModel.state as? UiState.Content)?.data?.tags
                    ?: sourceTags
                sourceTags = latest
                val currentTag = latest.firstOrNull { it.id == selectedSourceId }
                if (selectedSourceId != null &&
                    (currentTag == null ||
                        (selectedSubjectId != null && currentTag.categoryId != selectedSubjectId))
                ) {
                    selectedSourceId = null
                    applyDefaultCodeForSource(hasSource = false)
                }
                if (legacySourceName.isNotBlank()) {
                    latest.firstOrNull {
                        it.name == legacySourceName &&
                            (selectedSubjectId == null || it.categoryId == selectedSubjectId)
                    }?.let { tag ->
                        selectedSourceId = tag.id
                        legacySourceName = ""
                        applyDefaultCodeForSource(hasSource = true)
                    }
                }
            },
        )
    }

    if (showKnowledgeManager) {
        KnowledgePointManagerDialog(
            viewModel = knowledgePointViewModel,
            // 管理页固定只显示当前错题本的学科；无法解析当前学科时退回第一个学科。
            categoryId = selectedSubjectId ?: knowledgeCategories.firstOrNull()?.id,
            onDismiss = {
                showKnowledgeManager = false
                val managerState = knowledgePointViewModel.state
                val latest: List<KnowledgePointTag> = when (managerState) {
                    is UiState.Content -> managerState.data.tags
                    UiState.Empty -> emptyList()
                    else -> knowledgeTags
                }
                knowledgeTags = latest
                knowledgeCategories = when (managerState) {
                    is UiState.Content -> managerState.data.categories
                    else -> knowledgeCategories
                }
                val availableIds = latest.mapTo(HashSet()) { it.id }
                selectedIds.retainAll(availableIds)
                if (selectedSubjectId != null &&
                    knowledgeCategories.none { it.id == selectedSubjectId }
                ) {
                    selectedSubjectId = null
                }
                selectionLimitReached = false
            },
        )
    }
}

/**
 * 新建题目时的科目初值：
 * - 从某个知识分类错题本进入时由调用方预填；
 * - 从主页进入不填默认值（2026-11-28 用户要求）；
 * - 编辑既有题目时，若关联知识点同属一个分类，用该分类展示科目。
 */
private fun resolveInitialSubject(
    content: QuestionEditContent,
    initialSubjectCategoryId: String?,
): String? {
    if (initialSubjectCategoryId != null &&
        content.knowledgeCategories.any { it.id == initialSubjectCategoryId }
    ) {
        return initialSubjectCategoryId
    }
    if (content.questionId == null) return null
    val categoryIds = content.selectedKnowledgePointIds
        .mapNotNull { id -> content.tags.firstOrNull { it.id == id }?.categoryId }
        .distinct()
    return categoryIds.singleOrNull()
}

/** 选择行：左侧为字段名，右侧为当前值或已选小卡片，末尾是展开箭头。 */
/** 选择卡片：整行圆角描边容器，点按切换展开；内容由调用方排版。 */
@Composable
private fun SelectorCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = colors.surfaceContainerLow,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            content = content,
        )
    }
}

/** 选择卡片右端的展开箭头；展开后旋转 180°。 */
@Composable
private fun ExpandIndicator(expanded: Boolean) {
    Icon(
        painter = painterResource(R.drawable.ic_expand_more),
        contentDescription = if (expanded) "收起" else "展开",
        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.66f),
        modifier = Modifier
            .size(18.dp)
            .rotate(if (expanded) 180f else 0f),
    )
}

/** 选择框内的次要操作：展示在展开列表首行最右侧，文本与首行选项胶囊垂直居中。 */
@Composable
private fun CompactManageButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            // 首行 OptionCard 的上下内边距为 7dp；这里使用相同内边距，
            // 让两种文本（同为 12sp）的垂直中心落在同一条线上。
            .padding(start = 8.dp, end = 0.dp, top = 7.dp, bottom = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

/** 选项小卡片：来源使用主色、知识点使用赭石色。 */
@Composable
internal fun OptionCard(
    label: String,
    selected: Boolean,
    container: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = container,
        contentColor = contentColor,
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) contentColor.copy(alpha = 0.58f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (selected) {
                Text(text = "✓", style = MaterialTheme.typography.labelMedium)
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
            )
        }
    }
}

/** 已选项的圆角胶囊：来源与知识点共用同一形状，颜色按类型区分。 */
@Composable
private fun SelectionChipCard(
    name: String,
    container: Color,
    contentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = container,
        contentColor = contentColor,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 紧凑圆角文本框：高度贴近一行文字，前后可带「第 / 页」「分钟」等单位。 */
@Composable
private fun CompactField(
    prefix: String?,
    suffix: String?,
    value: String,
    placeholder: String,
    numeric: Boolean,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceContainerLow,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            prefix?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.onSurface),
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text,
                ),
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier.weight(1f),
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty() && placeholder.isNotBlank()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant.copy(alpha = 0.6f),
                                maxLines = 1,
                            )
                        }
                        inner()
                    }
                },
            )
            suffix?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FieldError(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
    )
}

/** 底部悬浮的「取消 / 保存」胶囊；样式与主页底部胶囊栏一致。 */
@Composable
private fun DrawerActionPills(
    canSave: Boolean,
    saving: Boolean,
    onCancel: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
    saveModifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillTextAction(
                label = "取消",
                color = colors.onSurface,
                onClick = onCancel,
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(18.dp)
                    .background(colors.outlineVariant),
            )
            PillTextAction(
                label = if (saving) "保存中…" else "保存",
                color = if (canSave) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.45f),
                enabled = canSave,
                onClick = onSave,
                modifier = saveModifier,
            )
        }
    }
}

@Composable
private fun PillTextAction(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            maxLines = 1,
        )
    }
}

/** 保存成功后应进入的错题本（科目）投影。 */
data class QuestionSavedNotebook(
    val categoryId: String,
    val categoryName: String,
)

/**
 * 解析保存后应进入的错题本：优先取显式选择的科目；
 * 未选科目时取第一个关联知识点（按编号升序）所属的分类。
 *
 * 用户可能同时关联多个分类的知识点；此时进入首个知识点所在的错题本，
 * 题目本身仍会出现在所有关联分类的错题本中。无可解析分类时返回 null。
 */
internal fun resolveSavedNotebook(
    selectedSubjectId: String?,
    selectedKnowledgePointIds: List<String>,
    knowledgeTags: List<KnowledgePointTag>,
    knowledgeCategories: List<KnowledgeCategoryItem>,
): QuestionSavedNotebook? {
    val tagsById = knowledgeTags.associateBy { it.id }
    val categoryId = selectedSubjectId
        ?: selectedKnowledgePointIds
            .sortedBy { tagsById[it]?.number ?: Int.MAX_VALUE }
            .firstNotNullOfOrNull { tagsById[it]?.categoryId }
        ?: return null
    val categoryName = knowledgeCategories.firstOrNull { it.id == categoryId }?.name
        ?: return null
    return QuestionSavedNotebook(categoryId, categoryName)
}
