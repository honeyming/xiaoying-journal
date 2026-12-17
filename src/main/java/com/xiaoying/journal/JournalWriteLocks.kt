package com.xiaoying.journal

class JournalWriteLocks(
    stripeCount: Int = 64,
) {
    private val stripes: Array<Any>

    init {
        require(stripeCount > 0) { "stripeCount must be positive" }
        stripes = Array(stripeCount) { Any() }
    }

    fun <T> withLock(key: String, block: () -> T): T {
        require(key.isNotBlank()) { "write lock key is required" }
        val index = (key.hashCode() and Int.MAX_VALUE) % stripes.size
        return synchronized(stripes[index], block)
    }
}
