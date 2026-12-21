package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion

interface QuestionGenerator {
    val name: String
    fun generate(raw: RawQuestionJson, seed: Long): ResolvedQuestion?
}

class GeneratorRegistry(
    generators: List<QuestionGenerator>,
) {
    private val byName: Map<String, QuestionGenerator> = generators.associateBy { it.name }

    fun get(name: String): QuestionGenerator? = byName[name]

    fun registeredNames(): Set<String> = byName.keys
}
