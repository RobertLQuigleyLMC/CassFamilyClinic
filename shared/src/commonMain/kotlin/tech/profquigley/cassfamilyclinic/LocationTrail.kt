package tech.profquigley.cassfamilyclinic

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * Response body of the backend's `/locations` endpoint: the clinic's most recent reported fixes,
 * and the server's road-following path through them (empty when it couldn't snap them to roads).
 */
@Serializable
internal data class LocationsResponse(
    val locations: List<JsonElement> = emptyList(),
    @SerialName("road_path") val roadPath: List<JsonElement> = emptyList(),
)

/** One GPS fix reported by the mobile clinic's tracker. */
@Serializable
internal data class LocationPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Double = 0.0,
    val timestampMillis: Long = 0,
)

/** One vertex of the server's road-snapped path. */
@Serializable
internal data class RoadPoint(val latitude: Double, val longitude: Double)

/**
 * The mobile clinic's recent path.
 * @property points the reported fixes, oldest first
 * @property roadPath the fixes snapped to roads, in travel order; empty if the server had none
 */
internal data class LocationTrail(
    val points: List<LocationPoint>,
    val roadPath: List<RoadPoint> = emptyList(),
) {
    /**
     * The (latitude, longitude) pairs to draw as the trail: the road path when there is one, since it
     * follows the streets, otherwise straight segments between the reported fixes.
     */
    val line: List<Pair<Double, Double>>
        get() = if (roadPath.size >= 2) roadPath.map { it.latitude to it.longitude }
        else points.map { it.latitude to it.longitude }
}

/**
 * Converts a `/locations` response into a [LocationTrail]. The server stores whatever the tracker
 * PUTs, so entries that don't parse or have out-of-range coordinates are skipped rather than
 * failing the whole trail.
 */
internal fun LocationsResponse.toLocationTrail(): LocationTrail =
    LocationTrail(
        points = locations.decodeValid(LocationPoint.serializer()) { it.latitude to it.longitude }
            .sortedBy { it.timestampMillis },
        // The server builds this path itself and returns it in travel order; don't reorder it.
        roadPath = roadPath.decodeValid(RoadPoint.serializer()) { it.latitude to it.longitude },
    )

private fun <T> List<JsonElement>.decodeValid(
    serializer: KSerializer<T>,
    coordinates: (T) -> Pair<Double, Double>,
): List<T> =
    mapNotNull { runCatching { eventsJson.decodeFromJsonElement(serializer, it) }.getOrNull() }
        .filter { coordinates(it).let { (lat, lng) -> lat in -90.0..90.0 && lng in -180.0..180.0 } }
