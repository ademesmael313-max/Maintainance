package com.upkeep.app.core.design.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.unit.dp

/**
 * Upkeep's icon set, drawn as plain vector paths so the app carries no icon library and
 * every glyph shares the same 24dp canvas, stroke weight and corner radius.
 * Icons are tinted by [androidx.compose.material3.Icon], so the paths are black.
 */
object UpkeepIcons {

    /** Dots and bars: the timeline. */
    val Timeline: ImageVector by lazy {
        build("Upkeep.Timeline") {
            path(fill = SolidColor(Color.Black)) {
                circle(6.4f, 7f, 2.3f)
                circle(6.4f, 12f, 2.3f)
                circle(6.4f, 17f, 2.3f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(11.4f, 7f)
                lineTo(19.6f, 7f)
                moveTo(11.4f, 12f)
                lineTo(17.2f, 12f)
                moveTo(11.4f, 17f)
                lineTo(19.6f, 17f)
            }
        }
    }

    /** A house with a doorway. */
    val Home: ImageVector by lazy {
        build("Upkeep.Home") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 3.1f)
                lineTo(21.2f, 11.2f)
                lineTo(18.6f, 11.2f)
                lineTo(18.6f, 20.7f)
                lineTo(13.7f, 20.7f)
                lineTo(13.7f, 15.1f)
                lineTo(10.3f, 15.1f)
                lineTo(10.3f, 20.7f)
                lineTo(5.4f, 20.7f)
                lineTo(5.4f, 11.2f)
                lineTo(2.8f, 11.2f)
                close()
            }
        }
    }

    /** A folder: receipts, warranties and manuals. */
    val Vault: ImageVector by lazy {
        build("Upkeep.Vault") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(3.2f, 6.6f)
                lineTo(9.2f, 6.6f)
                lineTo(11.2f, 9f)
                lineTo(20.8f, 9f)
                lineTo(20.8f, 18.4f)
                lineTo(3.2f, 18.4f)
                close()
            }
        }
    }

    val Add: ImageVector by lazy {
        build("Upkeep.Add") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(10.9f, 4.2f)
                lineTo(13.1f, 4.2f)
                lineTo(13.1f, 10.9f)
                lineTo(19.8f, 10.9f)
                lineTo(19.8f, 13.1f)
                lineTo(13.1f, 13.1f)
                lineTo(13.1f, 19.8f)
                lineTo(10.9f, 19.8f)
                lineTo(10.9f, 13.1f)
                lineTo(4.2f, 13.1f)
                lineTo(4.2f, 10.9f)
                lineTo(10.9f, 10.9f)
                close()
            }
        }
    }

    val Close: ImageVector by lazy {
        build("Upkeep.Close") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6.4f, 4.9f)
                lineTo(12f, 10.5f)
                lineTo(17.6f, 4.9f)
                lineTo(19.1f, 6.4f)
                lineTo(13.5f, 12f)
                lineTo(19.1f, 17.6f)
                lineTo(17.6f, 19.1f)
                lineTo(12f, 13.5f)
                lineTo(6.4f, 19.1f)
                lineTo(4.9f, 17.6f)
                lineTo(10.5f, 12f)
                lineTo(4.9f, 6.4f)
                close()
            }
        }
    }

    /** Viewfinder corners with a scan line. */
    val Scan: ImageVector by lazy {
        build("Upkeep.Scan") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 9f)
                lineTo(4f, 5.6f)
                lineTo(7.4f, 5.6f)
                moveTo(16.6f, 5.6f)
                lineTo(20f, 5.6f)
                lineTo(20f, 9f)
                moveTo(20f, 15f)
                lineTo(20f, 18.4f)
                lineTo(16.6f, 18.4f)
                moveTo(7.4f, 18.4f)
                lineTo(4f, 18.4f)
                lineTo(4f, 15f)
                moveTo(7f, 12f)
                lineTo(17f, 12f)
            }
        }
    }

    /** A clock: "something is due". */
    val Clock: ImageVector by lazy {
        build("Upkeep.Clock") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 3.4f)
                arcTo(8.6f, 8.6f, 0f, true, true, 12f, 20.6f)
                arcTo(8.6f, 8.6f, 0f, true, true, 12f, 3.4f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 7.4f)
                lineTo(12f, 12.3f)
                lineTo(15.9f, 14.4f)
            }
        }
    }

    /** Sliders, for settings. */
    val Sliders: ImageVector by lazy {
        build("Upkeep.Sliders") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(3.6f, 7.2f)
                lineTo(20.4f, 7.2f)
                moveTo(3.6f, 12f)
                lineTo(20.4f, 12f)
                moveTo(3.6f, 16.8f)
                lineTo(20.4f, 16.8f)
            }
            path(fill = SolidColor(Color.Black)) {
                circle(9f, 7.2f, 2.1f)
                circle(15.2f, 12f, 2.1f)
                circle(7.6f, 16.8f, 2.1f)
            }
        }
    }

    val Back: ImageVector by lazy {
        build("Upkeep.Back") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.4f, 5.2f)
                lineTo(3.6f, 12f)
                lineTo(10.4f, 18.8f)
                moveTo(3.6f, 12f)
                lineTo(20.4f, 12f)
            }
        }
    }

    /** An appliance: a chamfered box with a control line and an indicator. */
    val Item: ImageVector by lazy {
        build("Upkeep.Item") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.2f, 5.2f)
                lineTo(17.8f, 5.2f)
                lineTo(19.4f, 6.8f)
                lineTo(19.4f, 17.2f)
                lineTo(17.8f, 18.8f)
                lineTo(6.2f, 18.8f)
                lineTo(4.6f, 17.2f)
                lineTo(4.6f, 6.8f)
                close()
                moveTo(4.6f, 9.2f)
                lineTo(19.4f, 9.2f)
            }
            path(fill = SolidColor(Color.Black)) {
                circle(16.2f, 7.2f, 0.9f)
            }
        }
    }

    /** Something went wrong. */
    val Alert: ImageVector by lazy {
        build("Upkeep.Alert") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
            ) {
                moveTo(12f, 3.4f)
                arcTo(8.6f, 8.6f, 0f, true, true, 12f, 20.6f)
                arcTo(8.6f, 8.6f, 0f, true, true, 12f, 3.4f)
                moveTo(12f, 7.6f)
                lineTo(12f, 13.2f)
            }
            path(fill = SolidColor(Color.Black)) {
                circle(12f, 16.6f, 1.2f)
            }
        }
    }

    /** A tick: done. */
    val Check: ImageVector by lazy {
        build("Upkeep.Check") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.3f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(5f, 12.8f)
                lineTo(9.8f, 17.6f)
                lineTo(19f, 6.8f)
            }
        }
    }

    /** A calendar page: a date. */
    val Calendar: ImageVector by lazy {
        build("Upkeep.Calendar") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.8f, 7.2f)
                lineTo(19.2f, 7.2f)
                lineTo(19.2f, 19.4f)
                lineTo(4.8f, 19.4f)
                close()
                moveTo(4.8f, 11.2f)
                lineTo(19.2f, 11.2f)
                moveTo(8.6f, 4.2f)
                lineTo(8.6f, 7.2f)
                moveTo(15.4f, 4.2f)
                lineTo(15.4f, 7.2f)
            }
            path(fill = SolidColor(Color.Black)) {
                circle(9f, 14.9f, 1.1f)
            }
        }
    }

    /** A pencil: edit. */
    val Edit: ImageVector by lazy {
        build("Upkeep.Edit") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(15.2f, 3.4f)
                lineTo(20.6f, 8.8f)
                lineTo(18.7f, 10.7f)
                lineTo(13.3f, 5.3f)
                close()
                moveTo(12.1f, 6.5f)
                lineTo(17.5f, 11.9f)
                lineTo(8.6f, 20.8f)
                lineTo(3.2f, 21f)
                lineTo(3.4f, 15.4f)
                close()
            }
        }
    }

    /** A bin: delete. */
    val Delete: ImageVector by lazy {
        build("Upkeep.Delete") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4.6f, 7.2f)
                lineTo(19.4f, 7.2f)
                moveTo(9.4f, 7.2f)
                lineTo(9.4f, 4.4f)
                lineTo(14.6f, 4.4f)
                lineTo(14.6f, 7.2f)
                moveTo(6.6f, 7.2f)
                lineTo(7.6f, 20.2f)
                lineTo(16.4f, 20.2f)
                lineTo(17.4f, 7.2f)
                moveTo(10.6f, 10.4f)
                lineTo(10.9f, 17f)
                moveTo(13.4f, 10.4f)
                lineTo(13.1f, 17f)
            }
        }
    }

    /** Chevron up: move earlier in a list. */
    val ArrowUp: ImageVector by lazy {
        build("Upkeep.ArrowUp") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.2f, 14.8f)
                lineTo(12f, 8.8f)
                lineTo(17.8f, 14.8f)
            }
        }
    }

    /** Chevron down: move later in a list. */
    val ArrowDown: ImageVector by lazy {
        build("Upkeep.ArrowDown") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6.2f, 9.2f)
                lineTo(12f, 15.2f)
                lineTo(17.8f, 9.2f)
            }
        }
    }

    /** A shield with a tick: warranty cover. */
    val Shield: ImageVector by lazy {
        build("Upkeep.Shield") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(12f, 3.4f)
                lineTo(19.2f, 6.2f)
                lineTo(19.2f, 12.2f)
                arcTo(7.2f, 8.4f, 0f, false, true, 12f, 20.6f)
                arcTo(7.2f, 8.4f, 0f, false, true, 4.8f, 12.2f)
                lineTo(4.8f, 6.2f)
                close()
                moveTo(9f, 12f)
                lineTo(11.4f, 14.4f)
                lineTo(15.4f, 9.8f)
            }
        }
    }

    /** A magnifier: search across everything. */
    val Search: ImageVector by lazy {
        build("Upkeep.Search") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.1f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(10.6f, 4.4f)
                arcTo(6.2f, 6.2f, 0f, true, true, 10.6f, 16.8f)
                arcTo(6.2f, 6.2f, 0f, true, true, 10.6f, 4.4f)
                moveTo(15.4f, 15.4f)
                lineTo(19.8f, 19.8f)
            }
        }
    }

    /** A page with a folded corner: a document. */
    val File: ImageVector by lazy {
        build("Upkeep.File") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(6f, 3.6f)
                lineTo(14.2f, 3.6f)
                lineTo(18.6f, 8f)
                lineTo(18.6f, 20.4f)
                lineTo(6f, 20.4f)
                close()
                moveTo(14f, 3.8f)
                lineTo(14f, 8.2f)
                lineTo(18.4f, 8.2f)
            }
        }
    }

    /** A photograph: a frame with a horizon and a sun. */
    val Photo: ImageVector by lazy {
        build("Upkeep.Photo") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(4f, 5.4f)
                lineTo(20f, 5.4f)
                lineTo(20f, 18.6f)
                lineTo(4f, 18.6f)
                close()
                moveTo(4.4f, 15.6f)
                lineTo(9.6f, 10.8f)
                lineTo(13.6f, 14.4f)
                lineTo(16.4f, 12f)
                lineTo(19.6f, 15f)
            }
        }
    }

    /** A chevron pointing left, for the previous page. */
    val ChevronLeft: ImageVector by lazy {
        build("Upkeep.ChevronLeft") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(14.6f, 5.4f)
                lineTo(8.6f, 12f)
                lineTo(14.6f, 18.6f)
            }
        }
    }

    /** A chevron pointing right, for the next page. */
    val ChevronRight: ImageVector by lazy {
        build("Upkeep.ChevronRight") {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ) {
                moveTo(9.4f, 5.4f)
                lineTo(15.4f, 12f)
                lineTo(9.4f, 18.6f)
            }
        }
    }
}

private inline fun build(
    name: String,
    crossinline block: ImageVector.Builder.() -> Unit,
): ImageVector = ImageVector.Builder(
    name = name,
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
).apply(block).build()

/** Adds a full circle to a path using two half arcs. */
private fun PathBuilder.circle(centerX: Float, centerY: Float, radius: Float) {
    moveTo(centerX - radius, centerY)
    arcTo(radius, radius, 0f, true, true, centerX + radius, centerY)
    arcTo(radius, radius, 0f, true, true, centerX - radius, centerY)
    close()
}
