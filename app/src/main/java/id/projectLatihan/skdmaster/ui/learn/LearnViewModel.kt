package id.projectLatihan.skdmaster.ui.learn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import id.projectLatihan.skdmaster.domain.model.LessonStatus
import id.projectLatihan.skdmaster.domain.model.LessonWithProgress
import id.projectLatihan.skdmaster.domain.model.TestCategory
import id.projectLatihan.skdmaster.domain.repo.LessonRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LearnListUiState(
    val isLoading: Boolean = true,
    val allLessons: List<LessonWithProgress> = emptyList(),
    val selectedCategory: TestCategory? = null,
    val onlyBookmarked: Boolean = false,
    val searchQuery: String = "",
) {
    val completedCount: Int
        get() = allLessons.count { it.status == LessonStatus.COMPLETED }

    val totalCount: Int
        get() = allLessons.size

    val filteredLessons: List<LessonWithProgress>
        get() {
            val q = searchQuery.trim().lowercase()
            return allLessons.filter { item ->
                val matchesCat = selectedCategory == null || item.lesson.category == selectedCategory
                val matchesBm = !onlyBookmarked || item.isBookmarked
                val matchesQuery = q.isEmpty() ||
                    item.lesson.title.lowercase().contains(q) ||
                    item.lesson.summary.lowercase().contains(q) ||
                    item.lesson.subCategory.displayTitle.lowercase().contains(q)
                matchesCat && matchesBm && matchesQuery
            }
        }
}

@HiltViewModel
class LearnViewModel @Inject constructor(
    private val lessonRepository: LessonRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LearnListUiState())
    val uiState: StateFlow<LearnListUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            lessonRepository.ensureBundledLessonsLoaded()
        }
        viewModelScope.launch {
            lessonRepository.observeLessonsWithProgress().collect { lessons ->
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        allLessons = lessons,
                    )
                }
            }
        }
    }

    fun selectCategory(category: TestCategory?) {
        _uiState.update { it.copy(selectedCategory = category, onlyBookmarked = false) }
    }

    fun toggleBookmarkedFilter() {
        _uiState.update { it.copy(onlyBookmarked = !it.onlyBookmarked, selectedCategory = null) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }
}
