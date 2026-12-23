package io.github.nexgus.jiudge.core.map

import io.github.nexgus.jiudge.core.storage.ErrorCode
import io.github.nexgus.jiudge.core.storage.JiudgeException
import org.mapsforge.map.rendertheme.XmlRenderTheme
import org.mapsforge.map.rendertheme.XmlRenderThemeMenuCallback
import org.mapsforge.map.rendertheme.XmlThemeResourceProvider
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.SAXException
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

/**
 * 由已安裝的地圖樣式取出標示層的樣式, 即步道與道路的線及其白邊 (PIS §5.10).
 *
 * 結果不含引用圖檔的元素, 不需要地圖樣式的圖檔即可使用. 無法讀取或解析時為 MAP_UNREADABLE.
 */
object MarkingTheme {
    private const val ROAD_WIDTH = 0.4
    private const val HALO_WIDTH = 1.7
    private const val HALO_COLOR = "#FFFFFF"
    private val TRAILS = setOf("steps", "path", "footway", "track", "bridleway", "cycleway", "byway", "pedestrian")

    fun from(theme: File): Result<XmlRenderTheme> =
        try {
            Result.success(MemoryRenderTheme(theme.inputStream().use(::extract)))
        } catch (e: IOException) {
            Result.failure(JiudgeException(ErrorCode.MAP_UNREADABLE, e))
        } catch (e: SAXException) {
            Result.failure(JiudgeException(ErrorCode.MAP_UNREADABLE, e))
        }

    internal fun extract(theme: InputStream): ByteArray {
        val document = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(theme)
        val root = document.documentElement
        if (root.tagName != "rendertheme") throw SAXException("not a render theme")
        // 背景色會填滿圖磚, 使標示層不透明.
        root.removeAttribute("map-background")
        root.removeAttribute("map-background-outside")
        val rules = mutableListOf<Element>()
        for (node in root.children()) {
            when {
                node is Element && node.tagName == "rule" -> rules += node
                node is Element && node.tagName == "stylemenu" -> Unit
                else -> root.removeChild(node)
            }
        }
        // 白邊的規則全部排在前面, 使白邊畫在全部的標示之下.
        for (rule in rules) {
            val halo = rule.cloneNode(true) as Element
            if (keepMarkings(halo, isHighway = false, isRoad = false, isHalo = true)) root.insertBefore(halo, rules.first())
        }
        for (rule in rules) {
            if (!keepMarkings(rule, isHighway = false, isRoad = false, isHalo = false)) root.removeChild(rule)
        }
        val out = ByteArrayOutputStream()
        TransformerFactory.newInstance().newTransformer().transform(DOMSource(document), StreamResult(out))
        return out.toByteArray()
    }

    /** 只保留 [rule] 中的標示. 沒有剩下任何線時為 false. [isHighway] 與 [isRoad] 為上層規則的結果. */
    private fun keepMarkings(
        rule: Element,
        isHighway: Boolean,
        isRoad: Boolean,
        isHalo: Boolean,
    ): Boolean {
        val values = rule.getAttribute("v").split('|')
        // v 為 "~" 的規則比對的是沒有 highway 標籤的地物.
        val matches = "highway" in rule.getAttribute("k").split('|') && values != listOf("~")
        val highway = isHighway || matches
        val road = if (matches) values.none { it in TRAILS } else isRoad
        for (node in rule.children()) {
            val keep =
                node is Element &&
                    when (node.tagName) {
                        "rule" -> keepMarkings(node, highway, road, isHalo)
                        "line" -> highway && restyle(node, road, isHalo)
                        else -> false
                    }
            if (!keep) rule.removeChild(node)
        }
        return rule.hasChildNodes()
    }

    /** 改為標示層的線寬與顏色. 半透明, 以圖樣填色與沒有線寬的線為 false, 不列入標示. */
    private fun restyle(
        line: Element,
        isRoad: Boolean,
        isHalo: Boolean,
    ): Boolean {
        val stroke = line.getAttribute("stroke")
        val isTranslucent = stroke.length == "#AARRGGBB".length && !stroke.startsWith("#FF", ignoreCase = true)
        var width = line.getAttribute("stroke-width").toDoubleOrNull()
        if (width == null || isTranslucent || line.hasAttribute("src")) return false
        if (isRoad) width *= ROAD_WIDTH
        if (isHalo) {
            width *= HALO_WIDTH
            line.setAttribute("stroke", HALO_COLOR)
            line.removeAttribute("stroke-dasharray")
        }
        line.setAttribute("stroke-width", width.toFloat().toString())
        return true
    }

    private fun Node.children(): List<Node> = List(childNodes.length) { childNodes.item(it) }
}

private class MemoryRenderTheme(
    private val xml: ByteArray,
) : XmlRenderTheme {
    private var callback: XmlRenderThemeMenuCallback? = ThemeStyle
    private var resources: XmlThemeResourceProvider? = null

    override fun getMenuCallback(): XmlRenderThemeMenuCallback? = callback

    override fun setMenuCallback(callback: XmlRenderThemeMenuCallback?) {
        this.callback = callback
    }

    override fun getRelativePathPrefix(): String = ""

    override fun getRenderThemeAsStream(): InputStream = xml.inputStream()

    override fun getResourceProvider(): XmlThemeResourceProvider? = resources

    override fun setResourceProvider(provider: XmlThemeResourceProvider?) {
        resources = provider
    }
}
