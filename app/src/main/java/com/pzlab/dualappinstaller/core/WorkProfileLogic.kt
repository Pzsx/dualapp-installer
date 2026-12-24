package com.pzlab.dualappinstaller.core

/**
 * State of the Android work profile (managed profile), resolved from `pm list users` and the
 * device facts read through UserManager / DevicePolicyManager.
 */
data class WorkProfileStatus(
    val supported: Boolean = true,
    val present: Boolean = false,
    val userId: Int? = null,
    val name: String? = null,
    val ownedByThisApp: Boolean = false,
    val provisioningAllowed: Boolean = true,
) {
    /** Only when the device supports work profiles, none exists and the OS allows provisioning. */
    val canCreate: Boolean get() = supported && !present && provisioningAllowed
}

/** Device facts read in the app process; no Android types so resolve() is unit-tested on the JVM. */
data class WorkProfileFacts(
    val supported: Boolean = true,
    val provisioningAllowed: Boolean = true,
    val currentUserId: Int = 0,
    val callingUserIsManagedProfile: Boolean = false,
    val accessibleProfileIds: Set<Int> = emptySet(),
)

/**
 * Pure logic for creating and detecting the Android work profile (managed profile):
 * reading the `pm list users` flags, picking the work profile among users, resolving the
 * current state and producing the Korean labels of the 업무 프로필 settings section.
 */
object WorkProfileLogic {

    /** UserInfo.FLAG_MANAGED_PROFILE (0x20). Samsung's DUAL_APP clone user does not carry it. */
    const val MANAGED_PROFILE_FLAG = 0x00000020

    /** Secure Folder (user 150) is a Samsung-managed profile, never treated as a work profile. */
    const val SECURE_FOLDER_USER_ID = 150

    /** Name this app gives the work profile it provisions. */
    const val WORK_PROFILE_NAME = "업무 프로필"

    const val COMMON_HINT =
        "업무 프로필은 개인 공간과 분리된 별도의 앱 공간입니다. Island나 ADB 없이 여기서 바로 만들 수 있고, " +
            "기기에는 업무 프로필을 하나만 만들 수 있습니다. 지우려면 이 앱의 [업무 프로필 삭제]나 " +
            "설정 → 계정 및 백업 → 계정 관리 → 업무 탭 → 업무 프로필 삭제를 이용하세요."

    const val DELETE_FAILED_MESSAGE =
        "업무 프로필을 자동으로 삭제하지 못했습니다. 설정 → 계정 및 백업 → 계정 관리 → 업무 탭 → 업무 프로필 삭제로 지워 주세요."

    const val DELETE_NEEDS_SHIZUKU_MESSAGE =
        "Shizuku가 연결되어 있지 않아 자동으로 삭제할 수 없습니다. 설정 → 계정 및 백업 → 계정 관리 → 업무 탭 → 업무 프로필 삭제로 지워 주세요."

    const val OTHER_OWNER_HINT =
        "다른 앱(예: Island)에서 만든 업무 프로필입니다. 이 앱에서는 삭제할 수 없습니다. " +
            "삭제는 설정 → 계정 및 백업 → 계정 관리 → 업무 탭 → 업무 프로필 삭제에서 할 수 있습니다."

    const val BLOCKED_HINT =
        "이미 업무 프로필이 있거나 기기 정책으로 막혀 있어 지금은 만들 수 없습니다. " +
            "Shizuku를 연결한 뒤 새로고침하면 정확한 상태를 확인할 수 있습니다."

    const val UNSUPPORTED_HINT = "이 기기는 업무 프로필(관리 프로필) 기능을 지원하지 않습니다."

    const val OWNED_DELETE_HINT =
        "이 앱이 만든 업무 프로필입니다. 삭제하면 업무 프로필 안의 모든 앱과 데이터가 지워지며 되돌릴 수 없습니다."

    const val NONE_HINT =
        "기기당 하나만 만들 수 있습니다. 만든 뒤에는 홈 화면의 대상 프로필에서 업무 프로필을 선택해 앱을 복사 설치할 수 있습니다."

    /** Parses the hex flags column of `pm list users` ("1030", "0x1030"); null when not hex. */
    fun parseFlags(flags: String): Int? {
        val raw = flags.trim().removePrefix("0x").removePrefix("0X")
        if (raw.isEmpty() || raw.any { it.digitToIntOrNull(16) == null }) return null
        return raw.toLongOrNull(16)?.toInt()
    }

    fun hasManagedProfileFlag(flags: String): Boolean {
        val value = parseFlags(flags) ?: return false
        return (value and MANAGED_PROFILE_FLAG) != 0
    }

    /**
     * True for a real work profile user: never the owner (0), never Secure Folder (150), never a
     * Samsung DUAL_APP clone user, and the managed-profile flag must be set. The user id is
     * never hardcoded — whatever id the OS assigns (10, 11, …) is accepted.
     */
    fun isManagedProfileUser(user: AndroidUser): Boolean =
        user.id != 0 &&
            user.id != SECURE_FOLDER_USER_ID &&
            !PmUsersParser.isDualApp(user) &&
            hasManagedProfileFlag(user.flags)

    /**
     * Picks the work profile among the users from `pm list users`. When UserManager's accessible
     * profile ids are known, a managed-flag user inside them is preferred.
     */
    fun findManagedProfile(
        users: List<AndroidUser>,
        accessibleProfileIds: Set<Int> = emptySet(),
    ): AndroidUser? {
        val managed = users.filter { isManagedProfileUser(it) }
        return managed.firstOrNull { accessibleProfileIds.isEmpty() || it.id in accessibleProfileIds }
            ?: managed.firstOrNull()
    }

    fun resolve(
        users: List<AndroidUser>,
        facts: WorkProfileFacts,
        ownedProfileId: Int? = null,
    ): WorkProfileStatus {
        // Running inside the work profile itself (the copy the system installs as profile owner).
        if (facts.callingUserIsManagedProfile) {
            return WorkProfileStatus(
                supported = true,
                present = true,
                userId = facts.currentUserId,
                name = WORK_PROFILE_NAME,
                ownedByThisApp = ownedProfileId != null && ownedProfileId == facts.currentUserId,
                provisioningAllowed = false,
            )
        }
        val managed = findManagedProfile(users, facts.accessibleProfileIds)
        val present = managed != null
        return WorkProfileStatus(
            supported = facts.supported,
            present = present,
            userId = managed?.id,
            name = managed?.let { it.name.ifBlank { WORK_PROFILE_NAME } },
            ownedByThisApp = managed != null && ownedProfileId != null && ownedProfileId == managed.id,
            provisioningAllowed = if (present) false else facts.provisioningAllowed,
        )
    }

    fun statusTitle(status: WorkProfileStatus): String = when {
        !status.supported -> "이 기기는 업무 프로필을 지원하지 않습니다"
        status.present -> "이미 업무 프로필이 있습니다"
        !status.provisioningAllowed -> "지금은 업무 프로필을 만들 수 없습니다"
        else -> "업무 프로필이 없습니다"
    }

    fun statusDetail(status: WorkProfileStatus): String? = when {
        status.present && status.userId != null -> {
            val name = status.name?.takeIf { it.isNotBlank() }
            if (name != null) "user ${status.userId} · $name" else "user ${status.userId}"
        }
        else -> null
    }

    fun statusHint(status: WorkProfileStatus): String = when {
        !status.supported -> UNSUPPORTED_HINT
        status.present && status.ownedByThisApp -> OWNED_DELETE_HINT
        status.present -> OTHER_OWNER_HINT
        !status.provisioningAllowed -> BLOCKED_HINT
        else -> NONE_HINT
    }

    /** Chip label in the target-profile selector: 업무 프로필 (10), DUAL_APP (95), or the user name. */
    fun chipLabel(chip: UserChip): String = when {
        chip.isDualApp -> "DUAL_APP (${chip.id})"
        chip.isWorkProfile -> "업무 프로필 (${chip.id})"
        else -> "${chip.name} (${chip.id})"
    }

    fun provisioningResultMessage(resultOk: Boolean, status: WorkProfileStatus): String = when {
        !resultOk -> "업무 프로필 만들기가 취소되었습니다."
        status.present && status.userId != null ->
            "업무 프로필(user ${status.userId})을 만들었습니다. 홈 화면에서 프로필을 선택해 앱을 복사 설치하세요."
        else -> "업무 프로필 설정이 끝났지만 아직 프로필이 감지되지 않았습니다. 잠시 후 새로고침해 주세요."
    }

    fun deleteSuccessMessage(userId: Int): String = "업무 프로필(user $userId)을 삭제했습니다."

    fun notOwnedDeleteMessage(): String = "이 앱이 만든 업무 프로필만 삭제할 수 있습니다."
}
