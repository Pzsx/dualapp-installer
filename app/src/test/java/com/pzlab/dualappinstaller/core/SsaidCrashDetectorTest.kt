package com.pzlab.dualappinstaller.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SsaidCrashDetectorTest {

    private val pkg = "com.pickle.client"

    @Test
    fun detectsEventsAmCrashWithGenerateSsaidLocked() {
        val lines = listOf(
            "12-24 08:20:01.100  1000  1001 I am_proc_start: [0,1234,10096,com.pickle.client,activity,com.pickle.client/.MainActivity]",
            "12-24 08:20:01.400  1000  1001 I am_crash: [10096,1234,com.pickle.client,842281345,java.lang.IllegalStateException,Failed to get ssaid: generateSsaidLocked,Settings.java,1234]",
        )
        assertTrue(SsaidCrashDetector.detect(lines, pkg))
    }

    @Test
    fun detectsSsaidSettingsNotAccessibleLineForPackage() {
        val lines = listOf(
            "12-24 08:20:01.400  1000  1001 I am_crash: [10096,1234,com.pickle.client,0,java.lang.RuntimeException,Ssaid settings not accessible,Settings.java,55]",
        )
        assertTrue(SsaidCrashDetector.detect(lines, pkg))
    }

    @Test
    fun detectsIllegalStateExceptionEventForPackage() {
        val lines = listOf(
            "am_crash: [10096,1234,com.pickle.client,0,java.lang.IllegalStateException,boom,Settings.java,55]",
        )
        assertTrue(SsaidCrashDetector.detect(lines, pkg))
    }

    @Test
    fun detectsCrashBufferBlockForPackage() {
        val lines = listOf(
            "12-24 08:20:01.400 1234 1234 E AndroidRuntime: FATAL EXCEPTION: main",
            "12-24 08:20:01.400 1234 1234 E AndroidRuntime: Process: com.pickle.client, PID: 1234",
            "12-24 08:20:01.400 1234 1234 E AndroidRuntime: java.lang.IllegalStateException: Failed to get ssaid",
            "12-24 08:20:01.400 1234 1234 E AndroidRuntime: \tat android.provider.Settings\$GenerationCloudSettings.generateSsaidLocked(Settings.java:55)",
        )
        assertTrue(SsaidCrashDetector.detect(lines, pkg))
    }

    @Test
    fun ignoresUnrelatedCrashOfSamePackage() {
        val lines = listOf(
            "am_crash: [10096,1234,com.pickle.client,0,java.lang.NullPointerException,foo is null,Main.kt,10]",
            "12-24 08:20:01.400 1234 1234 E AndroidRuntime: Process: com.pickle.client, PID: 1234",
            "12-24 08:20:01.400 1234 1234 E AndroidRuntime: java.lang.NullPointerException: Attempt to invoke virtual method",
        )
        assertFalse(SsaidCrashDetector.detect(lines, pkg))
    }

    @Test
    fun ignoresSsaidCrashOfAnotherPackage() {
        val lines = listOf(
            "am_crash: [10010,2222,com.other.app,0,java.lang.IllegalStateException,Failed to get ssaid: generateSsaidLocked,Settings.java,55]",
            "12-24 08:20:01.400 2222 2222 E AndroidRuntime: Process: com.other.app, PID: 2222",
            "12-24 08:20:01.400 2222 2222 E AndroidRuntime: java.lang.IllegalStateException: Failed to get ssaid",
            "12-24 08:20:01.400 2222 2222 E AndroidRuntime: \tat android.provider.Settings\$GenerationCloudSettings.generateSsaidLocked(Settings.java:55)",
        )
        assertFalse(SsaidCrashDetector.detect(lines, pkg))
    }

    @Test
    fun detectsProcessWithSuffixForPackage() {
        val lines = listOf(
            "Process: com.pickle.client:push, PID: 999",
            "java.lang.IllegalStateException: Ssaid settings not accessible",
        )
        assertTrue(SsaidCrashDetector.detect(lines, pkg))
    }

    @Test
    fun linesAfterMarkerReturnsOnlyNewLines() {
        val output = """
            line1
            line2
            line3
        """.trimIndent()
        assertEquals(listOf("line3"), SsaidCrashDetector.linesAfterMarker(output, "line2"))
    }

    @Test
    fun linesAfterMarkerReturnsAllWhenMarkerMissing() {
        val output = "line1\nline2"
        assertEquals(listOf("line1", "line2"), SsaidCrashDetector.linesAfterMarker(output, "not-there"))
        assertEquals(listOf("line1", "line2"), SsaidCrashDetector.linesAfterMarker(output, null))
        assertEquals(listOf("line1", "line2"), SsaidCrashDetector.linesAfterMarker(output, ""))
    }

    @Test
    fun linesAfterMarkerDropsBlankLinesAndTrailingSpaces() {
        val output = "a  \n\nb\nc   \n"
        assertEquals(listOf("b", "c"), SsaidCrashDetector.linesAfterMarker(output, "a"))
    }

    @Test
    fun noticeTextMatchesBrief() {
        assertTrue(SSAID_NOTICE.contains("SSAID 크래시 감지"))
        assertTrue(SSAID_NOTICE.contains("듀얼 메신저 OFF"))
        assertTrue(SSAID_NOTICE.contains("재부팅"))
        assertTrue(SSAID_NOTICE.contains("ON으로 새 프로필 생성 필요"))
    }
}
