package id.projectLatihan.skdmaster.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.scoring.ResumeKind
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenLearn: () -> Unit,
    onOpenPractice: () -> Unit,
    onOpenLiveTest: () -> Unit,
    onOpenResult: (String) -> Unit,
    onResumeLiveTest: (String) -> Unit,
    onResumePractice: (String) -> Unit,
    onResumeLesson: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenMistakeBook: () -> Unit,
    onOpenPracticeSession: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val config = state.config
    val stats = state.stats
    val semantic = LocalSemanticColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.openAttemptEvents.collect { attemptId ->
            onOpenPracticeSession(attemptId)
        }
    }
    LaunchedEffect(state.actionMessage) {
        val msg = state.actionMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.dismissActionMessage()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.cd_open_settings),
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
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
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_beranda_hero),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .widthIn(max = 320.dp)
                                .fillMaxWidth()
                                .aspectRatio(2f),
                        )
                        Text(
                            text = stringResource(R.string.skd_syllabus_badge, config.syllabusYear),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.home_greeting),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.home_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = stringResource(
                                R.string.skd_summary_counts,
                                config.totalQuestions,
                                config.defaultDurationMinutes,
                                config.maxTotalScore,
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }
            }

            item {
                HomeStudyDashboardCard(
                    dashboard = state.dashboard,
                    onOpenSettings = onOpenSettings,
                )
            }

            state.todayPlan?.let { plan ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.img_latihan_hari_ini),
                                    contentDescription = stringResource(R.string.cd_img_latihan_hari_ini),
                                    modifier = Modifier.size(72.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.home_today_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    Text(
                                        text = plan.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                    if (state.masteryMap.hasDiagnosticData) {
                                        Text(
                                            text = stringResource(
                                                R.string.home_mastery_summary_fmt,
                                                state.masteryMap.totalFirstSeen,
                                                state.masteryMap.totalGuessedExcluded,
                                            ),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                }
                            }
                            Button(
                                onClick = viewModel::startTodayPractice,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.home_today_button))
                            }
                            if (plan.recommendTryOut) {
                                FilledTonalButton(
                                    onClick = onOpenLiveTest,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.home_open_tryout_button))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = viewModel::startDiagnostic,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(stringResource(R.string.home_diagnostic_button))
                                }
                                OutlinedButton(
                                    onClick = onOpenMistakeBook,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Text(stringResource(R.string.home_mistake_book_fmt, state.unresolvedMistakeCount))
                                }
                            }
                        }
                    }
                }
            }

            state.resumeTarget?.let { resume ->
                item {
                    HomeResumeCard(
                        resumeTarget = resume,
                        onResume = {
                            when (resume.kind) {
                                ResumeKind.LIVE_TEST -> onResumeLiveTest(resume.targetId)
                                ResumeKind.PRACTICE -> onResumePractice(resume.targetId)
                                ResumeKind.LESSON -> onResumeLesson(resume.targetId)
                            }
                        },
                    )
                }
            }

            if (stats.hasAnyData) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_progress_summary_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(
                                    R.string.home_binary_summary_fmt,
                                    stats.overallBinaryCorrect,
                                    stats.overallBinaryWrong,
                                    stats.overallBinaryEmpty,
                                    stats.overallBinaryAccuracyPercent,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (stats.tkp.total > 0) {
                                Text(
                                    text = stringResource(
                                        R.string.home_tkp_summary_fmt,
                                        stats.tkp.averageScore,
                                        stats.tkp.score5Count,
                                        stats.tkp.total,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = stringResource(R.string.result_tkp_disclaimer),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = stringResource(
                                    R.string.stats_overall_worked_time_fmt,
                                    stats.totalQuestionsAttempted,
                                    stats.overallAvgTimeSeconds,
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            stats.latestLiveTest?.let { latest ->
                item {
                    OutlinedCard(
                        onClick = { onOpenResult(latest.id) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.home_latest_livetest_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(
                                    R.string.home_latest_livetest_scores_fmt,
                                    latest.total,
                                    latest.scoreTwk,
                                    latest.scoreTiu,
                                    latest.scoreTkp,
                                ),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = when {
                                    latest.profile == id.projectLatihan.skdmaster.domain.model.ThresholdProfile.OLAHRAGAWAN_BERPRESTASI ->
                                        stringResource(R.string.skd_threshold_none)
                                    latest.passed -> stringResource(R.string.result_status_passed)
                                    else -> stringResource(R.string.result_status_failed)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    latest.profile == id.projectLatihan.skdmaster.domain.model.ThresholdProfile.OLAHRAGAWAN_BERPRESTASI ->
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    latest.passed -> semantic.success
                                    else -> MaterialTheme.colorScheme.error
                                },
                            )
                        }
                    }
                }
            }

            if (stats.weakestSubCategories.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = semantic.warningContainer),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.stats_weakest_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            stats.weakestSubCategories.forEachIndexed { idx, sub ->
                                Text(
                                    text = stringResource(
                                        R.string.stats_weakest_row_fmt,
                                        idx + 1,
                                        sub.category.name,
                                        sub.subCategory.displayTitle,
                                        sub.scoreRatioPercent,
                                        sub.totalCount,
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
                    text = stringResource(R.string.home_quick_actions),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onOpenPractice,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(text = stringResource(R.string.home_action_practice))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onOpenLearn,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = stringResource(R.string.home_action_learn))
                        }
                        OutlinedButton(
                            onClick = onOpenLiveTest,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(text = stringResource(R.string.home_action_livetest))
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
                            text = stringResource(R.string.home_reference_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = config.referenceRegulation,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        TestCategory.entries.forEach { cat ->
                            val rule = config.categoryRule(cat)
                            Text(
                                text = "${cat.name}: " + stringResource(
                                    R.string.skd_category_rule_fmt,
                                    rule.questionCount,
                                    rule.maxTotalScore,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
