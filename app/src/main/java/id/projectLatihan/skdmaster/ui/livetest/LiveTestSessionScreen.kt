package id.projectLatihan.skdmaster.ui.livetest

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.ui.components.FiguralPromptView
import id.projectLatihan.skdmaster.ui.components.FigureFromJsonTile
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LiveTestSessionScreen(
    onExitTemporarily: () -> Unit,
    onSubmitted: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LiveTestSessionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = LocalSemanticColors.current
    val context = LocalContext.current

    var showGridSheet by remember { mutableStateOf(false) }
    var showSubmitDialog by remember { mutableStateOf(false) }
    var showBackConfirmDialog by remember { mutableStateOf(false) }

    // Keep screen awake during CAT Live Test
    DisposableEffect(context) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Flush elapsed question time when moving to background (C7)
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

    BackHandler {
        showBackConfirmDialog = true
    }

    LaunchedEffect(state.navigateToResultAttemptId) {
        val finishedId = state.navigateToResultAttemptId
        if (finishedId != null) {
            viewModel.onResultNavigationHandled()
            onSubmitted(finishedId)
        }
    }

    if (showBackConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showBackConfirmDialog = false },
            title = { Text(stringResource(R.string.livetest_back_dialog_title)) },
            text = { Text(stringResource(R.string.livetest_back_dialog_body)) },
            confirmButton = {
                TextButton(onClick = {
                    showBackConfirmDialog = false
                    onExitTemporarily()
                }) {
                    Text(stringResource(R.string.livetest_back_confirm_leave))
                }
            },
            dismissButton = {
                Button(onClick = { showBackConfirmDialog = false }) {
                    Text(stringResource(R.string.livetest_back_stay))
                }
            },
        )
    }

    if (showSubmitDialog) {
        AlertDialog(
            onDismissRequest = { showSubmitDialog = false },
            title = { Text(stringResource(R.string.livetest_submit_dialog_title)) },
            text = {
                Text(
                    stringResource(
                        R.string.livetest_submit_dialog_body_fmt,
                        state.answeredCount,
                        state.unansweredCount,
                        state.flaggedCount,
                    ),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitDialog = false
                        viewModel.submitExam()
                    },
                    enabled = !state.isSubmitting,
                ) {
                    Text(stringResource(R.string.livetest_submit_confirm_button))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitDialog = false }) {
                    Text(stringResource(R.string.livetest_submit_cancel_button))
                }
            },
        )
    }

    if (showGridSheet) {
        ModalBottomSheet(onDismissRequest = { showGridSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.livetest_grid_title),
                    style = MaterialTheme.typography.titleLarge,
                )
                Text(
                    text = stringResource(
                        R.string.livetest_grid_legend_fmt,
                        state.answeredCount,
                        state.unansweredCount,
                        state.flaggedCount,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 52.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    itemsIndexed(state.items, key = { _, it -> it.id }) { idx, cell ->
                        val isCurrent = idx == state.currentIndex
                        val bg = when {
                            isCurrent -> MaterialTheme.colorScheme.primary
                            cell.flagged -> semantic.warningContainer
                            cell.selectedOptionId != null -> semantic.successContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        val fg = when {
                            isCurrent -> MaterialTheme.colorScheme.onPrimary
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Surface(
                            onClick = {
                                viewModel.jumpTo(idx)
                                showGridSheet = false
                            },
                            color = bg,
                            shape = MaterialTheme.shapes.small,
                            border = if (isCurrent) BorderStroke(2.dp, MaterialTheme.colorScheme.onPrimaryContainer) else null,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(4.dp),
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    color = fg,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    val sec = state.remainingSeconds
                    val hh = sec / 3600
                    val mm = (sec % 3600) / 60
                    val ss = sec % 60
                    val formatted = if (hh > 0) "%d:%02d:%02d".format(hh, mm, ss) else "%02d:%02d".format(mm, ss)
                    Column {
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.titleLarge,
                            color = if (sec < 300) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = stringResource(
                                R.string.session_progress_fmt,
                                (state.currentIndex + 1).coerceAtMost(state.items.size.coerceAtLeast(1)),
                                state.items.size,
                            ),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showGridSheet = true }) {
                        Icon(
                            imageVector = Icons.Outlined.Apps,
                            contentDescription = stringResource(R.string.livetest_grid_title),
                        )
                    }
                    TextButton(onClick = { showSubmitDialog = true }) {
                        Text(stringResource(R.string.livetest_submit_short))
                    }
                },
            )
        },
        bottomBar = {
            val item = state.currentItem
            if (item != null) {
                Surface(tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = viewModel::goPrevious,
                            enabled = state.currentIndex > 0,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(stringResource(R.string.session_prev_question))
                        }
                        FilledTonalButton(
                            onClick = viewModel::toggleFlagCurrent,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Icon(
                                imageVector = if (item.flagged) Icons.Filled.Flag else Icons.Outlined.Flag,
                                contentDescription = null,
                            )
                            Text(
                                text = stringResource(R.string.livetest_flag_button),
                                maxLines = 1,
                                modifier = Modifier.padding(start = 4.dp),
                            )
                        }
                        Button(
                            onClick = {
                                if (state.currentIndex == state.items.lastIndex) {
                                    showSubmitDialog = true
                                } else {
                                    viewModel.goNext()
                                }
                            },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(
                                if (state.currentIndex == state.items.lastIndex) {
                                    stringResource(R.string.livetest_submit_short)
                                } else {
                                    stringResource(R.string.session_next_short)
                                },
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        val item = state.currentItem
        if (state.isLoading || item == null) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(innerPadding),
            )
            return@Scaffold
        }

        val resolved = item.resolved
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AssistChip(onClick = {}, enabled = false, label = { Text(resolved.category.name) })
                    AssistChip(onClick = {}, enabled = false, label = { Text(resolved.subCategory.displayTitle) })
                    if (state.showTempoIndicator) {
                        val elapsedSec = state.currentItemElapsedSeconds
                        val tempoContainer = when {
                            elapsedSec <= 54L -> semantic.successContainer
                            elapsedSec <= 75L -> semantic.warningContainer
                            else -> MaterialTheme.colorScheme.errorContainer
                        }
                        AssistChip(
                            onClick = {},
                            enabled = false,
                            colors = AssistChipDefaults.assistChipColors(
                                disabledContainerColor = tempoContainer,
                                disabledLabelColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            label = {
                                Text(stringResource(R.string.livetest_tempo_chip_fmt, elapsedSec))
                            },
                        )
                    }
                    if (state.items.size > 1) {
                        AssistChip(
                            onClick = viewModel::skipForLater,
                            label = { Text(stringResource(R.string.livetest_skip_first_button)) },
                        )
                    }
                    if (item.flagged) {
                        AssistChip(
                            onClick = {},
                            enabled = false,
                            label = { Text(stringResource(R.string.livetest_flag_button)) },
                        )
                    }
                }
            }

            resolved.passage?.takeIf { it.isNotBlank() }?.let { passage ->
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Text(
                            text = passage,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(14.dp),
                        )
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
                val isSelected = item.selectedOptionId == option.id

                OutlinedCard(
                    onClick = { viewModel.selectOption(option.id) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp),
                    colors = CardDefaults.outlinedCardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    ),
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
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
