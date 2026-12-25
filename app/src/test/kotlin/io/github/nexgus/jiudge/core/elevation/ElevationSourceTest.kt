package io.github.nexgus.jiudge.core.elevation

import org.junit.Assert.assertEquals
import org.junit.Test
import org.mapsforge.core.model.LatLong

class ElevationSourceTest {
    private val datun = LatLong(25.1766, 121.5222)
    private val beigan = LatLong(26.2247, 119.9977)
    private val wuqiu = LatLong(24.9914, 119.4517)
    private val pengjia = LatLong(25.6284, 122.0713)
    private val keelungIslet = LatLong(25.1915, 121.7843)
    private val kinmen = LatLong(24.4602, 118.4130)

    @Test
    fun `main island, Keelung islet and Kinmen use the MOI data`() {
        for (p in listOf(datun, keelungIslet, kinmen)) assertEquals(setOf(ElevationSource.MOI), ElevationSource.of(listOf(p)))
    }

    @Test
    fun `Matsu, Wuqiu and the northern islets use AW3D30`() {
        for (p in listOf(beigan, wuqiu, pengjia)) assertEquals(setOf(ElevationSource.AW3D30), ElevationSource.of(listOf(p)))
    }

    @Test
    fun `a path across both areas lists both in declaration order`() {
        assertEquals(listOf(ElevationSource.MOI, ElevationSource.AW3D30), ElevationSource.of(listOf(beigan, datun)).toList())
    }

    @Test
    fun `no points give no source`() {
        assertEquals(emptySet<ElevationSource>(), ElevationSource.of(emptyList()))
    }
}
