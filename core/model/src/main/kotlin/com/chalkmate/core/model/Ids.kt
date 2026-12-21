package com.chalkmate.core.model

import kotlinx.serialization.Serializable

/** 26-character Crockford Base32 ULID (`canvas-ops` `$defs/ulid`). */
@Serializable
@JvmInline
value class OpId(val value: String) {
    init {
        require(Ulid.isValid(value)) { "Invalid opId: $value" }
    }
}

/** 26-character Crockford Base32 ULID shared by ops in one gesture group (`canvas-ops` 1.1). */
@Serializable
@JvmInline
value class GroupId(val value: String) {
    init {
        require(Ulid.isValid(value)) { "Invalid groupId: $value" }
    }
}

/** Board identifier (`b_<id>`). */
@Serializable
@JvmInline
value class BoardId(val value: String) {
    init {
        require(isValid(value)) { "Invalid boardId: $value" }
    }

    companion object {
        const val PREFIX: String = "b_"
        private val REGEX = Regex("^b_[A-Za-z0-9]{1,40}$")

        fun isValid(value: String): Boolean = REGEX.matches(value)
    }
}

/** Page identifier (`p_<id>`). */
@Serializable
@JvmInline
value class PageId(val value: String) {
    init {
        require(isValid(value)) { "Invalid pageId: $value" }
    }

    companion object {
        const val PREFIX: String = "p_"
        private val REGEX = Regex("^p_[A-Za-z0-9]{1,40}$")

        fun isValid(value: String): Boolean = REGEX.matches(value)
    }
}

/** Element identifier (`e_<id>`). */
@Serializable
@JvmInline
value class ElementId(val value: String) {
    init {
        require(isValid(value)) { "Invalid elementId: $value" }
    }

    companion object {
        const val PREFIX: String = "e_"
        private val REGEX = Regex("^e_[A-Za-z0-9]{1,40}$")

        fun isValid(value: String): Boolean = REGEX.matches(value)
    }
}

/** Local or account teacher identifier (`u_<id>`). */
@Serializable
@JvmInline
value class UserId(val value: String) {
    init {
        require(isValid(value)) { "Invalid userId: $value" }
    }

    companion object {
        const val PREFIX: String = "u_"
        private val REGEX = Regex("^u_[A-Za-z0-9]{1,40}$")

        fun isValid(value: String): Boolean = REGEX.matches(value)
    }
}

/** AI run identifier (`run_<id>`). */
@Serializable
@JvmInline
value class RunId(val value: String) {
    init {
        require(isValid(value)) { "Invalid runId: $value" }
    }

    companion object {
        const val PREFIX: String = "run_"
        private val REGEX = Regex("^run_[A-Za-z0-9]{1,40}$")

        fun isValid(value: String): Boolean = REGEX.matches(value)
    }
}

/** Asset identifier for image elements (`a_<id>`). */
@Serializable
@JvmInline
value class AssetId(val value: String) {
    init {
        require(isValid(value)) { "Invalid assetId: $value" }
    }

    companion object {
        const val PREFIX: String = "a_"
        private val REGEX = Regex("^a_[A-Za-z0-9]{1,40}$")

        fun isValid(value: String): Boolean = REGEX.matches(value)
    }
}

/** Theme-resolved design colour token (e.g. `ink.default`, `highlight.yellow`). */
@Serializable
@JvmInline
value class ColorToken(val value: String) {
    init {
        require(isValid(value)) { "Invalid colorToken: $value" }
    }

    companion object {
        private val REGEX = Regex("^[a-z][a-zA-Z0-9]*(\\.[a-z][a-zA-Z0-9]*)+$")

        fun isValid(value: String): Boolean = REGEX.matches(value)
    }
}
