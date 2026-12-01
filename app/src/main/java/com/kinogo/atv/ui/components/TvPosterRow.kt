package com.kinogo.atv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import com.kinogo.atv.ui.model.PosterUiModel

internal fun posterRowTargetIndex(index: Int, itemCount: Int, key: Key): Int? = when (key) {
    Key.DirectionLeft -> (index - 1).takeIf { it >= 0 }
    Key.DirectionRight -> (index + 1).takeIf { it < itemCount }
    else -> null
}

@Composable
fun TvPosterRow(
    items: List<PosterUiModel>,
    onOpenDetails: (String) -> Unit,
    hasMore: Boolean,
    onNearEnd: () -> Unit,
    modifier: Modifier = Modifier,
    firstFocus: FocusRequester? = null,
    preferredFocusItemId: String? = null,
    requestPreferredFocus: Boolean = false,
    onFocusedItemChanged: (String) -> Unit = {},
) {
    val listState = rememberLazyListState()
    val requesters = remember { mutableMapOf<String, FocusRequester>() }
    val itemIds = remember(items) { items.map(PosterUiModel::id) }

    LaunchedEffect(requestPreferredFocus, preferredFocusItemId, itemIds) {
        val index = itemIds.indexOf(preferredFocusItemId).takeIf { it >= 0 } ?: return@LaunchedEffect
        listState.scrollToItem(index)
        withFrameNanos { }
        requesters[requireNotNull(preferredFocusItemId)]?.requestFocus()
    }

    LazyRow(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 3.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
            val itemRequester = remember(item.id) { FocusRequester() }
            val requester = if (index == 0) firstFocus ?: itemRequester else itemRequester
            DisposableEffect(item.id, requester) {
                requesters[item.id] = requester
                onDispose { requesters.remove(item.id, requester) }
            }
            PosterCard(
                item = item,
                onClick = { onOpenDetails(item.id) },
                focusRequester = requester,
                onFocused = {
                    onFocusedItemChanged(item.id)
                    if (hasMore && index >= items.lastIndex - 3) onNearEnd()
                },
                modifier = Modifier
                    .width(142.dp)
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        val target = posterRowTargetIndex(index, items.size, event.key)
                            ?: return@onPreviewKeyEvent event.key == Key.DirectionRight
                        requesters[items[target].id]?.requestFocus() == true
                    },
            )
        }
    }
}
