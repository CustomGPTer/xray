// SPDX-License-Identifier: GPL-3.0-only
// X-Ray – Copyright (C) 2026 Jonathan Jackson – torusapps.com
// Forks must keep the torusapps.com credit. See NOTICE.
package com.jonjackson.xray.core.scan

import java.io.File
import java.util.zip.ZipFile

/**
 * Minimal, allocation-light reader that lists the classes *defined* in a dex file
 * (class_defs → type_ids → string_ids). No third-party parser needed for scanning.
 */
object DexClassReader {

    fun isDex(b: ByteArray) = b.size > 0x70 && b[0] == 'd'.code.toByte() && b[1] == 'e'.code.toByte() &&
        b[2] == 'x'.code.toByte() && b[3] == '\n'.code.toByte()

    /** Calls [onClass] with each defined class descriptor, e.g. `Lcom/example/Foo;`. Returns class count. */
    fun forEachDefinedClass(dex: ByteArray, onClass: (String) -> Unit): Int {
        if (!isDex(dex)) return 0
        val stringIdsOff = u32(dex, 0x3C)
        val typeIdsSize = u32(dex, 0x40)
        val typeIdsOff = u32(dex, 0x44)
        val classDefsSize = u32(dex, 0x60)
        val classDefsOff = u32(dex, 0x64)
        if (classDefsOff <= 0 || classDefsOff + classDefsSize * 32L > dex.size) return 0
        var n = 0
        for (i in 0 until classDefsSize) {
            val typeIdx = u32(dex, classDefsOff + i * 32)
            if (typeIdx !in 0 until typeIdsSize) continue
            val strIdx = u32(dex, typeIdsOff + typeIdx * 4)
            val dataOff = u32(dex, stringIdsOff + strIdx * 4)
            onClass(readMutf8(dex, dataOff))
            n++
        }
        return n
    }

    private fun u32(b: ByteArray, o: Int): Int =
        (b[o].toInt() and 0xFF) or ((b[o + 1].toInt() and 0xFF) shl 8) or
            ((b[o + 2].toInt() and 0xFF) shl 16) or ((b[o + 3].toInt() and 0xFF) shl 24)

    private fun readMutf8(b: ByteArray, start: Int): String {
        var p = start
        // skip uleb128 utf16 length
        while (b[p].toInt() and 0x80 != 0) p++
        p++
        val sb = StringBuilder(48)
        while (true) {
            val c = b[p].toInt() and 0xFF
            if (c == 0) break
            when {
                c < 0x80 -> { sb.append(c.toChar()); p++ }
                c and 0xE0 == 0xC0 -> {
                    sb.append((((c and 0x1F) shl 6) or (b[p + 1].toInt() and 0x3F)).toChar()); p += 2
                }
                else -> {
                    sb.append((((c and 0x0F) shl 12) or ((b[p + 1].toInt() and 0x3F) shl 6) or
                        (b[p + 2].toInt() and 0x3F)).toChar()); p += 3
                }
            }
        }
        return sb.toString()
    }

    /** Iterates every classes*.dex entry in an APK. */
    fun forEachDex(apk: File, onSkip: (name: String) -> Unit = {}, block: (name: String, bytes: ByteArray) -> Unit) {
        ZipFile(apk).use { z ->
            val entries = z.entries().toList()
                .filter { !it.isDirectory && it.name.matches(Regex("classes\\d*\\.dex")) }
                .sortedBy { it.name.length * 1000 + it.name.hashCode() % 1000 }
            for (e in entries) {
                if (e.size > 160L * 1024 * 1024) { onSkip(e.name); continue }  // reported, never silently left out
                val bytes = z.getInputStream(e).use { it.readBytes() }
                block(e.name, bytes)
            }
        }
    }
}
