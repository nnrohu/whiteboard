# Chalkmate Backend Tools (`chalkmate-tools`)

Deterministic server-side helper library planned in [ADR 0005](../../docs/adr/0005-python-fastapi-backend.md) and governed by [ADR 0020](../../docs/adr/0020-sympy-math-solver-and-backend-tools.md).

## Math solver (`chalkmate_tools.math_solver`)

- Uses **SymPy** (`>= 1.14.0`, BSD-3-Clause) strictly behind a Python `ast.parse(..., mode="eval")` whitelist compiler (never `eval()` or unsafe `sympy.sympify()`).
- Operations: `evaluate`, `simplify`, `factor`, `expand`, `solve`, `differentiate`, `integrate`.
- Safety guardrails: `MAX_EXPRESSION_LENGTH = 200`, `MAX_AST_NODES = 64`, `MAX_EXPONENT = 12`, allow-listed symbols (`x, y, z, t, a, b, c`), constants (`pi`, `e`, `E`), and single-argument functions (`sin`, `cos`, `tan`, `sqrt`, `log`, `exp`, `abs`/`Abs`).

## Checks

```bash
uv sync
uv run ruff check .
uv run mypy
uv run pytest
```
