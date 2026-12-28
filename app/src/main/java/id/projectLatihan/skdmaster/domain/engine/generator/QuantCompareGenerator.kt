package id.projectLatihan.skdmaster.domain.engine.generator

import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.domain.engine.verify.QuantCompareVerifier
import id.projectLatihan.skdmaster.domain.engine.verify.QuantRelation
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory

class QuantCompareGenerator(
    private val randomProvider: RandomProvider,
) : QuestionGenerator {
    override val name: String = "numeric.quant_compare"

    override fun generate(raw: RawQuestionJson, seed: Long, context: ResolveContext): ResolvedQuestion? {
        val rng = randomProvider.create(seed)
        val diff = raw.difficulty.coerceIn(1, 3)
        // Balance A (P>Q), B (P<Q), C (P=Q), D (ND) near ~25% each so letter-position guessing fails.
        val desiredRelation = QuantRelation.entries[rng.nextInt(4)]
        repeat(160) { attempt ->
            val spec = when {
                desiredRelation == QuantRelation.EQUAL && attempt < 120 -> QuantCompareSpecs.buildBalancedEqualSpec(rng, diff)
                desiredRelation == QuantRelation.INDETERMINATE && attempt < 120 -> QuantCompareSpecs.buildBalancedIndeterminateSpec(rng, diff)
                else -> when (diff) {
                    1 -> when (rng.nextInt(6)) {
                        0 -> QuantCompareSpecs.buildConcreteComparison(rng)
                        1 -> QuantCompareSpecs.buildLinearPositiveDomain(rng)
                        2 -> QuantCompareSpecs.buildNegativeDomainVaried(rng)
                        3 -> QuantCompareSpecs.buildQuadraticVariedDomain(rng)
                        4 -> NumericExtraBuilders.buildQuantExtra(0, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                        else -> NumericExtraBuilders.buildQuantExtra(2, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                    }
                    2 -> when (rng.nextInt(7)) {
                        0 -> QuantCompareSpecs.buildConcreteComparison(rng)
                        1 -> QuantCompareSpecs.buildNegativeDomainVaried(rng)
                        2 -> QuantCompareSpecs.buildThreeDataComparison(rng, allowNegative = true)
                        3 -> QuantCompareSpecs.buildQuadraticVariedDomain(rng)
                        4 -> NumericExtraBuilders.buildQuantExtra(0, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                        5 -> NumericExtraBuilders.buildQuantExtra(1, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                        else -> NumericExtraBuilders.buildQuantExtra(2, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                    }
                    else -> when (rng.nextInt(7)) {
                        0 -> QuantCompareSpecs.buildNegativeDomainVaried(rng)
                        1 -> QuantCompareSpecs.buildQuadraticVariedDomain(rng)
                        2 -> QuantCompareSpecs.buildThreeDataComparison(rng, allowNegative = true)
                        3 -> QuantCompareSpecs.buildShiftedLinearDomain(rng)
                        4 -> NumericExtraBuilders.buildQuantExtra(0, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                        5 -> NumericExtraBuilders.buildQuantExtra(1, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                        else -> NumericExtraBuilders.buildQuantExtra(3, rng).let { QuantSpec(it.stem, it.pExpr, it.qExpr, it.domain, it.explanation) }
                    }
                }
            }
            val proved = QuantCompareVerifier.proveRelation(spec.pExpr, spec.qExpr, spec.domain) ?: return@repeat
            if (attempt < 120 && proved != desiredRelation) return@repeat
            val options = listOf(
                ResolvedOption("gt", "P > Q", if (proved == QuantRelation.GREATER) 5 else 0),
                ResolvedOption("lt", "P < Q", if (proved == QuantRelation.LESS) 5 else 0),
                ResolvedOption("eq", "P = Q", if (proved == QuantRelation.EQUAL) 5 else 0),
                ResolvedOption(
                    "nd",
                    "Hubungan P dan Q tidak dapat ditentukan",
                    if (proved == QuantRelation.INDETERMINATE) 5 else 0,
                ),
            )
            if (!QuantCompareVerifier.verify(spec.pExpr, spec.qExpr, spec.domain, options)) return@repeat

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.GENERATOR,
                category = TestCategory.TIU,
                subCategory = SubCategory.PERBANDINGAN_KUANTITATIF,
                difficulty = diff,
                stem = spec.stem,
                options = options,
                explanation = "${spec.explanation} Cara cepat: uji 2–3 angka ekstrem sesuai domain (termasuk pecahan 0 < x < 1 bila diizinkan) pada P − Q.",
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }
}
