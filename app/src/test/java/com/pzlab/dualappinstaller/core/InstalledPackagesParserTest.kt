package com.pzlab.dualappinstaller.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstalledPackagesParserTest {

    @Test
    fun parsesPackageLines() {
        val output = """
            package:com.pickle.client
            package:com.kakao.talk
            package:com.android.chrome
        """.trimIndent()
        assertEquals(setOf("com.pickle.client", "com.kakao.talk", "com.android.chrome"), InstalledPackagesParser.parse(output))
    }

    @Test
    fun ignoresNoiseAndDuplicates() {
        val output = """
            WARNING: linker: something
            package:com.pickle.client
            package:com.pickle.client
            package: com.kakao.talk 
            not a package line
        """.trimIndent()
        val parsed = InstalledPackagesParser.parse(output)
        assertEquals(setOf("com.pickle.client", "com.kakao.talk"), parsed)
    }

    @Test
    fun handlesEmptyOutput() {
        assertTrue(InstalledPackagesParser.parse("").isEmpty())
    }

    @Test
    fun stripsTrailingUidField() {
        val parsed = InstalledPackagesParser.parse("package:com.foo.bar uid:10086")
        assertTrue(parsed.contains("com.foo.bar"))
        assertFalse(parsed.contains("uid:10086"))
    }
}
