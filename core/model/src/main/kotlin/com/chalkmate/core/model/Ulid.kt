package com.chalkmate.core.model

import kotlin.random.Random
import kotlin.time.Clock

/**
 * Pure-Kotlin Crockford Base32 ULID encoder (`S1-03` decision), conforming to
 * `contracts/canvas-ops.schema.json` `$defs/ulid`.
 */
object Ulid {
    const val LENGTH: Int = 26
    const val MAX_TIMESTAMP_MILLIS: Long = 0x0000_FFFF_FFFF_FFFFL

    private const val ALPHABET: String = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
    private const val TIMESTAMP_CHARS: Int = 10
    private const val RANDOM_BYTES: Int = 10
    private const val RANDOM_GROUPS: Int = 2
    private const val BYTES_PER_GROUP: Int = 5
    private const val CHARS_PER_GROUP: Int = 8
    private const val BITS_PER_CHAR: Int = 5
    private const val BITS_PER_BYTE: Int = 8
    private const val CHAR_MASK: Long = 0x1FL
    private const val BYTE_MASK: Long = 0xFFL
    private val REGEX = Regex("^[0-7][0-9A-HJKMNP-TV-Z]{25}$")

    fun isValid(value: String): Boolean = REGEX.matches(value)

    fun generate(clock: Clock = Clock.System, random: Random = Random.Default): String =
        generate(clock.now().toEpochMilliseconds(), random)

    fun generate(timestampMillis: Long, random: Random = Random.Default): String {
        require(timestampMillis in 0L..MAX_TIMESTAMP_MILLIS) {
            "ULID timestamp out of 48-bit range: $timestampMillis"
        }
        val chars = CharArray(LENGTH)
        var ts = timestampMillis
        for (i in TIMESTAMP_CHARS - 1 downTo 0) {
            chars[i] = ALPHABET[(ts and CHAR_MASK).toInt()]
            ts = ts ushr BITS_PER_CHAR
        }
        val randomBytes = ByteArray(RANDOM_BYTES)
        random.nextBytes(randomBytes)
        for (group in 0 until RANDOM_GROUPS) {
            val baseByte = group * BYTES_PER_GROUP
            var acc = 0L
            for (i in 0 until BYTES_PER_GROUP) {
                acc = (acc shl BITS_PER_BYTE) or (randomBytes[baseByte + i].toLong() and BYTE_MASK)
            }
            val baseChar = TIMESTAMP_CHARS + group * CHARS_PER_GROUP
            for (i in CHARS_PER_GROUP - 1 downTo 0) {
                chars[baseChar + i] = ALPHABET[(acc and CHAR_MASK).toInt()]
                acc = acc ushr BITS_PER_CHAR
            }
        }
        return chars.concatToString()
    }
}

/** Injectable ULID-backed generator for typed IDs across domain and data modules. */
class UlidGenerator(private val clock: Clock = Clock.System, private val random: Random = Random.Default) {
    fun nextUlid(): String = Ulid.generate(clock, random)

    fun nextOpId(): OpId = OpId(nextUlid())

    fun nextGroupId(): GroupId = GroupId(nextUlid())

    fun nextBoardId(): BoardId = BoardId(BoardId.PREFIX + nextUlid())

    fun nextPageId(): PageId = PageId(PageId.PREFIX + nextUlid())

    fun nextElementId(): ElementId = ElementId(ElementId.PREFIX + nextUlid())

    fun nextUserId(): UserId = UserId(UserId.PREFIX + nextUlid())

    fun nextRunId(): RunId = RunId(RunId.PREFIX + nextUlid())
}
