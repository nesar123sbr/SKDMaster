package id.projectLatihan.skdmaster.ui.practice

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.projectLatihan.skdmaster.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PracticeScreen(
    onStartAttempt: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PracticeHubViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.openAttemptEvents.collect { attemptId ->
            onStartAttempt(attemptId)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(title = { Text(text = stringResource(R.string.nav_practice)) })

        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            SegmentedButton(
                selected = state.selectedSegment == PracticeSegment.TOPIK,
                onClick = { viewModel.selectSegment(PracticeSegment.TOPIK) },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                label = { Text(stringResource(R.string.practice_segment_topic)) },
            )
            SegmentedButton(
                selected = state.selectedSegment == PracticeSegment.PAKET,
                onClick = { viewModel.selectSegment(PracticeSegment.PAKET) },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                label = { Text(stringResource(R.string.practice_segment_pack)) },
            )
        }

        if (state.isLoadingBank) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        state.errorMessage?.let { msg ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
                Text(
                    text = msg,
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }

        when (state.selectedSegment) {
            PracticeSegment.TOPIK -> PracticeTopicWizardContent(
                state = state,
                onSelectCategory = viewModel::selectCategory,
                onToggleSubCategory = viewModel::toggleSubCategory,
                onSelectCount = viewModel::selectQuestionCount,
                onToggleDifficulty = viewModel::toggleDifficulty,
                onSelectSource = viewModel::selectSource,
                onSelectTimer = viewModel::selectTimerMinutes,
                onStartPractice = viewModel::startConfiguredTopicPractice,
            )
            PracticeSegment.PAKET -> PracticePacksContent(
                packs = state.packs,
                packStats = state.packStats,
                isStarting = state.isStartingSession,
                onStartPack = viewModel::startPackPractice,
            )
        }
    }
}
