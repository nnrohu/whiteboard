package com.chalkmate.core.model

private const val BOARD_FOLDER_PREFIX: String = "b_"

// Two independent 64-bit FNV-1a lanes, each finished with the SplitMix64 mixer.
private const val FNV_OFFSET_1: Long = -0x340d631b7bdddcdbL
private const val FNV_OFFSET_2: Long = -0x61c8864680b583ebL
private const val FNV_PRIME: Long = 0x100000001b3L
private const val LANE_2_SALT: Int = 0x5bd1e995
private const val MIX_MULT_1: Long = -0x40a7b892e31b1a47L
private const val MIX_MULT_2: Long = -0x6b2fb644ecceee15L
private const val MIX_SHIFT_A: Int = 30
private const val MIX_SHIFT_B: Int = 27
private const val MIX_SHIFT_C: Int = 31
private const val HEX_RADIX: Int = 16
private const val HEX_CHARS_PER_LONG: Int = 16

/**
 * Folder for derived files that can't be tied to one board, such as page images saved before the
 * page revision is known. Deleting any board also deletes this folder (ADR 0009).
 */
const val UNSCOPED_DERIVED_FILES_FOLDER: String = "shared"

/**
 * Name of the folder that holds this board's derived, rebuildable files, such as saved page images
 * under `cacheDir/dry_pages/` (ADR 0009, `F7`).
 *
 * The name is a 128-bit hash of the board id, so no raw id appears in the cache (`#91`). `core:ink`
 * writes into the folder and `core:data` deletes it when the board is deleted; both use this
 * function so they always agree. Changing the hash orphans existing folders, which the startup sweep
 * in `core:data` then removes.
 */
fun BoardId.derivedFilesFolderName(): String {
    var h1 = FNV_OFFSET_1
    var h2 = FNV_OFFSET_2
    for (ch in value) {
        h1 = (h1 xor ch.code.toLong()) * FNV_PRIME
        h2 = (h2 xor (ch.code xor LANE_2_SALT).toLong()) * FNV_PRIME
    }
    return BOARD_FOLDER_PREFIX + mix64(h1).toHex() + mix64(h2).toHex()
}

private fun mix64(input: Long): Long {
    var z = input xor (input ushr MIX_SHIFT_A)
    z *= MIX_MULT_1
    z = z xor (z ushr MIX_SHIFT_B)
    z *= MIX_MULT_2
    return z xor (z ushr MIX_SHIFT_C)
}

private fun Long.toHex(): String = toULong().toString(HEX_RADIX).padStart(HEX_CHARS_PER_LONG, '0')
