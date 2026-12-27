package com.valutami.app.domain.geofence

import com.valutami.app.domain.calculator.parseFiniteDouble
import com.valutami.app.domain.calculator.parsePositiveFiniteDouble
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SchoolGeofencePolicyTest {

    @Test
    fun coordinateValidationCoversBoundariesAndRejectsInvalidValues() {
        assertTrue(SchoolGeofencePolicy.isValidCoordinate(0.0, 0.0))
        assertTrue(SchoolGeofencePolicy.isValidCoordinate(90.0, 180.0))
        assertTrue(SchoolGeofencePolicy.isValidCoordinate(-90.0, -180.0))
        assertTrue(SchoolGeofencePolicy.isValidCoordinate(45.4642, 9.1900))

        assertFalse(SchoolGeofencePolicy.isValidCoordinate(null, 9.19))
        assertFalse(SchoolGeofencePolicy.isValidCoordinate(45.46, null))
        assertFalse(SchoolGeofencePolicy.isValidCoordinate(90.1, 0.0))
        assertFalse(SchoolGeofencePolicy.isValidCoordinate(-90.1, 0.0))
        assertFalse(SchoolGeofencePolicy.isValidCoordinate(0.0, 180.1))
        assertFalse(SchoolGeofencePolicy.isValidCoordinate(0.0, -180.1))
        assertFalse(SchoolGeofencePolicy.isValidCoordinate(Double.NaN, 9.0))
        assertFalse(SchoolGeofencePolicy.isValidCoordinate(45.0, Double.POSITIVE_INFINITY))
        assertFalse(SchoolGeofencePolicy.isValidCoordinate(Double.NEGATIVE_INFINITY, 9.0))
    }

    @Test
    fun distanceMetersHandlesZeroKnownPairAndInvalidCoords() {
        assertEquals(0.0, SchoolGeofencePolicy.distanceMeters(45.4642, 9.1900, 45.4642, 9.1900), 0.001)

        // ~0.0009 deg latitude at Milan ≈ 100 meters
        val d = SchoolGeofencePolicy.distanceMeters(45.4642, 9.1900, 45.4651, 9.1900)
        assertTrue("Expected ~100m, got $d", d in 95.0..105.0)

        assertTrue(SchoolGeofencePolicy.distanceMeters(Double.NaN, 9.0, 45.0, 9.0).isNaN())
        assertTrue(SchoolGeofencePolicy.distanceMeters(95.0, 9.0, 45.0, 9.0).isNaN())
        assertTrue(SchoolGeofencePolicy.distanceMeters(45.0, Double.POSITIVE_INFINITY, 45.0, 9.0).isNaN())
    }

    @Test
    fun numberInputParserAcceptsItalianCommaAndRejectsNonFinite() {
        assertEquals(7.5, parseFiniteDouble("7,5")!!, 0.0001)
        assertEquals(28.0, parseFiniteDouble(" 28.0 ")!!, 0.0001)
        assertEquals(-0.25, parseFiniteDouble("-0,25")!!, 0.0001)
        assertEquals(0.0, parseFiniteDouble("0")!!, 0.0001)

        assertNull(parseFiniteDouble(""))
        assertNull(parseFiniteDouble("NaN"))
        assertNull(parseFiniteDouble("Infinity"))
        assertNull(parseFiniteDouble("-Infinity"))
        assertNull(parseFiniteDouble("1e309"))
        assertNull(parseFiniteDouble("abc"))

        assertEquals(80.5, parsePositiveFiniteDouble("80,5")!!, 0.0001)
        assertNull(parsePositiveFiniteDouble("0"))
        assertNull(parsePositiveFiniteDouble("-5,0"))
        assertNull(parsePositiveFiniteDouble("NaN"))
        assertNull(parsePositiveFiniteDouble("Infinity"))
    }

    @Test
    fun exitHysteresisScalesAndClampsProperly() {
        assertEquals(25.0, SchoolGeofencePolicy.computeExitHysteresisMeters(50), 0.001)
        assertEquals(40.0, SchoolGeofencePolicy.computeExitHysteresisMeters(200), 0.001)
        assertEquals(75.0, SchoolGeofencePolicy.computeExitHysteresisMeters(500), 0.001)
        assertEquals(25.0, SchoolGeofencePolicy.computeExitHysteresisMeters(10), 0.001)
        assertEquals(75.0, SchoolGeofencePolicy.computeExitHysteresisMeters(1000), 0.001)
    }

    @Test
    fun evaluateTransitionFullMatrix() {
        // 1. Outside -> inside (ALL) saves ALL, applies PRIORITY, notifies arrival
        val t1 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = false,
            distanceMeters = 50.0,
            radiusMeters = 200,
            autoSilentEnabled = true,
            hasDndPermission = true,
            currentInterruptionFilter = DndFilterValues.ALL,
            savedPreviousDndFilter = DndFilterValues.UNSET
        )
        assertTrue(t1.nextIsAtSchool)
        assertTrue(t1.shouldNotifyArrival)
        assertEquals(DndFilterValues.PRIORITY, t1.newDndFilterToApply)
        assertEquals(DndFilterValues.ALL, t1.nextSavedPreviousDndFilter)
        assertTrue(t1.dndActivatedNow)
        assertEquals(GeofenceStatusKind.ENTERED, t1.statusKind)

        // 2. Outside -> inside (ALARMS) saves ALARMS
        val t2 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = false,
            distanceMeters = 30.0,
            radiusMeters = 200,
            autoSilentEnabled = true,
            hasDndPermission = true,
            currentInterruptionFilter = DndFilterValues.ALARMS,
            savedPreviousDndFilter = DndFilterValues.UNSET
        )
        assertEquals(DndFilterValues.ALARMS, t2.nextSavedPreviousDndFilter)
        assertEquals(DndFilterValues.PRIORITY, t2.newDndFilterToApply)

        // 3. Outside -> inside (UNKNOWN) saves ALL fallback
        val t3 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = false,
            distanceMeters = 10.0,
            radiusMeters = 100,
            autoSilentEnabled = true,
            hasDndPermission = true,
            currentInterruptionFilter = DndFilterValues.UNKNOWN,
            savedPreviousDndFilter = DndFilterValues.UNSET
        )
        assertEquals(DndFilterValues.ALL, t3.nextSavedPreviousDndFilter)

        // 4. Already inside does NOT overwrite saved filter and does NOT re-notify
        val t4 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true,
            distanceMeters = 20.0,
            radiusMeters = 200,
            autoSilentEnabled = true,
            hasDndPermission = true,
            currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.ALARMS
        )
        assertTrue(t4.nextIsAtSchool)
        assertFalse(t4.shouldNotifyArrival)
        assertNull(t4.newDndFilterToApply)
        assertEquals(DndFilterValues.ALARMS, t4.nextSavedPreviousDndFilter)
        assertEquals(GeofenceStatusKind.STILL_INSIDE, t4.statusKind)

        // 5. Inside hysteresis band (radius 200 + 40 = 240, dist 220) stays inside
        val t5 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true,
            distanceMeters = 220.0,
            radiusMeters = 200,
            autoSilentEnabled = true,
            hasDndPermission = true,
            currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.ALARMS
        )
        assertTrue(t5.nextIsAtSchool)
        assertNull(t5.newDndFilterToApply)
        assertEquals(DndFilterValues.ALARMS, t5.nextSavedPreviousDndFilter)

        // 6. Beyond hysteresis (dist 260) exits and restores exact prior filter ALARMS
        val t6 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true,
            distanceMeters = 260.0,
            radiusMeters = 200,
            autoSilentEnabled = true,
            hasDndPermission = true,
            currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.ALARMS
        )
        assertFalse(t6.nextIsAtSchool)
        assertEquals(DndFilterValues.ALARMS, t6.newDndFilterToApply)
        assertEquals(DndFilterValues.UNSET, t6.nextSavedPreviousDndFilter)
        assertTrue(t6.dndRestoredNow)
        assertEquals(GeofenceStatusKind.EXITED, t6.statusKind)

        // 7. Already outside with user manual DND does NOT touch DND
        val t7 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = false,
            distanceMeters = 1000.0,
            radiusMeters = 200,
            autoSilentEnabled = true,
            hasDndPermission = true,
            currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.UNSET
        )
        assertFalse(t7.nextIsAtSchool)
        assertNull(t7.newDndFilterToApply)
        assertFalse(t7.dndRestoredNow)
        assertEquals(GeofenceStatusKind.STILL_OUTSIDE, t7.statusKind)

        // 8. GPS lost while inside preserves inside state and saved filter
        val t8 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true,
            distanceMeters = null,
            radiusMeters = 200,
            autoSilentEnabled = true,
            hasDndPermission = true,
            currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.ALARMS
        )
        assertTrue(t8.nextIsAtSchool)
        assertNull(t8.newDndFilterToApply)
        assertEquals(DndFilterValues.ALARMS, t8.nextSavedPreviousDndFilter)
        assertEquals(GeofenceStatusKind.LOCATION_UNAVAILABLE, t8.statusKind)

        // 9. forceExit restores saved filter; legacy upgrade restores ALL; outside leaves DND alone
        val t9a = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true, distanceMeters = null, radiusMeters = 200, autoSilentEnabled = true,
            hasDndPermission = true, currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.ALARMS, forceExit = true
        )
        assertEquals(DndFilterValues.ALARMS, t9a.newDndFilterToApply)
        assertEquals(DndFilterValues.UNSET, t9a.nextSavedPreviousDndFilter)

        val t9b = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true, distanceMeters = null, radiusMeters = 200, autoSilentEnabled = true,
            hasDndPermission = true, currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.UNSET, forceExit = true
        )
        assertNull(t9b.newDndFilterToApply)
        assertFalse(t9b.dndRestoredNow)

        val t9c = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = false, distanceMeters = null, radiusMeters = 200, autoSilentEnabled = true,
            hasDndPermission = true, currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.UNSET, forceExit = true
        )
        assertNull(t9c.newDndFilterToApply)

        // 10. disableAutoSilentOnly restores DND while remaining at school
        val t10 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true, distanceMeters = null, radiusMeters = 200, autoSilentEnabled = false,
            hasDndPermission = true, currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.ALARMS, disableAutoSilentOnly = true
        )
        assertTrue(t10.nextIsAtSchool)
        assertEquals(DndFilterValues.ALARMS, t10.newDndFilterToApply)
        assertEquals(DndFilterValues.UNSET, t10.nextSavedPreviousDndFilter)
        assertTrue(t10.dndRestoredNow)

        // 11. Enabling autoSilent while already inside saves current filter and applies PRIORITY without re-notifying
        val t11 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true, distanceMeters = 50.0, radiusMeters = 200, autoSilentEnabled = true,
            hasDndPermission = true, currentInterruptionFilter = DndFilterValues.ALARMS,
            savedPreviousDndFilter = DndFilterValues.UNSET
        )
        assertTrue(t11.nextIsAtSchool)
        assertFalse(t11.shouldNotifyArrival)
        assertEquals(DndFilterValues.PRIORITY, t11.newDndFilterToApply)
        assertEquals(DndFilterValues.ALARMS, t11.nextSavedPreviousDndFilter)
        assertTrue(t11.dndActivatedNow)

        // 12. Exit with hasDndPermission=false preserves saved filter so restoration can retry once re-granted
        val t12 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true, distanceMeters = 500.0, radiusMeters = 200, autoSilentEnabled = true,
            hasDndPermission = false, currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.ALARMS
        )
        assertFalse(t12.nextIsAtSchool)
        assertNull(t12.newDndFilterToApply)
        assertEquals(DndFilterValues.ALARMS, t12.nextSavedPreviousDndFilter)
        assertFalse(t12.dndRestoredNow)

        // 13. forceSimulateArrival enters cleanly without coords
        val t13 = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = false, distanceMeters = null, radiusMeters = 200, autoSilentEnabled = true,
            hasDndPermission = true, currentInterruptionFilter = DndFilterValues.ALL,
            savedPreviousDndFilter = DndFilterValues.UNSET, forceSimulateArrival = true
        )
        assertTrue(t13.nextIsAtSchool)
        assertTrue(t13.shouldNotifyArrival)
        assertTrue(t13.dndActivatedNow)
        assertEquals(DndFilterValues.PRIORITY, t13.newDndFilterToApply)
    }

    @Test
    fun manualDndNeverClobberedMissingPermissionRetainsSavedFilterAndNegativeDistanceUnavailable() {
        // Exit when savedPreviousDndFilter is UNSET must never clobber manual NONE DND to ALL.
        val exitUnset = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true,
            distanceMeters = 500.0,
            radiusMeters = 200,
            autoSilentEnabled = false,
            hasDndPermission = true,
            currentInterruptionFilter = DndFilterValues.NONE,
            savedPreviousDndFilter = DndFilterValues.UNSET
        )
        assertFalse(exitUnset.nextIsAtSchool)
        assertNull(exitUnset.newDndFilterToApply)
        assertFalse(exitUnset.dndRestoredNow)

        val forceExitUnset = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true,
            distanceMeters = null,
            radiusMeters = 200,
            autoSilentEnabled = false,
            hasDndPermission = true,
            currentInterruptionFilter = DndFilterValues.NONE,
            savedPreviousDndFilter = DndFilterValues.UNSET,
            forceExit = true
        )
        assertFalse(forceExitUnset.nextIsAtSchool)
        assertNull(forceExitUnset.newDndFilterToApply)
        assertFalse(forceExitUnset.dndRestoredNow)

        // Missing DND permission must keep savedPrev == NONE (3) intact on forceExit & disableAutoSilentOnly.
        val forceExitNoPerm = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true,
            distanceMeters = null,
            radiusMeters = 200,
            autoSilentEnabled = false,
            hasDndPermission = false,
            currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.NONE,
            forceExit = true
        )
        assertNull(forceExitNoPerm.newDndFilterToApply)
        assertEquals(DndFilterValues.NONE, forceExitNoPerm.nextSavedPreviousDndFilter)
        assertFalse(forceExitNoPerm.dndRestoredNow)

        val disableNoPerm = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = true,
            distanceMeters = null,
            radiusMeters = 200,
            autoSilentEnabled = false,
            hasDndPermission = false,
            currentInterruptionFilter = DndFilterValues.PRIORITY,
            savedPreviousDndFilter = DndFilterValues.NONE,
            disableAutoSilentOnly = true
        )
        assertNull(disableNoPerm.newDndFilterToApply)
        assertEquals(DndFilterValues.NONE, disableNoPerm.nextSavedPreviousDndFilter)
        assertFalse(disableNoPerm.dndRestoredNow)

        // Negative distance must be treated as LOCATION_UNAVAILABLE rather than ENTERED.
        val negativeDist = SchoolGeofencePolicy.evaluateTransition(
            wasAtSchool = false,
            distanceMeters = -10.0,
            radiusMeters = 200,
            autoSilentEnabled = true,
            hasDndPermission = true,
            currentInterruptionFilter = DndFilterValues.ALL,
            savedPreviousDndFilter = DndFilterValues.UNSET
        )
        assertEquals(GeofenceStatusKind.LOCATION_UNAVAILABLE, negativeDist.statusKind)
        assertFalse(negativeDist.nextIsAtSchool)
        assertNull(negativeDist.newDndFilterToApply)
    }

    @Test
    fun outsideLessonsNeighboursStayAudibleAndManualDndIsRespected() {
        fun decide(was: Boolean, distance: Double, current: Int, saved: Int, schoolTime: Boolean) =
            SchoolGeofencePolicy.evaluateTransition(
                wasAtSchool = was, distanceMeters = distance, radiusMeters = 200, autoSilentEnabled = true, hasDndPermission = true,
                currentInterruptionFilter = current, savedPreviousDndFilter = saved, isSchoolTime = schoolTime
            )
        // Lives next door, Sunday evening.
        val home = decide(false, 50.0, DndFilterValues.ALL, DndFilterValues.UNSET, false)
        assertFalse(home.nextIsAtSchool)
        assertEquals(null, home.newDndFilterToApply)
        // Lessons are over while still inside: the phone goes back to normal.
        assertEquals(DndFilterValues.ALL, decide(true, 50.0, DndFilterValues.PRIORITY, DndFilterValues.ALL, false).newDndFilterToApply)
        // Chose total silence by hand during the day: leaving school must not undo it.
        val manual = decide(true, 900.0, DndFilterValues.NONE, DndFilterValues.ALL, true)
        assertEquals(null, manual.newDndFilterToApply)
        assertEquals(DndFilterValues.UNSET, manual.nextSavedPreviousDndFilter)
        assertFalse(manual.dndRestoredNow)
    }
}
