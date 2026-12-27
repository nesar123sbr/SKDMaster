package id.projectLatihan.skdmaster.domain.engine

import id.projectLatihan.skdmaster.domain.engine.generator.GeneratorRegistry
import id.projectLatihan.skdmaster.domain.engine.generator.ResolveContext
import id.projectLatihan.skdmaster.domain.engine.template.TemplateEngine
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.StoredQuestion
import kotlinx.serialization.json.Json

interface QuestionResolutionService {
    fun resolve(
        question: StoredQuestion,
        seed: Long,
        context: ResolveContext = ResolveContext(),
    ): ResolvedQuestion?
}

class DefaultQuestionResolutionService(
    private val json: Json,
    private val staticResolver: StaticQuestionResolver,
    private val templateEngine: TemplateEngine,
    private val generatorRegistry: GeneratorRegistry,
) : QuestionResolutionService {

    override fun resolve(
        question: StoredQuestion,
        seed: Long,
        context: ResolveContext,
    ): ResolvedQuestion? {
        return runCatching {
            val raw = json.decodeFromString(RawQuestionJson.serializer(), question.payloadJson)
            val resolved = when (question.kind) {
                QuestionKind.STATIC -> staticResolver.resolve(raw, seed)
                QuestionKind.TEMPLATE -> templateEngine.resolve(raw, seed)
                QuestionKind.GENERATOR -> {
                    val genName = raw.generator ?: return null
                    generatorRegistry.get(genName)?.generate(raw, seed, context)
                }
            } ?: return null
            val isReviewed = if (question.kind == QuestionKind.STATIC) {
                question.reviewed
            } else {
                question.reviewed && resolved.reviewed
            }
            resolved.copy(
                reviewed = isReviewed,
                verificationLevel = question.verificationLevel.ifBlank { "UNVERIFIED" },
            )
        }.getOrNull()
    }
}
