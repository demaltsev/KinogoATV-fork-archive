package com.kinogo.atv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kinogo.atv.domain.PlaybackMediaPlan
import com.kinogo.atv.ui.KinogoTvTheme
import com.kinogo.atv.ui.components.TvActionButton
import com.kinogo.atv.ui.components.TvChoiceChip
import com.kinogo.atv.ui.model.PlaybackSelectionUiModel

/**
 * Full-screen D-pad native pre-play selector. Short-lived media addresses never enter its state.
 */
@Composable
fun PlaybackSourceSelectionScreen(
    title: String,
    requestedSelection: PlaybackSelectionUiModel,
    mediaPlan: PlaybackMediaPlan,
    resumePositionMs: Long,
    onNativeSelected: (sourceId: String, selection: PlaybackSelectionUiModel) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    highContrast: Boolean = false,
) {
    BackHandler(onBack = onBack)

    var nativeState by remember(mediaPlan, requestedSelection) {
        mutableStateOf(
            PlaybackSourceSelectionModel.initial(
                plan = mediaPlan,
                requested = requestedSelection,
            ),
        )
    }
    val primaryFocus = remember(mediaPlan) { FocusRequester() }
    val effectiveSelection = nativeState.toPlaybackSelection(requestedSelection)
    val mayContinue = shouldContinueFromPlaybackSelector(
        requestedSelection = requestedSelection,
        effectiveSelection = effectiveSelection,
        resumePositionMs = resumePositionMs,
    )
    val launchSelection = effectiveSelection.copy(resume = mayContinue)

    LaunchedEffect(mediaPlan) {
        runCatching { primaryFocus.requestFocus() }
    }

    KinogoTvTheme(highContrast = highContrast) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color.Black),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SelectorHeader(
                    title = title,
                    selection = effectiveSelection,
                    onBack = onBack,
                )

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val plan = mediaPlan
                    val state = nativeState
                    item(key = "native-heading") {
                        SelectorSectionHeading(
                            title = "Нативный плеер",
                            description = "Озвучка, сезон, серия и качество",
                        )
                    }
                    item(key = "voiceover") {
                        SelectorVoiceoverGrid(
                            options = PlaybackSourceSelectionModel
                                .voiceoverOptions(plan, state)
                                .map { it to it },
                            selectedId = state.voiceover,
                            onSelected = { value ->
                                nativeState = PlaybackSourceSelectionModel.selectVoiceover(
                                    plan = plan,
                                    state = state,
                                    voiceover = value,
                                )
                            },
                        )
                    }
                    val seasons = PlaybackSourceSelectionModel.seasonOptions(plan, state)
                    if (seasons.isNotEmpty()) {
                        item(key = "season") {
                            SelectorOptionsRow(
                                title = "Сезон",
                                options = seasons.map { it.toString() to it.toString() },
                                selectedId = state.season?.toString().orEmpty(),
                                onSelected = { value ->
                                    nativeState = PlaybackSourceSelectionModel.selectSeason(
                                        plan = plan,
                                        state = state,
                                        season = value.toInt(),
                                    )
                                },
                            )
                        }
                    }
                    val episodes = PlaybackSourceSelectionModel.episodeOptions(plan, state)
                    if (episodes.isNotEmpty()) {
                        item(key = "episode") {
                            SelectorOptionsRow(
                                title = "Серия",
                                options = episodes.map { it.toString() to "Серия $it" },
                                selectedId = state.episode?.toString().orEmpty(),
                                onSelected = { value ->
                                    nativeState = PlaybackSourceSelectionModel.selectEpisode(
                                        plan = plan,
                                        state = state,
                                        episode = value.toInt(),
                                    )
                                },
                            )
                        }
                    }
                    item(key = "quality") {
                        SelectorOptionsRow(
                            title = "Качество",
                            options = PlaybackSourceSelectionModel
                                .qualityOptions(plan, state)
                                .map { it to it },
                            selectedId = state.quality,
                            onSelected = { value ->
                                nativeState = PlaybackSourceSelectionModel.selectQuality(
                                    plan = plan,
                                    state = state,
                                    quality = value,
                                )
                            },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Выбор можно изменить во время просмотра",
                        color = Color(0xFFB7C8CF),
                        fontSize = 12.sp,
                    )
                    TvActionButton(
                        text = if (mayContinue) {
                            "Продолжить · ${formatPlaybackPosition(resumePositionMs)}"
                        } else {
                            "Смотреть"
                        },
                        onClick = {
                            onNativeSelected(
                                nativeState.sourceId,
                                launchSelection,
                            )
                        },
                        modifier = Modifier.focusRequester(primaryFocus),
                        primary = true,
                        leadingMark = "▶",
                    )
                }
            }
        }
    }
}

internal fun shouldContinueFromPlaybackSelector(
    requestedSelection: PlaybackSelectionUiModel,
    effectiveSelection: PlaybackSelectionUiModel,
    resumePositionMs: Long,
): Boolean = requestedSelection.resume &&
    resumePositionMs > 0L &&
    effectiveSelection.isSamePlaybackUnitAs(requestedSelection)

@Composable
private fun SelectorHeader(
    title: String,
    selection: PlaybackSelectionUiModel,
    onBack: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvActionButton(
            text = "Назад",
            onClick = onBack,
            leadingMark = "‹",
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val unit = if (selection.season != null && selection.episode != null) {
                "Сезон ${selection.season} · Серия ${selection.episode}"
            } else {
                "Фильм"
            }
            Text(
                text = "$unit · ${selection.voiceover} · ${selection.quality}",
                color = Color(0xFF9FB1C8),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SelectorSectionHeading(
    title: String,
    description: String,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xD9000000),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = description,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun SelectorVoiceoverGrid(
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelected: (String) -> Unit,
) {
    val visibleRows = ((options.size + 2) / 3).coerceIn(1, 3)
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = "Озвучка",
            color = Color(0xFFD8E2EF),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxWidth()
                .height((visibleRows * 49 + 4).dp),
            contentPadding = PaddingValues(2.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            gridItems(items = options, key = { it.first }) { (id, label) ->
                TvChoiceChip(
                    text = label,
                    selected = id == selectedId,
                    onClick = { onSelected(id) },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                )
            }
        }
    }
}

@Composable
private fun SelectorOptionsRow(
    title: String,
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelected: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            color = Color(0xFFD8E2EF),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            items(items = options, key = { it.first }) { (id, label) ->
                TvChoiceChip(
                    text = label,
                    selected = id == selectedId,
                    onClick = { onSelected(id) },
                )
            }
        }
    }
}

internal fun formatPlaybackPosition(positionMs: Long): String {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1_000L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}
