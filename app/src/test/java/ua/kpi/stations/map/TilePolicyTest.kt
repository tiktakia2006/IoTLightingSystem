package ua.kpi.stations.map

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TilePolicyTest {

    @Test
    fun tileCoordinatesMustMatchTheirZoomLevel() {
        assertTrue(TileKey(0, 0, 0).isValid())
        assertTrue(TileKey(3, 7, 7).isValid())
        assertTrue(TileKey(19, 524287, 524287).isValid())
        assertFalse(TileKey(-1, 0, 0).isValid())
        assertFalse(TileKey(20, 0, 0).isValid())
        assertFalse(TileKey(3, 8, 0).isValid())
        assertFalse(TileKey(3, 0, 8).isValid())
        assertFalse(TileKey(3, -1, 0).isValid())
    }

    @Test
    fun tilePayloadMustStayWithinSizeAndDimensions() {
        assertTrue(TilePayloadPolicy.acceptsByteCount(1))
        assertTrue(TilePayloadPolicy.acceptsByteCount(TilePayloadPolicy.MAX_BYTES))
        assertFalse(TilePayloadPolicy.acceptsByteCount(0))
        assertFalse(TilePayloadPolicy.acceptsByteCount(TilePayloadPolicy.MAX_BYTES + 1))
        assertTrue(TilePayloadPolicy.acceptsDimensions(256, 256))
        assertTrue(TilePayloadPolicy.acceptsDimensions(512, 512))
        assertFalse(TilePayloadPolicy.acceptsDimensions(0, 256))
        assertFalse(TilePayloadPolicy.acceptsDimensions(513, 256))
    }
}
