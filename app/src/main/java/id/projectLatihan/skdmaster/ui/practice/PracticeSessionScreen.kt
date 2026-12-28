package id.projectLatihan.skdmaster.ui.practice

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.AnswerConfidence
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.ui.components.FiguralPromptView
import id.projectLatihan.skdmaster.ui.components.FigureFromJsonTile
import id.projectLatihan.skdmaster.ui.components.ReportWrongReasonDialog
import id.projectLatihan.skdmaster.ui.components.VerificationBadgeRow
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeSessionScreen(
    onBack: () -> Unit,
    onFinished: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PracticeSessionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    var showPackSubmitDialog by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }

    if (showReportDialog) {
        ReportWrongReasonDialog(
            onSelectReason = { reason ->
                viewModel.reportCurrentItemWrong(reason)
                showReportDialog = false
            },
            onDismiss = { showReportDialog = false },
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> viewModel.onPauseOrStop()
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> viewModel.onResumeOrStart()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.navigateToResultAttemptId) {
        val finishedId = state.navigateToResultAttemptId
        if (finishedId != null) {
            viewModel.onResultNavigationHandled()
            onFinished(finishedId)
        }
    }

    if (showPackSubmitDialog) {
        val emptyCount = (state.items.size - state.answeredCount).coerceAtLeast(0)
        AlertDialog(
            onDismissRequest = { showPackSubmitDialog = false },
            title = { Text(stringResource(R.string.practice_pack_submit_dialog_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.practice_pack_submit_dialog_body_fmt,
                        state.answeredCount,
                        emptyCount,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showPackSubmitDialog = false
                        viewModel.finishSession()
                    },
                    enabled = !state.isFinishing,
                ) {
                    Text(stringResource(R.string.livetest_submit_confirm_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPackSubmitDialog = false }) {
                    Text(stringResource(R.string.livetest_submit_cancel_button))
                }
            },
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    val label = if (state.items.isNotEmpty()) {
                        stringResource(
                            R.string.session_progress_fmt,
                            state.currentIndex + 1,
                            state.items.size,
                        )
                    } else {
                        stringResource(R.string.nav_practice)
                    }
                    Text(text = label)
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
                    state.remainingSeconds?.let { sec ->
                        val mm = sec / 60
                        val ss = sec % 60
                        Text(
                            text = "%02d:%02d".format(mm, ss),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (sec < 60) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    }
                    IconButton(onClick = viewModel::toggleBookmarkCurrent) {
                        Icon(
                            imageVector = if (state.isCurrentBookmarked) {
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
        bottomBar = {
            if (state.currentItem != null) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.isPackWorkbookMode) {
                            OutlinedButton(
                                onClick = viewModel::goPrevious,
                                enabled = state.currentIndex > 0,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(stringResource(R.string.session_prev_question))
                            }
                            Button(
                                onClick = {
                                    if (state.isLastQuestion && state.answeredCount < state.items.size) {
                                        showPackSubmitDialog = true
                                    } else {
                                        viewModel.nextOrFinish()
                                    }
                                },
                                enabled = !state.isFinishing,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(
                                    if (state.isLastQuestion) {
                                        stringResource(R.string.session_submit_pack)
                                    } else {
                                        stringResource(R.string.session_next_question)
                                    },
                                )
                            }
                        } else if (!state.isCurrentChecked) {
                            Button(
                                onClick = viewModel::checkAnswer,
                                enabled = state.pendingOptionId != null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(text = stringResource(R.string.session_check_answer))
                            }
                        } else {
                            Button(
                                onClick = viewModel::nextOrFinish,
                                enabled = !state.isFinishing,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp),
                            ) {
                                val nextLabel = if (state.isLastQuestion) {
                                    stringResource(R.string.session_finish_and_result)
                                } else {
                                    stringResource(R.string.session_next_question)
                                }
                                Text(text = nextLabel)
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val item = state.currentItem
        if (state.isLoading) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(innerPadding),
            )
            return@Scaffold
        }
        if (item == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp),
            ) {
                Text(text = stringResource(R.string.session_empty_error))
            }
            return@Scaffold
        }

        val resolved = item.resolved
        val checked = state.isCurrentChecked
        val selectedId = if (checked) item.selectedOptionId else state.pendingOptionId
        val maxOptScore = resolved.maxOptionScore

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                val progress = (state.currentIndex + 1).toFloat() / state.items.size.coerceAtLeast(1)
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = {}, enabled = false, label = { Text(resolved.category.name) })
                    AssistChip(
                        onClick = {},
                        enabled = false,
                        label = { Text(resolved.subCategory.displayTitle) },
                    )
                }
            }

            resolved.passage?.takeIf { it.isNotBlank() }?.let { passage ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.session_passage_label),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(text = passage, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            item {
                Text(text = resolved.stem, style = MaterialTheme.typography.bodyLarge)
            }

            resolved.figurePromptJson?.let { promptJson ->
                item { FiguralPromptView(promptJson = promptJson) }
            }

            itemsIndexed(resolved.options, key = { _, opt -> opt.id }) { index, option ->
                val letter = ('A' + index).toString()
                val isSelected = selectedId == option.id
                val isBest = option.score == maxOptScore && option.score > 0

                val containerColor = when {
                    checked && isBest -> semantic.successContainer
                    checked && isSelected && resolved.category != TestCategory.TKP && !isBest ->
                        MaterialTheme.colorScheme.errorContainer
                    isSelected -> MaterialTheme.colorScheme.primaryContainer
                    else -> MaterialTheme.colorScheme.surface
                }
                val borderColor = when {
                    checked && isBest -> semantic.success
                    checked && isSelected && resolved.category != TestCategory.TKP && !isBest ->
                        MaterialTheme.colorScheme.error
                    isSelected -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outline
                }

                OutlinedCard(
                    onClick = { viewModel.selectOption(option.id) },
                    enabled = !checked,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = containerColor),
                    border = BorderStroke(if (isSelected || (checked && isBest)) 2.dp else 1.dp, borderColor),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(text = "$letter.", style = MaterialTheme.typography.titleMedium)
                        if (option.figureJson != null) {
                            FigureFromJsonTile(
                                figureJson = option.figureJson,
                                size = 76.dp,
                                accessibilityDescription = option.text,
                            )
                        } else {
                            Text(
                                text = option.text,
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (checked && resolved.category == TestCategory.TKP) {
                            Text(
                                text = stringResource(R.string.session_option_score_fmt, option.score),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isBest) semantic.success else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (!checked && !state.isPackWorkbookMode && state.pendingOptionId != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.practice_confidence_label),
                            style = MaterialTheme.typography.labelLarge,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AnswerConfidence.entries.forEach { conf ->
                                FilterChip(
                                    selected = state.selectedConfidence == conf,
                                    onClick = { viewModel.selectConfidence(conf) },
                                    label = { Text(conf.labelId) },
                                )
                            }
                        }
                        if (state.selectedConfidence == AnswerConfidence.TEBAK) {
                            Text(
                                text = stringResource(R.string.practice_confidence_guess_note),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (checked) {
                item {
                    val earned = resolved.scoreForOption(item.selectedOptionId)
                    val isOptimal = earned >= maxOptScore && earned > 0
                    val bannerBg = when {
                        isOptimal -> semantic.successContainer
                        resolved.category == TestCategory.TKP -> semantic.warningContainer
                        else -> MaterialTheme.colorScheme.errorContainer
                    }
                    val bannerTitle = when {
                        resolved.category == TestCategory.TKP ->
                            stringResource(R.string.session_feedback_tkp_fmt, earned)
                        isOptimal -> stringResource(R.string.session_feedback_correct, earned)
                        else -> stringResource(R.string.session_feedback_wrong)
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = bannerBg),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(text = bannerTitle, style = MaterialTheme.typography.titleMedium)
                            VerificationBadgeRow(
                                reviewed = resolved.reviewed,
                                verificationLevel = resolved.verificationLevel,
                                sourceNote = resolved.sourceNote,
                                sourceRef = resolved.sourceRef,
                            )
                            Text(
                                text = stringResource(R.string.session_explanation_title),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(text = resolved.explanation, style = MaterialTheme.typography.bodyMedium)
                            if (resolved.category == TestCategory.TKP) {
                                Text(
                                    text = stringResource(R.string.result_tkp_disclaimer),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val isReported = item.id in state.reportedItemIds
                            TextButton(
                                onClick = { showReportDialog = true },
                                enabled = !isReported,
                            ) {
                                Text(
                                    text = if (isReported) {
                                        if (resolved.kind == id.projectLatihan.skdmaster.domain.model.QuestionKind.STATIC) {
                                            stringResource(R.string.result_reported_done)
                                        } else {
                                            stringResource(R.string.result_reported_variation_done)
                                        }
                                    } else {
                                        stringResource(R.string.result_report_wrong)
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
