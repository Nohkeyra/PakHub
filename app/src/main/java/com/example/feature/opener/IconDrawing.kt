package com.example.feature.opener

import android.content.res.Resources
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave
import com.example.R
import kotlin.math.min
import org.xmlpull.v1.XmlPullParser

/** One movement of a pen, [width] wide. It begins when the pen has gone [start] far. */
private class Stroke(val width: Float, val path: Path, val start: Float) {
    val measure = PathMeasure(path, false)
    val length = measure.length
}

private class Letter(val shape: Path, val ink: Int, val strokes: List<Stroke>, val end: Float)

/** A colour spreads from [x], [y] inside its letter, once the pen has gone [after] far. */
private class Colour(val shape: Path, val paint: Int, val x: Float, val y: Float, val after: Float)

private class Pen(val letters: List<Letter>, val colours: List<Colour>, val length: Float)

/**
 * The app's icon as it is written: a brush lays the ground, four pens write R, P, W and U, and the colours follow.
 * The shapes and colours are those of the icon itself; `icon_strokes.txt` only adds the way of the pens.
 */
class IconDrawing private constructor(private val pens: List<Pen>, private val ground: Int) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val circle = Path().apply { addCircle(CENTRE, CENTRE, RADIUS, Path.Direction.CW) }
    private val brush = Path().apply {
        for (i in 0..BRUSH_TURNS) {
            val y = 200f + i * 680f / BRUSH_TURNS
            if (i == 0) moveTo(150f, y + 70f) else if (i % 2 == 0) lineTo(150f, y + 70f) else lineTo(930f, y - 70f)
        }
    }
    private val brushMeasure = PathMeasure(brush, false)
    private val part = Path()

    /** Draws the icon [time] ms after the brush began. With [overIcon] the finished icon lies there and is brushed over. */
    fun draw(canvas: Canvas, time: Float, overIcon: Boolean) {
        if (time < BRUSH_MS && overIcon) {
            fill.color = ground
            canvas.drawPath(circle, fill)
            pens.forEach { canvas.write(it, Float.MAX_VALUE, Float.MAX_VALUE) }
        }
        canvas.brush(time / BRUSH_MS)
        val written = (time - PENS_FROM) / (PENS_TO - PENS_FROM)
        if (written > 0f) pens.forEach { canvas.write(it, it.length * eased(min(written, 1f)), time) }
    }

    private fun Canvas.brush(progress: Float) {
        if (progress <= 0f) return
        fill.color = ground
        if (progress >= 1f) return drawPath(circle, fill)
        withSave {
            clipPath(circle)
            line.color = ground
            line.strokeWidth = 190f
            drawPart(brushMeasure, brushMeasure.length * progress)
        }
    }

    /** Writes as far as the pen has gone; [time] lets the colours spread at their own pace. */
    private fun Canvas.write(pen: Pen, gone: Float, time: Float) {
        for (letter in pen.letters) {
            if (gone <= letter.strokes.first().start) break
            fill.color = letter.ink
            if (gone >= letter.end) {
                drawPath(letter.shape, fill)
                continue
            }
            withSave {
                clipPath(letter.shape)
                line.color = letter.ink
                for (stroke in letter.strokes) {
                    if (gone <= stroke.start) break
                    line.strokeWidth = stroke.width
                    drawPart(stroke.measure, min(gone - stroke.start, stroke.length))
                }
            }
        }
        for (colour in pen.colours) {
            val radius = (time - PENS_FROM - (PENS_TO - PENS_FROM) * colour.after / pen.length) / COLOUR_MS
            if (radius <= 0f) continue
            fill.color = colour.paint
            if (radius >= 1f) {
                drawPath(colour.shape, fill)
                continue
            }
            withSave {
                clipPath(colour.shape)
                drawCircle(colour.x, colour.y, 40f * radius, fill)
            }
        }
    }

    private fun Canvas.drawPart(measure: PathMeasure, length: Float) {
        part.rewind()
        measure.getSegment(0f, length, part, true)
        drawPath(part, line)
    }

    /** A pen starts and stops softly. */
    private fun eased(x: Float) = when {
        x < 0.08f -> x * x / 0.16f
        x > 0.9f -> 1f - (1f - x) * (1f - x) / 0.2f
        else -> x
    }

    companion object {
        /** The icon is drawn on a sheet of this size; its circle takes two thirds, as Android's own opening picture does. */
        const val SHEET = 1080f
        private const val CENTRE = SHEET / 2
        private const val RADIUS = SHEET / 3
        private const val BRUSH_TURNS = 7
        private const val BRUSH_MS = 330f
        private const val PENS_FROM = 260f
        private const val PENS_TO = 1_330f
        private const val COLOUR_MS = 170f

        /** All letters and colours are there. */
        const val DONE_MS = PENS_TO + COLOUR_MS

        fun read(resources: Resources, ground: Int): IconDrawing {
            val shapes = mutableListOf<Pair<Path, Int>>()
            resources.getXml(R.drawable.ic_launcher_foreground).use { xml ->
                while (xml.next() != XmlPullParser.END_DOCUMENT) {
                    if (xml.eventType != XmlPullParser.START_TAG || xml.name != "path") continue
                    val shape = PathParser.createPathFromPathData(xml.getAttributeValue(ANDROID, "pathData"))
                    shape.fillType = Path.FillType.EVEN_ODD
                    shapes += shape to xml.getAttributeIntValue(ANDROID, "fillColor", 0)
                }
            }
            val pens = resources.openRawResource(R.raw.icon_strokes).bufferedReader().use { it.readText() }
                .split("pen\n").filter { it.isNotBlank() }.map { readPen(it, shapes) }
            return IconDrawing(pens, ground)
        }

        private fun readPen(text: String, shapes: List<Pair<Path, Int>>): Pen {
            val letters = mutableListOf<Letter>()
            val colours = mutableListOf<Colour>()
            var gone = 0f
            for (part in text.split("letter ").drop(1)) {
                val lines = part.trim().lines()
                val strokes = mutableListOf<Stroke>()
                for (row in lines.drop(1)) {
                    val numbers = row.substringAfter(' ').split(' ').map { it.toFloat() }
                    if (row.startsWith("colour")) {
                        val (shape, paint) = shapes[numbers[0].toInt()]
                        colours += Colour(shape, paint, numbers[1], numbers[2], gone)
                        continue
                    }
                    val path = Path().apply {
                        moveTo(numbers[1], numbers[2])
                        for (i in 3 until numbers.size step 2) lineTo(numbers[i], numbers[i + 1])
                    }
                    strokes += Stroke(numbers[0], path, gone).also { gone += it.length + 4f }
                }
                val (shape, ink) = shapes[lines.first().toInt()]
                letters += Letter(shape, ink, strokes, gone)
                gone += 5f
            }
            return Pen(letters, colours, gone)
        }

        private const val ANDROID = "http://schemas.android.com/apk/res/android"
    }
}
