"""AST-whitelisted SymPy math solver (ADR 0020).

Never invokes Python ``eval()`` or ``sympy.sympify()`` on untrusted input.
"""

from __future__ import annotations

import ast
import math
from collections.abc import Callable
from dataclasses import dataclass
from typing import Any, Literal

import sympy

MathOperation = Literal["evaluate", "simplify", "factor", "expand", "solve", "differentiate", "integrate"]

MAX_EXPRESSION_LENGTH = 200
MAX_AST_NODES = 64
MAX_EXPONENT = 12
MAX_LITERAL_ABS = 1_000_000_000

ALLOWED_SYMBOLS: frozenset[str] = frozenset({"x", "y", "z", "t", "a", "b", "c"})

_ALLOWED_CONSTANTS: dict[str, Any] = {
    "pi": sympy.pi,
    "e": sympy.E,
    "E": sympy.E,
}

_ALLOWED_FUNCTIONS: dict[str, Callable[[Any], Any]] = {
    "sin": sympy.sin,
    "cos": sympy.cos,
    "tan": sympy.tan,
    "sqrt": sympy.sqrt,
    "log": sympy.log,
    "exp": sympy.exp,
    "abs": sympy.Abs,
    "Abs": sympy.Abs,
}


class MathSolveError(ValueError):
    """Raised when an expression violates safety guardrails or cannot be solved."""


@dataclass(frozen=True)
class MathSolveResult:
    """Deterministic symbolic result returned by :func:`solve_math`."""

    operation: MathOperation
    input_expression: str
    variable: str | None
    result: str
    latex: str
    steps: tuple[str, ...]


def solve_math(
    expression: str,
    operation: MathOperation = "solve",
    variable: str | None = None,
) -> MathSolveResult:
    """Safely parse and process a math expression with SymPy."""
    cleaned = expression.strip()
    if not cleaned:
        raise MathSolveError("Expression must not be empty.")
    if len(cleaned) > MAX_EXPRESSION_LENGTH:
        raise MathSolveError(f"Expression exceeds {MAX_EXPRESSION_LENGTH} characters.")
    if variable is not None and variable not in ALLOWED_SYMBOLS:
        raise MathSolveError(f"Unsupported variable '{variable}'.")

    normalized = cleaned.replace("^", "**")
    if operation == "solve":
        return _handle_solve(cleaned, normalized, variable)

    if "=" in normalized:
        raise MathSolveError(f"Operation '{operation}' expects an expression without '='.")
    expr = _parse_safe_expr(normalized)
    if operation == "evaluate":
        return _handle_evaluate(cleaned, expr)
    if operation == "simplify":
        return _handle_simplify(cleaned, expr)
    if operation == "factor":
        return _handle_factor(cleaned, expr)
    if operation == "expand":
        return _handle_expand(cleaned, expr)
    if operation == "differentiate":
        target = _select_variable(expr, variable)
        diff_expr = sympy.simplify(sympy.diff(expr, target))
        return MathSolveResult(
            operation=operation,
            input_expression=cleaned,
            variable=str(target),
            result=str(diff_expr),
            latex=sympy.latex(diff_expr),
            steps=(
                f"Differentiate with respect to {target}: {sympy.sstr(expr)}",
                f"Result: {diff_expr}",
            ),
        )
    if operation == "integrate":
        target = _select_variable(expr, variable)
        int_expr = sympy.integrate(expr, target)
        return MathSolveResult(
            operation=operation,
            input_expression=cleaned,
            variable=str(target),
            result=f"{int_expr} + C",
            latex=f"{sympy.latex(int_expr)} + C",
            steps=(
                f"Integrate with respect to {target}: {sympy.sstr(expr)}",
                f"Result: {int_expr} + C",
            ),
        )
    raise MathSolveError(f"Unsupported operation '{operation}'.")


def _handle_evaluate(cleaned: str, expr: Any) -> MathSolveResult:
    simplified = sympy.simplify(expr)
    if simplified.free_symbols:
        return MathSolveResult(
            operation="evaluate",
            input_expression=cleaned,
            variable=None,
            result=str(simplified),
            latex=sympy.latex(simplified),
            steps=(f"Expression: {cleaned}", f"Simplified: {simplified}"),
        )
    exact = str(simplified)
    approx = sympy.N(simplified, 8)
    steps = [f"Expression: {cleaned}", f"Exact value: {exact}"]
    if str(approx) != exact and not simplified.is_Integer:
        steps.append(f"Approximate: {approx}")
    return MathSolveResult(
        operation="evaluate",
        input_expression=cleaned,
        variable=None,
        result=exact,
        latex=sympy.latex(simplified),
        steps=tuple(steps),
    )


def _handle_simplify(cleaned: str, expr: Any) -> MathSolveResult:
    simplified = sympy.simplify(expr)
    return MathSolveResult(
        operation="simplify",
        input_expression=cleaned,
        variable=None,
        result=str(simplified),
        latex=sympy.latex(simplified),
        steps=(f"Expression: {cleaned}", f"Simplified: {simplified}"),
    )


def _handle_factor(cleaned: str, expr: Any) -> MathSolveResult:
    factored = sympy.factor(expr)
    return MathSolveResult(
        operation="factor",
        input_expression=cleaned,
        variable=None,
        result=str(factored),
        latex=sympy.latex(factored),
        steps=(f"Expression: {cleaned}", f"Factored: {factored}"),
    )


def _handle_expand(cleaned: str, expr: Any) -> MathSolveResult:
    expanded = sympy.expand(expr)
    return MathSolveResult(
        operation="expand",
        input_expression=cleaned,
        variable=None,
        result=str(expanded),
        latex=sympy.latex(expanded),
        steps=(f"Expression: {cleaned}", f"Expanded: {expanded}"),
    )


def _handle_solve(cleaned: str, normalized: str, variable: str | None) -> MathSolveResult:
    parts = normalized.split("=")
    if len(parts) > 2:
        raise MathSolveError("Equation must contain at most one '=' sign.")
    if len(parts) == 2:
        lhs = _parse_safe_expr(parts[0])
        rhs = _parse_safe_expr(parts[1])
        equation = sympy.Eq(lhs, rhs)
        target = _select_variable(lhs - rhs, variable)
        display_eq = f"{lhs} = {rhs}"
    else:
        expr = _parse_safe_expr(parts[0])
        equation = sympy.Eq(expr, 0)
        target = _select_variable(expr, variable)
        display_eq = f"{expr} = 0"

    solutions = sympy.solve(equation, target)
    if not solutions:
        return MathSolveResult(
            operation="solve",
            input_expression=cleaned,
            variable=str(target),
            result="No solution",
            latex=r"\text{No solution}",
            steps=(f"Equation: {display_eq}", f"No symbolic solution found for {target}."),
        )
    formatted_parts = [f"{target} = {sol}" for sol in solutions]
    latex_parts = [f"{sympy.latex(target)} = {sympy.latex(sol)}" for sol in solutions]
    return MathSolveResult(
        operation="solve",
        input_expression=cleaned,
        variable=str(target),
        result=", ".join(formatted_parts),
        latex=r", \; ".join(latex_parts),
        steps=(
            f"Equation: {display_eq}",
            f"Solve for {target}",
            f"Solution: {', '.join(formatted_parts)}",
        ),
    )


def _select_variable(expr: Any, requested: str | None) -> Any:
    if requested is not None:
        return sympy.Symbol(requested)
    free = sorted(expr.free_symbols, key=str)
    if not free:
        return sympy.Symbol("x")
    if sympy.Symbol("x") in free:
        return sympy.Symbol("x")
    if len(free) == 1:
        return free[0]
    raise MathSolveError("Specify 'variable' when multiple variables appear in the expression.")


def _parse_safe_expr(raw: str) -> Any:
    text = raw.strip()
    if not text:
        raise MathSolveError("Expression must not be empty.")
    try:
        tree = ast.parse(text, mode="eval")
    except SyntaxError as exc:
        raise MathSolveError(f"Invalid math syntax: {exc.msg}.") from exc
    node_count = sum(1 for _ in ast.walk(tree))
    if node_count > MAX_AST_NODES:
        raise MathSolveError(f"Expression exceeds complexity limit ({MAX_AST_NODES} nodes).")
    return _eval_node(tree.body)


def _eval_node(node: ast.AST) -> Any:
    if isinstance(node, ast.Constant):
        return _eval_constant(node)
    if isinstance(node, ast.Name):
        if node.id in _ALLOWED_CONSTANTS:
            return _ALLOWED_CONSTANTS[node.id]
        if node.id in ALLOWED_SYMBOLS:
            return sympy.Symbol(node.id)
        raise MathSolveError(f"Unsupported symbol '{node.id}'.")
    if isinstance(node, ast.UnaryOp):
        operand = _eval_node(node.operand)
        if isinstance(node.op, ast.UAdd):
            return operand
        if isinstance(node.op, ast.USub):
            return -operand
        raise MathSolveError("Unsupported unary operator.")
    if isinstance(node, ast.BinOp):
        return _eval_binop(node)
    if isinstance(node, ast.Call):
        return _eval_call(node)
    raise MathSolveError("Unsupported syntax in expression.")


def _eval_constant(node: ast.Constant) -> Any:
    value = node.value
    if isinstance(value, bool) or not isinstance(value, (int, float)):
        raise MathSolveError("Only numeric constants are allowed.")
    if not math.isfinite(float(value)) or abs(float(value)) > MAX_LITERAL_ABS:
        raise MathSolveError("Numeric constant is out of range.")
    if isinstance(value, int):
        return sympy.Integer(value)
    return sympy.Rational(str(value))


def _eval_binop(node: ast.BinOp) -> Any:
    left = _eval_node(node.left)
    if isinstance(node.op, ast.Pow):
        exponent = _extract_bounded_exponent(node.right)
        return left**exponent
    right = _eval_node(node.right)
    if isinstance(node.op, ast.Add):
        return left + right
    if isinstance(node.op, ast.Sub):
        return left - right
    if isinstance(node.op, ast.Mult):
        return left * right
    if isinstance(node.op, ast.Div):
        if right == 0:
            raise MathSolveError("Division by zero is not allowed.")
        return left / right
    raise MathSolveError("Unsupported binary operator.")


def _extract_bounded_exponent(node: ast.AST) -> Any:
    if isinstance(node, ast.UnaryOp) and isinstance(node.op, (ast.UAdd, ast.USub)):
        inner = _extract_bounded_exponent(node.operand)
        return inner if isinstance(node.op, ast.UAdd) else -inner
    if not isinstance(node, ast.Constant) or isinstance(node.value, bool):
        raise MathSolveError("Exponent must be a bounded numeric constant.")
    if not isinstance(node.value, (int, float)) or not math.isfinite(float(node.value)):
        raise MathSolveError("Exponent must be a bounded numeric constant.")
    if abs(float(node.value)) > MAX_EXPONENT:
        raise MathSolveError(f"Exponent exceeds maximum allowed magnitude ({MAX_EXPONENT}).")
    return sympy.Integer(node.value) if isinstance(node.value, int) else sympy.Rational(str(node.value))


def _eval_call(node: ast.Call) -> Any:
    if not isinstance(node.func, ast.Name) or node.keywords or len(node.args) != 1:
        raise MathSolveError("Only single-argument allow-listed math functions are permitted.")
    fn = _ALLOWED_FUNCTIONS.get(node.func.id)
    if fn is None:
        raise MathSolveError(f"Unsupported function '{node.func.id}'.")
    return fn(_eval_node(node.args[0]))
