package id.projectLatihan.skdmaster.ui.practice

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.PackSummary
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.repo.PackAttemptStats
import id.projectLatihan.skdmaster.domain.selector.QuestionSourceFilter

@Composable
internal fun PracticeTopicWizardContent(
    state: PracticeHubUiState,
    onSelectCategory: (TestCategory?) -> Unit,
    onToggleSubCategory: (SubCategory) -> Unit,
    onSelectCount: (Int) -> Unit,
    onToggleDifficulty: (Int) -> Unit,
    onSelectSource: (QuestionSourceFilter) -> Unit,
    onSelectTimer: (Int?) -> Unit,
    onStartPractice: () -> Unit,
) {
    val subCategoriesForSelection = state.selectedCategory?.let { SubCategory.byCategory(it) }.orEmpty()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_latihan),
                        contentDescription = null,
                        modifier = Modifier.size(84.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.practice_header),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.practice_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.practice_wizard_category),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(
                            selected = state.selectedCategory == null,
                            onClick = { onSelectCategory(null) },
                            label = { Text(stringResource(R.string.cat_all_label)) },
                        )
                        TestCategory.entries.forEach { cat ->
                            val cnt = state.countsByCategory[cat] ?: 0
                            FilterChip(
                                selected = state.selectedCategory == cat,
                                onClick = { onSelectCategory(cat) },
                                label = { Text("${cat.name} ($cnt)") },
                            )
                        }
                    }

                    if (subCategoriesForSelection.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.practice_wizard_subcategory),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            subCategoriesForSelection.forEach { sub ->
                                FilterChip(
                                    selected = sub in state.selectedSubCategories,
                                    onClick = { onToggleSubCategory(sub) },
                                    label = { Text(sub.displayTitle) },
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = stringResource(R.string.practice_wizard_count),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(5, 10, 15, 20, 30).forEach { count ->
                            FilterChip(
                                selected = state.questionCount == count,
                                onClick = { onSelectCount(count) },
                                label = { Text("$count") },
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.practice_wizard_difficulty),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            1 to R.string.diff_easy,
                            2 to R.string.diff_medium,
                            3 to R.string.diff_hard,
                        ).forEach { (level, labelRes) ->
                            FilterChip(
                                selected = level in state.selectedDifficulties,
                                onClick = { onToggleDifficulty(level) },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.practice_wizard_source),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            QuestionSourceFilter.ALL to R.string.source_all,
                            QuestionSourceFilter.UNSEEN to R.string.source_unseen,
                            QuestionSourceFilter.WRONG_BEFORE to R.string.source_wrong,
                            QuestionSourceFilter.BOOKMARKED to R.string.source_bookmarked,
                        ).forEach { (src, labelRes) ->
                            FilterChip(
                                selected = state.sourceFilter == src,
                                onClick = { onSelectSource(src) },
                                label = { Text(stringResource(labelRes)) },
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.practice_wizard_timer),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf<Int?>(null, 10, 15, 20, 30).forEach { mins ->
                            FilterChip(
                                selected = state.timerMinutes == mins,
                                onClick = { onSelectTimer(mins) },
                                label = {
                                    Text(
                                        if (mins == null) {
                                            stringResource(R.string.timer_none)
                                        } else {
                                            stringResource(R.string.timer_minutes_fmt, mins)
                                        },
                                    )
                                },
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.practice_matching_count_fmt, state.matchingCount),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    if (state.matchingCount in 1 until state.questionCount) {
                        Text(
                            text = stringResource(
                                R.string.practice_shortage_note_fmt,
                                state.matchingCount,
                                state.questionCount,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    Button(
                        onClick = onStartPractice,
                        enabled = state.matchingCount > 0 && !state.isStartingSession,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        val actual = state.questionCount.coerceAtMost(state.matchingCount)
                        Text(
                            text = if (actual > 0) {
                                stringResource(R.string.practice_start_dynamic_fmt, actual)
                            } else {
                                stringResource(R.string.practice_no_match)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun PracticePacksContent(
    packs: List<PackSummary>,
    packStats: Map<String, PackAttemptStats>,
    isStarting: Boolean,
    onStartPack: (PackSummary) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_paket_soal),
                        contentDescription = null,
                        modifier = Modifier.size(84.dp),
                    )
                    Text(
                        text = stringResource(R.string.practice_packs_intro),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
        items(packs, key = { it.packId }) { pack ->
            val stat = packStats[pack.packId]
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(text = pack.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = stringResource(R.string.practice_pack_info_fmt, pack.questionCount, pack.version),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (stat != null) {
                            stringResource(
                                R.string.practice_pack_done_fmt,
                                stat.attemptCount,
                                stat.bestScore,
                            )
                        } else {
                            stringResource(R.string.practice_pack_not_done)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Button(
                        onClick = { onStartPack(pack) },
                        enabled = pack.questionCount > 0 && !isStarting,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (stat != null) {
                                stringResource(R.string.practice_pack_repeat_button)
                            } else {
                                stringResource(R.string.practice_pack_start_button)
                            },
                        )
                    }
                }
            }
        }
    }
}
