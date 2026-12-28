package id.projectLatihan.skdmaster.ui.livetest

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.selector.LiveTestScope
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTestScreen(
    onOpenLiveSession: (String) -> Unit,
    onOpenResult: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LiveTestHubViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    val config = state.config
    val avail = state.availability

    LaunchedEffect(viewModel) {
        viewModel.openSessionEvents.collect { attemptId ->
            onOpenLiveSession(attemptId)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(title = { Text(text = stringResource(R.string.nav_livetest)) })
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.autoSubmittedAttemptId?.let { finishedId ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = semantic.warningContainer),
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
                                    painter = painterResource(R.drawable.img_waktu_habis),
                                    contentDescription = stringResource(R.string.cd_img_waktu_habis),
                                    modifier = Modifier.size(68.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.livetest_auto_submitted_title),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = stringResource(R.string.livetest_auto_submitted_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    viewModel.dismissAutoSubmittedNotice()
                                    onOpenResult(finishedId)
                                }) {
                                    Text(stringResource(R.string.session_finish_and_result))
                                }
                                TextButton(onClick = viewModel::dismissAutoSubmittedNotice) {
                                    Text(stringResource(R.string.action_close))
                                }
                            }
                        }
                    }
                }
            }

            state.activeAttempt?.let { active ->
                item {
                    val remMins = state.remainingActiveMinutes(viewModel.clock.nowEpochMs())
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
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
                                    painter = painterResource(R.drawable.img_lanjutkan_sesi),
                                    contentDescription = stringResource(R.string.cd_img_lanjutkan_sesi),
                                    modifier = Modifier.size(68.dp),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.livetest_resume_title),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = stringResource(
                                            R.string.livetest_resume_body_fmt,
                                            active.title,
                                            remMins,
                                        ),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            Button(
                                onClick = { onOpenLiveSession(active.id) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(stringResource(R.string.livetest_resume_button))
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
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_live_test),
                            contentDescription = null,
                            modifier = Modifier.size(92.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.livetest_header),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Text(
                                text = stringResource(R.string.livetest_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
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
                            text = stringResource(R.string.livetest_scope_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                LiveTestScope.FULL_SKD to R.string.livetest_scope_full,
                                LiveTestScope.TWK_ONLY to R.string.livetest_scope_twk,
                                LiveTestScope.TIU_ONLY to R.string.livetest_scope_tiu,
                                LiveTestScope.TKP_ONLY to R.string.livetest_scope_tkp,
                            ).forEach { (scope, labelRes) ->
                                FilterChip(
                                    selected = state.selectedScope == scope,
                                    onClick = { viewModel.selectScope(scope) },
                                    label = { Text(stringResource(labelRes)) },
                                )
                            }
                        }

                        Text(
                            text = stringResource(R.string.livetest_profile_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ThresholdProfile.entries.forEach { profile ->
                                FilterChip(
                                    selected = state.selectedProfile == profile,
                                    onClick = { viewModel.selectProfile(profile) },
                                    label = { Text(profile.displayTitle) },
                                )
                            }
                        }

                        val rule = config.thresholdFor(state.selectedProfile)
                        val ruleDesc = when {
                            !rule.hasFixedThresholds -> stringResource(R.string.skd_threshold_none)
                            rule.minTotal != null -> stringResource(R.string.skd_threshold_total_fmt, rule.minTotal, rule.minTiu ?: 0)
                            else -> stringResource(
                                R.string.skd_threshold_umum_fmt,
                                rule.minTwk ?: 0,
                                rule.minTiu ?: 0,
                                rule.minTkp ?: 0,
                            )
                        }
                        Text(
                            text = "${stringResource(R.string.skd_threshold_label, state.selectedProfile.displayTitle)}: $ruleDesc",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.livetest_special_duration_title),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.livetest_duration_special,
                                        config.visualImpairmentDurationMinutes,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = state.useVisualImpairmentDuration,
                                onCheckedChange = viewModel::setVisualImpairmentDuration,
                            )
                        }
                    }
                }
            }

            state.errorMessage?.let { err ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                        )
                    }
                }
            }

            if (avail != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (avail.canRunFull) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                semantic.warningContainer
                            },
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (avail.canRunFull) {
                                Text(
                                    text = stringResource(
                                        R.string.livetest_ready_summary_fmt,
                                        avail.fullQuestionCount,
                                        avail.fullDurationMinutes,
                                    ),
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = stringResource(
                                        R.string.livetest_fresh_remaining_fmt,
                                        avail.freshTryOutsRemaining,
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Button(
                                    onClick = { viewModel.startLiveTest(allowMiniProportional = false) },
                                    enabled = !state.isStarting,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.livetest_start_button))
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.img_stok_habis),
                                        contentDescription = stringResource(R.string.cd_img_stok_habis),
                                        modifier = Modifier.size(68.dp),
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.livetest_shortage_title),
                                            style = MaterialTheme.typography.titleMedium,
                                        )
                                        avail.shortages.forEach { sh ->
                                            Text(
                                                text = stringResource(
                                                    R.string.livetest_shortage_item_fmt,
                                                    sh.category.name,
                                                    sh.available,
                                                    sh.required,
                                                ),
                                                style = MaterialTheme.typography.bodyMedium,
                                            )
                                        }
                                    }
                                }
                                if (avail.canRunMini) {
                                    FilledTonalButton(
                                        onClick = { viewModel.startLiveTest(allowMiniProportional = true) },
                                        enabled = !state.isStarting,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            stringResource(
                                                R.string.livetest_start_mini_fmt,
                                                avail.miniQuestionCount,
                                                avail.miniDurationMinutes,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.skd_quota_disclaimer_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = config.simulationQuotaDisclaimer,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        Text(
                            text = stringResource(R.string.livetest_passing_note),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            if (avail != null && avail.thinnestStockDays.isNotEmpty()) {
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.livetest_stock_days_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(R.string.livetest_stock_days_desc_fmt, state.dailyTargetQuestions),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            avail.thinnestStockDays.take(6).forEach { info ->
                                val line = if (info.hasDynamic) {
                                    stringResource(R.string.livetest_stock_days_dyn_fmt, info.subCategory.displayTitle)
                                } else {
                                    stringResource(
                                        R.string.livetest_stock_days_row_fmt,
                                        info.subCategory.displayTitle,
                                        info.freshStaticCount,
                                        info.estimatedDays,
                                    )
                                }
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
