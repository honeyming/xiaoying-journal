package com.xiaoying.journal

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class YingCollaborationProtocolTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun mapsLegacyTaskStatesToTheCollaborationLedger() {
        assertEquals("queued", YingCollaborationProtocol.ledgerStatus("waiting"))
        assertEquals("working", YingCollaborationProtocol.ledgerStatus("claimed"))
        assertEquals(
            "needs_review",
            YingCollaborationProtocol.ledgerStatus("answered"),
        )
        assertEquals("blocked", YingCollaborationProtocol.ledgerStatus("failed"))
        assertEquals("done", YingCollaborationProtocol.ledgerStatus("done"))
    }

    @Test
    fun onlyReviewAndBlockedTasksAskTheOwnerToAct() {
        assertTrue(YingCollaborationProtocol.needsMe("answered"))
        assertTrue(YingCollaborationProtocol.needsMe("blocked"))
        assertTrue(!YingCollaborationProtocol.needsMe("claimed"))
        assertTrue(!YingCollaborationProtocol.needsMe("done"))
    }

    @Test
    fun deliveryReceiptSurvivesClaimAndReview() {
        val store = YingTelegramDelegationStore(
            File(temporaryFolder.root, "delegations.json"),
        )
        store.record(
            taskId = "YX-TEST1234",
            agent = "CodeAgent_bot",
            chatId = "-100",
            permission = "full",
            messageId = 77L,
            task = "Inspect the export",
            transport = "telegram",
            deliveryState = "delivered",
        )

        val queued = store.find("YX-TEST1234")!!
        assertEquals("delivered", queued.getString("deliveryState"))
        assertEquals(77L, queued.getLong("messageId"))

        val working = store.claim(
            "YX-TEST1234",
            "CodeAgent_bot",
            "phone",
            "Phone",
        )
        assertEquals("working", working.getString("ledgerStatus"))

        store.markAnswered("YX-TEST1234", "Export is valid")
        val review = store.find("YX-TEST1234")!!
        assertEquals("needs_review", review.getString("ledgerStatus"))

        val done = store.approve("YX-TEST1234", "owner")
        assertEquals("done", done.getString("ledgerStatus"))
        assertEquals("delivered", done.getString("deliveryState"))
        assertTrue(done.optLong("approvedAt") > 0L)
    }
}
