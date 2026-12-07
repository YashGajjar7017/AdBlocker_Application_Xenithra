package com.prismshield.adblocker.data

import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

/**
 * Ultra-compact, zero-allocation binary-search domain set holding 500,000+ sorted domains
 * in a single contiguous UTF-8 ByteArray + IntArray of offsets (~13 MB RAM for 500k domains).
 */
class PackedSortedDomainSet private constructor(
    private val data: ByteArray,
    private val offsets: IntArray,
    val size: Int
) {

    fun contains(rawDomain: String): Boolean {
        if (size == 0) return false
        val len = rawDomain.length
        if (len == 0) return false

        var low = 0
        var high = size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val cmp = compareAt(mid, rawDomain)
            when {
                cmp < 0 -> low = mid + 1
                cmp > 0 -> high = mid - 1
                else -> return true
            }
        }
        return false
    }

    /**
     * Checks exact domain and all parent domain suffixes (e.g. a.b.c.com -> b.c.com -> c.com)
     * against the 500k packed set without allocating substrings.
     */
    fun findMatchingSuffix(domain: String): String? {
        if (size == 0 || domain.isEmpty()) return null
        if (containsSlice(domain, 0, domain.length)) return domain

        var idx = domain.indexOf('.')
        while (idx != -1 && idx + 1 < domain.length) {
            val start = idx + 1
            if (containsSlice(domain, start, domain.length)) {
                return domain.substring(start)
            }
            idx = domain.indexOf('.', start)
        }
        return null
    }

    private fun containsSlice(domain: String, start: Int, end: Int): Boolean {
        var low = 0
        var high = size - 1
        while (low <= high) {
            val mid = (low + high) ushr 1
            val cmp = compareSliceAt(mid, domain, start, end)
            when {
                cmp < 0 -> low = mid + 1
                cmp > 0 -> high = mid - 1
                else -> return true
            }
        }
        return false
    }

    private fun compareAt(index: Int, target: String): Int {
        return compareSliceAt(index, target, 0, target.length)
    }

    private fun compareSliceAt(index: Int, target: String, start: Int, end: Int): Int {
        val entryStart = offsets[index]
        val entryEnd = offsets[index + 1]
        val entryLen = entryEnd - entryStart
        val targetLen = end - start
        val minLen = minOf(entryLen, targetLen)

        for (i in 0 until minLen) {
            val a = data[entryStart + i].toInt() and 0xFF
            val c = target[start + i]
            val b = (if (c in 'A'..'Z') (c.code + 32) else c.code) and 0xFF
            if (a != b) return a - b
        }
        return entryLen - targetLen
    }

    companion object {
        fun loadFromGzipStream(stream: InputStream): PackedSortedDomainSet {
            GZIPInputStream(stream, 32 * 1024).use { gz ->
                return loadFromReader(BufferedReader(InputStreamReader(gz, Charsets.UTF_8), 32 * 1024))
            }
        }

        fun loadFromLines(lines: Sequence<String>, alreadySorted: Boolean = false): PackedSortedDomainSet {
            val items = if (alreadySorted) {
                lines.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toList()
            } else {
                lines.map { it.trim().lowercase() }.filter { it.isNotEmpty() }.distinct().sorted().toList()
            }
            return packSortedList(items)
        }

        private fun loadFromReader(reader: BufferedReader): PackedSortedDomainSet {
            val baos = ByteArrayOutputStream(12 * 1024 * 1024)
            var offsets = IntArray(520_000)
            var count = 0
            var needsSort = false
            var prev: String? = null

            reader.use { r ->
                var line = r.readLine()
                while (line != null) {
                    val trimmed = line.trim().lowercase()
                    if (trimmed.isNotEmpty() && !trimmed.startsWith("#")) {
                        val prevLine = prev
                        if (prevLine != null && trimmed <= prevLine) {
                            needsSort = true
                        }
                        prev = trimmed
                        if (count + 1 >= offsets.size) {
                            offsets = offsets.copyOf(offsets.size + (offsets.size ushr 1))
                        }
                        offsets[count] = baos.size()
                        val bytes = trimmed.toByteArray(Charsets.UTF_8)
                        baos.write(bytes)
                        count++
                    }
                    line = r.readLine()
                }
            }

            if (needsSort) {
                // Fallback if external file was unsorted
                val rawBytes = baos.toByteArray()
                val list = ArrayList<String>(count)
                for (i in 0 until count) {
                    val s = offsets[i]
                    val e = if (i + 1 < count) offsets[i + 1] else rawBytes.size
                    list.add(String(rawBytes, s, e - s, Charsets.UTF_8))
                }
                return packSortedList(list.distinct().sorted())
            }

            offsets[count] = baos.size()
            return PackedSortedDomainSet(
                data = baos.toByteArray(),
                offsets = offsets.copyOf(count + 1),
                size = count
            )
        }

        private fun packSortedList(sorted: List<String>): PackedSortedDomainSet {
            val baos = ByteArrayOutputStream(sorted.size * 22)
            val offsets = IntArray(sorted.size + 1)
            sorted.forEachIndexed { idx, domain ->
                offsets[idx] = baos.size()
                baos.write(domain.toByteArray(Charsets.UTF_8))
            }
            offsets[sorted.size] = baos.size()
            return PackedSortedDomainSet(
                data = baos.toByteArray(),
                offsets = offsets,
                size = sorted.size
            )
        }
    }
}
