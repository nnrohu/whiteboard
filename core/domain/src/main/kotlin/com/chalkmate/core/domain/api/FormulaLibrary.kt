package com.chalkmate.core.domain.api

import com.chalkmate.core.domain.internal.chemistryFormulaCards
import com.chalkmate.core.domain.internal.mathFormulaCards
import com.chalkmate.core.domain.internal.physicsFormulaCards
import com.chalkmate.core.model.Element

/** Classroom subject grouping for the offline Formula Reference Library (`S24-08`). */
enum class FormulaSubject {
    MATHEMATICS,
    PHYSICS,
    CHEMISTRY,
}

/**
 * Curated offline formula entry (`S24-08`). When [sympyExpression] is non-null it uses only
 * symbols allowed by `backend/tools/` (`x, y, z, t, a, b, c`) so `Solve with SymPy` succeeds
 * on pre-fill without auto-sending.
 */
data class FormulaCard(
    val id: String,
    val subject: FormulaSubject,
    val topic: String,
    val title: String,
    val latex: String,
    val sympyExpression: String? = null,
    val sympyOperation: MathOperation = MathOperation.SIMPLIFY,
) {
    init {
        require(id.isNotBlank()) { "Formula id must not be blank." }
        require(title.isNotBlank()) { "Formula title must not be blank." }
        require(latex.trim().length in 1..Element.Equation.MAX_LENGTH) {
            "Formula LaTeX must be 1..${Element.Equation.MAX_LENGTH} characters."
        }
        require(sympyExpression == null || sympyExpression.length in 1..MAX_MATH_EXPRESSION_LENGTH) {
            "SymPy expression must be 1..$MAX_MATH_EXPRESSION_LENGTH characters."
        }
    }
}

/** Transparent, versioned pure-Kotlin catalog of teacher-verified STEM formulas (`S24-08`). */
object FormulaLibrary {
    /** Complete ordered offline catalog (`>= 100` cards across Mathematics, Physics, Chemistry). */
    val all: List<FormulaCard> by lazy {
        mathFormulaCards + physicsFormulaCards + chemistryFormulaCards
    }

    /** Filters [all] by optional [subject] and case-insensitive substring [query] on title, topic, or LaTeX. */
    fun search(query: String = "", subject: FormulaSubject? = null): List<FormulaCard> {
        val needle = query.trim().lowercase()
        return all.filter { card ->
            (subject == null || card.subject == subject) &&
                (
                    needle.isEmpty() ||
                        card.title.lowercase().contains(needle) ||
                        card.topic.lowercase().contains(needle) ||
                        card.latex.lowercase().contains(needle)
                    )
        }
    }
}
