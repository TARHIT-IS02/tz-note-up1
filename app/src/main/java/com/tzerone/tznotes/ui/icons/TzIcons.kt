package com.tzerone.tznotes.ui.icons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import android.util.LruCache
import com.tzerone.tznotes.R
import com.tzerone.tznotes.data.model.FooterPresetIcon
import com.tzerone.tznotes.data.model.FooterTabItem

object TzIcons {

    private val VIEWBOX_REGEX = Regex("""viewBox\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val SPLIT_NUMS_REGEX = Regex("""[\s,]+""")
    private val ROOT_STROKE_REGEX = Regex("""<svg[^>]*\bstroke\s*=\s*["'](?!none)[^"']+["']""", RegexOption.IGNORE_CASE)
    private val ROOT_FILL_NONE_REGEX = Regex("""<svg[^>]*\bfill\s*=\s*["']none["']""", RegexOption.IGNORE_CASE)
    private val ROOT_STROKE_WIDTH_REGEX = Regex("""<svg[^>]*\bstroke-width\s*=\s*["']([0-9.]+)["']""", RegexOption.IGNORE_CASE)
    private val PATH_TAG_REGEX = Regex("""<path\b([^>]*)/?>""", RegexOption.IGNORE_CASE)
    private val CIRCLE_TAG_REGEX = Regex("""<circle\b([^>]*)/?>""", RegexOption.IGNORE_CASE)
    private val RECT_TAG_REGEX = Regex("""<rect\b([^>]*)/?>""", RegexOption.IGNORE_CASE)
    private val LINE_TAG_REGEX = Regex("""<line\b([^>]*)/?>""", RegexOption.IGNORE_CASE)
    private val POLY_TAG_REGEX = Regex("""<(polyline|polygon)\b([^>]*)/?>""", RegexOption.IGNORE_CASE)
    private val ATTR_REGEXES = mapOf(
        "fill" to Regex("""\bfill\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "stroke" to Regex("""\bstroke\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "stroke-width" to Regex("""\bstroke-width\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "d" to Regex("""\bd\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "cx" to Regex("""\bcx\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "cy" to Regex("""\bcy\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "r" to Regex("""\br\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "x" to Regex("""\bx\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "y" to Regex("""\by\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "width" to Regex("""\bwidth\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "height" to Regex("""\bheight\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "rx" to Regex("""\brx\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "ry" to Regex("""\bry\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "x1" to Regex("""\bx1\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "y1" to Regex("""\by1\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "x2" to Regex("""\bx2\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "y2" to Regex("""\by2\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "points" to Regex("""\bpoints\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
    )
    private val svgCache = LruCache<String, ParsedSvgData>(32)

    @Composable
    fun BrandMark(
        modifier: Modifier = Modifier,
        tint: Color = Color(0xFFECECEF)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_brand_mark),
            contentDescription = null,
            colorFilter = ColorFilter.tint(tint),
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    }

    @Composable
    fun AppIcon(
        modifier: Modifier = Modifier,
        contentDescription: String? = null
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_app_icon),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    }

    @Composable
    fun Pin(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M16.729 4.271c-.389-.391-1.021-.393-1.414-.004-.104.104-.176.227-.225.355-.832 1.736-1.748 2.715-2.904 3.293-1.297.64-2.786 1.085-5.186 1.085-.13 0-.26.025-.382.076-.245.102-.439.297-.541.541-.101.244-.101.52 0 .764.051.123.124.234.217.326l3.243 3.243-4.537 6.05 6.05-4.537 3.242 3.242c.092.094.203.166.326.217.122.051.252.078.382.078s.26-.027.382-.078c.245-.102.44-.295.541-.541.051-.121.077-.252.077-.381 0-2.4.444-3.889 1.083-5.166.577-1.156 1.556-2.072 3.293-2.904.129-.049.251-.121.354-.225.389-.393.387-1.025-.004-1.414l-3.997-4.02z"
            ).toPath()
        }
        ScaledPathIcon(path, 24f, 24f, tint, modifier)
    }

    @Composable
    fun Home(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M600,0L56.645,422.323V1200h373.829V730.541h339.054V1200h373.828V422.323L600,0z"
            ).toPath()
        }
        ScaledPathIcon(path, 1200f, 1200f, tint, modifier)
    }

    @Composable
    fun Sort(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M152.93 286.97c0 17.1-13.87 30.97-30.97 30.97-17.11 0-30.98-13.87-30.98-30.97v-177.4l-37.45 40.31c-11.63 12.5-31.19 13.2-43.68 1.57-12.49-11.62-13.19-31.18-1.57-43.68L99.33 9.79l2.06-1.94c12.69-11.35 32.2-10.26 43.55 2.43l91.05 101.47c11.35 12.69 10.26 32.2-2.43 43.55-12.68 11.36-32.19 10.27-43.55-2.42l-37.08-41.33v175.42zm236.24 71.77c11.35-12.69 30.86-13.78 43.55-2.43 12.69 11.36 13.78 30.87 2.42 43.56L344.1 501.34c-11.36 12.69-30.87 13.78-43.55 2.42l-2.02-1.97-91.09-97.95c-11.63-12.49-10.93-32.05 1.57-43.67 12.49-11.63 32.05-10.93 43.67 1.57l37.46 40.31V231.53c0-17.11 13.87-30.97 30.97-30.97s30.97 13.86 30.97 30.97v168.54l37.09-41.33z"
            ).toPath()
        }
        ScaledPathIcon(path, 512f, 512f, tint, modifier)
    }

    @Composable
    fun Code(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M16 18L22 12L16 6M8 6L2 12L8 18").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2.2f, tint, modifier)
    }

    @Composable
    fun Search(modifier: Modifier = Modifier, tint: Color = Color.White) {
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            val stroke = Stroke(width = 2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(
                color = tint,
                radius = 7f * sx,
                center = Offset(11f * sx, 11f * sy),
                style = stroke
            )
            drawLine(
                color = tint,
                start = Offset(20f * sx, 20f * sy),
                end = Offset(16.65f * sx, 16.65f * sy),
                strokeWidth = 2f * sx,
                cap = StrokeCap.Round
            )
        }
    }

    @Composable
    fun Close(modifier: Modifier = Modifier, tint: Color = Color.White) {
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            drawLine(tint, Offset(6f * sx, 6f * sy), Offset(18f * sx, 18f * sy), 2f * sx, StrokeCap.Round)
            drawLine(tint, Offset(18f * sx, 6f * sy), Offset(6f * sx, 18f * sy), 2f * sx, StrokeCap.Round)
        }
    }

    @Composable
    fun Back(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M15 5L8 12L15 19").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2.2f, tint, modifier)
    }

    @Composable
    fun Plus(modifier: Modifier = Modifier, tint: Color = Color.White) {
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            drawLine(tint, Offset(12f * sx, 5f * sy), Offset(12f * sx, 19f * sy), 2.4f * sx, StrokeCap.Round)
            drawLine(tint, Offset(5f * sx, 12f * sy), Offset(19f * sx, 12f * sy), 2.4f * sx, StrokeCap.Round)
        }
    }

    @Composable
    fun SettingsGear(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33 1.65 1.65 0 0 0-1 1.51V21a2 2 0 0 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82 1.65 1.65 0 0 0-1.51-1H3a2 2 0 0 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 0 1 4 0v.09a1.65 1.65 0 0 0 1 1.51 1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9a1.65 1.65 0 0 0 1.51 1H21a2 2 0 0 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1z"
            ).toPath()
        }
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            val stroke = Stroke(width = 2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            scale(sx, sy, pivot = Offset.Zero) {
                drawPath(path, tint, style = Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawCircle(tint, radius = 3f * sx, center = Offset(12f * sx, 12f * sy), style = stroke)
        }
    }

    @Composable
    fun Undo(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M9 14L4 9l5-5M4 9h10.5a5.5 5.5 0 0 1 0 11H11").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2f, tint, modifier)
    }

    @Composable
    fun Redo(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M15 14l5-5-5-5M20 9H9.5a5.5 5.5 0 0 0 0 11H13").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2f, tint, modifier)
    }

    @Composable
    fun Sparkles(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val big = remember {
            PathParser().parsePathString("M12 3l1.9 4.6L18.5 9.5l-4.6 1.9L12 16l-1.9-4.6L5.5 9.5l4.6-1.9L12 3z").toPath()
        }
        val small = remember {
            PathParser().parsePathString("M5.25 13.3l.76 1.78L7.8 15.85l-1.79.76L5.25 18.4l-.76-1.79-1.79-.76 1.79-.77.76-1.78z").toPath()
        }
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            scale(sx, sy, pivot = Offset.Zero) {
                drawPath(big, tint, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(small, tint, style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }

    @Composable
    fun MoreVert(modifier: Modifier = Modifier, tint: Color = Color.White) {
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            drawCircle(tint, 2f * sx, Offset(12f * sx, 5f * sy))
            drawCircle(tint, 2f * sx, Offset(12f * sx, 12f * sy))
            drawCircle(tint, 2f * sx, Offset(12f * sx, 19f * sy))
        }
    }

    @Composable
    fun LabelTag(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M20 13L13 20L4 11V4H11L20 13Z").toPath()
        }
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            scale(sx, sy, pivot = Offset.Zero) {
                drawPath(path, tint, style = Stroke(2f, join = StrokeJoin.Round))
            }
            drawCircle(tint, 1.4f * sx, Offset(8f * sx, 8f * sy))
        }
    }

    @Composable
    fun HistoryClock(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M3 12a9 9 0 1 0 3-6.7L3 8M3 3v5h5M12 7v5l3 2").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2f, tint, modifier)
    }

    @Composable
    fun DownloadTray(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M12 3V15M7 10L12 15L17 10M4 19H20").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2f, tint, modifier)
    }

    @Composable
    fun Share(modifier: Modifier = Modifier, tint: Color = Color.White) {
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            val stroke = Stroke(2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawCircle(tint, 2.8f * sx, Offset(18f * sx, 5f * sy), style = stroke)
            drawCircle(tint, 2.8f * sx, Offset(6f * sx, 12f * sy), style = stroke)
            drawCircle(tint, 2.8f * sx, Offset(18f * sx, 19f * sy), style = stroke)
            drawLine(tint, Offset(8.59f * sx, 13.51f * sy), Offset(15.42f * sx, 17.49f * sy), 2f * sx, StrokeCap.Round)
            drawLine(tint, Offset(15.41f * sx, 6.51f * sy), Offset(8.59f * sx, 10.49f * sy), 2f * sx, StrokeCap.Round)
        }
    }

    @Composable
    fun ArchiveBox(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val bodyPath = remember {
            PathParser().parsePathString(
                "M5 8.5V18C5 19.1046 5.89543 20 7 20H17C18.1046 20 19 19.1046 19 18V8.5"
            ).toPath()
        }
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            val stroke = Stroke(2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawRoundRect(
                color = tint,
                topLeft = Offset(3f * sx, 4f * sy),
                size = Size(18f * sx, 4.5f * sy),
                cornerRadius = CornerRadius(1.2f * sx, 1.2f * sy),
                style = stroke
            )
            scale(sx, sy, pivot = Offset.Zero) {
                drawPath(bodyPath, tint, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawLine(tint, Offset(10f * sx, 13f * sy), Offset(14f * sx, 13f * sy), 2f * sx, StrokeCap.Round)
        }
    }

    @Composable
    fun TrashBin(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M4 7H20M9 7V4.5C9 3.67157 9.67157 3 10.5 3H13.5C14.3284 3 15 3.67157 15 4.5V7M6 7L6.8 19.2C6.86 20.19 7.68 21 8.68 21H15.32C16.32 21 17.14 20.19 17.2 19.2L18 7"
            ).toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2f, tint, modifier)
    }

    @Composable
    fun ClearNote(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M7 20H20M4.5 14.5L13.8 5.2C14.6 4.4 15.9 4.4 16.7 5.2L19.8 8.3C20.6 9.1 20.6 10.4 19.8 11.2L11 20H6.5L4.5 18C3.7 17.2 3.7 15.3 4.5 14.5ZM9.5 9.5L15.5 15.5"
            ).toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 1.9f, tint, modifier)
    }

    @Composable
    fun RestoreArrow(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M4 4V9H9M4.5 15A8 8 0 1 0 6 7.3L4 9").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2f, tint, modifier)
    }

    @Composable
    fun EditPencil(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M16.737 3.727a1.3 1.3 0 0 1 1.839 0l1.697 1.697a1.3 1.3 0 0 1 0 1.838L8.818 18.718a.5.5 0 0 1-.256.136l-3.535.707a.5.5 0 0 1-.589-.588l.708-3.535a.5.5 0 0 1 .136-.256l8.84-8.839 3.535 3.536.707-.707-3.536-3.536 1.91-1.91Z"
            ).toPath()
        }
        ScaledPathIcon(path, 24f, 24f, tint, modifier)
    }

    @Composable
    fun PasteClipboard(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val bodyPath = remember {
            PathParser().parsePathString(
                "M16 4H18C19.1 4 20 4.9 20 6V20C20 21.1 19.1 22 18 22H6C4.9 22 4 21.1 4 20V6C4 4.9 4.9 4 6 4H8"
            ).toPath()
        }
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            val stroke = Stroke(2f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            scale(sx, sy, pivot = Offset.Zero) {
                drawPath(bodyPath, tint, style = Stroke(2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawRoundRect(
                color = tint,
                topLeft = Offset(8f * sx, 2f * sy),
                size = Size(8f * sx, 4f * sy),
                cornerRadius = CornerRadius(1f * sx, 1f * sy),
                style = stroke
            )
        }
    }

    @Composable
    fun CopySquares(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M3 16V4C3 2.89543 3.89543 2 5 2H15M9 22H18C19.1046 22 20 21.1046 20 20V8C20 6.89543 19.1046 6 18 6H9C7.89543 6 7 6.89543 7 8V20C7 21.1046 7.89543 22 9 22Z"
            ).toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2f, tint, modifier)
    }

    @Composable
    fun ChevronRight(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M9 6L15 12L9 18").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2f, tint, modifier)
    }

    @Composable
    fun ChevronDown(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M6 9L12 15L18 9").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2.2f, tint, modifier)
    }

    @Composable
    fun Checkmark(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M5 13L9 17L19 7").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2.8f, tint, modifier)
    }

    @Composable
    fun DocumentFile(modifier: Modifier = Modifier, tint: Color = Color.White, withLines: Boolean = false) {
        val path = remember(withLines) {
            PathParser().parsePathString(
                if (withLines) {
                    "M7 3H14L19 8V19C19 20.1046 18.1046 21 17 21H7C5.89543 21 5 20.1046 5 19V5C5 3.89543 5.89543 3 7 3ZM14 3V8H19M8.5 12H15.5M8.5 15.5H13"
                } else {
                    "M7 3H14L19 8V19C19 20.1046 18.1046 21 17 21H7C5.89543 21 5 20.1046 5 19V5C5 3.89543 5.89543 3 7 3ZM14 3V8H19"
                }
            ).toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 1.7f, tint, modifier)
    }

    @Composable
    fun Smartphone(modifier: Modifier = Modifier, tint: Color = Color.White) {
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            drawRoundRect(
                color = tint,
                topLeft = Offset(5f * sx, 2f * sy),
                size = Size(14f * sx, 20f * sy),
                cornerRadius = CornerRadius(2f * sx, 2f * sy),
                style = Stroke(1.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(tint, 1f * sx, Offset(12f * sx, 18f * sy))
        }
    }

    @Composable
    fun UserPerson(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val bodyPath = remember {
            PathParser().parsePathString(
                "M20 21V19C20 16.79 18.21 15 16 15H8C5.79 15 4 16.79 4 19V21"
            ).toPath()
        }
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            val stroke = Stroke(1.8f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            scale(sx, sy, pivot = Offset.Zero) {
                drawPath(bodyPath, tint, style = Stroke(1.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawCircle(tint, 4f * sx, Offset(12f * sx, 7f * sy), style = stroke)
        }
    }

    @Composable
    fun ReplaceDoc(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M16 3H8C5.79086 3 4 4.79086 4 7V17C4 19.2091 5.79086 21 8 21H16C18.2091 21 20 19.2091 20 17V7C20 4.79086 18.2091 3 16 3ZM9 12H15M9 16H13"
            ).toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 1.6f, tint, modifier)
    }

    @Composable
    fun Facebook(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M24 12.073c0-6.627-5.373-12-12-12s-12 5.373-12 12c0 5.99 4.388 10.954 10.125 11.854v-8.385H7.078v-3.47h3.047V9.43c0-3.007 1.792-4.669 4.533-4.669 1.312 0 2.686.235 2.686.235v2.953H15.83c-1.491 0-1.956.925-1.956 1.874v2.25h3.328l-.532 3.47h-2.796v8.385C19.612 23.027 24 18.062 24 12.073z"
            ).toPath()
        }
        ScaledPathIcon(path, 24f, 24f, tint, modifier)
    }

    @Composable
    fun Instagram(modifier: Modifier = Modifier, useBrandGradient: Boolean = false, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M12 2.163c3.204 0 3.584.012 4.85.07 3.252.148 4.771 1.691 4.919 4.919.058 1.265.069 1.645.069 4.849 0 3.205-.012 3.584-.069 4.849-.149 3.225-1.664 4.771-4.919 4.919-1.266.058-1.644.07-4.85.07-3.204 0-3.584-.012-4.849-.07-3.26-.149-4.771-1.699-4.919-4.92-.058-1.265-.07-1.644-.07-4.849 0-3.204.013-3.583.07-4.849.149-3.227 1.664-4.771 4.919-4.919 1.266-.057 1.645-.069 4.849-.069zm0-2.163c-3.259 0-3.667.014-4.947.072-4.358.2-6.78 2.618-6.98 6.98-.059 1.281-.073 1.689-.073 4.948 0 3.259.014 3.668.072 4.948.2 4.358 2.618 6.78 6.98 6.98 1.281.058 1.689.072 4.948.072 3.259 0 3.668-.014 4.948-.072 4.354-.2 6.782-2.618 6.979-6.98.059-1.28.073-1.689.073-4.948 0-3.259-.014-3.667-.072-4.947-.196-4.354-2.617-6.78-6.979-6.98-1.281-.059-1.69-.073-4.949-.073zm0 5.838c-3.403 0-6.162 2.759-6.162 6.162s2.759 6.163 6.162 6.163 6.162-2.759 6.162-6.163c0-3.403-2.759-6.162-6.162-6.162zm0 10.162c-2.209 0-4-1.79-4-4 0-2.209 1.791-4 4-4s4 1.791 4 4c0 2.21-1.791 4-4 4zm6.406-11.845c-.796 0-1.441.645-1.441 1.44s.645 1.44 1.441 1.44c.795 0 1.439-.645 1.439-1.44s-.644-1.44-1.439-1.44z"
            ).toPath()
        }
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            scale(sx, sy, pivot = Offset.Zero) {
                if (useBrandGradient) {
                    drawPath(
                        path,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color(0xFFF58529),
                                Color(0xFFDD2A7B),
                                Color(0xFF8134AF),
                                Color(0xFF515BD4)
                            ),
                            start = Offset(0f, 24f),
                            end = Offset(24f, 0f)
                        )
                    )
                } else {
                    drawPath(path, tint)
                }
            }
        }
    }

    @Composable
    fun YouTube(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M23.498 6.186a3.016 3.016 0 0 0-2.122-2.136C19.505 3.545 12 3.545 12 3.545s-7.505 0-9.377.505A3.017 3.017 0 0 0 .502 6.186C0 8.07 0 12 0 12s0 3.93.502 5.814a3.016 3.016 0 0 0 2.122 2.136c1.871.505 9.376.505 9.376.505s7.505 0 9.377-.505a3.015 3.015 0 0 0 2.122-2.136C24 15.93 24 12 24 12s0-3.93-.502-5.814zM9.545 15.568V8.432L15.818 12l-6.273 3.568z"
            ).toPath()
        }
        ScaledPathIcon(path, 24f, 24f, tint, modifier)
    }

    @Composable
    fun Telegram(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M11.944 0A12 12 0 0 0 0 12a12 12 0 0 0 12 12 12 12 0 0 0 12-12A12 12 0 0 0 12 0a12 12 0 0 0-.056 0zm5.262 7.172c.189.04.288.197.234.398l-2.023 9.531c-.057.26-.264.384-.525.268l-3.23-1.423-1.558 1.501c-.173.167-.323.235-.55.235l.23-3.27 5.952-5.378c.26-.233-.057-.362-.404-.132l-7.362 4.636-3.172-.991c-.26-.08-.268-.264 0-.374l12.414-4.783c.175-.067.356-.035.498.022z"
            ).toPath()
        }
        ScaledPathIcon(path, 24f, 24f, tint, modifier)
    }

    @Composable
    fun EmptyNotesIllustration(modifier: Modifier = Modifier, tint: Color = Color(0xFF3A3B44)) {
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 120f
            val sy = size.height / 120f
            val stroke = Stroke(width = 4f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawRoundRect(
                color = tint,
                topLeft = Offset(20f * sx, 16f * sy),
                size = Size(80f * sx, 98f * sy),
                cornerRadius = CornerRadius(10f * sx, 10f * sy),
                style = stroke
            )
            drawLine(tint, Offset(36f * sx, 40f * sy), Offset(84f * sx, 40f * sy), 4f * sx, StrokeCap.Round)
            drawLine(tint, Offset(36f * sx, 58f * sy), Offset(84f * sx, 58f * sy), 4f * sx, StrokeCap.Round)
            drawLine(tint, Offset(36f * sx, 76f * sy), Offset(66f * sx, 76f * sy), 4f * sx, StrokeCap.Round)
        }
    }

    @Composable
    fun ImageGallery(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val mountainPath = remember {
            PathParser().parsePathString("M21 15L16 10L5 21").toPath()
        }
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            val stroke = Stroke(1.9f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawRoundRect(
                color = tint,
                topLeft = Offset(3f * sx, 3f * sy),
                size = Size(18f * sx, 18f * sy),
                cornerRadius = CornerRadius(2.5f * sx, 2.5f * sy),
                style = stroke
            )
            drawCircle(tint, 1.8f * sx, Offset(8.5f * sx, 8.5f * sy))
            scale(sx, sy, pivot = Offset.Zero) {
                drawPath(mountainPath, tint, style = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }

    @Composable
    fun StarOutline(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M12 2.5l2.93 5.94 6.56.95-4.74 4.62 1.12 6.53L12 17.46l-5.87 3.08 1.12-6.53-4.74-4.62 6.56-.95L12 2.5z"
            ).toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 1.9f, tint, modifier)
    }

    @Composable
    fun BookmarkRibbon(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M6 4C6 3.44772 6.44772 3 7 3H17C17.5523 3 18 3.44772 18 4V21L12 17L6 21V4Z"
            ).toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 1.9f, tint, modifier)
    }

    @Composable
    fun FolderOutline(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M3 7C3 5.89543 3.89543 5 5 5H9.5L11.5 7H19C20.1046 7 21 7.89543 21 9V18C21 19.1046 20.1046 20 19 20H5C3.89543 20 3 19.1046 3 18V7Z"
            ).toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 1.9f, tint, modifier)
    }

    @Composable
    fun Checklist(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M3.5 7.5L5.5 9.5L8.5 5.5M3.5 16.5L5.5 18.5L8.5 14.5M11.5 7.5H20.5M11.5 16.5H20.5"
            ).toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2f, tint, modifier)
    }

    @Composable
    fun Lightbulb(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString(
                "M9 18h6M10 21h4M15.09 14c.18-.98.65-1.74 1.41-2.5A6.5 6.5 0 1 0 7.5 11.5c.76.76 1.23 1.52 1.41 2.5"
            ).toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 1.9f, tint, modifier)
    }

    @Composable
    fun BookJournal(modifier: Modifier = Modifier, tint: Color = Color.White) {
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val sx = size.width / 24f
            val sy = size.height / 24f
            val stroke = Stroke(1.9f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawRoundRect(
                color = tint,
                topLeft = Offset(4f * sx, 3f * sy),
                size = Size(16f * sx, 18f * sy),
                cornerRadius = CornerRadius(2.2f * sx, 2.2f * sy),
                style = stroke
            )
            drawLine(tint, Offset(8.5f * sx, 3f * sy), Offset(8.5f * sx, 21f * sy), 1.9f * sx, StrokeCap.Round)
            drawLine(tint, Offset(12f * sx, 8.5f * sy), Offset(16.5f * sx, 8.5f * sy), 1.8f * sx, StrokeCap.Round)
            drawLine(tint, Offset(12f * sx, 12.5f * sy), Offset(16.5f * sx, 12.5f * sy), 1.8f * sx, StrokeCap.Round)
        }
    }

    @Composable
    fun ShieldLock(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val shield = remember {
            PathParser().parsePathString(
                "M12 2.5L4.5 5.8V11.6C4.5 16.5 7.7 20.9 12 22C16.3 20.9 19.5 16.5 19.5 11.6V5.8L12 2.5Z"
            ).toPath()
        }
        StrokedPathIcon(shield, 24f, 24f, 1.9f, tint, modifier)
    }

    @Composable
    fun ArrowUp(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M6 15l6-6 6 6").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2f, tint, modifier)
    }

    @Composable
    fun ArrowDown(modifier: Modifier = Modifier, tint: Color = Color.White) {
        val path = remember {
            PathParser().parsePathString("M6 9l6 6 6-6").toPath()
        }
        StrokedPathIcon(path, 24f, 24f, 2f, tint, modifier)
    }

    @Composable
    fun PresetFooterIcon(
        iconKey: String,
        modifier: Modifier = Modifier,
        tint: Color = Color.White
    ) {
        when (FooterPresetIcon.fromKey(iconKey)) {
            FooterPresetIcon.PIN -> Pin(modifier = modifier, tint = tint)
            FooterPresetIcon.NOTES -> Home(modifier = modifier, tint = tint)
            FooterPresetIcon.CODE -> Code(modifier = modifier, tint = tint)
            FooterPresetIcon.PROMPTS -> Sparkles(modifier = modifier, tint = tint)
            FooterPresetIcon.IMAGE -> ImageGallery(modifier = modifier, tint = tint)
            FooterPresetIcon.STAR -> StarOutline(modifier = modifier, tint = tint)
            FooterPresetIcon.BOOKMARK -> BookmarkRibbon(modifier = modifier, tint = tint)
            FooterPresetIcon.FOLDER -> FolderOutline(modifier = modifier, tint = tint)
            FooterPresetIcon.CHECKLIST -> Checklist(modifier = modifier, tint = tint)
            FooterPresetIcon.BULB -> Lightbulb(modifier = modifier, tint = tint)
            FooterPresetIcon.BOOK -> BookJournal(modifier = modifier, tint = tint)
            FooterPresetIcon.TAG -> LabelTag(modifier = modifier, tint = tint)
        }
    }

    @Composable
    fun FooterTabIcon(
        tab: FooterTabItem,
        modifier: Modifier = Modifier,
        tint: Color = Color.White
    ) {
        if (tab.isCustomSvg) {
            CustomSvgIcon(svgRaw = tab.customSvg, modifier = modifier, tint = tint)
        } else {
            PresetFooterIcon(iconKey = tab.iconKey, modifier = modifier, tint = tint)
        }
    }

    fun isValidSvg(svgRaw: String): Boolean {
        val parsed = parseSvgData(svgRaw)
        return parsed.paths.isNotEmpty() || parsed.circles.isNotEmpty() || parsed.rects.isNotEmpty()
    }

    @Composable
    fun CustomSvgIcon(
        svgRaw: String,
        modifier: Modifier = Modifier,
        tint: Color = Color.White
    ) {
        val parsed = remember(svgRaw) { parseSvgData(svgRaw) }
        if (parsed.paths.isEmpty() && parsed.circles.isEmpty() && parsed.rects.isEmpty()) {
            LabelTag(modifier = modifier, tint = tint)
            return
        }
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            val vw = parsed.viewportWidth.coerceAtLeast(1f)
            val vh = parsed.viewportHeight.coerceAtLeast(1f)
            val uniform = minOf(size.width / vw, size.height / vh)
            if (uniform <= 0f || !uniform.isFinite()) return@Canvas
            val dx = (size.width - vw * uniform) * 0.5f
            val dy = (size.height - vh * uniform) * 0.5f
            translate(left = dx, top = dy) {
                scale(scaleX = uniform, scaleY = uniform, pivot = Offset.Zero) {
                    for (shape in parsed.paths) {
                        if (shape.fill) {
                            drawPath(shape.path, tint)
                        }
                        if (shape.stroke) {
                            drawPath(
                                shape.path,
                                tint,
                                style = Stroke(width = shape.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                    for (c in parsed.circles) {
                        if (c.fill) {
                            drawCircle(tint, radius = c.r, center = Offset(c.cx, c.cy))
                        }
                        if (c.stroke) {
                            drawCircle(
                                tint,
                                radius = c.r,
                                center = Offset(c.cx, c.cy),
                                style = Stroke(width = c.strokeWidth)
                            )
                        }
                    }
                    for (r in parsed.rects) {
                        if (r.fill) {
                            drawRoundRect(
                                color = tint,
                                topLeft = Offset(r.x, r.y),
                                size = Size(r.w, r.h),
                                cornerRadius = CornerRadius(r.rx, r.ry)
                            )
                        }
                        if (r.stroke) {
                            drawRoundRect(
                                color = tint,
                                topLeft = Offset(r.x, r.y),
                                size = Size(r.w, r.h),
                                cornerRadius = CornerRadius(r.rx, r.ry),
                                style = Stroke(width = r.strokeWidth)
                            )
                        }
                    }
                }
            }
        }
    }

    private data class ParsedSvgPath(
        val path: Path,
        val fill: Boolean,
        val stroke: Boolean,
        val strokeWidth: Float
    )

    private data class ParsedSvgCircle(
        val cx: Float,
        val cy: Float,
        val r: Float,
        val fill: Boolean,
        val stroke: Boolean,
        val strokeWidth: Float
    )

    private data class ParsedSvgRect(
        val x: Float,
        val y: Float,
        val w: Float,
        val h: Float,
        val rx: Float,
        val ry: Float,
        val fill: Boolean,
        val stroke: Boolean,
        val strokeWidth: Float
    )

    private data class ParsedSvgData(
        val viewportWidth: Float,
        val viewportHeight: Float,
        val paths: List<ParsedSvgPath>,
        val circles: List<ParsedSvgCircle>,
        val rects: List<ParsedSvgRect>
    )

    private fun extractAttr(tag: String, name: String): String? {
        val regex = ATTR_REGEXES[name] ?: Regex("""\b$name\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE)
        return regex.find(tag)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun parseSvgData(raw: String): ParsedSvgData {
        if (raw.isBlank()) return ParsedSvgData(24f, 24f, emptyList(), emptyList(), emptyList())
        svgCache.get(raw)?.let { return it }

        var vw = 24f
        var vh = 24f
        val viewBoxMatch = VIEWBOX_REGEX.find(raw)
        if (viewBoxMatch != null) {
            val nums = viewBoxMatch.groupValues[1].trim().split(SPLIT_NUMS_REGEX).mapNotNull { it.toFloatOrNull() }
            if (nums.size >= 4 && nums[2].isFinite() && nums[3].isFinite() && nums[2] > 0f && nums[3] > 0f) {
                vw = nums[2]
                vh = nums[3]
            }
        }

        val rootHasStroke = ROOT_STROKE_REGEX.containsMatchIn(raw)
        val rootFillNone = ROOT_FILL_NONE_REGEX.containsMatchIn(raw)
        val parsedRootSw = ROOT_STROKE_WIDTH_REGEX
            .find(raw)?.groupValues?.getOrNull(1)?.toFloatOrNull()
        val rootStrokeWidth = if (parsedRootSw != null && parsedRootSw.isFinite() && parsedRootSw > 0f) {
            parsedRootSw
        } else {
            vw / 12f
        }

        val paths = mutableListOf<ParsedSvgPath>()
        val circles = mutableListOf<ParsedSvgCircle>()
        val rects = mutableListOf<ParsedSvgRect>()

        fun resolvePaint(tag: String): Triple<Boolean, Boolean, Float> {
            val fillAttr = extractAttr(tag, "fill")
            val strokeAttr = extractAttr(tag, "stroke")
            val rawSw = extractAttr(tag, "stroke-width")?.toFloatOrNull()
            val sw = if (rawSw != null && rawSw.isFinite()) rawSw else rootStrokeWidth
            val hasStroke = when {
                strokeAttr != null -> !strokeAttr.equals("none", ignoreCase = true)
                else -> rootHasStroke
            }
            val hasFill = when {
                fillAttr != null -> !fillAttr.equals("none", ignoreCase = true)
                rootFillNone -> false
                hasStroke -> false
                else -> true
            }
            return Triple(hasFill || !hasStroke, hasStroke, sw.coerceAtLeast(0.6f))
        }

        for (m in PATH_TAG_REGEX.findAll(raw)) {
            val attrs = m.groupValues[1]
            val d = extractAttr(attrs, "d") ?: continue
            val parsed = runCatching { PathParser().parsePathString(d).toPath() }.getOrNull() ?: continue
            val (fill, stroke, sw) = resolvePaint(attrs)
            paths += ParsedSvgPath(parsed, fill, stroke, sw)
        }

        for (m in CIRCLE_TAG_REGEX.findAll(raw)) {
            val attrs = m.groupValues[1]
            val cx = extractAttr(attrs, "cx")?.toFloatOrNull()?.takeIf { it.isFinite() } ?: continue
            val cy = extractAttr(attrs, "cy")?.toFloatOrNull()?.takeIf { it.isFinite() } ?: continue
            val r = extractAttr(attrs, "r")?.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: continue
            val (fill, stroke, sw) = resolvePaint(attrs)
            circles += ParsedSvgCircle(cx, cy, r, fill, stroke, sw)
        }

        for (m in RECT_TAG_REGEX.findAll(raw)) {
            val attrs = m.groupValues[1]
            val x = extractAttr(attrs, "x")?.toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f
            val y = extractAttr(attrs, "y")?.toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f
            val w = extractAttr(attrs, "width")?.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: continue
            val h = extractAttr(attrs, "height")?.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } ?: continue
            val rx = extractAttr(attrs, "rx")?.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0f } ?: 0f
            val ry = extractAttr(attrs, "ry")?.toFloatOrNull()?.takeIf { it.isFinite() && it >= 0f } ?: rx
            val (fill, stroke, sw) = resolvePaint(attrs)
            rects += ParsedSvgRect(x, y, w, h, rx, ry, fill, stroke, sw)
        }

        for (m in LINE_TAG_REGEX.findAll(raw)) {
            val attrs = m.groupValues[1]
            val x1 = extractAttr(attrs, "x1")?.toFloatOrNull()?.takeIf { it.isFinite() } ?: continue
            val y1 = extractAttr(attrs, "y1")?.toFloatOrNull()?.takeIf { it.isFinite() } ?: continue
            val x2 = extractAttr(attrs, "x2")?.toFloatOrNull()?.takeIf { it.isFinite() } ?: continue
            val y2 = extractAttr(attrs, "y2")?.toFloatOrNull()?.takeIf { it.isFinite() } ?: continue
            val (_, _, sw) = resolvePaint(attrs)
            val p = Path().apply {
                moveTo(x1, y1)
                lineTo(x2, y2)
            }
            paths += ParsedSvgPath(p, fill = false, stroke = true, strokeWidth = sw)
        }

        for (m in POLY_TAG_REGEX.findAll(raw)) {
            val isPolygon = m.groupValues[1].equals("polygon", ignoreCase = true)
            val attrs = m.groupValues[2]
            val ptsStr = extractAttr(attrs, "points") ?: continue
            val nums = ptsStr.trim().split(SPLIT_NUMS_REGEX).mapNotNull { it.toFloatOrNull()?.takeIf { v -> v.isFinite() } }
            if (nums.size < 4) continue
            val p = Path().apply {
                moveTo(nums[0], nums[1])
                var idx = 2
                while (idx + 1 < nums.size) {
                    lineTo(nums[idx], nums[idx + 1])
                    idx += 2
                }
                if (isPolygon) close()
            }
            val (fill, stroke, sw) = resolvePaint(attrs)
            paths += ParsedSvgPath(p, fill = if (isPolygon) fill else false, stroke = stroke || !isPolygon, strokeWidth = sw)
        }

        return ParsedSvgData(vw, vh, paths, circles, rects).also { svgCache.put(raw, it) }
    }

    @Composable
    private fun ScaledPathIcon(
        path: Path,
        vw: Float,
        vh: Float,
        tint: Color,
        modifier: Modifier
    ) {
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f || vw <= 0f || vh <= 0f) return@Canvas
            scale(scaleX = size.width / vw, scaleY = size.height / vh, pivot = Offset.Zero) {
                drawPath(path, tint)
            }
        }
    }

    @Composable
    private fun StrokedPathIcon(
        path: Path,
        vw: Float,
        vh: Float,
        strokeWidth: Float,
        tint: Color,
        modifier: Modifier
    ) {
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f || vw <= 0f || vh <= 0f) return@Canvas
            scale(scaleX = size.width / vw, scaleY = size.height / vh, pivot = Offset.Zero) {
                drawPath(
                    path,
                    tint,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}
