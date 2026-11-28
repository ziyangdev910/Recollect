package com.recollect.feature.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.recollect.data.room.repository.KnowledgeCategoryItem

/**
 * 知识点 / 题目来源页面的学科筛选（2026-11-23 / 2026-11-28 用户要求）。
 *
 * 横向卡片，只列出各学科（2026-11-28 用户要求删除「全部」选项）；
 * 未选中任何学科时显示全部条目，再次点击已选学科即清除筛选。
 * 录入抽屉已改为「科目」选择行，不再使用该筛选行。
 */
@Composable
fun KnowledgeCategoryFilterRow(
    categories: List<KnowledgeCategoryItem>,
    selectedCategoryId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    // 打开时默认选中靠后的分类时，调用方可传入状态把该分类滚到可见位置。
    state: LazyListState = rememberLazyListState(),
) {
    if (categories.isEmpty()) return
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        state = state,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(categories, key = { it.id }) { category ->
            val selected = selectedCategoryId == category.id
            FilterChip(
                selected = selected,
                onClick = { onSelect(if (selected) null else category.id) },
                label = { Text(category.name) },
            )
        }
    }
}
