package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YingToolContractTest {
    @Test
    fun sharesReadCapabilitiesBetweenYingAndPhoneMcp() {
        val descriptor = YingToolRegistry.descriptor("search_notes")

        assertEquals(YingToolEffect.READ, descriptor.effect)
        assertTrue(YingToolSurface.YING in descriptor.surfaces)
        assertTrue(YingToolSurface.MCP in descriptor.surfaces)
        assertEquals(YingToolRepeatPolicy.SAFE, descriptor.repeatPolicy)
        assertTrue(descriptor.maxBatchItems > 1)
    }

    @Test
    fun keepsTelegramDelegationOutOfPhoneMcp() {
        val descriptor = YingToolRegistry.descriptor("telegram_delegate")

        assertTrue(YingToolSurface.YING in descriptor.surfaces)
        assertTrue(YingToolSurface.TELEGRAM in descriptor.surfaces)
        assertFalse(YingToolSurface.MCP in descriptor.surfaces)
    }

    @Test
    fun requiresCallIdDeduplicationForWrites() {
        val descriptor = YingToolRegistry.descriptor("workspace_delete")

        assertEquals(YingToolEffect.DANGEROUS, descriptor.effect)
        assertEquals(
            YingToolRepeatPolicy.DEDUPE_BY_CALL_ID,
            descriptor.repeatPolicy,
        )
        assertEquals(1, descriptor.maxBatchItems)
    }
}
