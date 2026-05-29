package com.marineyachtradar.mayara.data.model

/**
 * An AIS (Automatic Identification System) vessel target received from the SignalK stream.
 *
 * Coordinates are in decimal degrees. Speed/course are in SI units (m/s, radians)
 * to keep consistency with the ARPA target model and the server-side data format.
 *
 * @param mmsi          Maritime Mobile Service Identity (9-digit string).
 * @param name          Vessel name, null until a Type-24 static message arrives.
 * @param lat           Latitude in decimal degrees.
 * @param lon           Longitude in decimal degrees.
 * @param cogRad        Course Over Ground in radians true, null until received.
 * @param sogMs         Speed Over Ground in m/s, null until received.
 * @param headingRad    True heading in radians, null until received.
 * @param lastUpdateMs  System.currentTimeMillis() at the most-recent update.
 */
data class AisTarget(
    val mmsi: String,
    val name: String?,
    val lat: Double,
    val lon: Double,
    val cogRad: Double?,
    val sogMs: Double?,
    val headingRad: Double?,
    val lastUpdateMs: Long,
)

/**
 * A partial incremental delta from the SignalK stream for a single AIS vessel.
 *
 * All navigational fields are nullable — the server emits incremental updates so a single
 * message may contain only position, only COG/SOG, etc.
 *
 * @param name     Vessel name from a static AIS message, null if not in this update.
 * @param lat      Latitude in decimal degrees, null if not in this update.
 * @param lon      Longitude in decimal degrees, null if not in this update.
 * @param cogRad   Course Over Ground in radians, null if not in this update.
 * @param sogMs    Speed Over Ground in m/s, null if not in this update.
 * @param headingRad True heading in radians, null if not in this update.
 * @param isLost   True when the server marks this vessel as "Lost" (remove from map).
 */
data class AisVesselUpdate(
    val name: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val cogRad: Double? = null,
    val sogMs: Double? = null,
    val headingRad: Double? = null,
    val isLost: Boolean = false,
)
