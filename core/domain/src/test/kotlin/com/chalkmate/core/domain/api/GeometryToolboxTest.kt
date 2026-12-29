package com.chalkmate.core.domain.api

import com.chalkmate.core.model.ColorToken
import com.chalkmate.core.model.Element
import com.chalkmate.core.model.Page
import com.chalkmate.core.model.ShapeKind
import com.chalkmate.core.testing.api.FakeBoardRepository
import com.chalkmate.core.testing.api.FakeDispatcherProvider
import com.chalkmate.core.testing.api.FakeIdGenerator
import com.chalkmate.core.testing.api.FakeTeacherIdProvider
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class GeometryToolboxTest {
    @Test
    fun `angle normalization and snapping stay accurate across quadrants`() {
        assertEquals(350.0, GeometryToolboxMath.normalizeAngle360(-10.0), 0.001)
        assertEquals(-10.0, GeometryToolboxMath.normalizeAngleSigned(350.0), 0.001)
        assertEquals(45.0, GeometryToolboxMath.snapAngle(43.2, 5.0, enabled = true), 0.001)
        assertEquals(43.2, GeometryToolboxMath.snapAngle(43.2, 5.0, enabled = false), 0.001)
        assertEquals(90.0, GeometryToolboxMath.snapRulerAngle(87.4), 0.001)
        assertEquals(27.0, GeometryToolboxMath.snapRulerAngle(27.0), 0.001)
    }

    @Test
    fun `ruler projection clamps to segment length and page bounds`() {
        val ruler = RulerState(centerX = 800.0, centerY = 450.0, length = 400.0, angleDegrees = 0.0)
        val (start, end) = GeometryToolboxMath.rulerEndpoints(ruler)
        assertEquals(600.0, start.first, 0.001)
        assertEquals(1000.0, end.first, 0.001)
        val clamped = GeometryToolboxMath.projectOntoRulerEdge(1500.0, 480.0, ruler)
        assertEquals(1000.0, clamped.first, 0.001)
        assertEquals(450.0, clamped.second, 0.001)
    }

    @Test
    fun `protractor clamps to 180 while perigon spans full 360`() {
        val protractor = AngleToolState(measureAngleDegrees = 250.0, isPerigon = false)
        assertEquals(180.0, GeometryToolboxMath.angleDisplayDegrees(protractor), 0.001)
        val perigon = AngleToolState(measureAngleDegrees = 250.0, isPerigon = true)
        assertEquals(250.0, GeometryToolboxMath.angleDisplayDegrees(perigon), 0.001)
    }

    @Test
    fun `commit use case writes ruler angle stamp and compass circle or arc with undo`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val ids = FakeIdGenerator()
        val repo = FakeBoardRepository()
        val teacher = FakeTeacherIdProvider()
        val open = OpenOrCreateBoardUseCase(repo, repo, ids)
        val undo = UndoUseCase(repo, repo, ids, FakeDispatcherProvider(dispatcher), teacherIdProvider = teacher)
        val commit = CommitGeometryUseCase(repo, repo, teacher, ids)
        val boardId = open(null).id
        val pageId = repo.getBoard(boardId)!!.pages.first().id
        val blue = ColorToken("ink.blue")

        val rulerOp = commit.commitRulerEdge(boardId, pageId, RulerState(angleDegrees = -30.0), blue)
        assertIs<Element.Stroke>(rulerOp.element)
        undo(boardId)
        assertEquals(0, repo.getBoard(boardId)!!.pages.first().elements.size)

        val angleOps = commit.commitAngleStamp(
            boardId,
            pageId,
            AngleToolState(measureAngleDegrees = 240.0, isPerigon = true),
            blue,
        )
        assertEquals(4, angleOps.size)
        val groupId = angleOps.first().groupId
        assertNotNull(groupId)
        assertTrue(angleOps.all { it.groupId == groupId })
        assertEquals("240°", assertIs<Element.Text>(angleOps.last().element).text)
        undo(boardId)
        assertEquals(0, repo.getBoard(boardId)!!.pages.first().elements.size)

        val circleOp = commit.commitCompassArc(
            boardId,
            pageId,
            CompassState(radius = 200.0, sweepAngleDegrees = 360.0),
            blue,
        )
        val circle = assertIs<Element.Shape>(circleOp.element)
        assertEquals(ShapeKind.ELLIPSE, circle.shape)
        assertTrue(circle.bounds.x >= 0.0 && circle.bounds.x + circle.bounds.w <= Page.WIDTH)
        undo(boardId)
        assertEquals(0, repo.getBoard(boardId)!!.pages.first().elements.size)

        val arcOp = commit.commitCompassArc(
            boardId,
            pageId,
            CompassState(radius = 150.0, sweepAngleDegrees = 90.0),
            blue,
        )
        val arc = assertIs<Element.Stroke>(arcOp.element)
        assertTrue(arc.points.size >= 10)
        assertTrue(abs(arc.points.first().x - 950.0) < 1.0)
        undo(boardId)
        assertEquals(0, repo.getBoard(boardId)!!.pages.first().elements.size)
    }

    @Test
    fun `set square vertices match 45 and 30-60 presets and commit as one undoable group`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val ids = FakeIdGenerator()
        val repo = FakeBoardRepository()
        val teacher = FakeTeacherIdProvider()
        val open = OpenOrCreateBoardUseCase(repo, repo, ids)
        val undo = UndoUseCase(repo, repo, ids, FakeDispatcherProvider(dispatcher), teacherIdProvider = teacher)
        val commit = CommitGeometryUseCase(repo, repo, teacher, ids)
        val boardId = open(null).id
        val pageId = repo.getBoard(boardId)!!.pages.first().id
        val blue = ColorToken("ink.blue")

        val sq45 = SetSquareState(
            originX = 400.0,
            originY = 600.0,
            baseLength = 300.0,
            preset = SetSquarePreset.SQUARE_45,
        )
        val (r45, b45, p45) = SetSquareMath.vertices(sq45)
        assertEquals(400.0 to 600.0, r45)
        assertEquals(700.0, b45.first, 0.001)
        assertEquals(300.0, p45.second, 0.001)
        assertEquals(Triple(90, 45, 45), SetSquareMath.angles(SetSquarePreset.SQUARE_45))

        val sq30 = SetSquareState(
            originX = 1480.0,
            originY = 100.0,
            baseLength = 300.0,
            preset = SetSquarePreset.SQUARE_30_60,
        )
        val (_, b30, p30) = SetSquareMath.vertices(sq30)
        assertEquals(Page.WIDTH, b30.first, 0.001)
        assertEquals(0.0, p30.second, 0.001)
        assertEquals(Triple(90, 30, 60), SetSquareMath.angles(SetSquarePreset.SQUARE_30_60))

        val ops = commit.commitSetSquareTriangle(boardId, pageId, sq30, blue)
        assertEquals(6, ops.size)
        val groupId = ops.first().groupId
        assertNotNull(groupId)
        assertTrue(ops.all { it.groupId == groupId })
        val labels = ops.mapNotNull { (it.element as? Element.Text)?.text }
        assertEquals(listOf("90°", "30°", "60°"), labels)
        ops.forEach { op ->
            val bounds = op.element.bounds
            assertTrue(bounds.x >= 0.0 && bounds.y >= 0.0)
            assertTrue(bounds.x + bounds.w <= Page.WIDTH + 0.001)
            assertTrue(bounds.y + bounds.h <= Page.HEIGHT + 0.001)
        }
        undo(boardId)
        assertEquals(0, repo.getBoard(boardId)!!.pages.first().elements.size)
    }
}
