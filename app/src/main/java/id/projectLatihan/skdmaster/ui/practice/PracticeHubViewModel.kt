package id.projectLatihan.skdmaster.ui.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.domain.model.AttemptMode
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.repo.AttemptRepository
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PracticeHubUiState(
    val config: SkdConfig,
    val totalActiveQuestions: Int = 0,
    val countsByCategory: Map<TestCategory, Int> = emptyMap(),
    val isLoadingBank: Boolean = true,
    val isStartingSession: Boolean = false,
    val errorMessage: String? = null,
)

@HiltViewModel
class PracticeHubViewModel @Inject constructor(
    config: SkdConfig,
    private val questionRepository: QuestionRepository,
    private val attemptRepository: AttemptRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PracticeHubUiState(config = config))
    val uiState: StateFlow<PracticeHubUiState> = _uiState.asStateFlow()

    private val _openAttemptEvents = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val openAttemptEvents: SharedFlow<String> = _openAttemptEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            questionRepository.ensureBundledPacksLoaded()
            _uiState.update { it.copy(isLoadingBank = false) }
        }
        viewModelScope.launch {
            combine(
                questionRepository.observeActiveQuestionCount(),
                questionRepository.observeCategoryCounts(),
            ) { total, byCat ->
                total to byCat
            }.collect { (total, byCat) ->
                _uiState.update {
                    it.copy(
                        totalActiveQuestions = total,
                        countsByCategory = byCat,
                    )
                }
            }
        }
    }

    fun startQuickPractice(category: TestCategory? = null, count: Int = 10) {
        if (_uiState.value.isStartingSession) return
        viewModelScope.launch {
            _uiState.update { it.copy(isStartingSession = true, errorMessage = null) }
            val title = if (category == null) {
                "Latihan Cepat SKD ($count Soal)"
            } else {
                "Latihan ${category.name} ($count Soal)"
            }
            runCatching {
                attemptRepository.createPracticeAttempt(
                    title = title,
                    mode = AttemptMode.PRACTICE_TOPIC,
                    profile = ThresholdProfile.UMUM,
                    category = category,
                    questionCount = count,
                )
            }.onSuccess { attemptId ->
                _uiState.update { it.copy(isStartingSession = false) }
                _openAttemptEvents.tryEmit(attemptId)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isStartingSession = false,
                        errorMessage = err.message ?: "Gagal memulai latihan.",
                    )
                }
            }
        }
    }
}
