package com.xiaoying.journal

object YingCollaborationProtocol {
    private val terminal = setOf("done", "cancelled")
    private val active = setOf("waiting", "claimed", "queued", "working")
    private val needsOwner = setOf(
        "answered",
        "needs_answer",
        "needs_review",
        "failed",
        "timed_out",
        "blocked",
    )

    fun ledgerStatus(status: String): String = when (
        status.trim().lowercase()
    ) {
        "waiting", "queued" -> "queued"
        "claimed", "working" -> "working"
        "needs_answer" -> "needs_answer"
        "answered", "needs_review" -> "needs_review"
        "failed", "timed_out", "blocked" -> "blocked"
        "cancelled" -> "cancelled"
        "done" -> "done"
        else -> "blocked"
    }

    fun needsMe(status: String): Boolean =
        status.trim().lowercase() in needsOwner

    fun isActive(status: String): Boolean =
        status.trim().lowercase() in active

    fun isTerminal(status: String): Boolean =
        status.trim().lowercase() in terminal

    fun deliveryLabel(deliveryState: String): String = when (
        deliveryState.trim().lowercase()
    ) {
        "queued" -> "Queued"
        "merged" -> "Merged"
        "delivered" -> "Delivered"
        "undelivered" -> "Not delivered"
        else -> "Delivery uncertain"
    }
}
