package com.pzlab.dualappinstaller.workprofile

import android.app.Activity
import android.os.Bundle

/**
 * Receives DevicePolicyManager.ACTION_PROVISIONING_SUCCESSFUL in the work profile (declared with
 * android:permission="android.permission.BIND_DEVICE_ADMIN", so only the system can launch it).
 * Activates the new profile and finishes with RESULT_OK so the system provisioning UI completes.
 */
class ProvisioningSuccessActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WorkProfileManager.activateProfile(this)
        setResult(RESULT_OK)
        finish()
    }
}
