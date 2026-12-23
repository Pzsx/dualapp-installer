package com.pzlab.dualappinstaller.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolveActivityParserTest {

    @Test
    fun parsesBriefComponentLine() {
        val output = """
            priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
            com.pickle.client/.MainActivity
        """.trimIndent()
        assertEquals("com.pickle.client/.MainActivity", ResolveActivityParser.parse(output))
    }

    @Test
    fun parsesFullComponentForm() {
        val output = "com.kakao.talk/com.kakao.talk.activity.SplashActivity"
        assertEquals("com.kakao.talk/com.kakao.talk.activity.SplashActivity", ResolveActivityParser.parse(output))
    }

    @Test
    fun returnsNullWhenNoActivityFound() {
        val output = "No activity found"
        assertNull(ResolveActivityParser.parse(output))
        assertNull(ResolveActivityParser.parse(""))
    }

    @Test
    fun ignoresWarningLinesWithSlashesOrSpaces() {
        val output = """
            WARNING: linker: lib/foo.so
            priority=0 preferredOrder=0 match=0x108000 specificIndex=-1 isDefault=true
            com.pickle.client/.MainActivity
        """.trimIndent()
        assertEquals("com.pickle.client/.MainActivity", ResolveActivityParser.parse(output))
    }

    @Test
    fun takesLastComponentWhenMultipleLinesMatch() {
        val output = """
            com.foo/.FirstActivity
            com.foo/.SecondActivity
        """.trimIndent()
        assertEquals("com.foo/.SecondActivity", ResolveActivityParser.parse(output))
    }

    @Test
    fun validatesSafePackagesAndComponents() {
        assertTrue(ResolveActivityParser.isSafePackage("com.pickle.client"))
        assertFalse(ResolveActivityParser.isSafePackage("com.pickle.client; rm -rf /"))
        assertFalse(ResolveActivityParser.isSafePackage("single"))
        assertTrue(ResolveActivityParser.isSafeComponent("com.pickle.client/.MainActivity"))
        assertFalse(ResolveActivityParser.isSafeComponent("com.foo/.Main; reboot"))
    }
}
