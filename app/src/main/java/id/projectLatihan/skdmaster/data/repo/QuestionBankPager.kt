package id.projectLatihan.skdmaster.data.repo

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import id.projectLatihan.skdmaster.data.db.QuestionBrowseRow
import id.projectLatihan.skdmaster.data.db.SkdDatabase
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class QuestionBankPager @Inject constructor(
    private val database: SkdDatabase,
) {
    fun browse(category: TestCategory?, query: String): Flow<PagingData<QuestionBrowseRow>> {
        val cleanQuery = query.trim()
        return Pager(
            config = PagingConfig(
                pageSize = 40,
                prefetchDistance = 20,
                enablePlaceholders = false,
            ),
            pagingSourceFactory = {
                database.questionDao().pagingBrowse(
                    category = category?.name,
                    query = cleanQuery,
                )
            },
        ).flow
    }
}
