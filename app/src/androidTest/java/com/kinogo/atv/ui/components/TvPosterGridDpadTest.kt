package com.kinogo.atv.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.semantics.SemanticsActions
import com.kinogo.atv.ui.model.PosterUiModel
import org.junit.Rule
import org.junit.Test

class TvPosterGridDpadTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun visibleNeighbourReceivesFocusInsteadOfOnlyScrollingTheGrid() {
        val posters = (0 until 12).map { index ->
            PosterUiModel(
                id = index.toString(),
                title = "Фильм $index",
                subtitle = "Описание $index",
                accentArgb = 0xFF202020,
            )
        }
        composeRule.setContent {
            MaterialTheme {
                TvPosterGrid(
                    items = posters,
                    onOpenDetails = {},
                    emptyTitle = "",
                    emptyDescription = "",
                    hasMore = false,
                    onNearEnd = {},
                )
            }
        }

        val first = composeRule.onNodeWithContentDescription("Фильм 0, Описание 0")
        first.performSemanticsAction(SemanticsActions.RequestFocus)
        first.performKeyInput { pressKey(Key.DirectionRight) }
        composeRule.onNodeWithContentDescription("Фильм 1, Описание 1").assertIsFocused()
    }
}
