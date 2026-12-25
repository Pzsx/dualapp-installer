package com.pzlab.dualappinstaller.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandConsoleLogicTest {

    @Test
    fun normalizeTrimsAndRejectsBlank() {
        assertEquals("pm list users", CommandConsoleLogic.normalize("  pm list users  "))
        assertNull(CommandConsoleLogic.normalize(""))
        assertNull(CommandConsoleLogic.normalize("   \t "))
        assertNull(CommandConsoleLogic.normalize("\n"))
    }

    @Test
    fun normalizeCollapsesNewlinesIntoOneLine() {
        assertEquals("pm list users && id", CommandConsoleLogic.normalize("pm list users\n&& id"))
    }

    @Test
    fun addHistoryPutsLatestFirstAndDeduplicates() {
        val first = CommandConsoleLogic.addHistory(emptyList(), "pm list users")
        assertEquals(listOf("pm list users"), first)
        val second = CommandConsoleLogic.addHistory(first, " id ")
        assertEquals(listOf("id", "pm list users"), second)
        val again = CommandConsoleLogic.addHistory(second, "pm list users")
        assertEquals(listOf("pm list users", "id"), again)
    }

    @Test
    fun addHistoryKeepsAtMostFiveEntries() {
        var history = emptyList<String>()
        for (i in 1..8) history = CommandConsoleLogic.addHistory(history, "cmd $i")
        assertEquals(5, history.size)
        assertEquals(listOf("cmd 8", "cmd 7", "cmd 6", "cmd 5", "cmd 4"), history)
    }

    @Test
    fun addHistoryIgnoresBlankInput() {
        val history = listOf("pm list users")
        assertEquals(history, CommandConsoleLogic.addHistory(history, "   "))
    }

    @Test
    fun suggestionsShowDefaultsOnlyWhenHistoryIsEmpty() {
        val defaults = CommandConsoleLogic.suggestions(emptyList())
        assertEquals(CommandConsoleLogic.DEFAULT_SUGGESTIONS, defaults)
        assertTrue(defaults.contains("pm list users"))

        val recent = CommandConsoleLogic.suggestions(listOf("id", "pm list users"))
        assertEquals(listOf("id", "pm list users"), recent)
        assertFalse(recent.contains("pm list packages -3 --user 0 | head -20"))
    }

    @Test
    fun historyEncodingRoundTrips() {
        val history = listOf("pm list users", "id", "cmd 3", "cmd 4", "cmd 5", "cmd 6")
        val encoded = CommandConsoleLogic.encodeHistory(history)
        assertEquals(listOf("pm list users", "id", "cmd 3", "cmd 4", "cmd 5"), CommandConsoleLogic.decodeHistory(encoded))
        assertEquals(emptyList<String>(), CommandConsoleLogic.decodeHistory(null))
        assertEquals(emptyList<String>(), CommandConsoleLogic.decodeHistory(""))
    }

    @Test
    fun formatEntryShowsCommandExitCodeAndOutput() {
        val entry = CommandConsoleLogic.formatEntry(
            "pm list users",
            ShellResult(0, "Users:\n\tUserInfo{0:Pz Lab:13} running\n"),
        )
        assertEquals("$ pm list users\nexit=0\nUsers:\n\tUserInfo{0:Pz Lab:13} running", entry)
    }

    @Test
    fun formatEntryMarksEmptyOutput() {
        val entry = CommandConsoleLogic.formatEntry("true", ShellResult(0, "  \n"))
        assertEquals("$ true\nexit=0\n(출력 없음)", entry)
    }

    @Test
    fun formatEntryAddsTimeoutLineForTimedOutCommand() {
        val entry = CommandConsoleLogic.formatEntry("sleep 99", ShellResult(CommandConsoleLogic.TIMEOUT_EXIT_CODE, "partial"))
        assertEquals("$ sleep 99\nexit=-2 (시간 초과 15초)\npartial", entry)
    }

    @Test
    fun formatEntryDoesNotRepeatTimeoutTextFromService() {
        val raw = "partial\n[시간 초과 15초 — 프로세스를 종료했습니다]"
        val entry = CommandConsoleLogic.formatEntry("sleep 99", ShellResult(-2, raw))
        assertFalse(entry.contains("exit=-2 (시간 초과"))
        assertTrue(entry.contains("exit=-2\n"))
        assertTrue(entry.contains("[시간 초과 15초 — 프로세스를 종료했습니다]"))
    }

    @Test
    fun appendLogKeepsEarlierOutputSeparated() {
        val first = CommandConsoleLogic.formatEntry("id", ShellResult(0, "uid=2000(shell)"))
        val second = CommandConsoleLogic.formatEntry("whoami", ShellResult(0, "shell"))
        val combined = CommandConsoleLogic.appendLog(first, second)
        assertEquals("$first\n\n$second", combined)
        assertEquals(second, CommandConsoleLogic.appendLog("", second))
        assertEquals(first, CommandConsoleLogic.appendLog("  \n", first))
    }
}
