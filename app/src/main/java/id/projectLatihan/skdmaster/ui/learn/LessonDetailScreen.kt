package id.projectLatihan.skdmaster.ui.learn

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.LessonBlock
import id.projectLatihan.skdmaster.domain.model.LessonStatus
import kotlinx.coroutines.flow.distinctUntilChanged

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonDetailScreen(
    onBack: () -> Unit,
    onOpenQuizAttempt: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LessonDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val lwp = state.lessonWithProgress

    LaunchedEffect(viewModel) {
        viewModel.openQuizEvents.collect { attemptId ->
            onOpenQuizAttempt(attemptId)
        }
    }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { index ->
                if (index > 0) {
                    viewModel.saveScrollPos(index)
                }
            }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = lwp?.lesson?.subCategory?.displayTitle ?: stringResource(R.string.nav_learn),
                        maxLines = 1,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    TextButton(onClick = viewModel::decreaseFont) {
                        Text(stringResource(R.string.learn_font_smaller))
                    }
                    TextButton(onClick = viewModel::increaseFont) {
                        Text(stringResource(R.string.learn_font_larger))
                    }
                    IconButton(onClick = viewModel::toggleBookmark) {
                        Icon(
                            imageVector = if (lwp?.isBookmarked == true) {
                                Icons.Filled.Bookmark
                            } else {
                                Icons.Outlined.BookmarkBorder
                            },
                            contentDescription = stringResource(R.string.cd_toggle_bookmark),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        if (state.isLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(innerPadding),
            )
            return@Scaffold
        }

        if (lwp == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
            ) {
                Text(text = stringResource(R.string.learn_not_found))
            }
            return@Scaffold
        }

        val lesson = lwp.lesson
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = lesson.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (!lesson.reviewed) {
                        Text(
                            text = stringResource(R.string.learn_unreviewed_note),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                        )
                    }
                }
            }

            state.quizError?.let { msg ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    ) {
                        Text(text = msg, modifier = Modifier.padding(12.dp))
                    }
                }
            }

            itemsIndexed(lesson.blocks, key = { idx, _ -> "blk-$idx" }) { _, block ->
                val exState = (block as? LessonBlock.Example)?.let { state.examples[it.templateId] }
                LessonBlockView(
                    block = block,
                    fontScale = state.fontScale,
                    exampleState = exState,
                    isStartingQuiz = state.isStartingQuiz,
                    onEnsureExampleLoaded = viewModel::ensureExampleLoaded,
                    onNextExample = viewModel::nextExampleVariant,
                    onToggleExplanation = viewModel::toggleExampleExplanation,
                    onStartQuiz = viewModel::startMiniQuiz,
                )
            }

            item {
                val isDone = lwp.status == LessonStatus.COMPLETED
                Button(
                    onClick = viewModel::markCompleted,
                    enabled = !isDone,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isDone) {
                            stringResource(R.string.learn_completed_button)
                        } else {
                            stringResource(R.string.learn_mark_complete_button)
                        },
                    )
                }
            }
        }
    }
}
