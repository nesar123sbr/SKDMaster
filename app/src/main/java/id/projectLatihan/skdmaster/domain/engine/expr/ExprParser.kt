package id.projectLatihan.skdmaster.domain.engine.expr

internal enum class TokenType {
    NUMBER,
    IDENT,
    PLUS,
    MINUS,
    STAR,
    SLASH,
    PERCENT,
    CARET,
    LPAREN,
    RPAREN,
    COMMA,
    EQ,
    NEQ,
    LT,
    LTE,
    GT,
    GTE,
    AND,
    OR,
    BANG,
    EOF,
}

internal data class Token(
    val type: TokenType,
    val text: String,
    val pos: Int,
)

internal sealed interface ExprNode {
    data class Num(val value: Rational) : ExprNode
    data class Var(val name: String) : ExprNode
    data class Unary(val op: TokenType, val operand: ExprNode) : ExprNode
    data class Binary(val op: TokenType, val left: ExprNode, val right: ExprNode) : ExprNode
    data class Call(val name: String, val args: List<ExprNode>) : ExprNode
}

/**
 * Hand-written Pratt expression parser with strict length, token, and nesting depth guards
 * to resist malicious or malformed expressions safely.
 */
internal class ExprParser private constructor(
    private val tokens: List<Token>,
) {
    private var idx = 0
    private var depth = 0

    private fun peek(): Token = tokens[idx]
    private fun advance(): Token = tokens[idx++]

    private fun parseExpression(minPrec: Int): ExprNode {
        depth++
        if (depth > MAX_AST_DEPTH) {
            throw ExprException("Ekspresi terlalu dalam (melebihi batas $MAX_AST_DEPTH).")
        }
        try {
            var left = parsePrefix()
            while (true) {
                val tok = peek()
                val prec = infixPrecedence(tok.type)
                if (prec < minPrec) break
                advance()
                val nextMinPrec = if (tok.type == TokenType.CARET) prec else prec + 1
                val right = parseExpression(nextMinPrec)
                left = ExprNode.Binary(tok.type, left, right)
            }
            return left
        } finally {
            depth--
        }
    }

    private fun parsePrefix(): ExprNode {
        val tok = advance()
        return when (tok.type) {
            TokenType.NUMBER -> ExprNode.Num(Rational.parseDecimal(tok.text))
            TokenType.IDENT -> {
                if (peek().type == TokenType.LPAREN) {
                    advance() // '('
                    val args = mutableListOf<ExprNode>()
                    if (peek().type != TokenType.RPAREN) {
                        while (true) {
                            args.add(parseExpression(0))
                            if (args.size > MAX_FUNC_ARGS) {
                                throw ExprException("Terlalu banyak argumen fungsi '${tok.text}'.")
                            }
                            if (peek().type == TokenType.COMMA) {
                                advance()
                            } else {
                                break
                            }
                        }
                    }
                    expect(TokenType.RPAREN)
                    ExprNode.Call(tok.text, args)
                } else {
                    ExprNode.Var(tok.text)
                }
            }
            TokenType.MINUS, TokenType.PLUS, TokenType.BANG -> {
                val operand = parseExpression(PREC_UNARY)
                ExprNode.Unary(tok.type, operand)
            }
            TokenType.LPAREN -> {
                val inner = parseExpression(0)
                expect(TokenType.RPAREN)
                inner
            }
            else -> throw ExprException("Token tak terduga '${tok.text}' di posisi ${tok.pos}.")
        }
    }

    private fun expect(expected: TokenType) {
        val tok = advance()
        if (tok.type != expected) {
            throw ExprException("Diharapkan $expected, ditemukan '${tok.text}' di posisi ${tok.pos}.")
        }
    }

    private fun infixPrecedence(type: TokenType): Int = when (type) {
        TokenType.OR -> 1
        TokenType.AND -> 2
        TokenType.EQ, TokenType.NEQ -> 3
        TokenType.LT, TokenType.LTE, TokenType.GT, TokenType.GTE -> 4
        TokenType.PLUS, TokenType.MINUS -> 5
        TokenType.STAR, TokenType.SLASH, TokenType.PERCENT -> 6
        TokenType.CARET -> 8 // right-associative, binds tighter than unary on right
        else -> -1
    }

    companion object {
        private const val PREC_UNARY = 7
        private const val MAX_EXPR_LENGTH = 512
        private const val MAX_TOKENS = 256
        private const val MAX_AST_DEPTH = 32
        private const val MAX_FUNC_ARGS = 16

        fun parse(input: String): ExprNode {
            if (input.isBlank()) throw ExprException("Ekspresi kosong.")
            if (input.length > MAX_EXPR_LENGTH) {
                throw ExprException("Ekspresi terlalu panjang (maks $MAX_EXPR_LENGTH karakter).")
            }
            val tokens = tokenize(input)
            val parser = ExprParser(tokens)
            val root = parser.parseExpression(0)
            if (parser.peek().type != TokenType.EOF) {
                throw ExprException("Token berlebih '${parser.peek().text}' di posisi ${parser.peek().pos}.")
            }
            return root
        }

        private fun tokenize(src: String): List<Token> {
            val out = ArrayList<Token>(32)
            var i = 0
            val n = src.length
            while (i < n) {
                if (out.size >= MAX_TOKENS) {
                    throw ExprException("Terlalu banyak token dalam ekspresi (maks $MAX_TOKENS).")
                }
                val c = src[i]
                if (c.isWhitespace()) {
                    i++
                    continue
                }
                val start = i
                when {
                    c.isDigit() -> {
                        var hasDot = false
                        while (i < n && (src[i].isDigit() || (src[i] == '.' && !hasDot))) {
                            if (src[i] == '.') hasDot = true
                            i++
                        }
                        out.add(Token(TokenType.NUMBER, src.substring(start, i), start))
                    }
                    c.isLetter() || c == '_' -> {
                        while (i < n && (src[i].isLetterOrDigit() || src[i] == '_')) {
                            i++
                        }
                        out.add(Token(TokenType.IDENT, src.substring(start, i), start))
                    }
                    c == '+' -> { out.add(Token(TokenType.PLUS, "+", start)); i++ }
                    c == '-' -> { out.add(Token(TokenType.MINUS, "-", start)); i++ }
                    c == '*' -> { out.add(Token(TokenType.STAR, "*", start)); i++ }
                    c == '/' -> { out.add(Token(TokenType.SLASH, "/", start)); i++ }
                    c == '%' -> { out.add(Token(TokenType.PERCENT, "%", start)); i++ }
                    c == '^' -> { out.add(Token(TokenType.CARET, "^", start)); i++ }
                    c == '(' -> { out.add(Token(TokenType.LPAREN, "(", start)); i++ }
                    c == ')' -> { out.add(Token(TokenType.RPAREN, ")", start)); i++ }
                    c == ',' -> { out.add(Token(TokenType.COMMA, ",", start)); i++ }
                    c == '=' && i + 1 < n && src[i + 1] == '=' -> {
                        out.add(Token(TokenType.EQ, "==", start)); i += 2
                    }
                    c == '!' && i + 1 < n && src[i + 1] == '=' -> {
                        out.add(Token(TokenType.NEQ, "!=", start)); i += 2
                    }
                    c == '!' -> { out.add(Token(TokenType.BANG, "!", start)); i++ }
                    c == '<' && i + 1 < n && src[i + 1] == '=' -> {
                        out.add(Token(TokenType.LTE, "<=", start)); i += 2
                    }
                    c == '<' -> { out.add(Token(TokenType.LT, "<", start)); i++ }
                    c == '>' && i + 1 < n && src[i + 1] == '=' -> {
                        out.add(Token(TokenType.GTE, ">=", start)); i += 2
                    }
                    c == '>' -> { out.add(Token(TokenType.GT, ">", start)); i++ }
                    c == '&' && i + 1 < n && src[i + 1] == '&' -> {
                        out.add(Token(TokenType.AND, "&&", start)); i += 2
                    }
                    c == '|' && i + 1 < n && src[i + 1] == '|' -> {
                        out.add(Token(TokenType.OR, "||", start)); i += 2
                    }
                    else -> throw ExprException("Karakter tidak dikenali '$c' di posisi $start.")
                }
            }
            out.add(Token(TokenType.EOF, "", n))
            return out
        }
    }
}
