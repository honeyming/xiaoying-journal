package com.xiaoying.journal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingVoicePrivacyPolicyTest {
    @Test
    fun allowsCloudOnlyWhenEveryPrivacyBoundaryIsClear() {
        assertTrue(
            YingVoicePrivacyPolicy.allowsCloud(
                callerAllowsCloud = true,
                serverConfigured = true,
                globalAiEnabled = true,
                cloudConsent = true,
                noteAiAllowed = true,
            ),
        )
    }

    @Test
    fun privateNoteOrAiOffNeverAllowed() {
        assertFalse(
            YingVoicePrivacyPolicy.allowsCloud(
                callerAllowsCloud = true,
                serverConfigured = true,
                globalAiEnabled = true,
                cloudConsent = true,
                noteAiAllowed = false,
            ),
        )
        assertFalse(
            YingVoicePrivacyPolicy.allowsCloud(
                callerAllowsCloud = true,
                serverConfigured = true,
                globalAiEnabled = false,
                cloudConsent = true,
                noteAiAllowed = true,
            ),
        )
    }

    @Test
    fun missingConsentOrConfigurationFailsClosed() {
        assertFalse(
            YingVoicePrivacyPolicy.allowsCloud(
                callerAllowsCloud = true,
                serverConfigured = true,
                globalAiEnabled = true,
                cloudConsent = false,
                noteAiAllowed = true,
            ),
        )
        assertFalse(
            YingVoicePrivacyPolicy.allowsCloud(
                callerAllowsCloud = false,
                serverConfigured = true,
                globalAiEnabled = true,
                cloudConsent = true,
                noteAiAllowed = true,
            ),
        )
        assertFalse(
            YingVoicePrivacyPolicy.allowsCloud(
                callerAllowsCloud = true,
                serverConfigured = false,
                globalAiEnabled = true,
                cloudConsent = true,
                noteAiAllowed = true,
            ),
        )
    }
}
