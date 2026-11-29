package com.recollect.feature.entry

import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.recollect.common.UiState
import com.recollect.common.formatSourceDisplayName
import com.recollect.data.room.repository.KnowledgeCategoryItem
import com.recollect.data.room.repository.SourceTagItem
import kotlinx.coroutines.launch

/**
 * 题目来源标签库：名称列表、新增、编辑、删除。
 *
 * 打开时由 [categoryId] 固定学科范围（2026-11-29 用户要求删除顶部学科筛选，
 * 管理页只显示当前学科下的来源）。每个来源仍必须归属一个学科（复用知识点分类），
 * 删除前确认，仍被未归档题目引用的标签不可删除。
 * 页面只与 [SourceTagLibraryViewModel] 交互，不直接访问 Room/Context（R-03）。
 */
@Composable
fun SourceTagLibraryScreen(
    viewModel: SourceTagLibraryViewModel,
    modifier: Modifier = Modifier,
    /** 只显示该学科的来源；null 表示显示全部（独立页面无学科上下文时）。 */
    categoryId: String? = null,
) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) { viewModel.refresh() }

    var dialog by remember { mutableStateOf<SourceDialog?>(null) }

    val content = viewModel.state as? UiState.Content
    val tags = content?.data?.tags.orEmpty()
    val categories = content?.data?.categories.orEmpty()
    val categoryName = categories.firstOrNull { it.id == categoryId }?.name

    val filtered = remember(tags, categoryId) {
        tags.filter { tag ->
            categoryId == null || tag.categoryId == categoryId
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            categoryName?.let { SubjectCapsule(name = it) }
            Text(
                text = "共 ${filtered.size} 个来源",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    viewModel.clearActionError()
                    dialog = SourceDialog.Add
                },
            ) {
                Text("新增来源")
            }
        }

        viewModel.actionError?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
        }

        when (val state = viewModel.state) {
            UiState.Loading -> CircularProgressIndicator()
            UiState.Empty -> Text("来源标签库为空。点击「新增来源」创建第一个来源标签。")
            is UiState.Error -> {
                Text(state.message, color = MaterialTheme.colorScheme.error)
                if (state.retryable) {
                    TextButton(onClick = { scope.launch { viewModel.refresh() } }) {
                        Text("重试")
                    }
                }
            }
            is UiState.Content -> {
                if (filtered.isEmpty()) {
                    Text(
                        if (tags.isEmpty()) {
                            "来源标签库为空。点击「新增来源」创建第一个来源标签。"
                        } else {
                            "当前学科下暂无来源。"
                        },
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filtered, key = { it.id }) { tag ->
                            SourceTagRow(
                                tag = tag,
                                categoryName = categories.firstOrNull { it.id == tag.categoryId }?.name
                                    ?: "未分类",
                                onEdit = {
                                    viewModel.clearActionError()
                                    dialog = SourceDialog.Edit(tag)
                                },
                                onDelete = {
                                    viewModel.clearActionError()
                                    dialog = SourceDialog.Delete(tag)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    when (val current = dialog) {
        null -> Unit
        SourceDialog.Add -> SourceTagDialog(
            title = "新增来源",
            initialName = "",
            initialCategoryId = categoryId,
            lockCategory = categoryId != null,
            categories = categories,
            confirmLabel = "创建",
            errorMessage = viewModel.actionError,
            onDismiss = { dialog = null },
            onConfirm = { name, targetCategoryId ->
                scope.launch {
                    if (viewModel.add(name, targetCategoryId)) dialog = null
                }
            },
        )
        is SourceDialog.Edit -> SourceTagDialog(
            title = "编辑来源",
            initialName = current.tag.name,
            initialCategoryId = categoryId ?: current.tag.categoryId,
            lockCategory = categoryId != null,
            categories = categories,
            confirmLabel = "保存",
            errorMessage = viewModel.actionError,
            onDismiss = { dialog = null },
            onConfirm = { name, targetCategoryId ->
                scope.launch {
                    if (viewModel.update(current.tag.id, name, targetCategoryId)) dialog = null
                }
            },
        )
        is SourceDialog.Delete -> RecollectDialog(
            title = "删除来源「${current.tag.name}」",
            onDismissRequest = { dialog = null },
            actions = {
                RecollectDialogAction(text = "取消", onClick = { dialog = null })
                RecollectDialogAction(
                    text = "删除",
                    destructive = true,
                    onClick = {
                        scope.launch {
                            if (viewModel.delete(current.tag.id)) dialog = null
                        }
                    },
                )
            },
        ) {
            Text("确定删除「${current.tag.name}」吗？")
            viewModel.actionError?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

/**
 * 来源标签库的全屏窗口：从录入页打开，关闭后录入页仍保留未保存的表单内容。
 *
 * 导航栏与「知识点」页保持一致：左侧语义图标（关闭）+ 标题的 TopAppBar。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SourceTagManagerDialog(
    viewModel: SourceTagLibraryViewModel,
    onDismiss: () -> Unit,
    /** 只显示该学科的来源；由录入抽屉传入当前错题本的学科。 */
    categoryId: String? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                TopAppBar(
                    title = { Text("题目来源") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "关闭",
                            )
                        }
                    },
                )
                SourceTagLibraryScreen(
                    viewModel = viewModel,
                    modifier = Modifier.weight(1f),
                    categoryId = categoryId,
                )
            }
        }
    }
}

@Composable
private fun SourceTagRow(
    tag: SourceTagItem,
    categoryName: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatSourceDisplayName(categoryName, tag.name),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = if (tag.linkedQuestionCount > 0) {
                        "关联 ${tag.linkedQuestionCount} 道题，不能删除"
                    } else {
                        "未被题目引用"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (tag.linkedQuestionCount > 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            IconButton(onClick = onEdit) {
                Icon(
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = "编辑",
                )
            }
            IconButton(
                enabled = tag.linkedQuestionCount == 0,
                onClick = onDelete,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = "删除",
                )
            }
        }
    }
}

/**
 * 新增/编辑来源对话框：名称 + 学科。
 *
 * 从固定学科的「管理来源...」进入时，[lockCategory] 为 true，学科不可切换；
 * 独立页面（无固定学科）仍可选择学科。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SourceTagDialog(
    title: String,
    initialName: String,
    initialCategoryId: String?,
    lockCategory: Boolean,
    categories: List<KnowledgeCategoryItem>,
    confirmLabel: String,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var name by remember { mutableStateOf(initialName) }
    var selectedCategoryId by remember(initialCategoryId, lockCategory, categories) {
        mutableStateOf(initialCategoryId ?: categories.firstOrNull()?.id)
    }
    // 固定学科时直接使用打开时的学科，忽略选择状态。
    val effectiveCategoryId = if (lockCategory) initialCategoryId else selectedCategoryId
    val categoryName = effectiveCategoryId?.let { id ->
        categories.firstOrNull { it.id == id }?.name
    }
    RecollectDialog(
        title = title,
        onDismissRequest = onDismiss,
        scrollable = true,
        actions = {
            RecollectDialogAction(text = "取消", onClick = onDismiss)
            RecollectDialogAction(
                text = confirmLabel,
                enabled = name.isNotBlank() &&
                    effectiveCategoryId != null &&
                    categories.isNotEmpty(),
                onClick = { effectiveCategoryId?.let { onConfirm(name, it) } },
            )
        },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 左侧学科名：无背景纯文本，与输入框内的文字同高对齐，提示只需填写名称。
            Text(
                text = categoryName ?: "学科",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            CompactSourceNameField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.weight(1f),
            )
        }
        // 实时展示最终效果：学科 + 来源名称（新增与编辑使用同一位置）；名称为空时不显示。
        if (name.isNotBlank()) {
            Text(
                text = "显示效果：" + formatSourceDisplayName(
                    subjectName = categoryName,
                    sourceName = name,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!lockCategory) {
            Text("学科（必选）", style = MaterialTheme.typography.titleSmall)
            if (categories.isEmpty()) {
                Text(
                    "暂无学科。请先到首页「添加分类」创建学科，再新增来源。",
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                FlowRow(
                    // 与新增知识点弹窗一致：分类候选卡片间距收紧。
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    categories.forEach { category ->
                        FilterChip(
                            selected = category.id == selectedCategoryId,
                            onClick = { selectedCategoryId = category.id },
                            label = { Text(category.name) },
                        )
                    }
                }
            }
        }
        errorMessage?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
        }
    }
}

/**
 * 紧凑的来源名称输入框：48dp 高、圆角描边，文字垂直居中。
 *
 * Material3 的 `OutlinedTextField` 最小高度为 56dp，强制压到 48dp 会裁切输入文字；
 * 这里用 [BasicTextField] 自绘边框，既保持紧凑高度又能完整显示文字与占位符。
 */
@Composable
private fun CompactSourceNameField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        cursorBrush = SolidColor(colors.primary),
        interactionSource = interactionSource,
        modifier = modifier
            .height(48.dp)
            .border(
                width = 1.dp,
                color = if (focused) colors.primary else colors.outlineVariant,
                shape = RoundedCornerShape(12.dp),
            )
            .padding(horizontal = 14.dp),
        decorationBox = { innerTextField ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = "来源名称",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                    )
                }
                innerTextField()
            }
        },
    )
}

private sealed interface SourceDialog {
    data object Add : SourceDialog
    data class Edit(val tag: SourceTagItem) : SourceDialog
    data class Delete(val tag: SourceTagItem) : SourceDialog
}
