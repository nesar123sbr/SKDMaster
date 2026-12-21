package id.projectLatihan.skdmaster.domain.engine

import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import kotlinx.serialization.json.Json

interface QuestionResolutionService {
    fun resolve(question: StoredQuestion, seed: Long): ResolvedQuestion?
}

class DefaultQuestionResolutionService(
    private val json: Json,
    private val staticResolver: StaticQuestionResolver,
) : QuestionResolutionService {

    override fun resolve(question: StoredQuestion, seed: Long): ResolvedQuestion? {
        return runCatching {
            val raw = json.decodeFromString(RawQuestionJson.serializer(), question.payloadJson)
            when (question.kind) {
                QuestionKind.STATIC -> staticResolver.resolve(raw, seed)
                QuestionKind.TEMPLATE,
                QuestionKind.GENERATOR,
                -> null
            }
        }.getOrNull()
    }
}
