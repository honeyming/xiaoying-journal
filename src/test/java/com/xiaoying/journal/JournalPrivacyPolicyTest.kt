package com.xiaoying.journal

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JournalPrivacyPolicyTest {
    @Test
    fun coverOnlyAppearsWhenEnabledAndAppIsNotResumed() {
        assertFalse(JournalPrivacyPolicy.shouldShowCover(false, false))
        assertFalse(JournalPrivacyPolicy.shouldShowCover(true, true))
        assertTrue(JournalPrivacyPolicy.shouldShowCover(true, false))
    }

    @Test
    fun secureWindowFollowsTheExplicitSetting() {
        assertFalse(JournalPrivacyPolicy.shouldSecureWindow(false))
        assertTrue(JournalPrivacyPolicy.shouldSecureWindow(true))
    }
}
