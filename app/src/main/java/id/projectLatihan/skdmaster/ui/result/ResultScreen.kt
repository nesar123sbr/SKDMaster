package id.projectLatihan.skdmaster.ui.result

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.scoring.ReadinessCalculator
import id.projectLatihan.skdmaster.ui.components.FiguralPromptView
import id.projectLatihan.skdmaster.ui.components.FigureFromJsonTile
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
    var reportDialogItem by remember { mutableStateOf<id.projectLatihan.skdmaster.domain.model.AttemptItemRecord?>(null) }

    reportDialogItem?.let { targetItem ->
        val reasons = listOf(
            "Kunci jawaban salah",
            "Pembahasan keliru",
            "Fakta tidak akurat",
            "Pertanyaan ambigu",
            "Duplikat / sudah pernah muncul",
        )
        AlertDialog(
            onDismissRequest = { reportDialogItem = null },
            title = { Text(stringResource(R.string.result_report_dialog_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(R.string.result_report_dialog_desc),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    reasons.forEach { reason ->
                        TextButton(
                            onClick = {
                                viewModel.reportItemWrong(targetItem, reason)
                                reportDialogItem = null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(text = reason)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { reportDialogItem = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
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
                val cardBg = when {
                    attempt.mode != AttemptMode.LIVE_TEST -> MaterialTheme.colorScheme.primaryContainer
                    !summary.thresholdEvaluated -> MaterialTheme.colorScheme.secondaryContainer
                    summary.passed -> semantic.successContainer
                    else -> MaterialTheme.colorScheme.errorContainer
                }
                val resultIllustration = when {
                    attempt.mode == AttemptMode.LIVE_TEST && summary.thresholdEvaluated && summary.passed -> R.drawable.img_hasil_lulus
                    attempt.mode == AttemptMode.LIVE_TEST && summary.thresholdEvaluated -> R.drawable.img_hasil_belum
                    else -> R.drawable.img_hasil_latihan
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = cardBg),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Image(
                            painter = painterResource(resultIllustration),
                            contentDescription = null,
                            modifier = Modifier
                                .size(120.dp)
                                .align(Alignment.CenterHorizontally),
                        )
                        Text(
                            text = attempt.title,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.result_total_score_fmt, summary.totalScore),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        if (attempt.mode == AttemptMode.LIVE_TEST) {
                            val rule = state.thresholdRule
                            val statusText = when {
                                rule != null && !rule.hasFixedThresholds -> stringResource(R.string.result_status_no_fixed_threshold)
                                !summary.thresholdEvaluated -> stringResource(R.string.result_status_partial)
                                summary.passed -> stringResource(R.string.result_status_passed)
                                else -> stringResource(R.string.result_status_failed)
                            }
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (summary.thresholdEvaluated && rule != null) {
                                val targetText = if (rule.minTotal != null) {
                                    stringResource(R.string.skd_threshold_total_fmt, rule.minTotal, rule.minTiu ?: 0)
                                } else {
                                    stringResource(
                                        R.string.skd_threshold_umum_fmt,
                                        rule.minTwk ?: 0,
                                        rule.minTiu ?: 0,
                                        rule.minTkp ?: 0,
                                    )
                                }
                                Text(
                                    text = "${stringResource(R.string.skd_threshold_label, attempt.profile.displayTitle)}: $targetText",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                        val totalSec = (state.totalDurationMs / 1_000L).coerceAtLeast(0L)
                        val durMin = totalSec / 60
                        val durSec = totalSec % 60
                        Text(
                            text = stringResource(R.string.result_duration_fmt, durMin, durSec),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.result_category_scores),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (summary.twkCorrect + summary.twkWrong + summary.twkEmpty > 0) {
                            Text(
                                text = stringResource(
                                    R.string.result_twk_summary_fmt,
                                    summary.scoreTwk,
                                    summary.twkCorrect,
                                    summary.twkWrong,
                                    summary.twkEmpty,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (summary.tiuCorrect + summary.tiuWrong + summary.tiuEmpty > 0) {
                            Text(
                                text = stringResource(
                                    R.string.result_tiu_summary_fmt,
                                    summary.scoreTiu,
                                    summary.tiuCorrect,
                                    summary.tiuWrong,
                                    summary.tiuEmpty,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                        if (summary.tkpBreakdown.totalQuestions > 0) {
                            Text(
                                text = stringResource(
                                    R.string.result_tkp_summary_fmt,
                                    summary.scoreTkp,
                                    summary.tkpBreakdown.averageScore,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = stringResource(
                                    R.string.result_tkp_dist_fmt,
                                    summary.tkpBreakdown.score5Count,
                                    summary.tkpBreakdown.score3To4Count,
                                    summary.tkpBreakdown.score1To2Count,
                                    summary.tkpBreakdown.emptyCount,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = stringResource(R.string.result_tkp_disclaimer),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.result_subcategories_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        summary.subCategoryStats.forEach { stat ->
                            Text(
                                text = stringResource(
                                    R.string.result_subcategory_row_fmt,
                                    stat.subCategory.displayTitle,
                                    stat.correctOrBestCount,
                                    stat.totalQuestions,
                                    stat.scoreEarned,
                                    stat.maxPossibleScore,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                }
            }

            if (attempt.mode == AttemptMode.LIVE_TEST) {
                val orderComp = ReadinessCalculator.compareAnswerOrder(state.items)
                if (orderComp != null) {
                    item {
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.result_order_compare_title),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.result_order_half_fmt,
                                        "Awal",
                                        orderComp.firstHalf.count,
                                        orderComp.firstHalf.scoreRatioPercent,
                                        orderComp.firstHalf.avgTimeSeconds,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.result_order_half_fmt,
                                        "Akhir",
                                        orderComp.secondHalf.count,
                                        orderComp.secondHalf.scoreRatioPercent,
                                        orderComp.secondHalf.avgTimeSeconds,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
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
                val resolved = item.resolved
                val selectedIdx = resolved.options.indexOfFirst { it.id == item.selectedOptionId }
                val selectedOpt = selectedIdx.takeIf { it >= 0 }?.let { resolved.options[it] }
                val bestIdx = resolved.options.indices.maxByOrNull { resolved.options[it].score } ?: -1
                val bestOpt = bestIdx.takeIf { it >= 0 }?.let { resolved.options[it] }
                val earned = resolved.scoreForOption(item.selectedOptionId)
                val isReportedStatic = item.id in state.reportedItemIds
                val isReportedVariation = item.id in state.reportedVariationItemIds
                val isReported = isReportedStatic || isReportedVariation
                val isFiguralOptions = resolved.options.any { it.figureJson != null }

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "#${item.position + 1} • ${resolved.category.name} • ${resolved.displaySubCategoryTitle} (+$earned)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        val verifyText = when {
                            resolved.reviewed -> stringResource(R.string.verify_label_human)
                            resolved.verificationLevel == "AI_DUAL_CHECKED" -> stringResource(R.string.verify_label_ai_dual)
                            resolved.verificationLevel == "OFFICIAL_SOURCE" -> stringResource(R.string.verify_label_official)
                            else -> stringResource(R.string.verify_label_unverified)
                        }
                        Text(
                            text = verifyText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(text = resolved.stem, style = MaterialTheme.typography.bodyLarge)
                        resolved.figurePromptJson?.let { FiguralPromptView(promptJson = it) }
                        if (isFiguralOptions) {
                            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    val userLetter = selectedIdx.takeIf { it >= 0 }?.let { ('A' + it).toString() }
                                    Text(
                                        text = if (userLetter != null) {
                                            "${stringResource(R.string.result_your_figural_label)} ($userLetter)"
                                        } else {
                                            stringResource(R.string.result_not_answered)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                    selectedOpt?.figureJson?.let { fig ->
                                        FigureFromJsonTile(
                                            figureJson = fig,
                                            size = 64.dp,
                                            accessibilityDescription = selectedOpt.text,
                                        )
                                    }
                                }
                                bestOpt?.figureJson?.let { fig ->
                                    val bestLetter = ('A' + bestIdx).toString()
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "${stringResource(R.string.result_best_figural_label)} ($bestLetter)",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = semantic.success,
                                        )
                                        FigureFromJsonTile(
                                            figureJson = fig,
                                            size = 64.dp,
                                            accessibilityDescription = bestOpt.text,
                                        )
                                    }
                                }
                            }
                        } else {
                            val userAnswerText = selectedOpt?.text ?: stringResource(R.string.result_not_answered)
                            Text(
                                text = stringResource(R.string.result_your_answer_fmt, userAnswerText),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (bestOpt != null) {
                                Text(
                                    text = stringResource(R.string.result_best_answer_fmt, bestOpt.text),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = semantic.success,
                                )
                            }
                        }
                        if (resolved.category == TestCategory.TKP) {
                            resolved.options.forEachIndexed { idx, opt ->
                                val letter = ('A' + idx).toString()
                                Text(
                                    text = "$letter. ${opt.text} (${stringResource(R.string.session_option_score_fmt, opt.score)})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Text(
                            text = resolved.explanation,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val isBookmarked = item.questionId in state.bookmarkedQuestionIds
                            TextButton(onClick = { viewModel.toggleBookmark(item.questionId) }) {
                                Icon(
                                    imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = null,
                                )
                                Text(
                                    text = if (isBookmarked) {
                                        stringResource(R.string.result_bookmarked)
                                    } else {
                                        stringResource(R.string.result_bookmark_button)
                                    },
                                    modifier = Modifier.padding(start = 4.dp),
                                )
                            }
                            TextButton(
                                onClick = { reportDialogItem = item },
                                enabled = !isReported,
                            ) {
                                Text(
                                    text = when {
                                        isReportedVariation -> stringResource(R.string.result_reported_variation_done)
                                        isReportedStatic -> stringResource(R.string.result_reported_done)
                                        else -> stringResource(R.string.result_report_wrong)
                                    },
                                )
                            }
                        }
                    }
                }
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
