package id.projectLatihan.skdmaster.ui.learn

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.LessonStatus
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LearnScreen(
    onOpenLesson: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LearnViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(title = { Text(text = stringResource(R.string.nav_learn)) })

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.learn_header),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.learn_progress_fmt,
                                        state.completedCount,
                                        state.totalCount,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            Image(
                                painter = painterResource(R.drawable.img_belajar),
                                contentDescription = null,
                                modifier = Modifier.size(84.dp),
                            )
                        }
                        val ratio = if (state.totalCount > 0) {
                            state.completedCount.toFloat() / state.totalCount.toFloat()
                        } else {
                            0f
                        }
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    singleLine = true,
                    label = { Text(stringResource(R.string.learn_search_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = state.selectedCategory == null && !state.onlyBookmarked,
                        onClick = { viewModel.selectCategory(null) },
                        label = { Text(stringResource(R.string.result_filter_all)) },
                    )
                    TestCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = state.selectedCategory == cat,
                            onClick = { viewModel.selectCategory(cat) },
                            label = { Text(cat.name) },
                        )
                    }
                    FilterChip(
                        selected = state.onlyBookmarked,
                        onClick = viewModel::toggleBookmarkedFilter,
                        label = { Text(stringResource(R.string.learn_filter_bookmarked)) },
                    )
                }
            }

            if (state.isLoading) {
                item { LinearProgressIndicator(modifier = Modifier.fillMaxWidth()) }
            } else if (state.filteredLessons.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_kosong),
                            contentDescription = null,
                            modifier = Modifier.size(120.dp),
                        )
                        Text(
                            text = stringResource(R.string.learn_empty_filtered),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                items(state.filteredLessons, key = { it.lesson.lessonId }) { item ->
                    val lesson = item.lesson
                    val categoryDrawable = when (lesson.category) {
                        TestCategory.TWK -> R.drawable.img_twk
                        TestCategory.TIU -> R.drawable.img_tiu
                        TestCategory.TKP -> R.drawable.img_tkp
                    }
                    Card(
                        onClick = { onOpenLesson(lesson.lessonId) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Image(
                                painter = painterResource(categoryDrawable),
                                contentDescription = null,
                                modifier = Modifier.size(56.dp),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "${lesson.category.name} • ${lesson.subCategory.displayTitle}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (item.isBookmarked) {
                                            Icon(
                                                imageVector = Icons.Filled.Bookmark,
                                                contentDescription = stringResource(R.string.cd_bookmarked),
                                                tint = MaterialTheme.colorScheme.tertiary,
                                            )
                                        }
                                        if (item.status == LessonStatus.COMPLETED) {
                                            Icon(
                                                imageVector = Icons.Outlined.CheckCircle,
                                                contentDescription = stringResource(R.string.learn_status_completed),
                                                tint = semantic.success,
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = lesson.title,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = lesson.summary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val statusRes = when (item.status) {
                                    LessonStatus.COMPLETED -> R.string.learn_status_completed
                                    LessonStatus.IN_PROGRESS -> R.string.learn_status_in_progress
                                    LessonStatus.NOT_STARTED -> R.string.learn_status_not_started
                                }
                                Text(
                                    text = stringResource(statusRes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (item.status == LessonStatus.COMPLETED) {
                                        semantic.success
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
