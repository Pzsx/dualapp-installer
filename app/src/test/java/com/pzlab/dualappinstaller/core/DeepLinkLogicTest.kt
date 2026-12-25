package com.pzlab.dualappinstaller.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeepLinkLogicTest {

    @Test
    fun acceptsAppLinkWithUserQuery() {
        val url = "https://pzsx.github.io/open/dualapp?user=96"
        assertTrue(DeepLinkLogic.isAppLink(url))
        assertEquals(96, DeepLinkLogic.parseUserId(url))
        assertEquals(DeepLinkLogic.Link(96), DeepLinkLogic.parse(url))
    }

    @Test
    fun acceptsAppLinkWithoutQueryAndWithTrailingSlash() {
        assertTrue(DeepLinkLogic.isAppLink("https://pzsx.github.io/open/dualapp"))
        assertTrue(DeepLinkLogic.isAppLink("https://pzsx.github.io/open/dualapp/"))
        assertTrue(DeepLinkLogic.isAppLink("https://pzsx.github.io/open/dualapp/?user=95"))
        assertNull(DeepLinkLogic.parseUserId("https://pzsx.github.io/open/dualapp"))
        assertEquals(95, DeepLinkLogic.parseUserId("https://pzsx.github.io/open/dualapp/?user=95"))
    }

    @Test
    fun acceptsUserParameterAmongOthers() {
        assertEquals(97, DeepLinkLogic.parseUserId("https://pzsx.github.io/open/dualapp?foo=1&user=97&bar=2"))
        assertEquals(96, DeepLinkLogic.parseUserId("https://pzsx.github.io/open/dualapp?user=96&x=y"))
    }

    @Test
    fun rejectsOtherHostsSchemesAndPaths() {
        assertFalse(DeepLinkLogic.isAppLink("http://pzsx.github.io/open/dualapp?user=96"))
        assertFalse(DeepLinkLogic.isAppLink("https://example.com/open/dualapp?user=96"))
        assertFalse(DeepLinkLogic.isAppLink("https://pzsx.github.io/open/photo-frame"))
        assertFalse(DeepLinkLogic.isAppLink("https://pzsx.github.io/other/dualapp?user=96"))
        assertFalse(DeepLinkLogic.isAppLink("https://pzsx.github.io/"))
        assertFalse(DeepLinkLogic.isAppLink(""))
        assertFalse(DeepLinkLogic.isAppLink(null))
        assertFalse(DeepLinkLogic.isAppLink("not a url"))
        assertNull(DeepLinkLogic.parse("https://pzsx.github.io/open/photo-frame?user=96"))
    }

    @Test
    fun ignoresInvalidUserValues() {
        assertNotNull(DeepLinkLogic.parse("https://pzsx.github.io/open/dualapp"))
        assertNull(DeepLinkLogic.parseUserId("https://pzsx.github.io/open/dualapp?user=abc"))
        assertNull(DeepLinkLogic.parseUserId("https://pzsx.github.io/open/dualapp?user="))
        assertNull(DeepLinkLogic.parseUserId("https://pzsx.github.io/open/dualapp?user=0"))
        assertNull(DeepLinkLogic.parseUserId("https://pzsx.github.io/open/dualapp?user=-3"))
        assertNull(DeepLinkLogic.parseUserId("https://pzsx.github.io/open/dualapp?uid=96"))
    }

    @Test
    fun notFoundMessageNamesTheRequestedProfile() {
        assertEquals("요청한 프로필 96번을 찾지 못해 기본 프로필을 선택했습니다.", DeepLinkLogic.notFoundMessage(96))
    }
}
