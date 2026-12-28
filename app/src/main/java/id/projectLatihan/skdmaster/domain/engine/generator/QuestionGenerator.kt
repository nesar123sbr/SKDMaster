package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion

data class ResolveContext(
    val isLiveTest: Boolean = false,
    val preferredPatternIndex: Int? = null,
)

interface QuestionGenerator {
    val name: String
    fun generate(
        raw: RawQuestionJson,
        seed: Long,
        context: ResolveContext = ResolveContext(),
    ): ResolvedQuestion?
}

class GeneratorRegistry(
    generators: List<QuestionGenerator>,
) {
    private val byName: Map<String, QuestionGenerator> = generators.associateBy { it.name }

    fun get(name: String): QuestionGenerator? = byName[name]

    fun registeredNames(): Set<String> = byName.keys
}
