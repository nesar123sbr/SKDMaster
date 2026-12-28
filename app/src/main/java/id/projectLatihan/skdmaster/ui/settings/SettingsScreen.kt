package id.projectLatihan.skdmaster.ui.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.BuildConfig
import id.projectLatihan.skdmaster.R
import id.projectLatihan.skdmaster.ui.theme.LocalSemanticColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenQuestionBank: () -> Unit,
    onOpenFiguralGallery: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val semantic = LocalSemanticColors.current

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var resetConfirmStep by rememberSaveable { mutableIntStateOf(0) }

    val writeErrorText = stringResource(R.string.settings_backup_write_error)
    val readErrorText = stringResource(R.string.settings_backup_read_error)

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            viewModel.exportProgress { payload ->
                withContext(Dispatchers.IO) {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error(writeErrorText)
                    out.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write(payload)
                    }
                }
            }
        }
    }

    val autoBackupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            viewModel.setAutoBackupTreeUri(uri.toString())
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.restoreProgress {
                withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: error(readErrorText)
                    input.bufferedReader(Charsets.UTF_8).use { it.readText() }
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding(),
    ) {
        TopAppBar(
            title = { Text(text = stringResource(R.string.settings_header)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
            },
        )
        if (state.isBusy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            state.feedback?.let { fb ->
                item {
                    val isError = fb is SettingsFeedback.Error
                    val message = when (fb) {
                        SettingsFeedback.ExportSuccess ->
                            stringResource(R.string.settings_backup_export_success)
                        is SettingsFeedback.RestoreSuccess ->
                            stringResource(
                                R.string.settings_backup_restore_full_success_fmt,
                                fb.summary.attemptsRestored,
                                fb.summary.itemsRestored,
                                fb.summary.lessonsRestored,
                                fb.summary.bookmarksRestored,
                                fb.summary.statsRestored,
                                fb.summary.importedPacksRestored,
                                fb.summary.importedQuestionsRestored,
                            )
                        SettingsFeedback.ResetSuccess ->
                            stringResource(R.string.settings_reset_done)
                        is SettingsFeedback.Error -> fb.message
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isError) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                semantic.successContainer
                            },
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = viewModel::dismissFeedback) {
                                Text(stringResource(R.string.action_close))
                            }
                        }
                    }
                }
            }

            item {
                AppearanceSettingsCard(
                    preferences = state.preferences,
                    onSelectTheme = viewModel::setThemeMode,
                    onSelectFontScale = viewModel::setFontScale,
                )
            }

            item {
                ExamAndTargetSettingsCard(
                    preferences = state.preferences,
                    onSelectProfile = viewModel::setDefaultThresholdProfile,
                    onSelectDailyTarget = viewModel::setDailyTargetQuestions,
                    onOpenDatePicker = { showDatePicker = true },
                    onClearExamDate = { viewModel.setExamDateEpochDay(null) },
                    onToggleOnlyReviewed = viewModel::setOnlyReviewedQuestions,
                    onToggleTempoIndicator = viewModel::setShowTempoIndicator,
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BackupAndResetCards(
                        isBusy = state.isBusy,
                        autoBackupTreeUri = state.preferences.autoBackupTreeUri,
                        lastAutoBackupStatus = state.preferences.lastAutoBackupStatus,
                        onPickAutoBackupFolder = { autoBackupFolderLauncher.launch(null) },
                        onClearAutoBackupFolder = { viewModel.setAutoBackupTreeUri(null) },
                        onExportClick = { exportLauncher.launch("skd_master_backup.json") },
                        onRestoreClick = {
                            restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                        },
                        onResetClick = { resetConfirmStep = 1 },
                    )
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.bank_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.settings_bank_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onOpenQuestionBank,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(text = stringResource(R.string.settings_open_bank_button))
                        }
                        if (BuildConfig.DEBUG) {
                            OutlinedButton(
                                onClick = onOpenFiguralGallery,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(text = stringResource(R.string.figural_gallery_open_button))
                            }
                        }
                    }
                }
            }

            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Image(
                            painter = painterResource(R.drawable.img_offline),
                            contentDescription = stringResource(R.string.cd_img_offline),
                            modifier = Modifier.size(52.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.settings_config_section),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = stringResource(R.string.settings_offline_badge),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(
                                    R.string.settings_regulation_label,
                                    state.config.referenceRegulation,
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = stringResource(R.string.settings_version_label, BuildConfig.VERSION_NAME),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        ExamDatePickerModal(
            initialEpochDay = state.preferences.effectiveExamDateEpochDay,
            onDismiss = { showDatePicker = false },
            onDateSelected = { day -> viewModel.setExamDateEpochDay(day) },
        )
    }

    if (resetConfirmStep > 0) {
        DoubleResetConfirmDialogs(
            step = resetConfirmStep,
            onDismiss = { resetConfirmStep = 0 },
            onProceedToStep2 = { resetConfirmStep = 2 },
            onConfirmFinalReset = {
                resetConfirmStep = 0
                viewModel.resetAllProgress()
            },
        )
    }
}
