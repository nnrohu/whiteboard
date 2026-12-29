package com.chalkmate.core.domain.internal

import com.chalkmate.core.domain.api.AngleUnit
import com.chalkmate.core.domain.api.MathExpressionEvaluator
import com.chalkmate.core.domain.api.MathExpressionException
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private const val HALF_CIRCLE_DEG: Double = 180.0
private const val RAD_PER_DEG: Double = PI / HALF_CIRCLE_DEG
private const val DEG_PER_RAD: Double = HALF_CIRCLE_DEG / PI
private const val ASYMPTOTE_EPSILON: Double = 1e-12

private val CONSTANTS: Map<String, Double> = mapOf("pi" to PI, "e" to kotlin.math.E)
private val ADD_SUB_OPS: Set<Char> = setOf('+', '-')
private val MUL_DIV_OPS: Set<Char> = setOf('*', '/', '%')

private fun toRad(arg: Double, angleUnit: AngleUnit): Double =
    if (angleUnit == AngleUnit.DEG) arg * RAD_PER_DEG else arg

private fun fromRad(rad: Double, angleUnit: AngleUnit): Double =
    if (angleUnit == AngleUnit.DEG) rad * DEG_PER_RAD else rad

private val MATH_FUNCTIONS: Map<String, (Double, AngleUnit) -> Double> = mapOf(
    "sin" to { arg, unit -> sin(toRad(arg, unit)) },
    "cos" to { arg, unit -> cos(toRad(arg, unit)) },
    "tan" to { arg, unit ->
        val rad = toRad(arg, unit)
        if (abs(cos(rad)) < ASYMPTOTE_EPSILON) Double.NaN else tan(rad)
    },
    "asin" to { arg, unit -> fromRad(asin(arg), unit) },
    "acos" to { arg, unit -> fromRad(acos(arg), unit) },
    "atan" to { arg, unit -> fromRad(atan(arg), unit) },
    "sqrt" to { arg, _ -> sqrt(arg) },
    "abs" to { arg, _ -> abs(arg) },
    "ln" to { arg, _ -> ln(arg) },
    "log10" to { arg, _ -> log10(arg) },
    "log" to { arg, _ -> log10(arg) },
    "exp" to { arg, _ -> exp(arg) },
    "floor" to { arg, _ -> floor(arg) },
    "ceil" to { arg, _ -> ceil(arg) },
)

private fun checkExprDepth(depth: Int) {
    if (depth > MathExpressionEvaluator.MAX_DEPTH) {
        throw MathExpressionException("Expression nesting exceeds ${MathExpressionEvaluator.MAX_DEPTH}.")
    }
}

internal sealed interface MathExprNode {
    data class NumberNode(val value: Double) : MathExprNode
    data class VariableNode(val name: String) : MathExprNode
    data class UnaryNode(val op: Char, val arg: MathExprNode) : MathExprNode
    data class BinaryNode(val op: Char, val left: MathExprNode, val right: MathExprNode) : MathExprNode
    data class CallNode(val name: String, val arg: MathExprNode) : MathExprNode
}

internal class MathExprParser(private val input: String) {
    private var pos: Int = 0
    private var nodeCount: Int = 0
    val referencedVariables: MutableSet<String> = linkedSetOf()

    fun parse(): MathExprNode {
        val node = parseExpression(depth = 1)
        skipWhitespace()
        if (pos < input.length) {
            throw MathExpressionException("Unexpected token '${input[pos]}' at position $pos.")
        }
        return node
    }

    private fun parseExpression(depth: Int): MathExprNode =
        parseBinary(depth, ADD_SUB_OPS) { d -> parseBinary(d, MUL_DIV_OPS, ::parseUnary) }

    private fun parseBinary(depth: Int, ops: Set<Char>, next: (Int) -> MathExprNode): MathExprNode {
        checkExprDepth(depth)
        var left = next(depth)
        while (true) {
            skipWhitespace()
            val op = input.getOrNull(pos)
            if (op != null && op in ops) {
                pos++
                left = track(MathExprNode.BinaryNode(op, left, next(depth)))
            } else {
                break
            }
        }
        return left
    }

    // Unary minus binds looser than `^` so `-2^2 == -4` while `(-2)^2 == 4`.
    private fun parseUnary(depth: Int): MathExprNode {
        checkExprDepth(depth)
        skipWhitespace()
        val ch = input.getOrNull(pos)
        return if (ch == '+' || ch == '-') {
            pos++
            track(MathExprNode.UnaryNode(ch, parseUnary(depth + 1)))
        } else {
            parsePower(depth)
        }
    }

    private fun parsePower(depth: Int): MathExprNode {
        checkExprDepth(depth)
        val base = parsePrimary(depth)
        skipWhitespace()
        return if (input.getOrNull(pos) == '^') {
            pos++
            track(MathExprNode.BinaryNode('^', base, parseUnary(depth + 1)))
        } else {
            base
        }
    }

    private fun parsePrimary(depth: Int): MathExprNode {
        checkExprDepth(depth)
        skipWhitespace()
        val ch = input.getOrNull(pos) ?: throw MathExpressionException("Unexpected end of expression.")
        return when {
            ch == '(' -> parseParenthesized(depth + 1)
            ch.isDigit() || ch == '.' -> parseNumber()
            ch.isLetter() || ch == '_' -> parseIdentifierOrCall(depth + 1)
            else -> throw MathExpressionException("Unexpected character '$ch' at position $pos.")
        }
    }

    private fun parseParenthesized(depth: Int): MathExprNode {
        pos++
        val inner = parseExpression(depth)
        skipWhitespace()
        if (input.getOrNull(pos) != ')') throw MathExpressionException("Missing closing parenthesis ')'.")
        pos++
        return inner
    }

    private fun parseNumber(): MathExprNode {
        val start = pos
        while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) pos++
        val raw = input.substring(start, pos)
        val value = raw.toDoubleOrNull() ?: throw MathExpressionException("Invalid number '$raw'.")
        return track(MathExprNode.NumberNode(value))
    }

    private fun parseIdentifierOrCall(depth: Int): MathExprNode {
        val start = pos
        while (pos < input.length && (input[pos].isLetterOrDigit() || input[pos] == '_')) pos++
        val name = input.substring(start, pos).lowercase()
        skipWhitespace()
        return when {
            input.getOrNull(pos) == '(' -> {
                if (name !in MATH_FUNCTIONS) throw MathExpressionException("Unsupported function '$name'.")
                track(MathExprNode.CallNode(name, parseParenthesized(depth)))
            }

            name in CONSTANTS -> track(MathExprNode.NumberNode(CONSTANTS.getValue(name)))

            name in MathExpressionEvaluator.ALLOWED_VARIABLES -> {
                referencedVariables += name
                track(MathExprNode.VariableNode(name))
            }

            else -> throw MathExpressionException("Unknown symbol '$name'.")
        }
    }

    private fun skipWhitespace() {
        while (pos < input.length && input[pos].isWhitespace()) pos++
    }

    private fun track(node: MathExprNode): MathExprNode {
        nodeCount++
        if (nodeCount > MathExpressionEvaluator.MAX_NODES) {
            throw MathExpressionException("Expression exceeds ${MathExpressionEvaluator.MAX_NODES} nodes.")
        }
        return node
    }
}

internal fun evalMathNode(node: MathExprNode, vars: Map<String, Double>, angleUnit: AngleUnit): Double = when (node) {
    is MathExprNode.NumberNode -> node.value

    is MathExprNode.VariableNode -> vars[node.name] ?: Double.NaN

    is MathExprNode.UnaryNode -> {
        val arg = evalMathNode(node.arg, vars, angleUnit)
        if (node.op == '-') -arg else arg
    }

    is MathExprNode.BinaryNode -> evalBinary(
        op = node.op,
        left = evalMathNode(node.left, vars, angleUnit),
        right = evalMathNode(node.right, vars, angleUnit),
    )

    is MathExprNode.CallNode -> {
        val fn = MATH_FUNCTIONS[node.name] ?: return Double.NaN
        fn(evalMathNode(node.arg, vars, angleUnit), angleUnit)
    }
}

private fun evalBinary(op: Char, left: Double, right: Double): Double = when (op) {
    '+' -> left + right
    '-' -> left - right
    '*' -> left * right
    '/' -> if (abs(right) == 0.0) Double.NaN else left / right
    '%' -> if (abs(right) == 0.0) Double.NaN else left % right
    '^' -> if (abs(right) > MathExpressionEvaluator.MAX_EXPONENT_ABS) Double.NaN else left.pow(right)
    else -> Double.NaN
}
