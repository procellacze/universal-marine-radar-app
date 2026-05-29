package com.marineyachtradar.mayara.data.api

import com.marineyachtradar.mayara.data.model.AisVesselUpdate
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.PI
import kotlin.math.abs

/**
 * Unit tests for AIS-related parsing in [SignalKStreamClient].
 *
 * The mayara-server delivers AIS vessels using a path-based format:
 *   updates[].values[].path = "vessels.{MMSI}"
 *   updates[].values[].value = AisVesselApi object
 *
 * Tests cover:
 * 1. parseAisUpdates: full vessel object parsed correctly
 * 2. parseAisUpdates: vessels.self path ignored
 * 3. parseAisUpdates: radar control frame produces no AIS updates
 * 4. parseAisUpdates: position-only vessel object
 * 5. parseAisUpdates: MMSI extracted from URN-prefix path
 * 6. parseAisUpdates: status "Lost" sets isLost
 * 7. parseAisUpdates: vessel entry with no useful fields → empty list
 */
class AisStreamParsingTest {

    private val client = SignalKStreamClient()

    // ------------------------------------------------------------------
    // Full vessel update (all fields present)
    // ------------------------------------------------------------------

    @Test
    fun `parseAisUpdates parses full vessel delta`() {
        val json = """
        {
          "updates": [{
            "values": [{
              "path": "vessels.227334400",
              "value": {
                "mmsi": "227334400",
                "name": "NEXUS",
                "position": { "latitude": 52.5, "longitude": 4.8 },
                "heading": 1.6,
                "cog": 1.5,
                "sog": 5.0,
                "status": "Active"
              }
            }]
          }]
        }
        """.trimIndent()

        val results = client.parseAisUpdates(json)
        assertEquals(1, results.size)

        val update = results[0]
        assertEquals("227334400", update.mmsi)
        val upd = update.update
        assertEquals(52.5, upd.lat)
        assertEquals(4.8, upd.lon)
        assertEquals(1.5, upd.cogRad)
        assertEquals(5.0, upd.sogMs)
        assertEquals(1.6, upd.headingRad)
        assertEquals("NEXUS", upd.name)
        assertFalse(upd.isLost)
    }

    // ------------------------------------------------------------------
    // vessels.self path must be ignored
    // ------------------------------------------------------------------

    @Test
    fun `parseAisUpdates ignores vessels self path`() {
        val json = """
        {
          "updates": [{
            "values": [{
              "path": "vessels.self",
              "value": {
                "mmsi": "244100030",
                "position": { "latitude": 51.0, "longitude": 3.0 },
                "status": "Active"
              }
            }]
          }]
        }
        """.trimIndent()

        val results = client.parseAisUpdates(json)
        assertTrue(results.isEmpty(), "vessels.self must not produce AIS updates")
    }

    // ------------------------------------------------------------------
    // Radar control frame — no vessels.* paths at all
    // ------------------------------------------------------------------

    @Test
    fun `parseAisUpdates returns empty for radar control frame`() {
        val json = """
        {
          "updates": [{
            "values": [{
              "path": "radars.halo24.controls.gain",
              "value": { "value": 75, "auto": false }
            }]
          }]
        }
        """.trimIndent()

        val results = client.parseAisUpdates(json)
        assertTrue(results.isEmpty(), "Radar control frame must not produce AIS updates")
    }

    // ------------------------------------------------------------------
    // Position-only vessel update
    // ------------------------------------------------------------------

    @Test
    fun `parseAisUpdates handles position-only vessel update`() {
        val json = """
        {
          "updates": [{
            "values": [{
              "path": "vessels.123456789",
              "value": {
                "mmsi": "123456789",
                "position": { "latitude": 48.0, "longitude": 2.3 },
                "status": "Active"
              }
            }]
          }]
        }
        """.trimIndent()

        val results = client.parseAisUpdates(json)
        assertEquals(1, results.size)
        assertEquals("123456789", results[0].mmsi)
        assertEquals(48.0, results[0].update.lat)
        assertEquals(2.3, results[0].update.lon)
        assertNull(results[0].update.cogRad)
        assertNull(results[0].update.name)
    }

    // ------------------------------------------------------------------
    // MMSI extracted from URN-prefix path
    // ------------------------------------------------------------------

    @Test
    fun `parseAisUpdates handles URN prefix in path`() {
        val json = """
        {
          "updates": [{
            "values": [{
              "path": "vessels.urn:mrn:imo:mmsi:987654321",
              "value": {
                "mmsi": "987654321",
                "position": { "latitude": 50.0, "longitude": 5.0 },
                "status": "Active"
              }
            }]
          }]
        }
        """.trimIndent()

        val results = client.parseAisUpdates(json)
        assertEquals(1, results.size)
        assertEquals("987654321", results[0].mmsi)
    }

    // ------------------------------------------------------------------
    // status "Lost" → isLost = true
    // ------------------------------------------------------------------

    @Test
    fun `parseAisUpdates marks isLost when status is Lost`() {
        val json = """
        {
          "updates": [{
            "values": [{
              "path": "vessels.111222333",
              "value": {
                "mmsi": "111222333",
                "status": "Lost"
              }
            }]
          }]
        }
        """.trimIndent()

        val results = client.parseAisUpdates(json)
        assertEquals(1, results.size)
        assertTrue(results[0].update.isLost)
    }

    // ------------------------------------------------------------------
    // Vessel entry with no useful fields → empty list
    // ------------------------------------------------------------------

    @Test
    fun `parseAisUpdates returns empty for vessel with no useful fields`() {
        val json = """
        {
          "updates": [{
            "values": [{
              "path": "vessels.444555666",
              "value": {
                "mmsi": "444555666",
                "status": "Active"
              }
            }]
          }]
        }
        """.trimIndent()

        val results = client.parseAisUpdates(json)
        assertTrue(results.isEmpty(), "Vessel entry with no position/heading/name must not produce updates")
    }
}
