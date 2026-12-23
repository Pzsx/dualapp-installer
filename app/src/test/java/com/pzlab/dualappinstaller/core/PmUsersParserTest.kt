package com.pzlab.dualappinstaller.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PmUsersParserTest {

    private val sample = """
        Users:
        	UserInfo{0:Owner:c13} running
        	UserInfo{96:DUAL_APP:410} running
        	UserInfo{150:Secure Folder:10} running
    """.trimIndent()

    @Test
    fun parsesUserInfoLines() {
        val users = PmUsersParser.parse(sample)
        assertEquals(3, users.size)
        assertEquals(AndroidUser(0, "Owner", "c13"), users[0])
        assertEquals(AndroidUser(96, "DUAL_APP", "410"), users[1])
        assertEquals(AndroidUser(150, "Secure Folder", "10"), users[2])
    }

    @Test
    fun parsesEmptyAndGarbageOutput() {
        assertTrue(PmUsersParser.parse("").isEmpty())
        assertTrue(PmUsersParser.parse("Error: something went wrong").isEmpty())
    }

    @Test
    fun candidatesExcludeOwnerAndSecureFolder() {
        val candidates = PmUsersParser.candidates(PmUsersParser.parse(sample))
        assertEquals(listOf(96), candidates.map { it.id })
    }

    @Test
    fun candidatesPutDualAppFirstThenAscendingId() {
        val output = """
            Users:
            	UserInfo{0:Owner:c13} running
            	UserInfo{10:Island:10} running
            	UserInfo{97:DUAL_APP:410} running
            	UserInfo{95:DUAL_APP:410} running
            	UserInfo{150:Secure Folder:10} running
        """.trimIndent()
        val candidates = PmUsersParser.candidates(PmUsersParser.parse(output))
        assertEquals(listOf(95, 97, 10), candidates.map { it.id })
    }

    @Test
    fun defaultSelectionPrefersDualApp() {
        val output = """
            UserInfo{0:Owner:c13} running
            UserInfo{10:Island:10} running
            UserInfo{96:DUAL_APP:410} running
        """.trimIndent()
        val selected = PmUsersParser.defaultSelection(PmUsersParser.candidates(PmUsersParser.parse(output)))
        assertEquals(96, selected?.id)
        assertTrue(PmUsersParser.isDualApp(selected!!))
    }

    @Test
    fun defaultSelectionFallsBackToFirstSecondaryUser() {
        val output = """
            UserInfo{0:Owner:c13} running
            UserInfo{10:Island:10} running
        """.trimIndent()
        val selected = PmUsersParser.defaultSelection(PmUsersParser.candidates(PmUsersParser.parse(output)))
        assertEquals(10, selected?.id)
        assertFalse(PmUsersParser.isDualApp(selected!!))
    }

    @Test
    fun defaultSelectionIsNullWhenOnlyOwnerAndSecureFolder() {
        val output = """
            UserInfo{0:Owner:c13} running
            UserInfo{150:Secure Folder:10} running
        """.trimIndent()
        assertNull(PmUsersParser.defaultSelection(PmUsersParser.candidates(PmUsersParser.parse(output))))
    }

    @Test
    fun buildsChipsWithDisplayName() {
        val candidates = PmUsersParser.candidates(PmUsersParser.parse(sample))
        val chips = PmUsersParser.chips(candidates)
        assertEquals(1, chips.size)
        assertEquals(UserChip(96, "DUAL_APP", true), chips[0])
    }

    @Test
    fun chipNameFallsBackWhenBlank() {
        val chips = PmUsersParser.chips(listOf(AndroidUser(95, "", "0")))
        assertEquals("user 95", chips[0].name)
    }

    @Test
    fun dualAppMatchIsCaseInsensitive() {
        assertTrue(PmUsersParser.isDualApp(AndroidUser(95, "dual_app", "")))
        assertFalse(PmUsersParser.isDualApp(AndroidUser(95, "Work", "")))
    }

    @Test
    fun statusTextMatchesBriefWording() {
        assertEquals("Shizuku 미설치", ShizukuStatusText.title(ShizukuStatus.NOT_INSTALLED))
        assertEquals("Shizuku 미실행", ShizukuStatusText.title(ShizukuStatus.NOT_RUNNING))
        assertEquals("권한 필요", ShizukuStatusText.title(ShizukuStatus.PERMISSION_REQUIRED))
        assertEquals("연결됨 (uid=2000)", ShizukuStatusText.title(ShizukuStatus.READY, 2000))
        assertEquals("연결됨", ShizukuStatusText.title(ShizukuStatus.READY, null))
        assertEquals("셸 서비스 연결됨", ShizukuStatusText.hint(ShizukuStatus.READY, true))
        assertEquals("셸 서비스 연결 중…", ShizukuStatusText.hint(ShizukuStatus.READY, false))
    }
}
