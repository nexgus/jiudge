package io.github.nexgus.jiudge.core.places

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mapsforge.core.model.LatLong
import org.mapsforge.core.model.Tile

class NearestSettlementTest {
    private val at = LatLong(24.0, 121.0)

    private fun search(vararg settlements: Pair<String, LatLong>): String? =
        NearestSettlement.search(at) { tile -> settlements.filter { tile.contains(it.second) } }

    private fun Tile.contains(point: LatLong) = boundingBox.contains(point)

    @Test
    fun `the nearest wins over one found in an earlier ring`() {
        // 同一圖磚內對角較遠者先讀到, 相鄰圖磚中較近者後讀到.
        val tile = tileOf(at).boundingBox
        val corner = LatLong(tile.minLatitude + 0.0001, tile.maxLongitude - 0.0001)
        val centre = LatLong(tile.maxLatitude - 0.0002, tile.minLongitude + 0.0002)
        val outside = LatLong(tile.maxLatitude + 0.0002, tile.minLongitude + 0.0002)
        val name =
            NearestSettlement.search(centre) { t ->
                listOf("遠" to corner, "近" to outside).filter { t.contains(it.second) }
            }
        assertEquals("近", name)
    }

    @Test
    fun `settlements some kilometres away are found`() {
        assertEquals("東埔", search("東埔" to LatLong(24.1, 121.0), "更遠" to LatLong(24.2, 121.0)))
    }

    @Test
    fun `nothing within the limit gives null`() {
        var reads = 0
        assertNull(
            NearestSettlement.search(at) {
                reads++
                emptyList()
            },
        )
        assertTrue(reads > 0)
        assertNull(search("太遠" to LatLong(24.4, 121.0)))
    }

    private fun tileOf(point: LatLong): Tile {
        var found: Tile? = null
        NearestSettlement.search(point) { tile ->
            if (found == null) found = tile
            emptyList()
        }
        return found!!
    }
}
