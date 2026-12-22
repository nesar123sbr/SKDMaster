package id.projectLatihan.skdmaster.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.domain.model.StatsOverview
import id.projectLatihan.skdmaster.domain.model.SubCategoryPerformance
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.repo.StatsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StatsUiState(
    val isLoading: Boolean = true,
    val overview: StatsOverview = StatsOverview(),
    val selectedCategoryFilter: TestCategory? = null,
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
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatsUiState())
    val uiState: StateFlow<StatsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            statsRepository.observeStatsOverview().collect { overview ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        overview = overview,
                    )
                }
            }
        }
    }

    fun selectCategoryFilter(category: TestCategory?) {
        _uiState.update { it.copy(selectedCategoryFilter = category) }
    }
}
