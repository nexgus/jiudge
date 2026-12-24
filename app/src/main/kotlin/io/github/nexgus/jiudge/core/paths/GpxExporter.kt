package io.github.nexgus.jiudge.core.paths

import io.github.nexgus.jiudge.core.elevation.DemElevation
import io.github.nexgus.jiudge.core.elevation.Elevation
import io.github.nexgus.jiudge.core.storage.PathKind
import java.io.OutputStream
import java.io.Writer
import java.time.Instant
import java.util.Locale

/** 以串流寫出 GPX 1.1 (PIS §4.5). 不關閉輸出的串流, 只拋出它的寫入錯誤. */
object GpxExporter {
    private const val NAMESPACE = "http://www.topografix.com/GPX/1/1"

    fun write(
        path: SavedPath,
        out: OutputStream,
        dem: DemElevation,
    ) = write(path, out, dem::elevationAt)

    internal fun write(
        path: SavedPath,
        out: OutputStream,
        elevationAt: (Double, Double) -> Elevation,
    ) {
        val writer = out.bufferedWriter()
        val name = "<name>${escape(path.name)}</name>"
        writer.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        writer.append("<gpx version=\"1.1\" creator=\"Jiudge\" xmlns=\"$NAMESPACE\">\n")
        writer.append("<metadata>$name<time>${Instant.ofEpochMilli(path.createdAt)}</time></metadata>\n")
        if (path.kind == PathKind.PLAN) {
            for (section in path.sections) {
                writer.append("<rte>$name\n")
                for (p in section.points) writer.appendPoint("rtept", p, elevationAt)
                writer.append("</rte>\n")
            }
        } else {
            writer.append("<trk>$name\n")
            for (section in path.sections) {
                writer.append("<trkseg>\n")
                for (p in section.points) writer.appendPoint("trkpt", p, elevationAt)
                writer.append("</trkseg>\n")
            }
            writer.append("</trk>\n")
        }
        writer.append("</gpx>\n")
        writer.flush()
    }

    private fun Writer.appendPoint(
        element: String,
        point: TrackPoint,
        elevationAt: (Double, Double) -> Elevation,
    ) {
        append(String.format(Locale.ROOT, "<%s lat=\"%.7f\" lon=\"%.7f\">", element, point.lat, point.lon))
        val elevation = elevationAt(point.lat, point.lon)
        if (elevation is Elevation.Value) append(String.format(Locale.ROOT, "<ele>%.1f</ele>", elevation.meters))
        if (point.timeMs != null) append("<time>${Instant.ofEpochMilli(point.timeMs)}</time>")
        append("</$element>\n")
    }

    /** XML 不接受的控制字元即使寫成實體仍不合格式, 因此略去. */
    private fun escape(text: String): String =
        buildString {
            for (c in text) {
                when {
                    c == '&' -> append("&amp;")
                    c == '<' -> append("&lt;")
                    c == '>' -> append("&gt;")
                    c == '"' -> append("&quot;")
                    c >= ' ' && c != '\uFFFE' && c != '\uFFFF' || c == '\t' || c == '\n' || c == '\r' -> append(c)
                }
            }
        }
}
