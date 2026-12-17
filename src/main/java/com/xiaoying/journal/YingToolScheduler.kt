package com.xiaoying.journal

import java.util.concurrent.ExecutorService
import java.util.concurrent.Future
import org.json.JSONObject

class YingToolSchedulingCancelled : RuntimeException("Ying run cancelled")

class YingToolScheduler(
    private val readExecutor: ExecutorService,
    private val maxReadConcurrency: Int = 4,
) {
    fun executeOrdered(
        calls: List<YingValidatedToolCall>,
        execute: (YingValidatedToolCall) -> JSONObject,
        isCancelled: () -> Boolean = { false },
    ): List<JSONObject> {
        if (calls.isEmpty()) return emptyList()
        val uniqueCalls = ArrayList<YingValidatedToolCall>()
        val uniqueIndexById = HashMap<String, Int>()
        val callToUnique = IntArray(calls.size)
        calls.forEachIndexed { index, call ->
            val callId = call.call.id
            require(callId.isNotBlank()) {
                "Ying tool call id is required."
            }
            val existing = uniqueIndexById[callId]
            if (existing == null) {
                uniqueIndexById[callId] = uniqueCalls.size
                callToUnique[index] = uniqueCalls.size
                uniqueCalls += call
            } else {
                require(signature(uniqueCalls[existing]) == signature(call)) {
                    "Ying call id $callId was reused with different arguments."
                }
                callToUnique[index] = existing
            }
        }
        val uniqueResults = executeUniqueOrdered(
            calls = uniqueCalls,
            execute = execute,
            isCancelled = isCancelled,
        )
        return calls.indices.map { index ->
            JSONObject(uniqueResults[callToUnique[index]].toString())
        }
    }

    private fun executeUniqueOrdered(
        calls: List<YingValidatedToolCall>,
        execute: (YingValidatedToolCall) -> JSONObject,
        isCancelled: () -> Boolean,
    ): List<JSONObject> {
        val results = arrayOfNulls<JSONObject>(calls.size)
        var index = 0
        while (index < calls.size) {
            if (isCancelled()) throw YingToolSchedulingCancelled()
            if (calls[index].effect != YingToolEffect.READ) {
                results[index] = execute(calls[index])
                index += 1
                continue
            }
            val end = calls.indexOfFirstFrom(index) {
                it.effect != YingToolEffect.READ
            }.let { if (it < 0) calls.size else it }
            executeReadBatch(
                calls = calls.subList(index, end),
                offset = index,
                results = results,
                execute = execute,
                isCancelled = isCancelled,
            )
            index = end
        }
        return results.mapIndexed { resultIndex, value ->
            requireNotNull(value) {
                "Ying tool ${calls[resultIndex].call.id} produced no result."
            }
        }
    }

    private fun signature(call: YingValidatedToolCall): String =
        call.call.tool + "\n" +
            call.effect.name + "\n" +
            call.call.arguments

    private fun executeReadBatch(
        calls: List<YingValidatedToolCall>,
        offset: Int,
        results: Array<JSONObject?>,
        execute: (YingValidatedToolCall) -> JSONObject,
        isCancelled: () -> Boolean,
    ) {
        val futures = ArrayList<Future<JSONObject>>(calls.size)
        var cursor = 0
        try {
            while (cursor < calls.size) {
                if (isCancelled()) throw YingToolSchedulingCancelled()
                while (
                    futures.size < calls.size &&
                    futures.size < cursor + maxReadConcurrency
                ) {
                    val call = calls[futures.size]
                    futures += readExecutor.submit<JSONObject> {
                        if (isCancelled()) throw YingToolSchedulingCancelled()
                        execute(call)
                    }
                }
                results[offset + cursor] = futures[cursor].get()
                cursor += 1
            }
        } catch (error: Throwable) {
            futures.forEach { it.cancel(true) }
            when (val cause = error.cause ?: error) {
                is YingToolSchedulingCancelled ->
                    throw YingToolSchedulingCancelled()
                is RuntimeException -> throw cause
                else -> throw IllegalStateException(
                    cause.message ?: "Ying read tool failed.",
                    cause,
                )
            }
        }
    }

    private fun <T> List<T>.indexOfFirstFrom(
        start: Int,
        predicate: (T) -> Boolean,
    ): Int {
        for (index in start until size) {
            if (predicate(this[index])) return index
        }
        return -1
    }
}
