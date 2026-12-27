package com.valutami.app.domain.calculator

/**
 * Parses a decimal number accepting either comma or dot as separator and rejecting NaN / ±Infinity.
 */
fun parseFiniteDouble(raw: String): Double? =
    raw.trim().replace(",", ".").toDoubleOrNull()?.takeIf { it.isFinite() }

/**
 * Parses a strictly positive finite decimal number (> 0.0).
 */
fun parsePositiveFiniteDouble(raw: String): Double? =
    parseFiniteDouble(raw)?.takeIf { it > 0.0 }
