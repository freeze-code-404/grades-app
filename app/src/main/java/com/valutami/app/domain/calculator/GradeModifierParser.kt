package com.valutami.app.domain.calculator

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor

object GradeModifierParser {
    /**
     * Converte input italiani come "7+", "8-", "6½", "6 1/2", "7.5", "7,25", "7/8"
     * in un valore numerico compreso tra 0.0 e 10.0 usando i modificatori della carriera.
     */
    fun parse(
        input: String,
        plusModifier: Double = 0.25,
        minusModifier: Double = -0.25,
        halfModifier: Double = 0.50
    ): Double? {
        if (!plusModifier.isFinite() || !minusModifier.isFinite() || !halfModifier.isFinite()) {
            return null
        }

        val clean = input.trim()
            .replace(",", ".")
            .replace("1/2", "½")
            .replace(" ", "")
        if (clean.isEmpty()) return null

        // Notazione italiana a cavallo tipo "6/7" -> media 6.5
        val slashMatch = Regex("^(\\d{1,2})/(\\d{1,2})$").matchEntire(clean)
        if (slashMatch != null) {
            val a = slashMatch.groupValues[1].toDoubleOrNull()?.takeIf { it.isFinite() && it in 1.0..10.0 } ?: return null
            val b = slashMatch.groupValues[2].toDoubleOrNull()?.takeIf { it.isFinite() && it in 1.0..10.0 } ?: return null
            val avg = (a + b) / 2.0
            return avg.takeIf { it.isFinite() && it in 1.0..10.0 }
        }

        val modMatch = Regex("^(\\d{1,2}(?:\\.\\d+)?)([+-]{1,2})$").matchEntire(clean)
        if (modMatch != null) {
            val base = modMatch.groupValues[1].toDoubleOrNull()?.takeIf { it.isFinite() && it in 1.0..10.0 } ?: return null
            val mods = modMatch.groupValues[2]
            val delta = when (mods) {
                "+" -> plusModifier
                "-" -> minusModifier
                "++" -> plusModifier * 1.5
                "--" -> minusModifier * 1.5
                else -> 0.0
            }
            val result = (base + delta)
            return if (result.isFinite()) result.coerceIn(1.0, 10.0) else null
        }

        // Supporto "6½", "6 1/2", "7e½" o "7e.5" con halfModifier (esclude decimali puri come "6.5")
        val halfWordMatch = Regex("^(\\d{1,2})(?:e?½|e\\.5)$").matchEntire(clean)
        if (halfWordMatch != null) {
            val base = halfWordMatch.groupValues[1].toDoubleOrNull()?.takeIf { it.isFinite() && it in 1.0..10.0 } ?: return null
            val result = base + halfModifier
            return if (result.isFinite()) result.coerceIn(1.0, 10.0) else null
        }

        val numeric = clean.toDoubleOrNull() ?: return null
        return numeric.takeIf { it.isFinite() && it in 1.0..10.0 }
    }

    fun format(
        value: Double,
        plusModifier: Double = 0.25,
        minusModifier: Double = -0.25,
        halfModifier: Double = 0.50
    ): String {
        if (!value.isFinite() || !plusModifier.isFinite() || !minusModifier.isFinite() || !halfModifier.isFinite()) {
            return ""
        }
        val base = floor(value)
        val frac = value - base
        val eps = 0.03
        return when {
            abs(frac) < eps -> base.toInt().toString()
            abs(frac - plusModifier) < eps && plusModifier > 0 -> "${base.toInt()}+"
            abs(frac - halfModifier) < eps -> "${base.toInt()}½"
            abs((1.0 - frac) - abs(minusModifier)) < eps && minusModifier < 0 -> "${(base + 1).toInt()}-"
            else -> String.format(Locale.ITALY, "%.2f", value).trimEnd('0').trimEnd(',')
        }
    }
}
