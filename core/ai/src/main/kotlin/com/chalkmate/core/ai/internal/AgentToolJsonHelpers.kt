package com.chalkmate.core.ai.internal

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull

internal fun requireExactKeys(obj: JsonObject, expected: Set<String>, label: String) {
    require(obj.keys == expected) {
        "Invalid keys in $label: expected=$expected, actual=${obj.keys}"
    }
}

internal fun requireAllowedKeys(obj: JsonObject, required: Set<String>, optional: Set<String>, label: String) {
    val allowed = required + optional
    require(required.all { it in obj.keys } && obj.keys.all { it in allowed }) {
        "Invalid keys in $label: required=$required, allowed=$allowed, actual=${obj.keys}"
    }
}

internal fun JsonObject.requireObject(key: String): JsonObject =
    this[key] as? JsonObject ?: error("Expected object for '$key'")

internal fun JsonObject.requireString(key: String): String {
    val primitive = this[key] as? JsonPrimitive ?: error("Expected string for '$key'")
    require(primitive.isString) { "Expected string for '$key'" }
    return primitive.content
}

internal fun JsonObject.optionalString(key: String): String? = if (key !in this) null else requireString(key)

internal fun JsonObject.requireNullableString(key: String): String? = when (val element = this[key]) {
    JsonNull -> null

    is JsonPrimitive -> {
        require(element.isString) { "Expected string or null for '$key'" }
        element.content
    }

    else -> error("Expected string or null for '$key'")
}

internal fun JsonObject.requireNumber(key: String): Double {
    val primitive = this[key] as? JsonPrimitive ?: error("Expected number for '$key'")
    require(!primitive.isString) { "Expected number for '$key'" }
    return primitive.doubleOrNull ?: error("Expected finite number for '$key'")
}

internal fun JsonObject.optionalNumber(key: String): Double? = if (key !in this) null else requireNumber(key)
