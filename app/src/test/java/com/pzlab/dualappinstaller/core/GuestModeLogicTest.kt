package com.pzlab.dualappinstaller.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestModeLogicTest {

    // Real `pm list users` output from the Flip4 (2026-12-24): guest 11 has flags 414.
    private val flip4Output = """
        Users:
        	UserInfo{0:주인:4c13} running
        	UserInfo{10: Island :1030} running
        	UserInfo{11:Guest:414} running
        	UserInfo{95:DUAL_APP:20001010} running
        	UserInfo{150:Secure Folder:10061030} running
    """.trimIndent()

    @Test
    fun guestFullUserIsGuest() {
        assertTrue(GuestModeLogic.isGuestUser(AndroidUser(11, "Guest", "414")))
    }

    @Test
    fun digitalLegacyAndDemoFullUsersAreGuest() {
        assertTrue(GuestModeLogic.isGuestUser(AndroidUser(11, "디지털 유산", "410")))
        assertTrue(GuestModeLogic.isGuestUser(AndroidUser(12, "DemoTest", "500")))
    }

    @Test
    fun dualAppIsNotGuest() {
        assertFalse(GuestModeLogic.isGuestUser(AndroidUser(95, "DUAL_APP", "20001010")))
        assertFalse(GuestModeLogic.isGuestUser(AndroidUser(96, "dual_app", "20001010")))
    }

    @Test
    fun managedWorkProfileIsNotGuest() {
        assertFalse(GuestModeLogic.isGuestUser(AndroidUser(10, " Island ", "1030")))
    }

    @Test
    fun secureFolderAndOwnerAreNotGuest() {
        assertFalse(GuestModeLogic.isGuestUser(AndroidUser(150, "Secure Folder", "10061030")))
        assertFalse(GuestModeLogic.isGuestUser(AndroidUser(0, "주인", "4c13")))
    }

    @Test
    fun cloneProfileIsNotGuest() {
        assertFalse(GuestModeLogic.isGuestUser(AndroidUser(12, "CloneSpace", "1010")))
    }

    @Test
    fun realFlip4UsersClassifyCorrectly() {
        val users = PmUsersParser.parse(flip4Output)
        assertEquals(5, users.size)
        assertFalse(GuestModeLogic.isGuestUser(users.first { it.id == 0 }))
        assertFalse(GuestModeLogic.isGuestUser(users.first { it.id == 10 }))
        assertTrue(GuestModeLogic.isGuestUser(users.first { it.id == 11 }))
        assertFalse(GuestModeLogic.isGuestUser(users.first { it.id == 95 }))
        assertFalse(GuestModeLogic.isGuestUser(users.first { it.id == 150 }))
    }

    @Test
    fun chipsMarkOnlyGuestUserAsGuest() {
        val chips = PmUsersParser.chips(PmUsersParser.candidates(PmUsersParser.parse(flip4Output)))
        assertEquals(listOf(95, 10, 11), chips.map { it.id })
        val dual = chips.first { it.id == 95 }
        assertTrue(dual.isDualApp)
        assertFalse(dual.isWorkProfile)
        assertFalse(dual.isGuest)
        val work = chips.first { it.id == 10 }
        assertTrue(work.isWorkProfile)
        assertFalse(work.isGuest)
        val guest = chips.first { it.id == 11 }
        assertFalse(guest.isDualApp)
        assertFalse(guest.isWorkProfile)
        assertTrue(guest.isGuest)
    }

    @Test
    fun launchButtonHiddenOnlyForGuest() {
        assertFalse(GuestModeLogic.showLaunchButton(installed = true, isGuest = true))
        assertFalse(GuestModeLogic.showLaunchButton(installed = false, isGuest = true))
        assertTrue(GuestModeLogic.showLaunchButton(installed = true, isGuest = false))
        assertFalse(GuestModeLogic.showLaunchButton(installed = false, isGuest = false))
    }

    @Test
    fun launchGuardBlocksGuestAndAllowsProfiles() {
        assertFalse(GuestModeLogic.canLaunch(isGuest = true))
        assertTrue(GuestModeLogic.canLaunch(isGuest = false))
    }

    @Test
    fun guestChipHelperHandlesNullAndChips() {
        assertFalse(GuestModeLogic.isGuestChip(null))
        assertFalse(GuestModeLogic.isGuestChip(UserChip(95, "DUAL_APP", isDualApp = true)))
        assertTrue(GuestModeLogic.isGuestChip(UserChip(11, "Guest", isDualApp = false, isGuest = true)))
    }

    @Test
    fun noticeTextMatchesBrief() {
        assertEquals("게스트는 설치·삭제만 지원합니다. 실행은 전환 후 이용하세요.", GuestModeLogic.GUEST_NOTICE)
    }
}
