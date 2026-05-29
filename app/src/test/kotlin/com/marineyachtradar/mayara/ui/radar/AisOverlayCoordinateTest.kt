package com.marineyachtradar.mayara.ui.radar

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.math.abs

/**
 * Unit tests for [haversine] in [AisOverlayCanvas].
 *
 * All bearings are returned in [0, 2π) radians and distances in metres.
 */
class AisOverlayCoordinateTest {

    private val epsilon = 1.0  // 1-metre tolerance for distance

    // ------------------------------------------------------------------
    // Bearing checks
    // ------------------------------------------------------------------

    @Test
    fun `haversine target due north returns bearing near 0`() {
        // Move 1 degree north on same longitude
        val (bearingRad, distanceM) = haversine(52.0, 4.0, 53.0, 4.0)
        assertTrue(bearingRad < 0.01 || bearingRad > 2 * PI - 0.01,
            "Expected bearing near 0, got $bearingRad")
        assertTrue(distanceM > 100_000, "Expected ~111 km, got $distanceM")
    }

    @Test
    fun `haversine target due east returns bearing near PI over 2`() {
        val (bearingRad, _) = haversine(52.0, 4.0, 52.0, 5.0)
        assertEquals(PI / 2.0, bearingRad, 0.01)
    }

    @Test
    fun `haversine target due south returns bearing near PI`() {
        val (bearingRad, _) = haversine(52.0, 4.0, 51.0, 4.0)
        assertEquals(PI, bearingRad, 0.01)
    }

    @Test
    fun `haversine target due west returns bearing near 3 PI over 2`() {
        val (bearingRad, _) = haversine(52.0, 4.0, 52.0, 3.0)
        assertEquals(3.0 * PI / 2.0, bearingRad, 0.01)
    }

    // ------------------------------------------------------------------
    // Distance sanity checks
    // ------------------------------------------------------------------

    @Test
    fun `haversine distance is symmetric`() {
        val (_, d1) = haversine(52.0, 4.0, 52.5, 4.5)
        val (_, d2) = haversine(52.5, 4.5, 52.0, 4.0)
        assertEquals(d1, d2, epsilon)
    }

    @Test
    fun `haversine zero distance returns 0 metres`() {
        val (_, distanceM) = haversine(52.0, 4.0, 52.0, 4.0)
        assertEquals(0.0, distanceM, epsilon)
    }

    @Test
    fun `haversine distance matches known value for 1 degree lat`() {
        // With R=6_371_000 m: 1 degree latitude ≈ 111_195 m  (= 2π * R / 360)
        val (_, distanceM) = haversine(0.0, 0.0, 1.0, 0.0)
        assertEquals(111_195.0, distanceM, 10.0)  // within 10 m
    }

    // ------------------------------------------------------------------
    // Bearing always in [0, 2π)
    // ------------------------------------------------------------------

    @Test
    fun `haversine bearing is always non-negative`() {
        val pairs = listOf(
            Pair(52.0, 4.0) to Pair(51.0, 3.0),
            Pair(52.0, 4.0) to Pair(51.0, 5.0),
            Pair(52.0, 4.0) to Pair(53.0, 3.0),
            Pair(52.0, 4.0) to Pair(53.0, 5.0),
        )
        for ((from, to) in pairs) {
            val (bearingRad, _) = haversine(from.first, from.second, to.first, to.second)
            assertTrue(bearingRad >= 0.0, "Bearing must be >= 0, got $bearingRad for $from -> $to")
            assertTrue(bearingRad < 2 * PI, "Bearing must be < 2π, got $bearingRad for $from -> $to")
        }
    }
}
