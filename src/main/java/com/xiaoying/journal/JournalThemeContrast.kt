package com.xiaoying.journal

import java.util.Locale
import kotlin.math.pow

object JournalThemeContrast {
    data class TokenPair(
        val foreground: String,
        val background: String,
    ) {
        val label: String
            get() = "--$foreground / --$background"
    }

    data class Failure(
        val label: String,
        val ratio: Double,
    ) {
        override fun toString(): String =
            "$label ${String.format(Locale.US, "%.2f", ratio)}:1"
    }

    val requiredPairs = listOf(
        TokenPair("text", "bg"),
        TokenPair("text", "panel"),
        TokenPair("muted", "bg"),
        TokenPair("muted", "panel"),
        TokenPair("placeholder", "bg"),
        TokenPair("control-ink", "control-bg"),
        TokenPair("send-ink", "send-bg"),
        TokenPair("send-ink", "pink"),
        TokenPair("on-accent", "pink"),
        TokenPair("pink", "pink-field"),
        TokenPair("danger", "bg"),
        TokenPair("danger", "pink-field"),
        TokenPair("meta-accent", "bg"),
        TokenPair("audio-ink", "audio-bg"),
        TokenPair("audio-time", "audio-bg"),
        TokenPair("toast-ink", "toast-bg"),
        TokenPair("record-ink", "record-bg"),
    )

    fun failures(
        tokens: Map<String, String>,
        minimumRatio: Double = 4.5,
    ): List<Failure> = requiredPairs.mapNotNull { pair ->
        val foreground = tokens[pair.foreground]
        val background = tokens[pair.background]
        if (foreground == null || background == null) {
            Failure(
                label = if (foreground == null) {
                    "missing --${pair.foreground}"
                } else {
                    "missing --${pair.background}"
                },
                ratio = 0.0,
            )
        } else {
            val ratio = ratio(foreground, background)
            if (ratio < minimumRatio) {
                Failure(pair.label, ratio)
            } else {
                null
            }
        }
    }

    fun ratio(foreground: String, background: String): Double {
        val light = maxOf(
            relativeLuminance(foreground),
            relativeLuminance(background),
        )
        val dark = minOf(
            relativeLuminance(foreground),
            relativeLuminance(background),
        )
        return (light + 0.05) / (dark + 0.05)
    }

    private fun relativeLuminance(value: String): Double {
        val hex = value.trim().removePrefix("#")
        val expanded = when (hex.length) {
            3 -> hex.map { "$it$it" }.joinToString("")
            6 -> hex
            else -> error("Unsupported color token: $value")
        }
        val channels = listOf(0, 2, 4).map { offset ->
            val channel = expanded.substring(offset, offset + 2)
                .toInt(16) / 255.0
            if (channel <= 0.04045) {
                channel / 12.92
            } else {
                ((channel + 0.055) / 1.055).pow(2.4)
            }
        }
        return 0.2126 * channels[0] +
            0.7152 * channels[1] +
            0.0722 * channels[2]
    }
}
