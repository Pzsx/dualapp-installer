package com.pzlab.dualappinstaller.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Work profile (managed profile) detection and labels: `pm list users` flags, picking the work
 * profile (never owner 0, Secure Folder 150 or Samsung DUAL_APP), state resolution, ownership
 * and Korean messages. Nothing here touches Android.
 */
class WorkProfileLogicTest {

    private val flip4Users = PmUsersParser.parse(
        """
        Users:
        	UserInfo{0:Owner:4c13} running
        	UserInfo{10:Island:1030} running
        	UserInfo{95:DUAL_APP:20001010} running
        	UserInfo{150:Secure Folder:10061030} running
        """.trimIndent()
    )

    @Test
    fun parsesHexFlags() {
        assertEquals(0x1030, WorkProfileLogic.parseFlags("1030"))
        assertEquals(0x1030, WorkProfileLogic.parseFlags(" 0x1030 "))
        assertEquals(0x10, WorkProfileLogic.parseFlags("10"))
        assertNull(WorkProfileLogic.parseFlags(""))
        assertNull(WorkProfileLogic.parseFlags("xyz"))
        assertNull(WorkProfileLogic.parseFlags("0x"))
    }

    @Test
    fun managedProfileFlagIsOnlyTheManagedBit() {
        assertTrue(WorkProfileLogic.hasManagedProfileFlag("1030"))
        assertTrue(WorkProfileLogic.hasManagedProfileFlag("30"))
        assertTrue(WorkProfileLogic.hasManagedProfileFlag("0x1030"))
        assertFalse(WorkProfileLogic.hasManagedProfileFlag("10"))
        assertFalse(WorkProfileLogic.hasManagedProfileFlag("20001010"))
        assertFalse(WorkProfileLogic.hasManagedProfileFlag("c13"))
        assertFalse(WorkProfileLogic.hasManagedProfileFlag(""))
    }

    @Test
    fun findsTheWorkProfileAmongAllUsers() {
        val found = WorkProfileLogic.findManagedProfile(flip4Users)
        assertEquals(10, found?.id)
        assertEquals("Island", found?.name)
        assertFalse(WorkProfileLogic.isManagedProfileUser(flip4Users.first { it.id == 95 }))
        assertFalse(WorkProfileLogic.isManagedProfileUser(flip4Users.first { it.id == 150 }))
        assertFalse(WorkProfileLogic.isManagedProfileUser(flip4Users.first { it.id == 0 }))
    }

    @Test
    fun secureFolderAndDualAppAreNeverTheWorkProfile() {
        val users = PmUsersParser.parse(
            """
            UserInfo{0:Owner:4c13} running
            UserInfo{95:DUAL_APP:20001010} running
            UserInfo{150:Secure Folder:10061030} running
            """.trimIndent()
        )
        assertNull(WorkProfileLogic.findManagedProfile(users))
        // A Samsung DUAL_APP user is excluded even if its flags carry the managed bit.
        assertNull(WorkProfileLogic.findManagedProfile(listOf(AndroidUser(95, "DUAL_APP", "1030"))))
    }

    @Test
    fun workProfileIdIsWhateverTheOsAssigns() {
        val users = listOf(AndroidUser(11, "업무 프로필", "1030"))
        val status = WorkProfileLogic.resolve(
            users,
            WorkProfileFacts(supported = true, provisioningAllowed = false, accessibleProfileIds = setOf(11)),
        )
        assertTrue(status.present)
        assertEquals(11, status.userId)
        assertEquals("업무 프로필", status.name)
        assertEquals("이미 업무 프로필이 있습니다", WorkProfileLogic.statusTitle(status))
        assertEquals("user 11 · 업무 프로필", WorkProfileLogic.statusDetail(status))
    }

    @Test
    fun accessibleProfileIdsPreferTheProfileUserManagerReports() {
        val users = listOf(
            AndroidUser(10, "Old", "1030"),
            AndroidUser(11, "New", "1030"),
        )
        assertEquals(11, WorkProfileLogic.findManagedProfile(users, setOf(11))?.id)
        assertEquals(10, WorkProfileLogic.findManagedProfile(users, emptySet())?.id)
    }

    @Test
    fun noWorkProfileAllowsCreation() {
        val status = WorkProfileLogic.resolve(
            listOf(AndroidUser(0, "Owner", "4c13")),
            WorkProfileFacts(supported = true, provisioningAllowed = true),
        )
        assertFalse(status.present)
        assertTrue(status.canCreate)
        assertEquals("업무 프로필이 없습니다", WorkProfileLogic.statusTitle(status))
        assertNull(WorkProfileLogic.statusDetail(status))
        assertEquals(WorkProfileLogic.NONE_HINT, WorkProfileLogic.statusHint(status))
    }

    @Test
    fun existingWorkProfileCannotBeCreatedAgain() {
        val status = WorkProfileLogic.resolve(
            flip4Users,
            WorkProfileFacts(supported = true, provisioningAllowed = true, accessibleProfileIds = setOf(10, 95)),
        )
        assertTrue(status.present)
        assertEquals(10, status.userId)
        assertFalse(status.canCreate)
        assertFalse(status.provisioningAllowed)
        assertFalse(status.ownedByThisApp)
        assertEquals(WorkProfileLogic.OTHER_OWNER_HINT, WorkProfileLogic.statusHint(status))
    }

    @Test
    fun ownershipIsOnlyForTheProfileThisAppCreated() {
        val facts = WorkProfileFacts(supported = true, provisioningAllowed = false)
        val owned = WorkProfileLogic.resolve(flip4Users, facts, ownedProfileId = 10)
        assertTrue(owned.ownedByThisApp)
        assertEquals(WorkProfileLogic.OWNED_DELETE_HINT, WorkProfileLogic.statusHint(owned))

        val otherOwnedId = WorkProfileLogic.resolve(flip4Users, facts, ownedProfileId = 11)
        assertFalse(otherOwnedId.ownedByThisApp)
        assertEquals(WorkProfileLogic.OTHER_OWNER_HINT, WorkProfileLogic.statusHint(otherOwnedId))
    }

    @Test
    fun blockedAndUnsupportedStates() {
        val blocked = WorkProfileLogic.resolve(
            emptyList(),
            WorkProfileFacts(supported = true, provisioningAllowed = false),
        )
        assertFalse(blocked.present)
        assertFalse(blocked.canCreate)
        assertEquals("지금은 업무 프로필을 만들 수 없습니다", WorkProfileLogic.statusTitle(blocked))
        assertEquals(WorkProfileLogic.BLOCKED_HINT, WorkProfileLogic.statusHint(blocked))

        val unsupported = WorkProfileLogic.resolve(
            emptyList(),
            WorkProfileFacts(supported = false, provisioningAllowed = false),
        )
        assertFalse(unsupported.canCreate)
        assertEquals("이 기기는 업무 프로필을 지원하지 않습니다", WorkProfileLogic.statusTitle(unsupported))
        assertEquals(WorkProfileLogic.UNSUPPORTED_HINT, WorkProfileLogic.statusHint(unsupported))
    }

    @Test
    fun callingProcessInsideWorkProfileIsDetected() {
        val status = WorkProfileLogic.resolve(
            emptyList(),
            WorkProfileFacts(currentUserId = 10, callingUserIsManagedProfile = true, provisioningAllowed = true),
            ownedProfileId = 10,
        )
        assertTrue(status.present)
        assertEquals(10, status.userId)
        assertTrue(status.ownedByThisApp)
        assertFalse(status.canCreate)
        assertFalse(status.provisioningAllowed)
    }

    @Test
    fun chipLabelsIdentifyWorkProfileAndDualApp() {
        val chips = PmUsersParser.chips(PmUsersParser.candidates(flip4Users))
        assertEquals(listOf(95, 10), chips.map { it.id })
        val dual = chips.first { it.id == 95 }
        val work = chips.first { it.id == 10 }
        assertTrue(dual.isDualApp)
        assertFalse(dual.isWorkProfile)
        assertTrue(work.isWorkProfile)
        assertEquals("DUAL_APP (95)", WorkProfileLogic.chipLabel(dual))
        assertEquals("업무 프로필 (10)", WorkProfileLogic.chipLabel(work))
        assertEquals("기타 (12)", WorkProfileLogic.chipLabel(UserChip(12, "기타", isDualApp = false)))
    }

    @Test
    fun provisioningResultMessages() {
        val created = WorkProfileLogic.resolve(
            listOf(AndroidUser(10, "업무 프로필", "1030")),
            WorkProfileFacts(provisioningAllowed = false),
        )
        assertEquals(
            "업무 프로필(user 10)을 만들었습니다. 홈 화면에서 프로필을 선택해 앱을 복사 설치하세요.",
            WorkProfileLogic.provisioningResultMessage(true, created),
        )
        assertEquals(
            "업무 프로필 만들기가 취소되었습니다.",
            WorkProfileLogic.provisioningResultMessage(false, created),
        )
        val missing = WorkProfileLogic.resolve(emptyList(), WorkProfileFacts(provisioningAllowed = true))
        assertTrue(WorkProfileLogic.provisioningResultMessage(true, missing).startsWith("업무 프로필 설정이 끝났지만"))
        assertEquals("업무 프로필(user 10)을 삭제했습니다.", WorkProfileLogic.deleteSuccessMessage(10))
        assertTrue(WorkProfileLogic.DELETE_FAILED_MESSAGE.contains("계정 관리"))
        assertTrue(WorkProfileLogic.COMMON_HINT.contains("하나만"))
    }
}
