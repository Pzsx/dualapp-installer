package com.pzlab.dualappinstaller.workprofile

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.UserManager
import com.pzlab.dualappinstaller.core.WorkProfileFacts
import com.pzlab.dualappinstaller.core.WorkProfileLogic

/**
 * Android side of work profile (managed profile) creation and detection.
 *
 * Provisioning uses the standard DPC-first flow available since Android 5.0 (API 21) and still
 * the supported path on Android 12–16: the system ManagedProvisioning UI handles
 * [DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE] with our
 * [WorkProfileAdminReceiver] as `EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME`. The system
 * creates the profile, copies this app into it and sets the receiver as its profile owner;
 * the profile is named and activated from inside the work profile when the system delivers
 * `ACTION_PROVISIONING_SUCCESSFUL` ([ProvisioningSuccessActivity]) or
 * `ACTION_PROFILE_PROVISIONING_COMPLETE` ([WorkProfileAdminReceiver]).
 */
object WorkProfileManager {

    fun adminComponent(context: Context): ComponentName =
        ComponentName(context.packageName, WorkProfileAdminReceiver::class.java.name)

    /** The device can host a managed profile at all (PackageManager.FEATURE_MANAGED_USERS). */
    fun hasManagedUsersFeature(context: Context): Boolean = try {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_MANAGED_USERS)
    } catch (_: Throwable) {
        false
    }

    /** DevicePolicyManager.isProvisioningAllowed(ACTION_PROVISION_MANAGED_PROFILE). */
    fun isProvisioningAllowed(context: Context): Boolean = try {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        dpm != null && dpm.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
    } catch (_: Throwable) {
        false
    }

    /**
     * Device facts for [WorkProfileLogic.resolve]: UserManager's accessible profiles
     * ([UserManager.getUserProfiles]), whether *this* process runs inside a managed profile
     * ([UserManager.isManagedProfile]) and the OS provisioning gate.
     */
    fun collectFacts(context: Context): WorkProfileFacts {
        val userManager = try {
            context.getSystemService(UserManager::class.java)
        } catch (_: Throwable) {
            null
        }
        // UserHandle's user id is only reachable through hashCode() in the public SDK (it returns
        // the identifier); Process.myUserHandle() is the calling user (0 in the main profile).
        val myUserId = try {
            Process.myUserHandle().hashCode()
        } catch (_: Throwable) {
            0
        }
        val accessible: Set<Int> = try {
            userManager?.userProfiles
                ?.map { it.hashCode() }
                ?.filter { it != myUserId }
                ?.toSet()
                ?: emptySet()
        } catch (_: Throwable) {
            emptySet()
        }
        val callingManaged = try {
            // UserManager.isManagedProfile() is public from Android 11 (API 30).
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && userManager?.isManagedProfile == true
        } catch (_: Throwable) {
            false
        }
        return WorkProfileFacts(
            supported = hasManagedUsersFeature(context),
            provisioningAllowed = isProvisioningAllowed(context),
            currentUserId = myUserId,
            callingUserIsManagedProfile = callingManaged,
            accessibleProfileIds = accessible,
        )
    }

    /** Intent for the OS provisioning flow; the user approves once on the system screen. */
    fun provisioningIntent(context: Context): Intent =
        Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            putExtra(
                DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME,
                adminComponent(context),
            )
        }

    /**
     * Runs inside the work profile after provisioning ([ProvisioningSuccessActivity] /
     * [WorkProfileAdminReceiver]): names the profile and enables it so the badged work apps
     * appear in the launcher. Safe to call more than once.
     */
    fun activateProfile(context: Context) {
        try {
            val dpm = context.getSystemService(DevicePolicyManager::class.java) ?: return
            if (!dpm.isProfileOwnerApp(context.packageName)) return
            val admin = adminComponent(context)
            runCatching { dpm.setProfileName(admin, WorkProfileLogic.WORK_PROFILE_NAME) }
            dpm.setProfileEnabled(admin)
        } catch (_: Throwable) {
            // Provisioning reports its own failure; never crash the admin receiver/activity.
        }
    }
}
