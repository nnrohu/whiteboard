package com.chalkmate.core.model

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonClassDiscriminator

/** Who produced a canvas operation (`canvas-ops` `$defs/author`). */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("kind")
sealed interface Author {
    @Serializable
    @SerialName("teacher")
    data class Teacher(val userId: UserId) : Author

    @Serializable
    @SerialName("ai")
    data class Ai(val runId: RunId) : Author

    @Serializable
    @SerialName("system")
    data class System(val reason: SystemReason) : Author
}

/** Reason for a [Author.System] operation. */
@Serializable
enum class SystemReason {
    @SerialName("migration")
    MIGRATION,

    @SerialName("import")
    IMPORT,

    @SerialName("template")
    TEMPLATE,
}
