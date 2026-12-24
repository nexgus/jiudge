package io.github.nexgus.jiudge.core.map

import org.junit.Assert.assertArrayEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.mapsforge.map.layer.hills.DemFileFS
import org.mapsforge.map.layer.hills.HgtFileInfo
import org.mapsforge.map.layer.hills.ShadingAlgorithm
import org.mapsforge.map.layer.hills.SimpleShadingAlgorithm
import java.io.File
import java.nio.ByteBuffer
import kotlin.random.Random

class ParallelShadingTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class Info(
        file: File,
        size: Long,
    ) : HgtFileInfo(DemFileFS(file), 23.0, 120.0, 24.0, 121.0, size)

    private fun hgt(
        side: Int,
        length: Int = side * side * 2,
        height: (Int) -> Int,
    ): HgtFileInfo {
        val bytes = ByteBuffer.allocate(side * side * 2)
        repeat(side * side) { bytes.putShort(height(it).toShort()) }
        val file = folder.newFile().apply { writeBytes(bytes.array().copyOf(length)) }
        return Info(file, side * side * 2L)
    }

    private fun ShadingAlgorithm.shadesOf(info: HgtFileInfo): ByteArray = transformToByteBuffer(info, 1, 14, 1.0, 1.0).bytes

    private fun assertSame(info: HgtFileInfo) = assertArrayEquals(SimpleShadingAlgorithm().shadesOf(info), ParallelShading().shadesOf(info))

    @Test
    fun `matches mapsforge on gentle and steep terrain`() {
        val random = Random(1)
        assertSame(hgt(101) { 1000 + random.nextInt(60) })
        assertSame(hgt(101) { random.nextInt(-500, 9000) })
    }

    @Test
    fun `matches mapsforge where heights are missing`() {
        val random = Random(2)
        assertSame(hgt(101) { if (random.nextInt(3) == 0) VOID else random.nextInt(200) })
        // 整段皆為缺值時, 補上的值須由更上方的段落傳下來.
        assertSame(hgt(101) { if (it / 101 in 20..70 || it < 40) VOID else random.nextInt(200) })
        assertSame(hgt(101) { VOID })
    }

    @Test
    fun `matches mapsforge when there are fewer rows than parts`() {
        val random = Random(3)
        assertSame(hgt(6) { random.nextInt(200) })
    }

    @Test
    fun `falls back to mapsforge when the file is cut short`() {
        val random = Random(4)
        val cut = hgt(101, length = 101 * 60 * 2 + 7) { random.nextInt(200) }
        val expected = SimpleShadingAlgorithm().transformToByteBuffer(cut, 1, 14, 1.0, 1.0)?.bytes
        assertArrayEquals(expected, ParallelShading().transformToByteBuffer(cut, 1, 14, 1.0, 1.0)?.bytes)
    }

    private companion object {
        const val VOID = -32768
    }
}
