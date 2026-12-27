package id.projectLatihan.skdmaster.ui.bank

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import id.projectLatihan.skdmaster.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuestionBankScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: QuestionBankViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pagedQuestions = viewModel.pagedQuestions.collectAsLazyPagingItems()

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val name = uri.lastPathSegment?.substringAfterLast('/') ?: "pack.json"
            viewModel.importPackUri(uri, name)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(text = stringResource(R.string.bank_title)) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        painter = painterResource(R.drawable.img_bank_soal),
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.practice_bank_count_fmt, state.activeQuestionCount),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringResource(R.string.settings_bank_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = { openDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    enabled = !state.isImporting,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(imageVector = Icons.Outlined.FileOpen, contentDescription = null)
                    Text(
                        text = stringResource(R.string.bank_import_saf_button),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
                if (state.isImporting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = stringResource(R.string.bank_importing_progress_fmt, state.importingReadCount),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                state.lastImportBanner?.let { msg ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = viewModel::dismissBanner) {
                                Text(stringResource(R.string.action_close))
                            }
                        }
                    }
                }
            }

            PrimaryTabRow(selectedTabIndex = state.selectedTab.ordinal) {
                Tab(
                    selected = state.selectedTab == BankTab.PACKS,
                    onClick = { viewModel.selectTab(BankTab.PACKS) },
                    text = { Text(stringResource(R.string.bank_tab_packs)) },
                )
                Tab(
                    selected = state.selectedTab == BankTab.QUESTIONS,
                    onClick = { viewModel.selectTab(BankTab.QUESTIONS) },
                    text = { Text(stringResource(R.string.bank_tab_questions)) },
                )
                Tab(
                    selected = state.selectedTab == BankTab.AI_CREATE,
                    onClick = { viewModel.selectTab(BankTab.AI_CREATE) },
                    text = { Text(stringResource(R.string.bank_tab_ai)) },
                )
                Tab(
                    selected = state.selectedTab == BankTab.REPORTS,
                    onClick = { viewModel.selectTab(BankTab.REPORTS) },
                    text = { Text(stringResource(R.string.bank_tab_reports)) },
                )
            }

            when (state.selectedTab) {
                BankTab.PACKS -> PacksTabContent(
                    packs = state.packs,
                    onToggleActive = viewModel::togglePackActive,
                    onDeletePack = viewModel::deletePack,
                )
                BankTab.QUESTIONS -> QuestionsBrowserTabContent(
                    selectedCategory = state.selectedCategory,
                    searchQuery = state.searchQuery,
                    pagedItems = pagedQuestions,
                    onSelectCategory = viewModel::setCategoryFilter,
                    onSearchChange = viewModel::setSearchQuery,
                    onRestoreReported = viewModel::restoreReportedQuestion,
                )
                BankTab.AI_CREATE -> AiQuestionTabContent(
                    selectedSubCategory = state.selectedAiSubCategory,
                    selectedCount = state.selectedAiCount,
                    generatedPrompt = state.generatedAiPrompt,
                    pastedJson = state.pastedAiJson,
                    isImporting = state.isImporting,
                    lastAiReport = state.lastAiImportReport,
                    unreviewedAiQuestions = state.unreviewedAiQuestions,
                    onSelectSubCategory = viewModel::selectAiSubCategory,
                    onSelectCount = viewModel::selectAiCount,
                    onPastedJsonChange = viewModel::updatePastedAiJson,
                    onImportPastedJson = viewModel::importPastedAiJson,
                    onConfirmReviewed = viewModel::confirmAiQuestionReviewed,
                    onRejectQuestion = viewModel::rejectAiQuestion,
                )
                BankTab.REPORTS -> ImportReportsTabContent(reports = state.reports)
            }
        }
    }
}
