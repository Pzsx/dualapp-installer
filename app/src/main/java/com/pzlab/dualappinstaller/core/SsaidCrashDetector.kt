package com.pzlab.dualappinstaller.core

/**
 * Detects the Samsung DUAL_APP SSAID crash right after `am start`:
 * a fresh dual-messenger profile sometimes crashes on launch with
 * `generateSsaidLocked` / `Ssaid settings not accessible` / `IllegalStateException`.
 */
object SsaidCrashDetector {

    /** Returns only the log lines printed after [marker] (a line captured just before `am start`). */
    fun linesAfterMarker(output: String, marker: String?): List<String> {
        val lines = output.lines().map { it.trimEnd() }.filter { it.isNotBlank() }
        if (marker.isNullOrBlank()) return lines
        val target = marker.trimEnd()
        val index = lines.indexOfLast { it == target }
        return if (index >= 0) lines.drop(index + 1) else lines
    }

    /**
     * [lines] come from `logcat -b events -b crash -d -t N`.
     * [packageName] is the app that was just launched. A line (events buffer) or crash block
     * (crash buffer, introduced by `Process: <pkg>, PID: ...`) for that package containing
     * ssaid / IllegalStateException counts as the crash.
     */
    fun detect(lines: List<String>, packageName: String): Boolean {
        val pkg = packageName.lowercase()
        var crashBlockForPkg = false
        for (raw in lines) {
            val line = raw.trim().lowercase()
            if (line.isEmpty()) {
                crashBlockForPkg = false
                continue
            }
            val processIndex = line.indexOf("process:")
            if (processIndex >= 0) {
                val proc = line.substring(processIndex + "process:".length).substringBefore(',').trim()
                crashBlockForPkg = proc == pkg || proc.startsWith("$pkg:")
            } else if (line.startsWith("am_")) {
                crashBlockForPkg = false
            }
            val mentionsPkg = line.contains(pkg)
            val hasSsaid = line.contains("ssaid") // generateSsaidLocked / Ssaid settings not accessible
            val hasIllegalState = line.contains("illegalstateexception")
            if ((mentionsPkg || crashBlockForPkg) && (hasSsaid || hasIllegalState)) return true
        }
        return false
    }
}
