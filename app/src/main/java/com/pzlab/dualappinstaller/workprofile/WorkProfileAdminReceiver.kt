package com.pzlab.dualappinstaller.workprofile

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * Device admin of this app. During work profile provisioning the system copies this app into
 * the new profile and makes this receiver its profile owner; [onProfileProvisioningComplete]
 * runs inside that profile and activates it.
 */
class WorkProfileAdminReceiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        super.onProfileProvisioningComplete(context, intent)
        WorkProfileManager.activateProfile(context)
    }
}
