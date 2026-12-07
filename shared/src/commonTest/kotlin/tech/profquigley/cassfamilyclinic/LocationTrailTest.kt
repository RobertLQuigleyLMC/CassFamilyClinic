package tech.profquigley.cassfamilyclinic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LocationTrailTest {

    @Test
    fun convertsResponseToTrailSortedOldestFirst() {
        val json = """
            {"locations": [
              {"latitude": 41.80, "longitude": -86.60, "accuracy": 5.0, "timestampMillis": 3000, "extra": 1},
              {"latitude": 41.78, "longitude": -86.62, "accuracy": 8.0, "timestampMillis": 1000},
              {"latitude": 41.79, "longitude": -86.61, "timestampMillis": 2000}
            ]}
        """.trimIndent()
        val trail = eventsJson.decodeFromString(LocationsResponse.serializer(), json).toLocationTrail()
        assertEquals(listOf(1000L, 2000L, 3000L), trail.points.map { it.timestampMillis })
        assertEquals(LocationPoint(41.80, -86.60, 5.0, 3000), trail.points.last())
        assertEquals(0.0, trail.points[1].accuracy)
    }

    @Test
    fun skipsMalformedAndOutOfRangeEntries() {
        val json = """
            {"locations": [
              {"latitude": 41.80, "longitude": -86.60, "timestampMillis": 1},
              {"lat": 41.0, "lng": -86.0},
              "garbage",
              {"latitude": 91.0, "longitude": -86.60, "timestampMillis": 2}
            ]}
        """.trimIndent()
        val trail = eventsJson.decodeFromString(LocationsResponse.serializer(), json).toLocationTrail()
        assertEquals(1, trail.points.size)
    }

    @Test
    fun emptyResponseGivesEmptyTrail() {
        val trail = eventsJson.decodeFromString(LocationsResponse.serializer(), """{"locations": []}""").toLocationTrail()
        assertTrue(trail.points.isEmpty())
        assertTrue(trail.roadPath.isEmpty())
        assertTrue(trail.line.isEmpty())
    }

    @Test
    fun drawsRoadPathWhenServerSnappedTheFixes() {
        val json = """
            {"locations": [
              {"latitude": 41.84, "longitude": -86.25, "timestampMillis": 2000},
              {"latitude": 41.83, "longitude": -86.26, "timestampMillis": 1000}
            ],
             "road_path": [
              {"latitude": 41.830, "longitude": -86.260},
              {"latitude": 41.835, "longitude": -86.258},
              {"latitude": 41.840, "longitude": -86.250}
            ],
             "message": ""}
        """.trimIndent()
        val trail = eventsJson.decodeFromString(LocationsResponse.serializer(), json).toLocationTrail()
        assertEquals(
            listOf(RoadPoint(41.830, -86.260), RoadPoint(41.835, -86.258), RoadPoint(41.840, -86.250)),
            trail.roadPath,
        )
        assertEquals(listOf(41.830 to -86.260, 41.835 to -86.258, 41.840 to -86.250), trail.line)
        // The latest-position marker still comes from the newest reported fix.
        assertEquals(LocationPoint(41.84, -86.25, timestampMillis = 2000), trail.points.last())
    }

    @Test
    fun keepsRoadPathInServerOrder() {
        // Road vertices carry no timestamps; their order is the direction of travel and must not change.
        val json = """
            {"locations": [],
             "road_path": [
              {"latitude": 41.90, "longitude": -86.20},
              {"latitude": 41.80, "longitude": -86.30},
              {"latitude": 41.85, "longitude": -86.25}
            ]}
        """.trimIndent()
        val trail = eventsJson.decodeFromString(LocationsResponse.serializer(), json).toLocationTrail()
        assertEquals(listOf(41.90, 41.80, 41.85), trail.roadPath.map { it.latitude })
    }

    @Test
    fun fallsBackToStraightSegmentsWithoutUsableRoadPath() {
        val fixes = """
            {"latitude": 41.84, "longitude": -86.25, "timestampMillis": 2000},
            {"latitude": 41.83, "longitude": -86.26, "timestampMillis": 1000}
        """
        val expected = listOf(41.83 to -86.26, 41.84 to -86.25)
        for (roadPath in listOf(
            "",                                                     // field missing (older server)
            """, "road_path": []""",                                // no road data or no match
            """, "road_path": [{"latitude": 41.83, "longitude": -86.26}]""", // too short to draw
            """, "road_path": [{"latitude": 95.0, "longitude": -86.26}, "garbage"]""", // nothing usable
        )) {
            val json = """{"locations": [$fixes]$roadPath}"""
            val trail = eventsJson.decodeFromString(LocationsResponse.serializer(), json).toLocationTrail()
            assertEquals(expected, trail.line, "road_path variant: $roadPath")
        }
    }

    @Test
    fun skipsMalformedRoadPathVertices() {
        val json = """
            {"locations": [],
             "road_path": [
              {"latitude": 41.83, "longitude": -86.26},
              {"lat": 41.0, "lng": -86.0},
              {"latitude": 41.84, "longitude": -186.0},
              {"latitude": 41.85, "longitude": -86.24}
            ]}
        """.trimIndent()
        val trail = eventsJson.decodeFromString(LocationsResponse.serializer(), json).toLocationTrail()
        assertEquals(listOf(RoadPoint(41.83, -86.26), RoadPoint(41.85, -86.24)), trail.roadPath)
    }
}
