package id.projectLatihan.skdmaster.domain.engine.template

import id.projectLatihan.skdmaster.core.RandomProvider
import id.projectLatihan.skdmaster.domain.engine.PoolProvider
import id.projectLatihan.skdmaster.domain.engine.expr.EvalValue
import id.projectLatihan.skdmaster.domain.engine.expr.ExprEvaluator
import id.projectLatihan.skdmaster.domain.engine.expr.Rational
import id.projectLatihan.skdmaster.domain.engine.expr.ValueFormatter
import id.projectLatihan.skdmaster.domain.model.QuestionKind
import id.projectLatihan.skdmaster.domain.model.RawQuestionJson
import id.projectLatihan.skdmaster.domain.model.ResolvedOption
import id.projectLatihan.skdmaster.domain.model.ResolvedQuestion
import id.projectLatihan.skdmaster.domain.model.SubCategory
import id.projectLatihan.skdmaster.domain.model.TestCategory
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random

/**
 * Deterministic TEMPLATE question engine backed by exact BigInteger Rational math.
 * - Resamples up to 200 times if constraints fail or answer does not fit its format.
 * - Drops invalid/duplicate distractors individually and backfills plausible unique distractors.
 * - Independently verifies answer evaluation and uniqueness before returning.
 */
class TemplateEngine(
    private val randomProvider: RandomProvider,
    private val poolProvider: PoolProvider,
) {
    fun resolve(raw: RawQuestionJson, seed: Long): ResolvedQuestion? {
        val category = runCatching { TestCategory.valueOf(raw.category.trim().uppercase()) }.getOrNull() ?: return null
        val subCategory = SubCategory.fromCodeOrNull(raw.subCategory) ?: return null
        val stemTemplate = raw.stem?.takeIf { it.isNotBlank() } ?: return null
        val answerObj = raw.answer ?: return null
        val answerExpr = answerObj["value"]?.jsonPrimitive?.content ?: return null
        val answerFormat = answerObj["format"]?.jsonPrimitive?.content ?: "int"
        val answerUnit = answerObj["unit"]?.jsonPrimitive?.content.orEmpty()

        val rng = randomProvider.create(seed)

        for (attempt in 0 until MAX_RESAMPLE_ATTEMPTS) {
            val env = sampleParameters(raw.params, rng) ?: continue
            if (!computeDerived(raw.derived, env)) continue
            if (!checkConstraints(raw.constraints, env)) continue

            val answerEval = runCatching { ExprEvaluator.eval(answerExpr, env) }.getOrNull() ?: continue
            val formattedCore = ValueFormatter.format(answerEval, answerFormat) ?: continue
            val answerText = attachUnit(formattedCore, answerUnit)

            // Collect valid unique distractors; drop only defective ones
            val distractorTexts = linkedSetOf<String>()
            for (dObj in raw.distractors) {
                if (distractorTexts.size >= 4) break
                val dExpr = dObj["value"]?.jsonPrimitive?.content ?: continue
                val dFmt = dObj["format"]?.jsonPrimitive?.content ?: answerFormat
                val dUnit = dObj["unit"]?.jsonPrimitive?.content ?: answerUnit
                val dVal = runCatching { ExprEvaluator.eval(dExpr, env) }.getOrNull() ?: continue
                val dCore = ValueFormatter.format(dVal, dFmt) ?: continue
                val dText = attachUnit(dCore, dUnit)
                if (dText != answerText && dText.isNotBlank()) {
                    distractorTexts.add(dText)
                }
            }

            // Auto-fill missing distractors cleanly without throwing away the question
            if (distractorTexts.size < 4 && answerEval is EvalValue.Num) {
                fillAutoDistractors(
                    answerVal = answerEval.value,
                    answerText = answerText,
                    format = answerFormat,
                    unit = answerUnit,
                    out = distractorTexts,
                    rng = rng,
                )
            }
            if (distractorTexts.size < 4) continue

            val renderedStem = interpolate(stemTemplate, env) ?: continue
            val renderedPassage = raw.passage?.let { interpolate(it, env) ?: return@let null }
            val renderedExplanation = interpolate(raw.explanation, env) ?: continue
            if (renderedStem.contains('{') || renderedExplanation.contains('{')) continue

            val options = buildList {
                add(ResolvedOption(id = "ans", text = answerText, score = 5))
                distractorTexts.take(4).forEachIndexed { idx, txt ->
                    add(ResolvedOption(id = "d${idx + 1}", text = txt, score = 0))
                }
            }.let { list -> if (raw.shuffleOptions) list.shuffled(rng) else list }

            // Independent verification pass: re-evaluate answer expression directly from env
            if (!verifyTemplateOutput(answerExpr, answerFormat, answerUnit, env, options)) continue

            return ResolvedQuestion(
                questionId = raw.id,
                kind = QuestionKind.TEMPLATE,
                category = category,
                subCategory = subCategory,
                difficulty = raw.difficulty.coerceIn(1, 3),
                passage = renderedPassage,
                stem = renderedStem,
                options = options,
                explanation = renderedExplanation,
                sourceNote = raw.sourceNote,
                reviewed = raw.reviewed,
            )
        }
        return null
    }

    private fun verifyTemplateOutput(
        answerExpr: String,
        answerFormat: String,
        answerUnit: String,
        env: Map<String, EvalValue>,
        options: List<ResolvedOption>,
    ): Boolean {
        if (options.size != 5) return false
        if (options.map { it.text }.toSet().size != 5) return false
        val recomputed = runCatching { ExprEvaluator.eval(answerExpr, env) }.getOrNull() ?: return false
        val expectedText = ValueFormatter.format(recomputed, answerFormat)?.let { attachUnit(it, answerUnit) }
            ?: return false
        val matching = options.filter { it.text == expectedText }
        return matching.size == 1 && matching.first().score == 5 && options.count { it.score == 5 } == 1
    }

    private fun sampleParameters(
        params: Map<String, JsonObject>,
        rng: Random,
    ): MutableMap<String, EvalValue>? {
        val env = LinkedHashMap<String, EvalValue>()
        for ((name, spec) in params) {
            val type = spec["type"]?.jsonPrimitive?.content?.lowercase() ?: return null
            when (type) {
                "int" -> {
                    val min = spec["min"]?.jsonPrimitive?.intOrNull ?: return null
                    val max = spec["max"]?.jsonPrimitive?.intOrNull ?: return null
                    val step = (spec["step"]?.jsonPrimitive?.intOrNull ?: 1).coerceAtLeast(1)
                    if (max < min) return null
                    val steps = ((max - min) / step) + 1
                    val picked = min + rng.nextInt(steps) * step
                    env[name] = EvalValue.Num(Rational.of(picked))
                }
                "choice" -> {
                    val values = extractChoiceValues(spec) ?: return null
                    val distinctFrom = (spec["distinctFrom"] as? JsonArray)
                        ?.mapNotNull { it.jsonPrimitive.content }
                        .orEmpty()
                    val excluded = distinctFrom.mapNotNull { key ->
                        when (val v = env[key]) {
                            is EvalValue.Str -> v.value
                            is EvalValue.Num -> v.value.toString()
                            else -> null
                        }
                    }.toSet()
                    val available = values.filter { it !in excluded }
                    if (available.isEmpty()) return null
                    val chosen = available[rng.nextInt(available.size)]
                    val numeric = chosen.toLongOrNull()
                    env[name] = if (numeric != null && spec["asNumber"]?.jsonPrimitive?.content == "true") {
                        EvalValue.Num(Rational.of(numeric))
                    } else {
                        EvalValue.Str(chosen)
                    }
                }
                else -> return null
            }
        }
        return env
    }

    private fun extractChoiceValues(spec: JsonObject): List<String>? {
        val poolName = spec["pool"]?.jsonPrimitive?.content
        if (!poolName.isNullOrBlank()) {
            return poolProvider.getPool(poolName).takeIf { it.isNotEmpty() }
        }
        val inline = spec["values"] as? JsonArray ?: return null
        return inline.map { it.jsonPrimitive.content }.takeIf { it.isNotEmpty() }
    }

    private fun computeDerived(
        derived: Map<String, String>,
        env: MutableMap<String, EvalValue>,
    ): Boolean {
        for ((name, expr) in derived) {
            val value = runCatching { ExprEvaluator.eval(expr, env) }.getOrNull() ?: return false
            env[name] = value
        }
        return true
    }

    private fun checkConstraints(
        constraints: List<String>,
        env: Map<String, EvalValue>,
    ): Boolean {
        for (cond in constraints) {
            val ok = runCatching { ExprEvaluator.evalBool(cond, env) }.getOrNull() ?: return false
            if (!ok) return false
        }
        return true
    }

    private fun fillAutoDistractors(
        answerVal: Rational,
        answerText: String,
        format: String,
        unit: String,
        out: MutableSet<String>,
        rng: Random,
    ) {
        val fmt = format.trim().lowercase()
        val step: Rational = when {
            fmt == "clock" -> Rational.of(30)
            fmt == "rupiah" -> Rational.of(if (answerVal >= Rational.of(10_000)) 5_000L else 1_000L)
            fmt == "percent" -> Rational.of(5, 100)
            fmt == "fraction" -> Rational.of(1, answerVal.den.toInt().coerceIn(2, 12))
            fmt.startsWith("decimal:") -> Rational.of(1, 2)
            else -> {
                val mag = answerVal.abs()
                when {
                    mag >= Rational.of(100) -> Rational.of(10)
                    mag >= Rational.of(30) -> Rational.of(5)
                    else -> Rational.ONE
                }
            }
        }
        val allowNegative = fmt != "clock" && fmt != "rupiah" && answerVal.isNegative
        val desiredRank = rng.nextInt(5)
        val neededTotal = (4 - out.size).coerceAtLeast(0)
        if (neededTotal == 0) return

        val belowTarget = desiredRank.coerceAtMost(neededTotal)
        var addedBelow = 0
        for (k in 1..20) {
            if (addedBelow >= belowTarget) break
            val cand = answerVal - step * Rational.of(k)
            if (!allowNegative && cand.isNegative) break
            val formatted = ValueFormatter.format(EvalValue.Num(cand), format) ?: continue
            val text = attachUnit(formatted, unit)
            if (text != answerText && text.isNotBlank() && out.add(text)) addedBelow++
        }
        val aboveTarget = neededTotal - addedBelow
        var addedAbove = 0
        for (k in 1..24) {
            if (addedAbove >= aboveTarget) break
            val cand = answerVal + step * Rational.of(k)
            val formatted = ValueFormatter.format(EvalValue.Num(cand), format) ?: continue
            val text = attachUnit(formatted, unit)
            if (text != answerText && text.isNotBlank() && out.add(text)) addedAbove++
        }
        // Fallback fill if upper/lower bound exhausted
        for (k in 1..24) {
            if (out.size >= 4) break
            val cand = answerVal + Rational.of(k)
            val formatted = ValueFormatter.format(EvalValue.Num(cand), format) ?: continue
            val text = attachUnit(formatted, unit)
            if (text != answerText && text.isNotBlank()) out.add(text)
        }
    }

    private fun interpolate(template: String, env: Map<String, EvalValue>): String? {
        var failed = false
        val rendered = INTERPOLATION_REGEX.replace(template) { match ->
            val inner = match.groupValues[1].trim()
            val evaluated = runCatching { ExprEvaluator.eval(inner, env) }.getOrNull()
            if (evaluated == null) {
                failed = true
                match.value
            } else {
                when (evaluated) {
                    is EvalValue.Str -> evaluated.value
                    is EvalValue.Num -> evaluated.value.toString()
                    is EvalValue.Bool -> evaluated.value.toString()
                }
            }
        }
        return if (failed) null else rendered
    }

    private fun attachUnit(core: String, unit: String): String =
        if (unit.isBlank()) core else "$core $unit"

    companion object {
        const val MAX_RESAMPLE_ATTEMPTS = 200
        private val INTERPOLATION_REGEX = Regex("""\{([^{}]+)\}""")
    }
}
