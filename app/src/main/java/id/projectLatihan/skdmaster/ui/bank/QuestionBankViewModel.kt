package id.projectLatihan.skdmaster.ui.bank

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.data.db.QuestionBrowseRow
import id.projectLatihan.skdmaster.data.pack.PackImporterService
import id.projectLatihan.skdmaster.data.repo.QuestionBankPager
import id.projectLatihan.skdmaster.domain.model.PackSummary
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.pack.ImportReportSummary
import id.projectLatihan.skdmaster.domain.repo.QuestionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class BankTab {
    PACKS,
    QUESTIONS,
    REPORTS,
}

data class QuestionBankUiState(
    val selectedTab: BankTab = BankTab.PACKS,
    val packs: List<PackSummary> = emptyList(),
    val reports: List<ImportReportSummary> = emptyList(),
    val activeQuestionCount: Int = 0,
    val selectedCategory: TestCategory? = null,
    val searchQuery: String = "",
    val isImporting: Boolean = false,
    val importingReadCount: Int = 0,
    val lastImportBanner: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class QuestionBankViewModel @Inject constructor(
    private val questionRepository: QuestionRepository,
    private val packImporterService: PackImporterService,
    private val questionBankPager: QuestionBankPager,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuestionBankUiState())
    val uiState: StateFlow<QuestionBankUiState> = _uiState.asStateFlow()

    private val filterFlow = MutableStateFlow<Pair<TestCategory?, String>>(null to "")

    val pagedQuestions: Flow<PagingData<QuestionBrowseRow>> = filterFlow
        .flatMapLatest { (cat, query) -> questionBankPager.browse(cat, query) }
        .cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            questionRepository.ensureBundledPacksLoaded()
        }
        viewModelScope.launch {
            combine(
                questionRepository.observePacks(),
                questionRepository.observeImportReports(),
                questionRepository.observeActiveQuestionCount(),
            ) { packs, reports, activeCount ->
                Triple(packs, reports, activeCount)
            }.collect { (packs, reports, activeCount) ->
                _uiState.update {
                    it.copy(
                        packs = packs,
                        reports = reports,
                        activeQuestionCount = activeCount,
                    )
                }
            }
        }
    }

    fun selectTab(tab: BankTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun setCategoryFilter(category: TestCategory?) {
        _uiState.update { it.copy(selectedCategory = category) }
        filterFlow.value = category to _uiState.value.searchQuery
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        filterFlow.value = _uiState.value.selectedCategory to query
    }

    fun togglePackActive(packId: String, active: Boolean) {
        viewModelScope.launch {
            questionRepository.setPackActive(packId, active)
        }
    }

    fun deletePack(packId: String) {
        viewModelScope.launch {
            questionRepository.deletePack(packId)
        }
    }

    fun restoreReportedQuestion(questionId: String) {
        viewModelScope.launch {
            questionRepository.clearQuestionReportedWrong(questionId)
        }
    }

    fun importPackUri(uri: Uri, displayName: String) {
        if (_uiState.value.isImporting) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isImporting = true,
                    importingReadCount = 0,
                    lastImportBanner = null,
                )
            }
            val report = packImporterService.importFromUri(
                uri = uri,
                displayName = displayName,
                onProgress = { count ->
                    _uiState.update { it.copy(importingReadCount = count) }
                },
            )
            _uiState.update {
                it.copy(
                    isImporting = false,
                    selectedTab = BankTab.REPORTS,
                    lastImportBanner = "${report.packTitle}: +${report.insertedCount} baru, " +
                        "${report.updatedCount} diperbarui, ${report.skippedCount} dilewati, " +
                        "${report.warningCount} peringatan.",
                )
            }
        }
    }

    fun dismissBanner() {
        _uiState.update { it.copy(lastImportBanner = null) }
    }
}
