package com.kos.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.os.Environment
import android.view.View
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt

// Lo que K'Os pone encima del juego: imágenes fijas que se pintan una vez y no cuestan nada por fotograma.

/** Un rectángulo en puntos, sin depender de Android. */
internal data class Area(val left: Int, val top: Int, val width: Int, val height: Int)

/** Dónde queda algo de proporción [aspect] (ancho entre alto) dentro de [room]: entero y centrado. */
internal fun fitIn(room: Area, aspect: Float): Area {
    if (room.width <= 0 || room.height <= 0 || !aspect.isFinite() || aspect <= 0f) return room
    val wide = min(room.width.toFloat(), room.height * aspect)
    val (w, h) = wide.roundToInt() to (wide / aspect).roundToInt()
    return Area(room.left + (room.width - w) / 2, room.top + (room.height - h) / 2, w, h)
}

/**
 * El hueco de un marco de [width] por [height], por lo opaco que es cada punto ([alpha], de 0 a 255): desde el centro
 * hasta lo que lo tapa del todo, así que las sombras del borde y una rejilla quedan dentro. Null si no lo tiene.
 */
internal fun holeOf(width: Int, height: Int, alpha: (Int, Int) -> Int): Area? {
    val (x, y) = width / 2 to height / 2
    fun open(px: Int, py: Int) = alpha(px, py) < SOLID
    if (width <= 0 || height <= 0 || !open(x, y)) return null
    val left = (x downTo 0).takeWhile { open(it, y) }.last()
    val right = (x until width).takeWhile { open(it, y) }.last()
    val top = (y downTo 0).takeWhile { open(x, it) }.last()
    val bottom = (y until height).takeWhile { open(x, it) }.last()
    return Area(left, top, right - left + 1, bottom - top + 1).takeIf { it.width >= width / 4 && it.height >= height / 4 }
}

private const val SOLID = 250

/** El hueco [hole] de un marco de [width] por [height], una vez puesto el marco en [place]. */
internal fun holeIn(place: Area, width: Int, height: Int, hole: Area): Area {
    val (sx, sy) = place.width.toFloat() / width to place.height.toFloat() / height
    val (left, top) = (hole.left * sx).roundToInt() to (hole.top * sy).roundToInt()
    return Area(place.left + left, place.top + top, ((hole.left + hole.width) * sx).roundToInt() - left, ((hole.top + hole.height) * sy).roundToInt() - top)
}

/** Un marco puesto por la persona, con su hueco. */
internal class Bezel(val image: Bitmap, val hole: Area)

/** Lado más largo que se admite en un marco: más que una pantalla 4K sería memoria tirada. */
private const val BEZEL_SIDE = 3840

/** Dónde va el marco de cada sistema: un PNG con su id. K'Os no trae ninguno. */
internal fun bezelFile(system: String): File = File(Environment.getExternalStorageDirectory(), "RetroArch/kos/marcos/$system.png")

/** El marco de [system], o null si no hay o no sirve. Lee del disco: fuera del hilo principal. */
internal fun loadBezel(system: String): Bezel? = runCatching {
    val file = bezelFile(system).takeIf { it.isFile } ?: return null
    val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, size)
    if (size.outWidth !in 1..BEZEL_SIDE || size.outHeight !in 1..BEZEL_SIDE) return null
    val image = BitmapFactory.decodeFile(file.path) ?: return null
    holeOf(image.width, image.height) { x, y -> Color.alpha(image.getPixel(x, y)) }?.let { Bezel(image, it) }
}.getOrNull()

/** El marco, entero y centrado en la vista. */
internal class BezelView(context: Context, val bezel: Bezel) : View(context) {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)

    fun place(width: Int, height: Int): Area = fitIn(Area(0, 0, width, height), bezel.image.width.toFloat() / bezel.image.height)

    override fun onDraw(canvas: Canvas) = place(width, height).let { canvas.drawBitmap(bezel.image, null, Rect(it.left, it.top, it.left + it.width, it.top + it.height), paint) }
}

/**
 * Algo que se pinta justo encima de la imagen del juego, en [area]. El motor integrado lo enseña con [CoverView] y a
 * RetroArch se le da hecha imagen ([applyLook]): es el mismo dibujo en los dos.
 */
internal abstract class Cover {
    var area = Area(0, 0, 0, 0)
        set(value) {
            if (field == value) return
            field = value
            if (value.width > 0 && value.height > 0) prepare(value.width, value.height)
        }

    /** Prepara lo que se vaya a pintar en un hueco de [w] por [h]. */
    protected abstract fun prepare(w: Int, h: Int)

    /** Pinta con el origen en la esquina de la imagen. */
    protected abstract fun cover(canvas: Canvas, w: Float, h: Float)

    fun draw(canvas: Canvas) {
        if (area.width <= 0 || area.height <= 0) return
        canvas.save()
        canvas.translate(area.left.toFloat(), area.top.toFloat())
        cover(canvas, area.width.toFloat(), area.height.toFloat())
        canvas.restore()
    }

    /** Una tira de color que se repite en los dos sentidos. */
    protected fun strip(w: Int, h: Int, color: (x: Int, y: Int) -> Int): Shader =
        BitmapShader(Bitmap.createBitmap(IntArray(w * h) { color(it % w, it / w) }, w, h, Bitmap.Config.ARGB_8888), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
}

/** Los filtros que son una imagen fija encima del juego, y no un shader. */
internal val COVER_FILTERS = setOf(Filter.Lines, Filter.Grid, Filter.Tube)

/** La capa de [filter], si es de [COVER_FILTERS]; [lcd] son los píxeles de la pantalla de una portátil. */
internal fun coverOf(filter: Filter, lcd: Pair<Int, Int>?): Cover? = when (filter) {
    Filter.Lines -> LinesCover()
    Filter.Grid -> GridCover(lcd)
    Filter.Tube -> TubeCover()
    else -> null
}

/** La capa del filtro puesto, encima del juego. */
internal class CoverView(context: Context) : View(context) {
    var cover: Cover? = null
        set(value) {
            field = value
            value?.area = area
            invalidate()
        }

    var area = Area(0, 0, 0, 0)
        set(value) {
            if (field == value) return
            field = value
            cover?.area = value
            invalidate()
        }

    override fun onDraw(canvas: Canvas) { cover?.draw(canvas) }
}

/** Líneas de barrido, como las de una tele de tubo. */
internal class LinesCover : Cover() {
    private val soft = Paint().apply { color = 0x2E000000 }
    private val dark = Paint().apply { color = 0x66000000 }

    override fun prepare(w: Int, h: Int) = Unit

    override fun cover(canvas: Canvas, w: Float, h: Float) {
        val step = h / TUBE_LINES
        for (line in 0 until TUBE_LINES) {
            val y = line * step
            canvas.drawRect(0f, y + step * 0.45f, w, y + step * 0.65f, soft)
            canvas.drawRect(0f, y + step * 0.65f, w, y + step, dark)
        }
    }
}

/** Columnas de cada trío de fósforo de un tubo: rojo, verde y azul. */
private const val TRIAD = 3

/** Líneas de una tele de tubo con una consola de las de entonces. */
private const val TUBE_LINES = 240

/**
 * Lo que oscurece la rejilla, de 0 a 255, en el punto [at] de un lado de [length] puntos con [cells] celdas: nada en el
 * centro de cada una y [depth] entre dos, más estrecho cuanto mayor es [sharp]. En curva: con escalones, donde a una celda
 * no le toca un número entero de puntos (4,5 en una tele de 1080) unas líneas saldrían más gordas que otras.
 */
internal fun gridAlpha(at: Int, length: Int, cells: Int, depth: Int, sharp: Int = 1): Int {
    var gap = 1.0
    repeat(sharp) { gap *= (1 + cos(2 * PI * (at + 0.5) * cells / length)) / 2 }
    return (depth * gap).toInt()
}

/**
 * Rejilla ligera: la de los píxeles de la pantalla en una portátil ([lcd]), y las líneas y columnas de
 * un tubo en las demás. Solo oscurece, así que el negro sigue negro.
 */
internal class GridCover(private val lcd: Pair<Int, Int>?) : Cover() {
    private val rows = Paint()
    private val columns = Paint()

    override fun prepare(w: Int, h: Int) {
        rows.shader = strip(1, h) { _, y -> (if (lcd != null) gridAlpha(y, h, lcd.second, 110, sharp = 3) else 10 + gridAlpha(y, h, TUBE_LINES, 100)) shl 24 }
        columns.shader = if (lcd != null) strip(w, 1) { x, _ -> gridAlpha(x, w, lcd.first, 110, sharp = 3) shl 24 } else strip(TRIAD, 1) { x, _ -> (if (x == TRIAD - 1) 26 else 0) shl 24 }
    }

    override fun cover(canvas: Canvas, w: Float, h: Float) {
        canvas.drawRect(0f, 0f, w, h, rows)
        canvas.drawRect(0f, 0f, w, h, columns)
    }
}

/** Cuánto tiñe el fósforo, de 0 a 1: más se ve mejor en lo claro, pero levanta el negro. */
private const val PHOSPHOR = 0.11

/**
 * El color de un punto del tubo: el fósforo de su columna [x] y, encima, la línea oscura de su fila [y] de [height]. Una
 * capa no puede quitar solo el verde y el azul de lo que tiene debajo: tiñe un poco del color que toca.
 */
internal fun tubeColor(x: Int, y: Int, height: Int): Int {
    val dark = (8 + gridAlpha(y, height, TUBE_LINES, 118)) / 255.0
    val alpha = 1 - (1 - PHOSPHOR) * (1 - dark)
    val light = (255 * PHOSPHOR * (1 - dark) / alpha).roundToInt()
    return ((alpha * 255).roundToInt() shl 24) or (light shl (16 - 8 * (x % TRIAD)))
}

/**
 * Una tele de tubo: fósforo de tres colores, líneas de barrido, el cristal algo abombado con las esquinas redondas y
 * los bordes en penumbra.
 */
internal class TubeCover : Cover() {
    private val phosphor = Paint()
    private val vignette = Paint()
    private val black = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val shade = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.argb(26, 0, 0, 0) }
    private val glass = Path()
    private val outside = Path()

    override fun prepare(w: Int, h: Int) {
        phosphor.shader = strip(TRIAD, h) { x, y -> tubeColor(x, y, h) }
        val (cx, cy) = w / 2f to h / 2f
        vignette.shader = RadialGradient(0f, 0f, 1f, intArrayOf(0, 0, Color.argb(34, 0, 0, 0), Color.argb(118, 0, 0, 0)), floatArrayOf(0f, 0.5f, 0.78f, 1f), Shader.TileMode.CLAMP)
            .apply { setLocalMatrix(Matrix().apply { setScale(hypot(cx, cy) * w / hypot(w.toFloat(), h.toFloat()) * SPREAD, hypot(cx, cy) * h / hypot(w.toFloat(), h.toFloat()) * SPREAD); postTranslate(cx, cy) }) }
        // Cada lado se comba hacia fuera, y la esquina es una curva entre los dos.
        val (bx, by) = w * BOW to h * BOW
        val r = h * CORNER
        val (fw, fh) = w.toFloat() to h.toFloat()
        glass.rewind()
        glass.moveTo(bx + r, by)
        glass.quadTo(cx, -by, fw - bx - r, by)
        glass.quadTo(fw - bx, by, fw - bx, by + r)
        glass.quadTo(fw + bx, cy, fw - bx, fh - by - r)
        glass.quadTo(fw - bx, fh - by, fw - bx - r, fh - by)
        glass.quadTo(cx, fh + by, bx + r, fh - by)
        glass.quadTo(bx, fh - by, bx, fh - by - r)
        glass.quadTo(-bx, cy, bx, by + r)
        glass.quadTo(bx, by, bx + r, by)
        glass.close()
        outside.rewind()
        outside.fillType = Path.FillType.EVEN_ODD
        outside.addRect(0f, 0f, fw, fh, Path.Direction.CW)
        outside.addPath(glass)
    }

    override fun cover(canvas: Canvas, w: Float, h: Float) {
        canvas.clipRect(0f, 0f, w, h)
        canvas.drawRect(0f, 0f, w, h, phosphor)
        canvas.drawRect(0f, 0f, w, h, vignette)
        // La penumbra del borde: trazos cada vez más anchos, uno sobre otro.
        for (i in 1..EDGE_STEPS) canvas.drawPath(glass, shade.apply { strokeWidth = h * EDGE * i / EDGE_STEPS })
        canvas.drawPath(outside, black)
    }

    private companion object {
        const val SPREAD = 1.42f
        const val BOW = 0.006f
        const val CORNER = 0.05f
        const val EDGE = 0.035f
        const val EDGE_STEPS = 7
    }
}
