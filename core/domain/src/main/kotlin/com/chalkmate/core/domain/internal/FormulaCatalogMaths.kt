package com.chalkmate.core.domain.internal

import com.chalkmate.core.domain.api.FormulaCard
import com.chalkmate.core.domain.api.FormulaSubject.MATHEMATICS
import com.chalkmate.core.domain.api.MathOperation.DIFFERENTIATE
import com.chalkmate.core.domain.api.MathOperation.EXPAND
import com.chalkmate.core.domain.api.MathOperation.FACTOR
import com.chalkmate.core.domain.api.MathOperation.INTEGRATE
import com.chalkmate.core.domain.api.MathOperation.SIMPLIFY
import com.chalkmate.core.domain.api.MathOperation.SOLVE

private fun math(
    id: String,
    topic: String,
    title: String,
    latex: String,
    sympy: String? = null,
    op: com.chalkmate.core.domain.api.MathOperation = SIMPLIFY,
): FormulaCard = FormulaCard(id, MATHEMATICS, topic, title, latex, sympy, op)

internal val mathFormulaCards: List<FormulaCard> = listOf(
    // Algebra (14)
    math(
        "m_quad",
        "Algebra",
        "Quadratic formula",
        """x = \frac{-b \pm \sqrt{b^2 - 4ac}}{2a}""",
        "a*x^2 + b*x + c = 0",
        SOLVE,
    ),
    math("m_disc", "Algebra", "Discriminant", """\Delta = b^2 - 4ac"""),
    math("m_sq_sum", "Algebra", "Square of a sum", """(a + b)^2 = a^2 + 2ab + b^2""", "(a + b)^2", EXPAND),
    math("m_sq_diff", "Algebra", "Square of a difference", """(a - b)^2 = a^2 - 2ab + b^2""", "(a - b)^2", EXPAND),
    math("m_diff_sq", "Algebra", "Difference of squares", """a^2 - b^2 = (a - b)(a + b)""", "a^2 - b^2", FACTOR),
    math("m_cube_sum", "Algebra", "Cube of a sum", """(a + b)^3 = a^3 + 3a^2b + 3ab^2 + b^3""", "(a + b)^3", EXPAND),
    math("m_sum_cubes", "Algebra", "Sum of cubes", """a^3 + b^3 = (a + b)(a^2 - ab + b^2)""", "a^3 + b^3", FACTOR),
    math(
        "m_diff_cubes",
        "Algebra",
        "Difference of cubes",
        """a^3 - b^3 = (a - b)(a^2 + ab + b^2)""",
        "a^3 - b^3",
        FACTOR,
    ),
    math("m_lin_slope", "Algebra", "Slope-intercept line", """y = mx + c"""),
    math("m_slope_pts", "Algebra", "Slope between two points", """m = \frac{y_2 - y_1}{x_2 - x_1}"""),
    math("m_ap_term", "Algebra", "Arithmetic progression nth term", """a_n = a_1 + (n - 1)d"""),
    math("m_ap_sum", "Algebra", "Arithmetic series sum", """S_n = \frac{n}{2}(2a_1 + (n - 1)d)"""),
    math("m_gp_term", "Algebra", "Geometric progression nth term", """a_n = a_1 r^{n-1}"""),
    math("m_gp_sum", "Algebra", "Geometric series sum", """S_n = a_1 \frac{1 - r^n}{1 - r}"""),
    // Exponents & Logarithms (5)
    math("m_exp_mul", "Logs", "Product of powers", """a^m \cdot a^n = a^{m+n}"""),
    math("m_exp_div", "Logs", "Quotient of powers", """\frac{a^m}{a^n} = a^{m-n}"""),
    math("m_log_mul", "Logs", "Log of product", """\log(ab) = \log a + \log b"""),
    math("m_log_div", "Logs", "Log of quotient", """\log\left(\frac{a}{b}\right) = \log a - \log b"""),
    math("m_log_pow", "Logs", "Log power rule", """\log(a^k) = k \log a"""),
    // Geometry & Mensuration (10)
    math("m_pyth", "Geometry", "Pythagorean theorem", """a^2 + b^2 = c^2"""),
    math("m_dist", "Geometry", "Distance formula", """d = \sqrt{(x_2 - x_1)^2 + (y_2 - y_1)^2}"""),
    math("m_mid", "Geometry", "Midpoint formula", """M = \left(\frac{x_1+x_2}{2}, \frac{y_1+y_2}{2}\right)"""),
    math("m_tri_area", "Geometry", "Triangle area", """A = \frac{1}{2}bh"""),
    math("m_heron", "Geometry", "Heron's formula", """A = \sqrt{s(s-a)(s-b)(s-c)}"""),
    math("m_circle_a", "Geometry", "Circle area", """A = \pi r^2"""),
    math("m_circle_c", "Geometry", "Circle circumference", """C = 2\pi r"""),
    math("m_sphere_v", "Geometry", "Sphere volume", """V = \frac{4}{3}\pi r^3"""),
    math("m_cyl_v", "Geometry", "Cylinder volume", """V = \pi r^2 h"""),
    math("m_cone_v", "Geometry", "Cone volume", """V = \frac{1}{3}\pi r^2 h"""),
    // Trigonometry (8)
    math(
        "m_trig_pyth",
        "Trig",
        "Pythagorean identity",
        """\sin^2\theta + \cos^2\theta = 1""",
        "sin(x)^2 + cos(x)^2",
        SIMPLIFY,
    ),
    math("m_trig_tan", "Trig", "Tangent identity", """\tan\theta = \frac{\sin\theta}{\cos\theta}"""),
    math("m_trig_2sin", "Trig", "Double angle sine", """\sin(2\theta) = 2\sin\theta\cos\theta""", "sin(2*x)", SIMPLIFY),
    math("m_trig_2cos", "Trig", "Double angle cosine", """\cos(2\theta) = \cos^2\theta - \sin^2\theta"""),
    math("m_trig_sum", "Trig", "Sine addition", """\sin(a + b) = \sin a\cos b + \cos a\sin b"""),
    math("m_law_sin", "Trig", "Law of sines", """\frac{a}{\sin A} = \frac{b}{\sin B} = \frac{c}{\sin C}"""),
    math("m_law_cos", "Trig", "Law of cosines", """c^2 = a^2 + b^2 - 2ab\cos C"""),
    math("m_arc_len", "Trig", "Arc length", """s = r\theta"""),
    // Calculus (6)
    math(
        "m_diff_pow",
        "Calculus",
        "Power rule derivative",
        """\frac{d}{dx}(x^n) = nx^{n-1}""",
        "x^3",
        DIFFERENTIATE,
    ),
    math(
        "m_diff_sin",
        "Calculus",
        "Derivative of sin(x)",
        """\frac{d}{dx}(\sin x) = \cos x""",
        "sin(x)",
        DIFFERENTIATE,
    ),
    math(
        "m_diff_cos",
        "Calculus",
        "Derivative of cos(x)",
        """\frac{d}{dx}(\cos x) = -\sin x""",
        "cos(x)",
        DIFFERENTIATE,
    ),
    math(
        "m_diff_exp",
        "Calculus",
        "Derivative of exp(x)",
        """\frac{d}{dx}(e^x) = e^x""",
        "exp(x)",
        DIFFERENTIATE,
    ),
    math(
        "m_int_pow",
        "Calculus",
        "Power rule integral",
        """\int x^n dx = \frac{x^{n+1}}{n+1} + C""",
        "x^2",
        INTEGRATE,
    ),
    math("m_int_sin", "Calculus", "Integral of sin(x)", """\int \sin x\,dx = -\cos x + C""", "sin(x)", INTEGRATE),
    // Statistics & Probability (4)
    math("m_mean", "Stats", "Arithmetic mean", """\bar{x} = \frac{1}{n}\sum_{i=1}^{n} x_i"""),
    math("m_var", "Stats", "Population variance", """\sigma^2 = \frac{1}{n}\sum (x_i - \bar{x})^2"""),
    math("m_perm", "Stats", "Permutations", """P(n, r) = \frac{n!}{(n - r)!}"""),
    math("m_comb", "Stats", "Combinations", """C(n, r) = \frac{n!}{r!(n - r)!}"""),
)
