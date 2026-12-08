package com.metrolist.music.ui.utils

/**
 * Minimal, zero-dependency ISO/IEC 18004 QR Code encoder (Byte mode, ECC Level L, Versions 1..4).
 * Supports payloads up to 78 UTF-8 bytes (ideal for Listen Together room invite links).
 */
object QrCodeGenerator {
    private data class VersionSpec(
        val version: Int,
        val size: Int,
        val dataCodewords: Int,
        val ecCodewords: Int,
        val alignmentPos: Int, // -1 if none (v1)
    )

    // Single-block ECC-L specs from ISO/IEC 18004 Table 9
    private val VERSION_SPECS = listOf(
        VersionSpec(1, 21, 19, 7, -1),
        VersionSpec(2, 25, 34, 10, 18),
        VersionSpec(3, 29, 55, 15, 22),
        VersionSpec(4, 33, 80, 20, 26),
    )

    // Precomputed 15-bit format strings for ECC Level L (01) and masks 0..7 (BCH + XOR 0x5412)
    private val FORMAT_INFO_L = intArrayOf(
        0x77C4, 0x72F3, 0x7DAA, 0x789D,
        0x662F, 0x6318, 0x6C41, 0x6976,
    )

    fun encode(text: String): Array<BooleanArray>? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        // Byte mode overhead: 4-bit mode + 8-bit count + payload + up to 4-bit terminator
        val spec = VERSION_SPECS.firstOrNull { bytes.size + 2 <= it.dataCodewords } ?: return null

        val bits = ArrayList<Boolean>(spec.dataCodewords * 8)
        fun appendBits(value: Int, count: Int) {
            for (i in count - 1 downTo 0) {
                bits.add(((value ushr i) and 1) != 0)
            }
        }

        // Mode 0100 (Byte), 8-bit length, payload
        appendBits(0b0100, 4)
        appendBits(bytes.size, 8)
        for (b in bytes) appendBits(b.toInt() and 0xFF, 8)

        val capacityBits = spec.dataCodewords * 8
        val terminator = minOf(4, capacityBits - bits.size)
        appendBits(0, terminator)
        while (bits.size % 8 != 0) bits.add(false)

        val data = ByteArray(spec.dataCodewords)
        val byteCount = bits.size / 8
        for (i in 0 until byteCount) {
            var v = 0
            for (b in 0 until 8) {
                v = (v shl 1) or if (bits[i * 8 + b]) 1 else 0
            }
            data[i] = v.toByte()
        }
        var padIdx = 0
        for (i in byteCount until spec.dataCodewords) {
            data[i] = (if (padIdx % 2 == 0) 0xEC else 0x11).toByte()
            padIdx++
        }

        val ecc = computeReedSolomon(data, spec.ecCodewords)
        val allCodewords = ByteArray(data.size + ecc.size)
        System.arraycopy(data, 0, allCodewords, 0, data.size)
        System.arraycopy(ecc, 0, allCodewords, data.size, ecc.size)

        val size = spec.size
        val baseModules = Array(size) { BooleanArray(size) }
        val isFunction = Array(size) { BooleanArray(size) }

        fun setFunc(r: Int, c: Int, dark: Boolean) {
            baseModules[r][c] = dark
            isFunction[r][c] = true
        }

        // Finder patterns + separators
        fun drawFinder(top: Int, left: Int) {
            for (dr in -1..7) {
                for (dc in -1..7) {
                    val r = top + dr
                    val c = left + dc
                    if (r !in 0 until size || c !in 0 until size) continue
                    val dark = dr in 0..6 && dc in 0..6 && (
                        dr == 0 || dr == 6 || dc == 0 || dc == 6 ||
                            (dr in 2..4 && dc in 2..4)
                        )
                    setFunc(r, c, dark)
                }
            }
        }
        drawFinder(0, 0)
        drawFinder(0, size - 7)
        drawFinder(size - 7, 0)

        // Timing patterns
        for (i in 8 until size - 8) {
            val dark = i % 2 == 0
            setFunc(6, i, dark)
            setFunc(i, 6, dark)
        }

        // Alignment pattern (Versions 2..4 have a single alignment pattern at (pos, pos))
        if (spec.alignmentPos > 0) {
            val center = spec.alignmentPos
            for (dr in -2..2) {
                for (dc in -2..2) {
                    val dark = maxOf(kotlin.math.abs(dr), kotlin.math.abs(dc)) != 1
                    setFunc(center + dr, center + dc, dark)
                }
            }
        }

        // Dark module
        setFunc(size - 8, 8, true)

        // Reserve format info cells
        for (i in 0..8) {
            if (i != 6) {
                isFunction[8][i] = true
                isFunction[i][8] = true
            }
        }
        for (i in 0 until 8) {
            isFunction[8][size - 1 - i] = true
            isFunction[size - 1 - i][8] = true
        }

        // Place data bits in zigzag columns right-to-left
        var bitIdx = 0
        val totalBits = allCodewords.size * 8
        var col = size - 1
        var upward = true
        while (col > 0) {
            if (col == 6) col-- // Skip vertical timing column
            for (step in 0 until size) {
                val r = if (upward) size - 1 - step else step
                for (dc in 0..1) {
                    val c = col - dc
                    if (!isFunction[r][c]) {
                        val dark = if (bitIdx < totalBits) {
                            val b = allCodewords[bitIdx ushr 3].toInt() and 0xFF
                            ((b ushr (7 - (bitIdx and 7))) and 1) != 0
                        } else {
                            false
                        }
                        baseModules[r][c] = dark
                        bitIdx++
                    }
                }
            }
            col -= 2
            upward = !upward
        }

        // Pick lowest-penalty mask (0..7)
        var bestMatrix: Array<BooleanArray>? = null
        var bestPenalty = Int.MAX_VALUE
        for (mask in 0..7) {
            val mat = Array(size) { r -> baseModules[r].clone() }
            for (r in 0 until size) {
                for (c in 0 until size) {
                    if (!isFunction[r][c] && shouldInvert(mask, r, c)) {
                        mat[r][c] = !mat[r][c]
                    }
                }
            }
            writeFormatBits(mat, FORMAT_INFO_L[mask])
            val penalty = evaluatePenalty(mat)
            if (penalty < bestPenalty) {
                bestPenalty = penalty
                bestMatrix = mat
            }
        }
        return bestMatrix
    }

    private fun shouldInvert(mask: Int, r: Int, c: Int): Boolean = when (mask) {
        0 -> (r + c) % 2 == 0
        1 -> r % 2 == 0
        2 -> c % 3 == 0
        3 -> (r + c) % 3 == 0
        4 -> ((r / 2) + (c / 3)) % 2 == 0
        5 -> (r * c) % 2 + (r * c) % 3 == 0
        6 -> ((r * c) % 2 + (r * c) % 3) % 2 == 0
        else -> ((r + c) % 2 + (r * c) % 3) % 2 == 0
    }

    private fun writeFormatBits(mat: Array<BooleanArray>, fmt: Int) {
        val size = mat.size
        // Bit 14 (MSB) -> 0 (LSB)
        fun bit(pos: Int): Boolean = ((fmt ushr pos) and 1) != 0
        // Around top-left finder
        for (i in 0..5) mat[8][i] = bit(14 - i)
        mat[8][7] = bit(8)
        mat[8][8] = bit(7)
        mat[7][8] = bit(6)
        for (i in 0..5) mat[5 - i][8] = bit(5 - i)
        // Bottom-left & top-right
        for (i in 0..6) mat[size - 1 - i][8] = bit(14 - i)
        for (i in 0..7) mat[8][size - 8 + i] = bit(7 - i)
    }

    private fun evaluatePenalty(mat: Array<BooleanArray>): Int {
        val n = mat.size
        var score = 0
        // Rule 1: runs of 5+ same-colored modules in rows & cols
        for (r in 0 until n) {
            var run = 1
            for (c in 1 until n) {
                if (mat[r][c] == mat[r][c - 1]) {
                    run++
                    if (run == 5) score += 3 else if (run > 5) score += 1
                } else run = 1
            }
        }
        for (c in 0 until n) {
            var run = 1
            for (r in 1 until n) {
                if (mat[r][c] == mat[r - 1][c]) {
                    run++
                    if (run == 5) score += 3 else if (run > 5) score += 1
                } else run = 1
            }
        }
        // Rule 2: 2x2 blocks
        for (r in 0 until n - 1) {
            for (c in 0 until n - 1) {
                val v = mat[r][c]
                if (v == mat[r][c + 1] && v == mat[r + 1][c] && v == mat[r + 1][c + 1]) {
                    score += 3
                }
            }
        }
        return score
    }

    private fun gfMul(a: Int, b: Int): Int {
        var x = a
        var y = b
        var res = 0
        while (y > 0) {
            if ((y and 1) != 0) res = res xor x
            x = x shl 1
            if ((x and 0x100) != 0) x = x xor 0x11D
            y = y ushr 1
        }
        return res
    }

    private fun computeReedSolomon(data: ByteArray, ecCount: Int): ByteArray {
        var gen = intArrayOf(1)
        var root = 1
        for (i in 0 until ecCount) {
            val next = IntArray(gen.size + 1)
            for (j in gen.indices) {
                next[j] = next[j] xor gen[j]
                next[j + 1] = next[j + 1] xor gfMul(gen[j], root)
            }
            gen = next
            root = gfMul(root, 2)
        }

        val rem = IntArray(ecCount)
        for (b in data) {
            val factor = (b.toInt() and 0xFF) xor rem[0]
            System.arraycopy(rem, 1, rem, 0, ecCount - 1)
            rem[ecCount - 1] = 0
            for (j in 0 until ecCount) {
                rem[j] = rem[j] xor gfMul(gen[j + 1], factor)
            }
        }
        return ByteArray(ecCount) { rem[it].toByte() }
    }
}
