package com.chalkmate.feature.board.internal

import com.chalkmate.core.domain.api.AddEquationUseCase
import com.chalkmate.core.domain.api.AddPageUseCase
import com.chalkmate.core.domain.api.AddShapeUseCase
import com.chalkmate.core.domain.api.AddStrokeUseCase
import com.chalkmate.core.domain.api.AddTextUseCase
import com.chalkmate.core.domain.api.BoardReader
import com.chalkmate.core.domain.api.ClearPageUseCase
import com.chalkmate.core.domain.api.CommitGeometryUseCase
import com.chalkmate.core.domain.api.CommitGraphPlotUseCase
import com.chalkmate.core.domain.api.DeleteElementsUseCase
import com.chalkmate.core.domain.api.DeletePageUseCase
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.DuplicateElementsUseCase
import com.chalkmate.core.domain.api.DuplicatePageUseCase
import com.chalkmate.core.domain.api.ElementClipboard
import com.chalkmate.core.domain.api.EraseStrokesUseCase
import com.chalkmate.core.domain.api.FlipSelectionUseCase
import com.chalkmate.core.domain.api.HandwritingModelManager
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.domain.api.ImportPdfPagesUseCase
import com.chalkmate.core.domain.api.InsertClassroomDiagramUseCase
import com.chalkmate.core.domain.api.InsertImageUseCase
import com.chalkmate.core.domain.api.InsertSolvedStepsUseCase
import com.chalkmate.core.domain.api.LocalImageAssetStore
import com.chalkmate.core.domain.api.MathSolver
import com.chalkmate.core.domain.api.MoveElementsUseCase
import com.chalkmate.core.domain.api.ObserveBoardHistoryUseCase
import com.chalkmate.core.domain.api.OpLogReader
import com.chalkmate.core.domain.api.OpLogWriter
import com.chalkmate.core.domain.api.OpenOrCreateBoardUseCase
import com.chalkmate.core.domain.api.PageDeleter
import com.chalkmate.core.domain.api.PageOpReader
import com.chalkmate.core.domain.api.PageRevisionReader
import com.chalkmate.core.domain.api.PageThumbnailProvider
import com.chalkmate.core.domain.api.PasteElementsUseCase
import com.chalkmate.core.domain.api.PdfPageImporter
import com.chalkmate.core.domain.api.PdfPageStreamImporter
import com.chalkmate.core.domain.api.RecognizeStrokesToTextUseCase
import com.chalkmate.core.domain.api.RedoUseCase
import com.chalkmate.core.domain.api.ReorderElementsUseCase
import com.chalkmate.core.domain.api.ReorderPagesUseCase
import com.chalkmate.core.domain.api.ResizeElementsUseCase
import com.chalkmate.core.domain.api.RotateSelectionUseCase
import com.chalkmate.core.domain.api.SessionSettingsRepository
import com.chalkmate.core.domain.api.SetPageBackgroundUseCase
import com.chalkmate.core.domain.api.SetPageTitleUseCase
import com.chalkmate.core.domain.api.SnapSelectionToShapeUseCase
import com.chalkmate.core.domain.api.StrokeRecognizer
import com.chalkmate.core.domain.api.TeacherIdProvider
import com.chalkmate.core.domain.api.UndoUseCase
import com.chalkmate.core.domain.api.UpdateEquationUseCase
import com.chalkmate.core.domain.api.UpdateImageAltUseCase
import com.chalkmate.core.domain.api.UpdateTextUseCase
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.CanvasOp
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.UlidGenerator
import com.chalkmate.core.model.UserId
import dagger.BindsOptionalOf
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import java.security.SecureRandom
import java.util.Optional
import kotlin.random.asKotlinRandom
import kotlin.time.Clock

@Suppress("LongParameterList") // Bundles domain use cases, settings repo, and dispatchers for Hilt ViewModel wiring.
internal class BoardViewModelDependencies(
    val openOrCreateBoard: OpenOrCreateBoardUseCase,
    val addStroke: AddStrokeUseCase,
    val eraseStrokes: EraseStrokesUseCase,
    val addPage: AddPageUseCase,
    val deletePage: PageDeleter,
    val setPageBackground: SetPageBackgroundUseCase,
    val setPageTitle: SetPageTitleUseCase,
    val moveElements: MoveElementsUseCase,
    val duplicateElements: DuplicateElementsUseCase,
    val deleteElements: DeleteElementsUseCase,
    val addShape: AddShapeUseCase,
    val addText: AddTextUseCase,
    val updateText: UpdateTextUseCase,
    val addEquation: AddEquationUseCase? = null,
    val updateEquation: UpdateEquationUseCase? = null,
    val insertImage: InsertImageUseCase?,
    val updateImageAlt: UpdateImageAltUseCase,
    val resizeElements: ResizeElementsUseCase,
    val reorderPages: ReorderPagesUseCase,
    val duplicatePage: DuplicatePageUseCase,
    val clearPage: ClearPageUseCase,
    val reorderElements: ReorderElementsUseCase,
    val pageRevisionReader: PageRevisionReader,
    val pageOpReader: PageOpReader,
    val undo: UndoUseCase,
    val redo: RedoUseCase,
    val observeBoardHistory: ObserveBoardHistoryUseCase,
    val sessionSettingsRepository: SessionSettingsRepository,
    val dispatchers: DispatcherProvider,
    val importPdfPages: ImportPdfPagesUseCase? = null,
    val elementClipboard: ElementClipboard? = null,
    val pasteElements: PasteElementsUseCase? = null,
    val snapSelectionToShape: SnapSelectionToShapeUseCase? = null,
    val recognizeStrokesToText: RecognizeStrokesToTextUseCase? = null,
    val rotateSelection: RotateSelectionUseCase? = null,
    val flipSelection: FlipSelectionUseCase? = null,
    val pageThumbnailProvider: PageThumbnailProvider? = null,
    val mathSolver: MathSolver? = null,
    val insertSolvedSteps: InsertSolvedStepsUseCase? = null,
    val insertDiagram: InsertClassroomDiagramUseCase? = null,
    val commitGeometry: CommitGeometryUseCase? = null,
    val commitGraphPlot: CommitGraphPlotUseCase? = null,
)

@Module
@InstallIn(ViewModelComponent::class)
internal abstract class BoardHiltModule {
    @BindsOptionalOf
    abstract fun bindOptionalDispatcherProvider(): DispatcherProvider

    @BindsOptionalOf
    abstract fun bindOptionalIdGenerator(): IdGenerator

    @BindsOptionalOf
    abstract fun bindOptionalPageOpReader(): PageOpReader

    @BindsOptionalOf
    abstract fun bindOptionalLocalImageAssetStore(): LocalImageAssetStore

    @BindsOptionalOf
    abstract fun bindOptionalPdfPageImporter(): PdfPageImporter

    @BindsOptionalOf
    abstract fun bindOptionalPdfPageStreamImporter(): PdfPageStreamImporter

    @BindsOptionalOf
    abstract fun bindOptionalElementClipboard(): ElementClipboard

    @BindsOptionalOf
    abstract fun bindOptionalHandwritingModelManager(): HandwritingModelManager

    @BindsOptionalOf
    abstract fun bindOptionalStrokeRecognizer(): StrokeRecognizer

    @BindsOptionalOf
    abstract fun bindOptionalPageThumbnailProvider(): PageThumbnailProvider

    @BindsOptionalOf
    abstract fun bindOptionalMathSolver(): MathSolver

    companion object {
        @Suppress("LongParameterList") // Hilt factory method assembling domain use cases from bound interfaces.
        @Provides
        fun provideBoardViewModelDependencies(
            boardReader: BoardReader,
            opLogReader: OpLogReader,
            opLogWriter: OpLogWriter,
            teacherIdProvider: TeacherIdProvider,
            pageRevisionReader: PageRevisionReader,
            sessionSettingsRepository: SessionSettingsRepository,
            optionalDispatchers: Optional<DispatcherProvider>,
            optionalIdGenerator: Optional<IdGenerator>,
            optionalPageOpReader: Optional<PageOpReader>,
            optionalLocalImageAssetStore: Optional<LocalImageAssetStore>,
            optionalPdfPageImporter: Optional<PdfPageImporter>,
            optionalPdfPageStreamImporter: Optional<PdfPageStreamImporter>,
            optionalElementClipboard: Optional<ElementClipboard>,
            optionalHandwritingModelManager: Optional<HandwritingModelManager>,
            optionalStrokeRecognizer: Optional<StrokeRecognizer>,
            optionalPageThumbnailProvider: Optional<PageThumbnailProvider>,
            optionalMathSolver: Optional<MathSolver>,
        ): BoardViewModelDependencies {
            val dispatchers = optionalDispatchers.orElse(DefaultBoardDispatchers)
            val ids = optionalIdGenerator.orElseGet { DefaultBoardIdGenerator }
            val pageOpReader = optionalPageOpReader.orElse(NoOpPageOpReader)
            val extras = buildOptionalBoardExtras(
                boardReader, opLogWriter, teacherIdProvider, ids, sessionSettingsRepository,
                optionalLocalImageAssetStore, optionalPdfPageImporter, optionalPdfPageStreamImporter,
                optionalElementClipboard, optionalHandwritingModelManager, optionalStrokeRecognizer,
            )
            return BoardViewModelDependencies(
                openOrCreateBoard = OpenOrCreateBoardUseCase(boardReader, opLogWriter, ids),
                addStroke = AddStrokeUseCase(opLogWriter, teacherIdProvider, ids),
                eraseStrokes = EraseStrokesUseCase(opLogWriter, teacherIdProvider, ids),
                addPage = AddPageUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                deletePage = DeletePageUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                setPageBackground = SetPageBackgroundUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                setPageTitle = SetPageTitleUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                moveElements = MoveElementsUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                duplicateElements = DuplicateElementsUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                deleteElements = DeleteElementsUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                addShape = AddShapeUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                addText = AddTextUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                updateText = UpdateTextUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                addEquation = AddEquationUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                updateEquation = UpdateEquationUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                insertImage = extras.insertImage,
                updateImageAlt = UpdateImageAltUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                resizeElements = ResizeElementsUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                reorderPages = ReorderPagesUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                duplicatePage = DuplicatePageUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                clearPage = ClearPageUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                reorderElements = ReorderElementsUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                pageRevisionReader = pageRevisionReader,
                pageOpReader = pageOpReader,
                undo = UndoUseCase(opLogReader, opLogWriter, ids, dispatchers, teacherIdProvider = teacherIdProvider),
                redo = RedoUseCase(opLogReader, opLogWriter, ids, dispatchers, teacherIdProvider = teacherIdProvider),
                observeBoardHistory = ObserveBoardHistoryUseCase(opLogReader, dispatchers),
                sessionSettingsRepository = sessionSettingsRepository,
                dispatchers = dispatchers,
                importPdfPages = extras.importPdfPages,
                elementClipboard = extras.elementClipboard,
                pasteElements = extras.pasteElements,
                snapSelectionToShape = SnapSelectionToShapeUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                recognizeStrokesToText = extras.recognizeStrokesToText,
                rotateSelection = RotateSelectionUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                flipSelection = FlipSelectionUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                pageThumbnailProvider = optionalPageThumbnailProvider.orElse(null),
                mathSolver = optionalMathSolver.orElse(null),
                insertSolvedSteps = InsertSolvedStepsUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                insertDiagram = InsertClassroomDiagramUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                commitGeometry = CommitGeometryUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
                commitGraphPlot = CommitGraphPlotUseCase(boardReader, opLogWriter, teacherIdProvider, ids),
            )
        }
    }
}

private object DefaultBoardDispatchers : DispatcherProvider {
    override val main: CoroutineDispatcher = Dispatchers.Main.immediate
    override val io: CoroutineDispatcher = Dispatchers.IO
    override val default: CoroutineDispatcher = Dispatchers.Default
}

private object DefaultBoardIdGenerator : IdGenerator {
    private val ulid: UlidGenerator by lazy {
        UlidGenerator(Clock.System, SecureRandom().asKotlinRandom())
    }

    override fun nextOpId(): OpId = ulid.nextOpId()

    override fun nextGroupId(): GroupId = ulid.nextGroupId()

    override fun nextBoardId(): BoardId = ulid.nextBoardId()

    override fun nextPageId(): PageId = ulid.nextPageId()

    override fun nextElementId(): ElementId = ulid.nextElementId()

    override fun nextUserId(): UserId = ulid.nextUserId()

    override fun nextRunId(): RunId = ulid.nextRunId()
}

internal object NoOpPageOpReader : PageOpReader {
    override suspend fun getPageOps(boardId: BoardId, pageId: PageId): List<CanvasOp> = emptyList()
}

private data class OptionalBoardExtras(
    val insertImage: InsertImageUseCase?,
    val importPdfPages: ImportPdfPagesUseCase?,
    val elementClipboard: ElementClipboard?,
    val pasteElements: PasteElementsUseCase?,
    val recognizeStrokesToText: RecognizeStrokesToTextUseCase?,
)

@Suppress("LongParameterList")
private fun buildOptionalBoardExtras(
    boardReader: BoardReader,
    opLogWriter: OpLogWriter,
    teacherIdProvider: TeacherIdProvider,
    ids: IdGenerator,
    settingsRepository: SessionSettingsRepository,
    optionalAssetStore: Optional<LocalImageAssetStore>,
    optionalImporter: Optional<PdfPageImporter>,
    optionalStreamImporter: Optional<PdfPageStreamImporter>,
    optionalClipboard: Optional<ElementClipboard>,
    optionalModelManager: Optional<HandwritingModelManager>,
    optionalRecognizer: Optional<StrokeRecognizer>,
): OptionalBoardExtras {
    val insertImage = optionalAssetStore.map { store ->
        InsertImageUseCase(boardReader, opLogWriter, store, teacherIdProvider, ids)
    }.orElse(null)
    val importPdfPages = when {
        !optionalAssetStore.isPresent -> null

        optionalStreamImporter.isPresent -> ImportPdfPagesUseCase(
            boardReader,
            opLogWriter,
            optionalAssetStore.get(),
            optionalStreamImporter.get(),
            teacherIdProvider,
            ids,
        )

        optionalImporter.isPresent -> ImportPdfPagesUseCase(
            boardReader,
            opLogWriter,
            optionalAssetStore.get(),
            optionalImporter.get(),
            teacherIdProvider,
            ids,
        )

        else -> null
    }
    val elementClipboard = optionalClipboard.orElse(null)
    val pasteElements = elementClipboard?.let { clipboard ->
        PasteElementsUseCase(boardReader, opLogWriter, clipboard, teacherIdProvider, ids)
    }
    val recognizeStrokesToText = if (optionalModelManager.isPresent && optionalRecognizer.isPresent) {
        RecognizeStrokesToTextUseCase(
            boardReader,
            opLogWriter,
            teacherIdProvider,
            ids,
            optionalModelManager.get(),
            optionalRecognizer.get(),
            settingsRepository,
        )
    } else {
        null
    }
    return OptionalBoardExtras(insertImage, importPdfPages, elementClipboard, pasteElements, recognizeStrokesToText)
}
