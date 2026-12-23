package app.gatito.pastillas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/** Piezas dibujadas que comparten el widget, la app y las tarjetas. */
class Art(private val t: Colors, density: Float) {
    private val scale = density.coerceIn(1f, 3f)
    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun line(color: Int, w: Float) = fill(color).apply { style = Paint.Style.STROKE; strokeWidth = w; strokeCap = Paint.Cap.ROUND }
    private fun draw(w: Float, h: Float, block: Canvas.() -> Unit): Bitmap =
        Bitmap.createBitmap((w * scale).toInt(), (h * scale).toInt(), Bitmap.Config.ARGB_8888).also { Canvas(it).apply { scale(scale, scale); block() } }

    /** Una casilla por día hacia el premio, y su dibujo al final. */
    fun boxes(filled: Int, available: Int, days: Int, coffee: Boolean): Bitmap = draw(324f, 40f) {
        val step = minOf(40f, 280f / days); val left = 280f - step * days
        repeat(days) { i ->
            save(); translate(left + i * step + step / 2, 20f); scale(step / 40f, step / 40f); rotate(-24f)
            val r = RectF(-17f, -9f, 17f, 9f)
            if (i < filled) {
                clipPath(Path().apply { addRoundRect(r, 9f, 9f, Path.Direction.CW) })
                drawRect(r, fill(-1)); drawRect(-17f, -9f, -2f, 9f, fill(MED_COLORS[1]))
                val face = line(INK, 1.5f)
                for (ex in listOf(1.5f, 8.5f)) drawArc(ex, -4f, ex + 4f, 0f, 180f, 180f, false, face)
                drawArc(4f, -1f, 10f, 5f, 20f, 140f, false, face)
            } else drawRoundRect(r, 9f, 9f, fill(t.slot))
            restore()
        }
        drawCircle(302f, 20f, 18f, fill(if (available > 0) CREAM else t.slot))
        val end = if (coffee) Icons.cup else Icons.gift
        Pixel.draw(this, end, 302f - end.w, 20f - end.h, 2f, if (available > 0) INK else t.text)
    }

    /** Barra con un segmento por toma. */
    fun progress(list: List<Dose>, width: Float = 320f): Bitmap = draw(width, 10f) {
        val n = maxOf(1, list.size); val step = (width + 4f) / n
        val done = list.count { it.status == Status.TAKEN }
        repeat(n) { i -> drawRect(i * step, 0f, (i + 1) * step - 4f, 10f, fill(if (i < done) t.lit else t.slot)) }
    }

    fun status(s: Status, size: Int): Bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
        val c = Canvas(it); val u = size / 14f
        val ring = if (s == Status.PENDING) t.off else if (s == Status.TAKEN) t.lit else t.text
        // Casilla con esquinas de píxel.
        fun box(inset: Float, color: Int) { val p = fill(color).apply { isAntiAlias = false }
            c.drawRect(inset + u, inset, size - inset - u, size - inset, p); c.drawRect(inset, inset + u, size - inset, size - inset - u, p) }
        box(0f, ring)
        if (s == Status.PENDING) box(1.5f * u, t.card)
        val icon = when (s) { Status.TAKEN -> Icons.check; Status.SKIPPED -> Icons.minus; else -> null } ?: return@also
        Pixel.draw(c, icon, (size - icon.w * u) / 2, (size - icon.h * u) / 2, u, t.bg)
    }

    fun dots(on: List<Boolean>): Bitmap {
        val perRow = if (on.size <= 90) 30 else (on.size + 2) / 3
        val step = 320f / perRow; val rows = (on.size + perRow - 1) / perRow
        return draw(320f, step * rows) { on.forEachIndexed { i, v -> val x = i % perRow * step; val y = i / perRow * step
            drawRect(x + step * .12f, y + step * .12f, x + step * .88f, y + step * .88f, fill(if (v) t.lit else t.slot)) } }
    }
}
