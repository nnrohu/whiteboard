package com.chalkmate.core.testing.api

import com.chalkmate.core.domain.api.BoardTitleFormatter
import com.chalkmate.core.domain.api.DispatcherProvider
import com.chalkmate.core.domain.api.IdGenerator
import com.chalkmate.core.model.BoardId
import com.chalkmate.core.model.ElementId
import com.chalkmate.core.model.GroupId
import com.chalkmate.core.model.OpId
import com.chalkmate.core.model.PageId
import com.chalkmate.core.model.RunId
import com.chalkmate.core.model.UlidGenerator
import com.chalkmate.core.model.UserId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.TestDispatcher
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Controllable [Clock] fake whose [now] value stays fixed until explicitly changed via
 * [advanceBy] or [setNow].
 */
class FakeClock(initialInstant: Instant = DEFAULT_INSTANT) : Clock {
    private val lock = Any()
    private var current: Instant = initialInstant

    override fun now(): Instant = synchronized(lock) { current }

    /** Moves the clock forward (or backward) by [duration]. */
    fun advanceBy(duration: Duration) {
        synchronized(lock) { current += duration }
    }

    /** Sets the current instant explicitly. */
    fun setNow(instant: Instant) {
        synchronized(lock) { current = instant }
    }

    companion object {
        val DEFAULT_INSTANT: Instant = Instant.parse("2026-12-18T09:00:00Z")
    }
}

/**
 * Deterministic ULID-backed [IdGenerator] fake built on [UlidGenerator] with a controllable [Clock]
 * and seeded [Random]. Every emitted ID conforms to `contracts/canvas-ops.schema.json`.
 */
class FakeIdGenerator(clock: Clock = FakeClock(), random: Random = Random(DEFAULT_SEED)) : IdGenerator {
    private val lock = Any()
    private val generator = UlidGenerator(clock, random)

    override fun nextOpId(): OpId = synchronized(lock) { generator.nextOpId() }

    override fun nextGroupId(): GroupId = synchronized(lock) { generator.nextGroupId() }

    override fun nextBoardId(): BoardId = synchronized(lock) { generator.nextBoardId() }

    override fun nextPageId(): PageId = synchronized(lock) { generator.nextPageId() }

    override fun nextElementId(): ElementId = synchronized(lock) { generator.nextElementId() }

    override fun nextUserId(): UserId = synchronized(lock) { generator.nextUserId() }

    override fun nextRunId(): RunId = synchronized(lock) { generator.nextRunId() }

    companion object {
        const val DEFAULT_SEED: Long = 0L
    }
}

/**
 * [DispatcherProvider] fake backed by [TestDispatcher] so all injected dispatchers (`main`, `io`,
 * and `default`) share a single [TestCoroutineScheduler] in unit tests.
 */
class FakeDispatcherProvider(
    override val main: CoroutineDispatcher,
    override val io: CoroutineDispatcher = main,
    override val default: CoroutineDispatcher = main,
) : DispatcherProvider {
    constructor(dispatcher: TestDispatcher = StandardTestDispatcher()) : this(
        main = dispatcher,
        io = dispatcher,
        default = dispatcher,
    )

    constructor(scheduler: TestCoroutineScheduler) : this(StandardTestDispatcher(scheduler))
}

/**
 * Locale- and timezone-independent [BoardTitleFormatter] fake that formats UTC timestamps by
 * default or delegates to [formatter] for custom assertions (`BH2`, ADR 0009).
 */
class FakeBoardTitleFormatter(private val formatter: (Instant) -> String = ::defaultUtcBoardTitle) :
    BoardTitleFormatter {
    override fun formatDefaultTitle(createdAt: Instant): String = formatter(createdAt)
}

private fun defaultUtcBoardTitle(createdAt: Instant): String {
    val iso = createdAt.toString()
    val date = iso.substringBefore('T')
    val time = iso.substringAfter('T').take(UTC_TIME_LENGTH)
    return "$date $time UTC"
}

private const val UTC_TIME_LENGTH = 5
