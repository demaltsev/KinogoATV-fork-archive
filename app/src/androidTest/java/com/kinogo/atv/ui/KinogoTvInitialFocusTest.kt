package com.kinogo.atv.ui

import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.input.key.Key
import org.junit.Rule
import org.junit.Test

class KinogoTvInitialFocusTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun coldShellStartsOnSelectedNavigationItem() {
        composeRule.setContent {
            KinogoTvApp()
        }

        composeRule.onNodeWithContentDescription("Главная").assertIsFocused()
    }

    @Test
    fun railBrandIsNotPartOfTheDpadFocusGraph() {
        composeRule.setContent {
            KinogoTvApp()
        }

        composeRule.onNodeWithContentDescription("Главная")
            .performKeyInput { pressKey(Key.DirectionUp) }
        val search = composeRule.onNodeWithContentDescription("Поиск").assertIsFocused()
        search.performKeyInput { pressKey(Key.DirectionUp) }
        search.assertIsFocused()
    }
}
