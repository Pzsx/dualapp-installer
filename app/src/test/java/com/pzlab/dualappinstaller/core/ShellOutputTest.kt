package com.pzlab.dualappinstaller.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShellOutputTest {

    @Test
    fun roundTripMultilineOutput() {
        val raw = ShellOutput.encode(0, "Package com.pickle.client installed for user 96\nline2")
        val result = ShellOutput.decode(raw)
        assertEquals(0, result.exitCode)
        assertTrue(result.isSuccess)
        assertEquals("Package com.pickle.client installed for user 96\nline2", result.output)
    }

    @Test
    fun roundTripEmptyOutput() {
        val result = ShellOutput.decode(ShellOutput.encode(1, ""))
        assertEquals(1, result.exitCode)
        assertFalse(result.isSuccess)
        assertEquals("", result.output)
    }

    @Test
    fun decodeRawTextWithoutPrefixIsFailure() {
        val result = ShellOutput.decode("some random text")
        assertEquals(-1, result.exitCode)
        assertEquals("some random text", result.output)
    }

    @Test
    fun decodeNullIsFailure() {
        val result = ShellOutput.decode(null)
        assertEquals(-1, result.exitCode)
        assertEquals("", result.output)
    }

    @Test
    fun decodeKeepsTrailingNewlinesInBody() {
        val result = ShellOutput.decode(ShellOutput.encode(0, "a\n\nb\n"))
        assertEquals(0, result.exitCode)
        assertEquals("a\n\nb\n", result.output)
    }
}
