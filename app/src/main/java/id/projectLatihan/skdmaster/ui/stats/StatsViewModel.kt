package id.projectLatihan.skdmaster.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.core.ThresholdRule
import id.projectLatihan.skdmaster.domain.model.MistakeCause
import id.projectLatihan.skdmaster.domain.model.StatsOverview
import id.projectLatihan.skdmaster.domain.model.SubCategoryPerformance
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.model.ThresholdProfile
import id.projectLatihan.skdmaster.domain.repo.MistakeRepository
import id.projectLatihan.skdmaster.domain.repo.StatsRepository
import id.projectLatihan.skdmaster.domain.repo.UserPreferencesRepository
import id.projectLatihan.skdmaster.domain.scoring.MasteryMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StatsUiState(
    val isLoading: Boolean = true,
    val overview: StatsOverview = StatsOverview(),
    val selectedCategoryFilter: TestCategory? = null,
    val masteryMap: MasteryMap = MasteryMap(),
    val mistakeCauseCounts: Map<MistakeCause?, Int> = emptyMap(),
    val activeProfile: ThresholdProfile = ThresholdProfile.UMUM,
    val activeThresholdRule: ThresholdRule? = null,
) {
    val filteredSubCategories: List<SubCategoryPerformance>
        get() = if (selectedCategoryFilter == null) {
            overview.subCategories
        } else {
            overview.subCategories.filter { it.category == selectedCategoryFilter }
        }
}

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val statsRepository: StatsRepository,
    private val mistakeRepository: MistakeRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val skdConfig: SkdConfig,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                statsRepository.observeStatsOverview(),
                mistakeRepository.observeMasteryMap(),
                mistakeRepository.observeMistakes(),
                userPreferencesRepository.observePreferences(),
            ) { overview, mastery, mistakes, prefs ->
                val causeCounts = mistakes.groupingBy { it.cause }.eachCount()
                val rule = skdConfig.thresholdFor(prefs.defaultThresholdProfile)
                StatsUiState(
                    isLoading = false,
                    overview = overview,
                    selectedCategoryFilter = _uiState.value.selectedCategoryFilter,
                    masteryMap = mastery,
                    mistakeCauseCounts = causeCounts,
                    activeProfile = prefs.defaultThresholdProfile,
                    activeThresholdRule = rule,
                )
            }.collect { next ->
                _uiState.value = next
            }
        }
    }

    fun selectCategoryFilter(category: TestCategory?) {
        _uiState.update { it.copy(selectedCategoryFilter = category) }
    }
}
