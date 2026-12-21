package com.chalkmate.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A teacher's whiteboard document consisting of an ordered list of [Page]s and optional [title]. */
@Serializable
data class Board(val id: BoardId, val pages: List<Page> = emptyList(), val title: String? = null) {
    init {
        require(pages.distinctBy { it.id }.size == pages.size) { "Duplicate page ids on board $id" }
    }
}

/** One fixed 16:9 canvas screen inside a [Board]. Coordinates use [WIDTH] x [HEIGHT] page units. */
@Serializable
data class Page(
    val id: PageId,
    val background: PageBackground = PageBackground.PLAIN,
    val title: String? = null,
    val elements: List<Element> = emptyList(),
) {
    init {
        require(title == null || title.length <= PageSpec.MAX_TITLE_LENGTH) {
            "Page title exceeds ${PageSpec.MAX_TITLE_LENGTH} chars"
        }
        require(elements.distinctBy { it.id }.size == elements.size) { "Duplicate element ids on page $id" }
    }

    companion object {
        const val WIDTH: Double = 1600.0
        const val HEIGHT: Double = 900.0
    }
}

/** Supported page backgrounds (`canvas-ops` `$defs/page/properties/background`). */
@Serializable
enum class PageBackground {
    @SerialName("plain")
    PLAIN,

    @SerialName("ruled")
    RULED,

    @SerialName("grid")
    GRID,

    @SerialName("dots")
    DOTS,
}

/** Payload describing page index, background, and optional title when creating a [Page]. */
@Serializable
data class PageSpec(val index: Int, val background: PageBackground, val title: String? = null) {
    init {
        require(index >= 0) { "Page index must be >= 0, got $index" }
        require(title == null || title.length <= MAX_TITLE_LENGTH) {
            "Page title exceeds $MAX_TITLE_LENGTH chars"
        }
    }

    companion object {
        const val MAX_TITLE_LENGTH: Int = 200
    }
}
