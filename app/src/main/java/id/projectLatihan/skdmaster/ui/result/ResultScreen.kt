package id.projectLatihan.skdmaster.ui.result

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.AttemptItemRecord
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.scoring.ReadinessCalculator
import id.projectLatihan.skdmaster.ui.components.ReportWrongReasonDialog
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(
    onDone: () -> Unit,
    onStartRetryAttempt: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ResultViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val exportDoneText = stringResource(R.string.result_export_reported_done)
    var reportDialogItem by remember { mutableStateOf<AttemptItemRecord?>(null) }

    reportDialogItem?.let { targetItem ->
        ReportWrongReasonDialog(
            onSelectReason = { reason ->
                viewModel.reportItemWrong(targetItem, reason)
                reportDialogItem = null
            },
            onDismiss = { reportDialogItem = null },
        )
    }

    val exportReportedLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val payload = viewModel.buildReportedWrongExportJson()
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    viewModel.setExportMessage(exportDoneText)
                }
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.retryAttemptEvents.collect { newId ->
            onStartRetryAttempt(newId)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.result_title)) },
                navigationIcon = {
                    IconButton(onClick = onDone) {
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

        val attempt = state.attempt
        val summary = state.summary
        if (attempt == null || summary == null) {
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

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                ResultSummaryCard(
                    attempt = attempt,
                    summary = summary,
                    thresholdRule = state.thresholdRule,
                    totalDurationMs = state.totalDurationMs,
                )
            }
            item {
                ResultCategoryScoresCard(summary = summary)
            }
            item {
                ResultSubCategoryBreakdownCard(summary = summary)
            }
            if (attempt.mode == AttemptMode.LIVE_TEST) {
                val orderComp = ReadinessCalculator.compareAnswerOrder(state.items)
                if (orderComp != null) {
                    item {
                        ResultOrderComparisonCard(
                            firstHalf = orderComp.firstHalf,
                            secondHalf = orderComp.secondHalf,
                        )
                    }
                }
            }
            item {
                Text(
                    text = stringResource(R.string.result_review_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.filter == ReviewFilter.ALL,
                        onClick = { viewModel.setFilter(ReviewFilter.ALL) },
                        label = { Text(stringResource(R.string.result_filter_all)) },
                    )
                    FilterChip(
                        selected = state.filter == ReviewFilter.NEEDS_WORK,
                        onClick = { viewModel.setFilter(ReviewFilter.NEEDS_WORK) },
                        label = { Text(stringResource(R.string.result_filter_wrong)) },
                    )
                    FilterChip(
                        selected = state.filter == ReviewFilter.OPTIMAL,
                        onClick = { viewModel.setFilter(ReviewFilter.OPTIMAL) },
                        label = { Text(stringResource(R.string.result_filter_best)) },
                    )
                }
            }
            items(state.filteredItems, key = { it.id }) { item ->
                ResultReviewItemCard(
                    item = item,
                    isBookmarked = item.questionId in state.bookmarkedQuestionIds,
                    isReportedStatic = item.id in state.reportedItemIds,
                    isReportedVariation = item.id in state.reportedVariationItemIds,
                    onToggleBookmark = { viewModel.toggleBookmark(item.questionId) },
                    onReportWrong = { reportDialogItem = item },
                )
            }
            if (state.wrongOrSuboptimalCount > 0) {
                item {
                    FilledTonalButton(
                        onClick = viewModel::retryWrongQuestions,
                        enabled = !state.isStartingRetry,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.result_retry_wrong_fmt,
                                state.wrongOrSuboptimalCount,
                            ),
                        )
                    }
                }
            }
            item {
                OutlinedButton(
                    onClick = viewModel::replaySameAttempt,
                    enabled = !state.isStartingRetry && state.items.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.result_same_replay_button))
                }
            }
            if (state.hasAnyReportedWrong) {
                item {
                    OutlinedButton(
                        onClick = { exportReportedLauncher.launch("skd_reported_wrong.json") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = stringResource(R.string.result_export_reported_button))
                    }
                }
            }
            state.exportMessage?.let { msg ->
                item {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = semantic.success,
                    )
                }
            }
            item {
                Button(
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(text = stringResource(R.string.result_done_button))
                }
            }
        }
    }
}
