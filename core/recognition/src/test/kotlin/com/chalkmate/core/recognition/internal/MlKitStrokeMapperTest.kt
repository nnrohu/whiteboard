package com.chalkmate.core.recognition.internal

import com.chalkmate.core.domain.api.HandwritingLanguage
import com.chalkmate.core.testing.api.HandwritingFixtures
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MlKitStrokeMapperTest {
    @Test
    fun `maps English and Hindi to canonical ML Kit BCP-47 tags`() {
        assertEquals("en-US", MlKitStrokeMapper.languageTagFor(HandwritingLanguage.ENGLISH))
        assertEquals("hi", MlKitStrokeMapper.languageTagFor(HandwritingLanguage.HINDI))
    }

    @Test
    fun `preserves coordinates and enforces strictly increasing timestamps across strokes`() {
        val strokes = HandwritingFixtures.englishStrokes()
        val mapped = MlKitStrokeMapper.mapPoints(strokes)
        assertEquals(2, mapped.size)

        val firstPoints = mapped[0].points
        val secondPoints = mapped[1].points
        assertEquals(strokes[0].points.first().x.toFloat(), firstPoints.first().x)
        assertEquals(strokes[0].points.first().y.toFloat(), firstPoints.first().y)

        assertTrue(firstPoints.zipWithNext().all { (a, b) -> b.timestampMs > a.timestampMs })
        assertTrue(secondPoints.first().timestampMs > firstPoints.last().timestampMs)
        assertTrue(secondPoints.zipWithNext().all { (a, b) -> b.timestampMs > a.timestampMs })
    }
}
