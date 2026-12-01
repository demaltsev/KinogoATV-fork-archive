package com.kinogo.atv.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kinogo.atv.domain.CatalogBrowseFilters
import com.kinogo.atv.domain.CatalogControls
import com.kinogo.atv.ui.components.CatalogFilterBar
import com.kinogo.atv.ui.components.TvActionButton
import com.kinogo.atv.ui.components.TvPosterRow
import com.kinogo.atv.ui.model.PosterUiModel

private const val HOME_TOP_SECTION = "top"
private const val HOME_NEW_SECTION = "new"

internal fun homeFocusKey(section: String, itemId: String): String = "$section:$itemId"

internal fun homeFocusedItemId(key: String?, section: String): String? =
    key?.takeIf { it.startsWith("$section:") }?.substringAfter(':')

@Composable
fun HomeScreen(
    items: List<PosterUiModel>,
    newItems: List<PosterUiModel>,
    controls: CatalogControls,
    filters: CatalogBrowseFilters,
    hasMore: Boolean,
    newHasMore: Boolean,
    onLoadMore: () -> Unit,
    onNewLoadMore: () -> Unit,
    onFiltersChanged: (CatalogBrowseFilters) -> Unit,
    onOpenDetails: (String) -> Unit,
    modifier: Modifier = Modifier,
    isLoading: Boolean = false,
    newIsLoading: Boolean = false,
    errorMessage: String? = null,
    newErrorMessage: String? = null,
    onRetry: () -> Unit = {},
    onNewRetry: () -> Unit = {},
    requestInitialFocus: Boolean = true,
    lastFocusedItemId: String? = null,
    onFocusedItemChanged: (String) -> Unit = {},
) {
    val firstFocus = remember { FocusRequester() }
    val topFocusedItemId = homeFocusedItemId(lastFocusedItemId, HOME_TOP_SECTION)
    val newFocusedItemId = homeFocusedItemId(lastFocusedItemId, HOME_NEW_SECTION)
    val hasRestorableItem = topFocusedItemId in items.map(PosterUiModel::id) ||
        newFocusedItemId in newItems.map(PosterUiModel::id)
    var restorePreferredFocus by remember {
        mutableStateOf(requestInitialFocus && lastFocusedItemId != null)
    }
    LaunchedEffect(requestInitialFocus, lastFocusedItemId, hasRestorableItem, items, newItems) {
        if (requestInitialFocus && !hasRestorableItem && (items.isNotEmpty() || newItems.isNotEmpty())) {
            firstFocus.requestFocus()
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        CatalogFilterBar(
            controls = controls,
            filters = filters,
            onFiltersChanged = onFiltersChanged,
            modifier = Modifier.fillMaxWidth(),
        )
        HomeSection(
            title = "Топ за 3 дня",
            items = items,
            hasMore = hasMore,
            isLoading = isLoading,
            errorMessage = errorMessage,
            onRetry = onRetry,
            onLoadMore = onLoadMore,
            onOpenDetails = onOpenDetails,
            firstFocus = firstFocus,
            preferredFocusItemId = topFocusedItemId,
            requestPreferredFocus = restorePreferredFocus && topFocusedItemId in items.map { it.id },
            onFocusedItemChanged = {
                restorePreferredFocus = false
                onFocusedItemChanged(homeFocusKey(HOME_TOP_SECTION, it))
            },
            modifier = Modifier.weight(1f),
        )
        HomeSection(
            title = "Новинки",
            items = newItems,
            hasMore = newHasMore,
            isLoading = newIsLoading,
            errorMessage = newErrorMessage,
            onRetry = onNewRetry,
            onLoadMore = onNewLoadMore,
            onOpenDetails = onOpenDetails,
            firstFocus = firstFocus.takeIf { items.isEmpty() },
            preferredFocusItemId = newFocusedItemId,
            requestPreferredFocus = restorePreferredFocus && newFocusedItemId in newItems.map { it.id },
            onFocusedItemChanged = {
                restorePreferredFocus = false
                onFocusedItemChanged(homeFocusKey(HOME_NEW_SECTION, it))
            },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HomeSection(
    title: String,
    items: List<PosterUiModel>,
    hasMore: Boolean,
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenDetails: (String) -> Unit,
    modifier: Modifier = Modifier,
    firstFocus: FocusRequester? = null,
    preferredFocusItemId: String? = null,
    requestPreferredFocus: Boolean = false,
    onFocusedItemChanged: (String) -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
            )
            if (errorMessage != null) {
                TvActionButton(
                    text = "Повторить",
                    onClick = onRetry,
                    modifier = if (items.isEmpty() && firstFocus != null) {
                        Modifier.focusRequester(firstFocus)
                    } else Modifier,
                )
            } else if (isLoading) {
                Text("Загрузка…", color = Color(0xFF8C8C8C), fontSize = 12.sp)
            }
        }
        when {
            items.isNotEmpty() -> TvPosterRow(
                items = items,
                onOpenDetails = onOpenDetails,
                hasMore = hasMore,
                onNearEnd = onLoadMore,
                firstFocus = firstFocus,
                preferredFocusItemId = preferredFocusItemId,
                requestPreferredFocus = requestPreferredFocus,
                onFocusedItemChanged = onFocusedItemChanged,
                modifier = Modifier.fillMaxSize(),
            )
            errorMessage != null -> Text(errorMessage, color = Color(0xFFFFB4AB), fontSize = 13.sp)
            isLoading -> Text("Материалы загружаются", color = Color(0xFF8C8C8C), fontSize = 13.sp)
            else -> Text("Материалы не найдены", color = Color(0xFF8C8C8C), fontSize = 13.sp)
        }
    }
}
