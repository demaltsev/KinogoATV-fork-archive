package com.kinogo.atv.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kinogo.atv.R
import com.kinogo.atv.ui.model.TvDestination
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun KinogoNavigationRail(
    selected: TvDestination,
    onSelected: (TvDestination) -> Unit,
    modifier: Modifier = Modifier,
    onAboutRequested: () -> Unit = {},
    requestInitialFocus: Boolean = false,
) {
    val destinations = TvDestination.entries
    val itemFocusRequesters = remember(destinations.size) {
        List(destinations.size) { FocusRequester() }
    }
    val selectedFocusRequester = itemFocusRequesters[preferredRailFocusIndex(selected, destinations)]

    LaunchedEffect(requestInitialFocus) {
        if (requestInitialFocus) {
            repeat(5) {
                withFrameNanos { }
                if (runCatching { selectedFocusRequester.requestFocus() }.getOrDefault(false)) {
                    return@LaunchedEffect
                }
            }
        }
    }

    Surface(
        modifier = modifier.width(RailExpandedWidth).fillMaxHeight(),
        shape = RoundedCornerShape(0.dp),
        color = Color.Black,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .focusProperties {
                    onEnter = {
                        selectedFocusRequester.requestFocus()
                        cancelFocusChange()
                    }
                }
                .focusGroup()
                .padding(horizontal = 7.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RailBrand(onClick = onAboutRequested)
            Spacer(Modifier.size(2.dp))
            destinations.forEachIndexed { index, destination ->
                NavigationRailItem(
                    destination = destination,
                    selected = selected == destination,
                    focusRequester = itemFocusRequesters[index],
                    onClick = { onSelected(destination) },
                )
            }
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun RailBrand(onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(50.dp)
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = RAIL_ABOUT_CONTENT_DESCRIPTION },
        shape = RoundedCornerShape(12.dp),
        color = if (focused) Color(0xFF242424) else Color.Transparent,
        border = if (focused) BorderStroke(2.dp, Color.White) else null,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.ic_cinema_mark),
                contentDescription = null,
                modifier = Modifier.size(34.dp),
            )
        }
    }
}

internal const val RAIL_ABOUT_CONTENT_DESCRIPTION = "О программе"

@Composable
private fun NavigationRailItem(
    destination: TvDestination,
    selected: Boolean,
    focusRequester: FocusRequester,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val iconColor = if (selected) MaterialTheme.colorScheme.primary else Color(0xFFD8D8D8)
    Surface(
        onClick = onClick,
        modifier = Modifier
            .focusRequester(focusRequester)
            .size(50.dp)
            .onFocusChanged { focused = it.isFocused }
            .semantics {
                contentDescription = destination.title
                this.selected = selected
            },
        shape = RoundedCornerShape(12.dp),
        color = when {
            focused -> Color(0xFF242424)
            selected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
            else -> Color.Transparent
        },
        border = if (focused) BorderStroke(2.dp, Color.White) else null,
    ) {
        Box(contentAlignment = Alignment.Center) {
            NavigationIcon(destination, iconColor)
        }
    }
}

internal fun preferredRailFocusIndex(
    selected: TvDestination,
    destinations: List<TvDestination> = TvDestination.entries,
): Int = destinations.indexOf(selected).takeIf { it >= 0 } ?: 0

@Composable
private fun NavigationIcon(destination: TvDestination, color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val lineWidth = 2.dp.toPx()
        val stroke = Stroke(width = lineWidth, cap = StrokeCap.Round)
        when (destination) {
            TvDestination.Search -> {
                drawCircle(color, size.minDimension * 0.27f, Offset(size.width * 0.43f, size.height * 0.43f), style = stroke)
                drawLine(color, Offset(size.width * 0.62f, size.height * 0.62f), Offset(size.width * 0.84f, size.height * 0.84f), lineWidth, StrokeCap.Round)
            }
            TvDestination.Home -> drawPath(
                Path().apply {
                    moveTo(size.width * 0.16f, size.height * 0.48f)
                    lineTo(size.width * 0.5f, size.height * 0.18f)
                    lineTo(size.width * 0.84f, size.height * 0.48f)
                    moveTo(size.width * 0.23f, size.height * 0.43f)
                    lineTo(size.width * 0.23f, size.height * 0.82f)
                    lineTo(size.width * 0.77f, size.height * 0.82f)
                    lineTo(size.width * 0.77f, size.height * 0.43f)
                },
                color,
                style = stroke,
            )
            TvDestination.Catalog -> repeat(2) { row ->
                repeat(2) { column ->
                    drawRoundRect(
                        color,
                        Offset(size.width * (0.16f + column * 0.4f), size.height * (0.16f + row * 0.4f)),
                        Size(size.width * 0.27f, size.height * 0.27f),
                        CornerRadius(2.dp.toPx()),
                        style = stroke,
                    )
                }
            }
            TvDestination.Favorites -> drawPath(
                Path().apply {
                    moveTo(size.width * 0.25f, size.height * 0.15f)
                    lineTo(size.width * 0.75f, size.height * 0.15f)
                    lineTo(size.width * 0.75f, size.height * 0.85f)
                    lineTo(size.width * 0.5f, size.height * 0.68f)
                    lineTo(size.width * 0.25f, size.height * 0.85f)
                    close()
                },
                color,
                style = stroke,
            )
            TvDestination.History -> {
                drawArc(color, 35f, 290f, false, style = stroke)
                drawLine(color, center, Offset(center.x, size.height * 0.31f), lineWidth, StrokeCap.Round)
                drawLine(color, center, Offset(size.width * 0.68f, center.y), lineWidth, StrokeCap.Round)
                drawLine(color, Offset(size.width * 0.2f, size.height * 0.35f), Offset(size.width * 0.13f, size.height * 0.58f), lineWidth, StrokeCap.Round)
                drawLine(color, Offset(size.width * 0.2f, size.height * 0.35f), Offset(size.width * 0.42f, size.height * 0.38f), lineWidth, StrokeCap.Round)
            }
            TvDestination.Settings -> {
                drawCircle(color, size.minDimension * 0.17f, style = stroke)
                repeat(8) { index ->
                    val angle = Math.toRadians(index * 45.0)
                    drawLine(
                        color,
                        Offset(center.x + cos(angle).toFloat() * size.width * 0.29f, center.y + sin(angle).toFloat() * size.height * 0.29f),
                        Offset(center.x + cos(angle).toFloat() * size.width * 0.4f, center.y + sin(angle).toFloat() * size.height * 0.4f),
                        lineWidth,
                        StrokeCap.Round,
                    )
                }
            }
        }
    }
}
