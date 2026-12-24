package com.pzlab.dualappinstaller.core

/**
 * Rules for guest / switchable full users (e.g. `pm create-user --guest`, Three digital legacy
 * or demo user). Those users replace the whole screen instead of running beside the owner, so
 * this app only offers install (`pm install-existing`) and delete (`pm uninstall`) for them —
 * launching is left to the user's switcher (User-Hopper etc.) after switching.
 *
 * DUAL_APP, the managed work profile and Secure Folder are simultaneous profiles and keep the
 * existing 복사 설치 / 실행 / 삭제 behaviour untouched.
 */
object GuestModeLogic {

    /** UserInfo.FLAG_GUEST (0x00000004): temporary guest user. */
    const val FLAG_GUEST = 0x00000004

    /** UserInfo.FLAG_FULL (0x00000400): full user (guest / secondary / demo / digital legacy). */
    const val FLAG_FULL = 0x00000400

    /** UserInfo.FLAG_PROFILE (0x00001000): profile that lives beside the owner (clone, managed). */
    const val FLAG_PROFILE = 0x00001000

    const val GUEST_NOTICE = "게스트는 설치·삭제만 지원합니다. 실행은 전환 후 이용하세요."

    const val GUEST_LAUNCH_BLOCKED = "게스트는 실행을 지원하지 않습니다. 전환 후 이용하세요."

    /**
     * True for a guest / switchable full user: never the owner (0), never Secure Folder (150),
     * never Samsung DUAL_APP, never the managed work profile. A profile (FLAG_PROFILE) without
     * the managed flag (e.g. clone profile) is also not treated as a guest.
     */
    fun isGuestUser(user: AndroidUser): Boolean {
        if (user.id == 0) return false
        if (user.id == WorkProfileLogic.SECURE_FOLDER_USER_ID) return false
        if (PmUsersParser.isDualApp(user)) return false
        if (WorkProfileLogic.isManagedProfileUser(user)) return false
        val flags = WorkProfileLogic.parseFlags(user.flags)
        // Unparseable flags: fall back to "not one of the simultaneous profiles".
        if (flags == null) return true
        if ((flags and FLAG_FULL) != 0 || (flags and FLAG_GUEST) != 0) return true
        return (flags and FLAG_PROFILE) == 0
    }

    /** `실행` button is shown only for installed apps on a non-guest target. */
    fun showLaunchButton(installed: Boolean, isGuest: Boolean): Boolean = installed && !isGuest

    /** Guard used by the ViewModel before building any launch command. */
    fun canLaunch(isGuest: Boolean): Boolean = !isGuest

    fun isGuestChip(chip: UserChip?): Boolean = chip?.isGuest == true
}
