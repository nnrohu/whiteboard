package com.chalkmate.core.model

/**
 * Applies [ElementChanges] to an existing [Element], enforcing kind compatibility per
 * `contracts/canvas-ops.schema.json` ("Only fields valid for the element's kind may be sent").
 */
internal fun applyElementChanges(element: Element, changes: ElementChanges): Element = when (element) {
    is Element.Stroke -> applyStrokeChanges(element, changes)
    is Element.Text -> applyTextChanges(element, changes)
    is Element.Shape -> applyShapeChanges(element, changes)
    is Element.Equation -> applyEquationChanges(element, changes)
    is Element.Image -> applyImageChanges(element, changes)
}

private fun applyStrokeChanges(e: Element.Stroke, c: ElementChanges): Element.Stroke {
    require(c.text == null && c.latex == null && c.shape == null && c.style == null && c.alt == null) {
        "Invalid fields in update_element changes for stroke ${e.id.value}"
    }
    return e.copy(
        bounds = c.bounds ?: e.bounds,
        rotation = c.rotation ?: e.rotation,
        brush = c.brush ?: e.brush,
        points = c.points ?: e.points,
    )
}

private fun applyTextChanges(e: Element.Text, c: ElementChanges): Element.Text {
    require(c.brush == null && c.points == null && c.latex == null && c.shape == null && c.alt == null) {
        "Invalid fields in update_element changes for text ${e.id.value}"
    }
    require(c.style == null || c.style is TextStyle) {
        "Expected TextStyle in update_element changes for text ${e.id.value}"
    }
    return e.copy(
        bounds = c.bounds ?: e.bounds,
        rotation = c.rotation ?: e.rotation,
        text = c.text ?: e.text,
        style = c.style ?: e.style,
    )
}

private fun applyShapeChanges(e: Element.Shape, c: ElementChanges): Element.Shape {
    require(c.brush == null && c.points == null && c.text == null && c.latex == null && c.alt == null) {
        "Invalid fields in update_element changes for shape ${e.id.value}"
    }
    require(c.style == null || c.style is ShapeStyle) {
        "Expected ShapeStyle in update_element changes for shape ${e.id.value}"
    }
    return e.copy(
        bounds = c.bounds ?: e.bounds,
        rotation = c.rotation ?: e.rotation,
        shape = c.shape ?: e.shape,
        style = c.style ?: e.style,
    )
}

private fun applyEquationChanges(e: Element.Equation, c: ElementChanges): Element.Equation {
    require(c.brush == null && c.points == null && c.text == null && c.shape == null && c.alt == null) {
        "Invalid fields in update_element changes for equation ${e.id.value}"
    }
    require(c.style == null || c.style is TextStyle) {
        "Expected TextStyle in update_element changes for equation ${e.id.value}"
    }
    return e.copy(
        bounds = c.bounds ?: e.bounds,
        rotation = c.rotation ?: e.rotation,
        latex = c.latex ?: e.latex,
        style = c.style ?: e.style,
    )
}

private fun applyImageChanges(e: Element.Image, c: ElementChanges): Element.Image {
    require(
        c.brush == null && c.points == null && c.text == null &&
            c.latex == null && c.shape == null && c.style == null,
    ) {
        "Invalid fields in update_element changes for image ${e.id.value}"
    }
    return e.copy(
        bounds = c.bounds ?: e.bounds,
        rotation = c.rotation ?: e.rotation,
        alt = c.alt ?: e.alt,
    )
}
