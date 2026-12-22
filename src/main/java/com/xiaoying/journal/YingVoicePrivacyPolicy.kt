package com.xiaoying.journal

object YingVoicePrivacyPolicy {
    fun allowsCloud(
        callerAllowsCloud: Boolean,
        serverConfigured: Boolean,
        globalAiEnabled: Boolean,
        cloudConsent: Boolean,
        noteAiAllowed: Boolean,
    ): Boolean =
        callerAllowsCloud &&
            serverConfigured &&
            globalAiEnabled &&
            cloudConsent &&
            noteAiAllowed
}
