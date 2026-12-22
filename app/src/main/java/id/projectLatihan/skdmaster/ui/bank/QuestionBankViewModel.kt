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
import id.projectLatihan.skdmaster.domain.model.RawOptionJson
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.pack.AiQuestionProcessor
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
import kotlinx.serialization.json.Json
import javax.inject.Inject

enum class BankTab {
    PACKS,
    QUESTIONS,
    AI_CREATE,
    REPORTS,
}

data class UnreviewedAiQuestionItem(
    val id: String,
    val category: TestCategory,
    val subCategory: SubCategory,
    val passage: String?,
    val stem: String,
    val options: List<RawOptionJson>,
    val explanation: String,
)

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
    // AI Creation workflow state (V2 Tahap 5)
    val selectedAiSubCategory: SubCategory = SubCategory.PELAYANAN_PUBLIK,
    val selectedAiCount: Int = 5,
    val generatedAiPrompt: String = "",
    val pastedAiJson: String = "",
    val lastAiImportReport: ImportReportSummary? = null,
    val unreviewedAiQuestions: List<UnreviewedAiQuestionItem> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class QuestionBankViewModel @Inject constructor(
    private val questionRepository: QuestionRepository,
    private val packImporterService: PackImporterService,
    private val questionBankPager: QuestionBankPager,
    private val json: Json,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuestionBankUiState())
    val uiState: StateFlow<QuestionBankUiState> = _uiState.asStateFlow()

    private val filterFlow = MutableStateFlow<Pair<TestCategory?, String>>(null to "")
    private var cachedPromptTemplate: String = ""

    val pagedQuestions: Flow<PagingData<QuestionBrowseRow>> = filterFlow
        .flatMapLatest { (cat, query) -> questionBankPager.browse(cat, query) }
        .cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            questionRepository.ensureBundledPacksLoaded()
            cachedPromptTemplate = runCatching { packImporterService.loadAiPromptTemplate() }.getOrDefault("")
            rebuildAiPrompt()
        }
        viewModelScope.launch {
            combine(
                questionRepository.observePacks(),
                questionRepository.observeImportReports(),
                questionRepository.observeActiveQuestionCount(),
                questionRepository.observeUnreviewedAiQuestions(),
            ) { packs, reports, activeCount, unreviewedAi ->
                BankStreamSlice(packs, reports, activeCount, unreviewedAi)
            }.collect { slice ->
                val mappedAi = slice.unreviewedAi.mapNotNull { stored ->
                    val raw = runCatching {
                        json.decodeFromString(RawQuestionJson.serializer(), stored.payloadJson)
                    }.getOrNull() ?: return@mapNotNull null
                    UnreviewedAiQuestionItem(
                        id = stored.id,
                        category = stored.category,
                        subCategory = stored.subCategory,
                        passage = raw.passage,
                        stem = raw.stem.orEmpty(),
                        options = raw.options,
                        explanation = raw.explanation,
                    )
                }
                _uiState.update {
                    it.copy(
                        packs = slice.packs,
                        reports = slice.reports,
                        activeQuestionCount = slice.activeCount,
                        unreviewedAiQuestions = mappedAi,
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
        viewModelScope.launch { questionRepository.setPackActive(packId, active) }
    }

    fun deletePack(packId: String) {
        viewModelScope.launch { questionRepository.deletePack(packId) }
    }

    fun restoreReportedQuestion(questionId: String) {
        viewModelScope.launch { questionRepository.clearQuestionReportedWrong(questionId) }
    }

    fun selectAiSubCategory(subCategory: SubCategory) {
        if (subCategory.isFigural) return
        _uiState.update { it.copy(selectedAiSubCategory = subCategory) }
        rebuildAiPrompt()
    }

    fun selectAiCount(count: Int) {
        _uiState.update { it.copy(selectedAiCount = count.coerceIn(1, 30)) }
        rebuildAiPrompt()
    }

    fun updatePastedAiJson(text: String) {
        _uiState.update { it.copy(pastedAiJson = text) }
    }

    fun importPastedAiJson() {
        val state = _uiState.value
        if (state.isImporting || state.pastedAiJson.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true, lastImportBanner = null) }
            val report = packImporterService.importAiPastedJson(
                rawPastedText = state.pastedAiJson,
                selectedSubCategory = state.selectedAiSubCategory,
            )
            _uiState.update {
                it.copy(
                    isImporting = false,
                    lastAiImportReport = report,
                    pastedAiJson = if (report.insertedCount > 0) "" else it.pastedAiJson,
                    lastImportBanner = "${report.packTitle}: +${report.insertedCount} soal baru " +
                        "(menunggu 'Sudah kucek'), ${report.skippedCount} dilewati, ${report.warningCount} peringatan.",
                )
            }
            rebuildAiPrompt()
        }
    }

    fun confirmAiQuestionReviewed(questionId: String) {
        viewModelScope.launch {
            questionRepository.markQuestionReviewed(questionId)
        }
    }

    fun rejectAiQuestion(questionId: String) {
        viewModelScope.launch {
            questionRepository.markQuestionReportedWrong(questionId)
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
                onProgress = { count -> _uiState.update { it.copy(importingReadCount = count) } },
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

    private fun rebuildAiPrompt() {
        viewModelScope.launch {
            val s = _uiState.value
            val template = cachedPromptTemplate.ifBlank {
                runCatching { packImporterService.loadAiPromptTemplate() }.getOrDefault("")
            }
            cachedPromptTemplate = template
            val existing = runCatching {
                questionRepository.getExistingStemSnippets(s.selectedAiSubCategory, limit = 25)
            }.getOrDefault(emptyList())
            val built = AiQuestionProcessor.buildPrompt(
                template = template,
                subCategory = s.selectedAiSubCategory,
                count = s.selectedAiCount,
                existingStemSnippets = existing,
            )
            _uiState.update { it.copy(generatedAiPrompt = built) }
        }
    }
}

private data class BankStreamSlice(
    val packs: List<PackSummary>,
    val reports: List<ImportReportSummary>,
    val activeCount: Int,
    val unreviewedAi: List<id.projectLatihan.skdmaster.domain.model.StoredQuestion>,
)
