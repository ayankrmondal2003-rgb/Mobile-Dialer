package com.ayan.dialer.recorder

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Recording file names: when, and which input, never who. "call_2026-12-28_10-15-03_vr.m4a".
 * No number or name ever goes into a file name.
 */
object RecordingNames {
    private val Stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")
    private val Pattern = Regex("""call_(\d{4}-\d{2}-\d{2}_\d{2}-\d{2}-\d{2})_([a-z]+)\.m4a""")

    fun fileName(startMillis: Long, zone: ZoneId, source: RecordingSource): String =
        "call_" + Stamp.format(Instant.ofEpochMilli(startMillis).atZone(zone)) + "_" + source.key + ".m4a"

    /** When and with which input a file was recorded; null for files this app didn't name. */
    fun parse(fileName: String): Pair<LocalDateTime, RecordingSource>? {
        val m = Pattern.matchEntire(fileName) ?: return null
        val source = RecordingSource.fromKey(m.groupValues[2]) ?: return null
        return LocalDateTime.parse(m.groupValues[1], Stamp) to source
    }
}
