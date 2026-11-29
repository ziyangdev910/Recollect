package com.recollect.feature.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.recollect.common.UiState
import com.recollect.data.room.repository.KnowledgeCategoryItem
import com.recollect.data.room.repository.KnowledgePointTag
import kotlinx.coroutines.launch

/**
 * 知识点标签库：名称列表、新增、编辑、删除。
 *
 * 每个知识点就是一个标签，必须归属一个学科；打开时由 [categoryId] 固定学科范围
 *（2026-11-29 用户要求删除顶部学科筛选，管理页只显示当前学科的标签）。
 * 删除前确认，仍被未归档题目引用的标签不可删除（D-12）。
 * 页面只与 [KnowledgePointLibraryViewModel] 交互，不直接访问 Room/Context（R-03）。
 */
@Composable
fun KnowledgePointLibraryScreen(
    viewModel: KnowledgePointLibraryViewModel,
    modifier: Modifier = Modifier,
    /** 只显示该学科的知识点；null 表示显示全部（独立页面无学科上下文时）。 */
    categoryId: String? = null,
) {
    val scope = rememberCoroutineScope()
    LaunchedEffect(viewModel) { viewModel.refresh() }

    var dialog by remember { mutableStateOf<LibraryDialog?>(null) }

    val tags = (viewModel.state as? UiState.Content)?.data?.tags.orEmpty()
    val categories = (viewModel.state as? UiState.Content)?.data?.categories.orEmpty()
    val categoryName = categories.firstOrNull { it.id == categoryId }?.name

    val filtered = remember(tags, categoryId) {
        tags.filter { tag ->
            categoryId == null || tag.categoryId == categoryId
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            // 2026-11-23 用户要求：缩小列表内容与顶部导航栏之间的间距。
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
                text = "共 ${filtered.size} 个知识点",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = {
                    viewModel.clearActionError()
                    dialog = LibraryDialog.Add
                },
            ) {
                Text("新增知识点")
            }
        }

        viewModel.actionError?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error)
        }

        when (val state = viewModel.state) {
            UiState.Loading -> CircularProgressIndicator()
            UiState.Empty -> Text("标签库为空。点击「新增知识点」创建第一个知识点标签。")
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
                            "标签库为空。点击「新增知识点」创建第一个知识点标签。"
                        } else {
                            "当前学科下暂无知识点。"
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
                            TagRow(
                                tag = tag,
                                categoryName = categories.firstOrNull { it.id == tag.categoryId }?.name
                                    ?: "未分类",
                                onEdit = {
                                    viewModel.clearActionError()
                                    dialog = LibraryDialog.Edit(tag)
                                },
                                onDelete = {
                                    viewModel.clearActionError()
                                    dialog = LibraryDialog.Delete(tag)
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
        LibraryDialog.Add -> KnowledgePointDialog(
            title = if (categoryName != null) "新增${categoryName}知识点" else "新增知识点",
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
        is LibraryDialog.Edit -> {
            // 编辑弹窗同样带上学科，例如「编辑数学知识点」。
            val editSubjectName = categoryName
                ?: categories.firstOrNull { it.id == current.tag.categoryId }?.name
            KnowledgePointDialog(
                title = if (editSubjectName != null) {
                    "编辑${editSubjectName}知识点"
                } else {
                    "编辑知识点"
                },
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
        }
        is LibraryDialog.Delete -> RecollectDialog(
            title = "删除知识点 「${current.tag.name}」",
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
            Text(
                "确定删除知识点「${current.tag.name}」吗？",
            )
            viewModel.actionError?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }
        }
    }

}

/**
 * 知识点标签库的全屏窗口：从录入页打开，关闭后录入页仍保留未保存的表单内容。
 *
 * 交互与「来源标签」窗口一致：左侧语义图标（关闭）+ 标题的 TopAppBar。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KnowledgePointManagerDialog(
    viewModel: KnowledgePointLibraryViewModel,
    onDismiss: () -> Unit,
    /** 只显示该学科的知识点；由录入抽屉传入当前错题本的学科。 */
    categoryId: String? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(modifier = Modifier.fillMaxSize()) {
                TopAppBar(
                    title = { Text("知识点") },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = "关闭",
                            )
                        }
                    },
                )
                KnowledgePointLibraryScreen(
                    viewModel = viewModel,
                    modifier = Modifier.weight(1f),
                    categoryId = categoryId,
                )
            }
        }
    }
}

@Composable
private fun TagRow(
    tag: KnowledgePointTag,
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
                Text(tag.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = buildString {
                        // append(categoryName)
                        // append(" · ")
                        append(
                            if (tag.linkedQuestionCount > 0) {
                                "关联 ${tag.linkedQuestionCount} 道题，不能删除"
                            } else {
                                "未被题目引用"
                            },
                        )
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
 * 新增/编辑知识点对话框：名称 + 学科。
 *
 * 从固定学科的「管理知识点...」进入时，[lockCategory] 为 true，学科不可切换，
 * 只显示当前学科；独立页面（无固定学科）仍可选择学科。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KnowledgePointDialog(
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
    RecollectDialog(
        title = title,
        onDismissRequest = onDismiss,
        scrollable = true,
        actions = {
            RecollectDialogAction(text = "取消", onClick = onDismiss)
            RecollectDialogAction(
                text = confirmLabel,
                enabled = name.isNotBlank() && effectiveCategoryId != null && categories.isNotEmpty(),
                onClick = { effectiveCategoryId?.let { onConfirm(name, it) } },
            )
        },
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("知识点名称") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        if (!lockCategory) {
            Text("分类（必选）", style = MaterialTheme.typography.titleSmall)
            if (categories.isEmpty()) {
                Text(
                    "暂无分类。请先到首页「添加分类」创建分类，再新增知识点。",
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                FlowRow(
                    // 2026-11-28 用户要求：缩小分类列表的卡片间距。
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

/** 管理页条目计数前的学科胶囊标签。 */
@Composable
internal fun SubjectCapsule(name: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            maxLines = 1,
        )
    }
}

private sealed interface LibraryDialog {
    data object Add : LibraryDialog
    data class Edit(val tag: KnowledgePointTag) : LibraryDialog
    data class Delete(val tag: KnowledgePointTag) : LibraryDialog
}
