"""Tests for AST-whitelisted SymPy math solver (ADR 0020)."""

from __future__ import annotations

import pytest

from chalkmate_tools import MAX_EXPRESSION_LENGTH, MathSolveError, solve_math


def test_solve_linear_equation() -> None:
    res = solve_math("2*x + 5 = 17", operation="solve")
    assert res.variable == "x"
    assert res.result == "x = 6"
    assert res.latex == "x = 6"
    assert len(res.steps) == 3


def test_solve_quadratic_equation_with_caret() -> None:
    res = solve_math("x^2 - 5*x + 6 = 0", operation="solve")
    assert res.result == "x = 2, x = 3"
    assert "x = 2" in res.latex and "x = 3" in res.latex


def test_solve_without_equals_assumes_zero() -> None:
    res = solve_math("x - 4", operation="solve")
    assert res.result == "x = 4"


def test_simplify_expression() -> None:
    res = solve_math("(x^2 - 1)/(x - 1)", operation="simplify")
    assert res.result == "x + 1"


def test_factor_and_expand_expressions() -> None:
    factored = solve_math("x^2 - 5*x + 6", operation="factor")
    assert factored.operation == "factor"
    assert factored.result == "(x - 3)*(x - 2)"
    assert "x - 3" in factored.latex and "x - 2" in factored.latex

    expanded = solve_math("(x + 2)^2", operation="expand")
    assert expanded.operation == "expand"
    assert expanded.result == "x**2 + 4*x + 4"
    assert "x^{2}" in expanded.latex

    with pytest.raises(MathSolveError, match="without '='"):
        solve_math("x^2 - 1 = 0", operation="factor")
    with pytest.raises(MathSolveError, match="without '='"):
        solve_math("(x + 1)^2 = 0", operation="expand")


def test_evaluate_exact_rational() -> None:
    res = solve_math("1/2 + 1/3", operation="evaluate")
    assert res.result == "5/6"
    assert r"\frac{5}{6}" in res.latex
    assert any("Approximate" in step for step in res.steps)


def test_differentiate_and_integrate() -> None:
    diff = solve_math("x^3 + 2*x", operation="differentiate", variable="x")
    assert diff.result == "3*x**2 + 2"
    integ = solve_math("3*x^2 + 2", operation="integrate", variable="x")
    assert integ.result == "x**3 + 2*x + C"


def test_multivariable_requires_variable_for_solve() -> None:
    with pytest.raises(MathSolveError, match="Specify 'variable'"):
        solve_math("a*y + b = 0", operation="solve")
    res = solve_math("a*y + b = 0", operation="solve", variable="y")
    assert res.result == "y = -b/a"


@pytest.mark.parametrize(
    "bad_expr",
    [
        "",
        "__import__('os').system('echo hi')",
        "x.real",
        "lambda x: x",
        "eval('1+1')",
        "2**100",
        "x**x",
        "1/0",
        "x = 1 = 2",
        "unknown_fn(x)",
        "foo + 1",
        "1" * (MAX_EXPRESSION_LENGTH + 1),
        "+".join(["1"] * 70),
    ],
)
def test_rejects_unsafe_or_invalid_inputs(bad_expr: str) -> None:
    with pytest.raises(MathSolveError):
        solve_math(bad_expr, operation="solve")
