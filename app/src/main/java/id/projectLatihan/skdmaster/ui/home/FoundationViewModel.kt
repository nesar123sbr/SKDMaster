package id.projectLatihan.skdmaster.ui.home

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.core.SkdConfig
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

data class FoundationUiState(
    val config: SkdConfig,
    val subCategoriesByCategory: Map<TestCategory, List<SubCategory>>,
)

@HiltViewModel
class FoundationViewModel @Inject constructor(
    config: SkdConfig,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        FoundationUiState(
            config = config,
            subCategoriesByCategory = TestCategory.entries.associateWith { SubCategory.byCategory(it) },
        ),
    )
    val uiState: StateFlow<FoundationUiState> = _uiState.asStateFlow()
}
