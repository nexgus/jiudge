package io.github.nexgus.jiudge.core.map

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class MarkingThemeTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `only lines under a highway rule are kept`() {
        val lines =
            marked(
                """
                <hillshading/>
                <rule e="way" k="natural" v="water"><area fill="#0000FF"/><line stroke="#0000FF" stroke-width="1"/></rule>
                <rule e="way" k="area:highway" v="pedestrian"><line stroke="#111111" stroke-width="1"/></rule>
                <rule e="way" k="piste:type|highway" v="~"><line stroke="#222222" stroke-width="1"/></rule>
                <rule e="any" k="*" v="*"><rule e="way" k="railway|highway" v="path">
                  <line stroke="#333333" stroke-width="1"/>
                  <symbol src="file:res/x.svg"/><caption k="name"/><pathText k="name"/><lineSymbol src="file:res/y.svg"/>
                  <rule e="any" k="*" v="*" zoom-min="15"><line stroke="#444444" stroke-width="1"/></rule>
                </rule></rule>
                """,
            )

        assertEquals(listOf("#FFFFFF", "#FFFFFF", "#333333", "#444444"), lines.map { it.getAttribute("stroke") })
        assertEquals(setOf("rendertheme", "rule", "line"), lines.first().ownerDocument.tags())
    }

    @Test
    fun `translucent and patterned lines are removed`() {
        val lines =
            marked(
                """
                <rule e="way" k="highway" v="path">
                  <line stroke="#80112233" stroke-width="1"/>
                  <line src="file:res/pattern.png" stroke-width="1"/>
                  <line stroke="#ff112233" stroke-width="1"/>
                  <line stroke="#445566" stroke-width="1"/>
                </rule>
                """,
            )

        assertEquals(listOf("#ff112233", "#445566"), lines.drop(2).map { it.getAttribute("stroke") })
        assertEquals(4, lines.size)
    }

    @Test
    fun `roads become narrower and trails keep their width`() {
        val lines =
            marked(
                """
                <rule e="way" k="highway" v="primary|secondary"><line stroke="#1" stroke-width="2"/></rule>
                <rule e="way" k="highway" v="track|service"><line stroke="#2" stroke-width="2"/></rule>
                <rule e="way" k="highway" v="*"><line stroke="#3" stroke-width="2"/>
                  <rule e="way" k="highway" v="steps"><line stroke="#4" stroke-width="2"/></rule>
                  <rule e="way" k="surface" v="paved"><line stroke="#5" stroke-width="2"/></rule>
                </rule>
                """,
            )

        assertWidths(listOf(0.8, 2.0, 0.8, 2.0, 0.8), lines.drop(5))
        assertWidths(listOf(1.36, 3.4, 1.36, 3.4, 1.36), lines.take(5))
    }

    @Test
    fun `every halo is solid and comes before every marking`() {
        val lines =
            marked(
                """
                <rule e="way" k="highway" v="path"><line stroke="#1" stroke-width="1" stroke-dasharray="5,5"/></rule>
                <rule e="way" k="highway" v="steps"><line stroke="#2" stroke-width="1" stroke-dasharray="2,2"/></rule>
                """,
            )

        assertEquals(listOf("#FFFFFF", "#FFFFFF", "#1", "#2"), lines.map { it.getAttribute("stroke") })
        assertEquals(listOf("", "", "5,5", "2,2"), lines.map { it.getAttribute("stroke-dasharray") })
    }

    @Test
    fun `rule conditions and the style menu stay and the background is removed`() {
        val lines =
            marked(
                """
                <stylemenu id="m" defaultvalue="hiking" defaultlang="en"><layer id="hiking"><cat id="hike"/></layer></stylemenu>
                <rule cat="hike" e="way" k="highway" v="path" zoom-min="13" closed="no"><line stroke="#1" stroke-width="1"/></rule>
                """,
            )
        val document = lines.first().ownerDocument

        assertEquals(1, document.getElementsByTagName("stylemenu").length)
        assertEquals(1, document.getElementsByTagName("cat").length)
        assertFalse(document.documentElement.hasAttribute("map-background"))
        assertFalse(document.documentElement.hasAttribute("map-background-outside"))
        assertEquals("4", document.documentElement.getAttribute("version"))
        for (line in lines) {
            val rule = line.parentNode as Element
            assertEquals(
                listOf("hike", "way", "highway", "path", "13", "no"),
                listOf("cat", "e", "k", "v", "zoom-min", "closed").map(rule::getAttribute),
            )
        }
    }

    @Test
    fun `missing or malformed theme is unreadable`() {
        val malformed = folder.newFile().apply { writeText("<rendertheme><rule>") }
        val other = folder.newFile().apply { writeText("<html/>") }

        for (file in listOf(File(folder.root, "none.xml"), malformed, other)) {
            val error = MarkingTheme.from(file).exceptionOrNull()
            assertEquals(ErrorCode.MAP_UNREADABLE, (error as JiudgeException).code)
        }
    }

    @Test
    fun `theme can be read more than once`() {
        val theme =
            MarkingTheme
                .from(
                    file("""<rule e="way" k="highway" v="path"><line stroke="#1" stroke-width="1"/></rule>"""),
                ).getOrThrow()

        val first = theme.renderThemeAsStream.readBytes()

        assertTrue(first.isNotEmpty())
        assertEquals(first.size, theme.renderThemeAsStream.readBytes().size)
    }

    private fun assertWidths(
        expected: List<Double>,
        lines: List<Element>,
    ) = expected.zip(lines).forEach { (width, line) -> assertEquals(width, line.getAttribute("stroke-width").toDouble(), 1e-6) }

    private fun marked(rules: String): List<Element> {
        val xml = MarkingTheme.from(file(rules)).getOrThrow().renderThemeAsStream
        val lines =
            DocumentBuilderFactory
                .newInstance()
                .newDocumentBuilder()
                .parse(xml)
                .getElementsByTagName("line")
        return List(lines.length) { lines.item(it) as Element }
    }

    private fun org.w3c.dom.Document.tags(): Set<String> {
        val all = getElementsByTagName("*")
        return List(all.length) { (all.item(it) as Element).tagName }.toSet()
    }

    private fun file(rules: String): File =
        folder.newFile().apply {
            writeText(
                """<rendertheme xmlns="http://mapsforge.org/renderTheme" version="4" map-background="#FFFFFF" """ +
                    """map-background-outside="#FFFFFF"><!-- c -->$rules</rendertheme>""",
            )
        }
}
