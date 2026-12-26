package com.valutami.app.domain.calculator

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GradeModifierParserTest {

    @Test
    fun parseStandardItalianModifiers() {
        assertEquals(7.25, GradeModifierParser.parse("7+")!!, 0.001)
        assertEquals(7.75, GradeModifierParser.parse("8-")!!, 0.001)
        assertEquals(6.50, GradeModifierParser.parse("6½")!!, 0.001)
        assertEquals(6.50, GradeModifierParser.parse("6 1/2")!!, 0.001)
        assertEquals(6.50, GradeModifierParser.parse("6/7")!!, 0.001)
        assertEquals(7.75, GradeModifierParser.parse("7,75")!!, 0.001)
        assertEquals(1.0, GradeModifierParser.parse("1-")!!, 0.001)
        assertEquals(10.0, GradeModifierParser.parse("10+")!!, 0.001)
    }

    @Test
    fun parseCustomModifiers() {
        assertEquals(7.30, GradeModifierParser.parse("7+", plusModifier = 0.30, minusModifier = -0.20)!!, 0.001)
        assertEquals(7.80, GradeModifierParser.parse("8-", plusModifier = 0.30, minusModifier = -0.20)!!, 0.001)
        assertEquals(6.40, GradeModifierParser.parse("6½", halfModifier = 0.40)!!, 0.001)
        assertEquals(6.40, GradeModifierParser.parse("6 1/2", halfModifier = 0.40)!!, 0.001)
        // Plain decimal "6.5" / "6,5" must NOT be altered by halfModifier
        assertEquals(6.50, GradeModifierParser.parse("6.5", halfModifier = 0.40)!!, 0.001)
        assertEquals(6.50, GradeModifierParser.parse("6,5", halfModifier = 0.40)!!, 0.001)
    }

    @Test
    fun parseInvalidValuesReturnsNull() {
        assertNull(GradeModifierParser.parse(""))
        assertNull(GradeModifierParser.parse("abc"))
        assertNull(GradeModifierParser.parse("11"))
        assertNull(GradeModifierParser.parse("0"))
        assertNull(GradeModifierParser.parse("0+"))
        assertNull(GradeModifierParser.parse("11-"))
        assertNull(GradeModifierParser.parse("15++"))
        assertNull(GradeModifierParser.parse("0½"))
        assertNull(GradeModifierParser.parse("11½"))
        assertNull(GradeModifierParser.parse("7+", plusModifier = Double.NaN))
        assertNull(GradeModifierParser.parse("8-", minusModifier = Double.NEGATIVE_INFINITY))
        assertNull(GradeModifierParser.parse("6½", halfModifier = Double.POSITIVE_INFINITY))
        assertNull(GradeModifierParser.parse("NaN"))
        assertNull(GradeModifierParser.parse("Infinity"))
    }

    @Test
    fun formatBackToItalianLabels() {
        assertEquals("7", GradeModifierParser.format(7.0))
        assertEquals("7+", GradeModifierParser.format(7.25))
        assertEquals("6½", GradeModifierParser.format(6.50))
        assertEquals("8-", GradeModifierParser.format(7.75))
        assertEquals("", GradeModifierParser.format(Double.NaN))
    }
}
