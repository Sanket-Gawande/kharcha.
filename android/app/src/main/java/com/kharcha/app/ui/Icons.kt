package com.kharcha.app.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/** Stroke icons from the design (24×24, round caps). Tint them with Icon(tint=…). */
object KIcons {
    private fun icon(name: String, width: Float, vararg paths: String): ImageVector {
        val b = ImageVector.Builder(name = name, defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        for (d in paths) {
            b.addPath(
                pathData = PathParser().parsePathString(d).toNodes(),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
        return b.build()
    }

    val Chart = icon("chart", 2.2f, "M5 20V11M12 20V4M19 20v-6")
    val ChevronDown = icon("down", 2.4f, "M6 9l6 6 6-6")
    val Back = icon("back", 2.4f, "M15 5l-7 7 7 7")
    val Prev = icon("prev", 2.6f, "M15 6l-6 6 6 6")
    val Next = icon("next", 2.6f, "M9 6l6 6-6 6")
    val Calendar = icon("calendar", 2.2f, "M6 5h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V8a3 3 0 0 1 3-3z", "M3 10h18M8 3v4M16 3v4")
    val Pencil = icon("pencil", 2.4f, "M4 20h4L19 9l-4-4L4 16z")
    val Carry = icon("carry", 2.6f, "M3 12a9 9 0 0 1 15-6.7L21 8M21 3v5h-5")
    val Send = icon("send", 2.6f, "M12 19V5M5 12l7-7 7 7")
    val Plus = icon("plus", 2.6f, "M12 5v14M5 12h14")
    val Check = icon("check", 2.8f, "M5 12l5 5 9-10")
    val Alert = icon("alert", 2.4f, "M12 8v5M12 16.5v0.5", "M10.3 3.9L2.4 18a2 2 0 0 0 1.7 3h15.8a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z")
    val Backspace = icon("backspace", 2.2f, "M21 5H9l-6 7 6 7h12a1 1 0 0 0 1-1V6a1 1 0 0 0-1-1z", "M12 9l6 6M18 9l-6 6")
    val Fingerprint = icon(
        "fingerprint", 2f,
        "M12 11v3", "M8 12a4 4 0 0 1 8 0v2a8 8 0 0 1-1 4", "M6 10a6 6 0 0 1 12 0",
        "M4 13v-2a8 8 0 0 1 2-5.3", "M20 11v2", "M9 15a7 7 0 0 1-1 4",
    )
    val Trash = icon("trash", 2.2f, "M4 7h16M10 11v6M14 11v6", "M6 7l1 13h10l1-13", "M9 7V4h6v3")
    val Lock = icon("lock", 2.2f, "M7 11V8a5 5 0 0 1 10 0v3", "M5 11h14v10H5z")
}
