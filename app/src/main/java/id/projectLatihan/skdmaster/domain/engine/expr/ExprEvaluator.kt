package id.projectLatihan.skdmaster.domain.engine.expr

sealed interface EvalValue {
    data class Num(val value: Rational) : EvalValue
    data class Bool(val value: Boolean) : EvalValue
    data class Str(val value: String) : EvalValue
}

object ExprEvaluator {

    fun eval(expression: String, env: Map<String, EvalValue> = emptyMap()): EvalValue {
        val ast = ExprParser.parse(expression)
        return evalNode(ast, env)
    }

    fun evalRational(expression: String, env: Map<String, EvalValue> = emptyMap()): Rational {
        return when (val v = eval(expression, env)) {
            is EvalValue.Num -> v.value
            else -> throw ExprException("Ekspresi '$expression' tidak menghasilkan bilangan.")
        }
    }

    fun evalBool(expression: String, env: Map<String, EvalValue> = emptyMap()): Boolean {
        return when (val v = eval(expression, env)) {
            is EvalValue.Bool -> v.value
            else -> throw ExprException("Ekspresi '$expression' tidak menghasilkan nilai logika.")
        }
    }

    private fun evalNode(node: ExprNode, env: Map<String, EvalValue>): EvalValue {
        return when (node) {
            is ExprNode.Num -> EvalValue.Num(node.value)
            is ExprNode.Var -> when (node.name) {
                "true" -> EvalValue.Bool(true)
                "false" -> EvalValue.Bool(false)
                else -> env[node.name]
                    ?: throw ExprException("Variabel tidak ditemukan: '${node.name}'.")
            }
            is ExprNode.Unary -> evalUnary(node, env)
            is ExprNode.Binary -> evalBinary(node, env)
            is ExprNode.Call -> evalCall(node, env)
        }
    }

    private fun evalUnary(node: ExprNode.Unary, env: Map<String, EvalValue>): EvalValue {
        val v = evalNode(node.operand, env)
        return when (node.op) {
            TokenType.MINUS -> EvalValue.Num(-requireNum(v, "unary -"))
            TokenType.PLUS -> EvalValue.Num(requireNum(v, "unary +"))
            TokenType.BANG -> EvalValue.Bool(!requireBool(v, "!"))
            else -> throw ExprException("Operator unary tidak dikenal: ${node.op}")
        }
    }

    private fun evalBinary(node: ExprNode.Binary, env: Map<String, EvalValue>): EvalValue {
        if (node.op == TokenType.AND) {
            val l = requireBool(evalNode(node.left, env), "&&")
            return EvalValue.Bool(l && requireBool(evalNode(node.right, env), "&&"))
        }
        if (node.op == TokenType.OR) {
            val l = requireBool(evalNode(node.left, env), "||")
            return EvalValue.Bool(l || requireBool(evalNode(node.right, env), "||"))
        }

        val left = evalNode(node.left, env)
        val right = evalNode(node.right, env)

        return when (node.op) {
            TokenType.PLUS -> EvalValue.Num(requireNum(left, "+") + requireNum(right, "+"))
            TokenType.MINUS -> EvalValue.Num(requireNum(left, "-") - requireNum(right, "-"))
            TokenType.STAR -> EvalValue.Num(requireNum(left, "*") * requireNum(right, "*"))
            TokenType.SLASH -> EvalValue.Num(requireNum(left, "/") / requireNum(right, "/"))
            TokenType.PERCENT -> EvalValue.Num(requireNum(left, "%") % requireNum(right, "%"))
            TokenType.CARET -> EvalValue.Num(requireNum(left, "^").pow(requireNum(right, "^")))
            TokenType.EQ -> EvalValue.Bool(valuesEqual(left, right))
            TokenType.NEQ -> EvalValue.Bool(!valuesEqual(left, right))
            TokenType.LT -> EvalValue.Bool(requireNum(left, "<") < requireNum(right, "<"))
            TokenType.LTE -> EvalValue.Bool(requireNum(left, "<=") <= requireNum(right, "<="))
            TokenType.GT -> EvalValue.Bool(requireNum(left, ">") > requireNum(right, ">"))
            TokenType.GTE -> EvalValue.Bool(requireNum(left, ">=") >= requireNum(right, ">="))
            else -> throw ExprException("Operator biner tidak dikenal: ${node.op}")
        }
    }

    private fun evalCall(node: ExprNode.Call, env: Map<String, EvalValue>): EvalValue {
        val args = node.args.map { evalNode(it, env) }
        fun numArg(i: Int): Rational = requireNum(args[i], node.name)
        fun expectArity(expected: Int) {
            if (args.size != expected) {
                throw ExprException("Fungsi '${node.name}' membutuhkan $expected argumen, diterima ${args.size}.")
            }
        }
        fun expectAtLeast(min: Int) {
            if (args.size < min) {
                throw ExprException("Fungsi '${node.name}' membutuhkan minimal $min argumen.")
            }
        }

        return when (node.name) {
            "abs" -> { expectArity(1); EvalValue.Num(numArg(0).abs()) }
            "round" -> { expectArity(1); EvalValue.Num(numArg(0).roundHalfUp()) }
            "floor" -> { expectArity(1); EvalValue.Num(numArg(0).floor()) }
            "ceil" -> { expectArity(1); EvalValue.Num(numArg(0).ceil()) }
            "sqrt" -> { expectArity(1); EvalValue.Num(numArg(0).exactSqrt()) }
            "pow" -> { expectArity(2); EvalValue.Num(numArg(0).pow(numArg(1))) }
            "gcd" -> { expectArity(2); EvalValue.Num(Rational.gcd(numArg(0), numArg(1))) }
            "lcm" -> { expectArity(2); EvalValue.Num(Rational.lcm(numArg(0), numArg(1))) }
            "mod" -> { expectArity(2); EvalValue.Num(numArg(0).modEuclid(numArg(1))) }
            "min" -> {
                expectAtLeast(2)
                var best = numArg(0)
                for (i in 1 until args.size) {
                    val cur = numArg(i)
                    if (cur < best) best = cur
                }
                EvalValue.Num(best)
            }
            "max" -> {
                expectAtLeast(2)
                var best = numArg(0)
                for (i in 1 until args.size) {
                    val cur = numArg(i)
                    if (cur > best) best = cur
                }
                EvalValue.Num(best)
            }
            // Formatting helpers usable inside template interpolation e.g. {clock(tiba)}
            "clock" -> {
                expectArity(1)
                val formatted = ValueFormatter.format(args[0], "clock")
                    ?: throw ExprException("Format clock gagal untuk ${args[0]}.")
                EvalValue.Str(formatted)
            }
            "rupiah" -> {
                expectArity(1)
                val formatted = ValueFormatter.format(args[0], "rupiah")
                    ?: throw ExprException("Format rupiah gagal untuk ${args[0]}.")
                EvalValue.Str(formatted)
            }
            "percent" -> {
                expectArity(1)
                val formatted = ValueFormatter.format(args[0], "percent")
                    ?: throw ExprException("Format percent gagal untuk ${args[0]}.")
                EvalValue.Str(formatted)
            }
            "fraction" -> {
                expectArity(1)
                val formatted = ValueFormatter.format(args[0], "fraction")
                    ?: throw ExprException("Format fraction gagal untuk ${args[0]}.")
                EvalValue.Str(formatted)
            }
            "int" -> {
                expectArity(1)
                val formatted = ValueFormatter.format(args[0], "int")
                    ?: throw ExprException("Format int gagal untuk ${args[0]}.")
                EvalValue.Str(formatted)
            }
            "decimal" -> {
                expectArity(2)
                val places = numArg(1).toIntExact()
                val formatted = ValueFormatter.format(args[0], "decimal:$places")
                    ?: throw ExprException("Format decimal:$places gagal untuk ${args[0]}.")
                EvalValue.Str(formatted)
            }
            else -> throw ExprException("Fungsi tidak dikenal: '${node.name}'.")
        }
    }

    private fun valuesEqual(a: EvalValue, b: EvalValue): Boolean = when {
        a is EvalValue.Num && b is EvalValue.Num -> a.value == b.value
        a is EvalValue.Bool && b is EvalValue.Bool -> a.value == b.value
        a is EvalValue.Str && b is EvalValue.Str -> a.value == b.value
        else -> false
    }

    private fun requireNum(v: EvalValue, ctx: String): Rational =
        (v as? EvalValue.Num)?.value ?: throw ExprException("Operasi '$ctx' membutuhkan angka.")

    private fun requireBool(v: EvalValue, ctx: String): Boolean =
        (v as? EvalValue.Bool)?.value ?: throw ExprException("Operasi '$ctx' membutuhkan boolean.")
}
