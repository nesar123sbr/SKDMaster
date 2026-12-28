package id.projectLatihan.skdmaster.ui.mistakes

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.MistakeCause

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MistakeBookScreen(
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onOpenPracticeSession: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MistakeBookViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.openAttemptEvents.collect { attemptId ->
            onOpenPracticeSession(attemptId)
        }
    }
    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissMessage()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.mistake_book_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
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

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.mistake_book_count_fmt, state.unresolvedCount),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    FilterChip(
                        selected = state.showResolved,
                        onClick = viewModel::toggleShowResolved,
                        label = { Text(stringResource(R.string.mistake_book_show_resolved)) },
                    )
                }
            }

            if (state.visibleEntries.isEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.img_buku_kesalahan_kosong),
                                contentDescription = stringResource(R.string.cd_img_buku_kesalahan_kosong),
                                modifier = Modifier.size(120.dp),
                            )
                            Text(
                                text = stringResource(R.string.mistake_book_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                items(state.visibleEntries, key = { it.attemptItemId }) { entry ->
                    var showExplanation by remember(entry.attemptItemId) { mutableStateOf(false) }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "${entry.subCategory.category.name} • ${entry.subCategory.displayTitle} (${entry.scoreEarned}/${entry.maxScore})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = entry.stemPreview.ifBlank { entry.questionId },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            if (entry.explanation.isNotBlank()) {
                                TextButton(onClick = { showExplanation = !showExplanation }) {
                                    Text(
                                        if (showExplanation) {
                                            stringResource(R.string.mistake_book_hide_explanation)
                                        } else {
                                            stringResource(R.string.mistake_book_show_explanation)
                                        },
                                    )
                                }
                                if (showExplanation) {
                                    Text(
                                        text = entry.explanation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (entry.subCategory.category == id.projectLatihan.skdmaster.domain.model.TestCategory.TKP) {
                                        Text(
                                            text = stringResource(R.string.result_tkp_disclaimer),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                MistakeCause.entries.forEach { cause ->
                                    FilterChip(
                                        selected = entry.cause == cause,
                                        onClick = { viewModel.tagCause(entry.attemptItemId, cause) },
                                        label = { Text(cause.labelId) },
                                    )
                                }
                            }
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                entry.lessonId?.let { lessonId ->
                                    OutlinedButton(onClick = { onOpenLesson(lessonId) }) {
                                        Text(stringResource(R.string.mistake_book_open_lesson))
                                    }
                                }
                                OutlinedButton(onClick = { viewModel.openSiblingQuestion(entry) }) {
                                    Text(stringResource(R.string.mistake_book_sibling_button))
                                }
                                OutlinedButton(onClick = { viewModel.replaySameQuestion(entry) }) {
                                    Text(stringResource(R.string.mistake_book_replay_same_button))
                                }
                            }
                            TextButton(onClick = { viewModel.toggleResolved(entry) }) {
                                Text(
                                    if (entry.resolved) {
                                        stringResource(R.string.mistake_book_reopen)
                                    } else {
                                        stringResource(R.string.mistake_book_mark_resolved)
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
