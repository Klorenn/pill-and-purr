package app.gatito.pastillas

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

/** Animaciones de los gatos, con sus accesorios. */
object Cat {
    const val FRAMES = 8
    /** Cuadro para mostrar sin animación: en el del café ya se ve la taza. */
    fun still(m: Mood) = if (m == Mood.COFFEE) 5 else 0
    const val FRAME_MS = 170L
    private const val W = 362
    private const val H = 432
    private const val CELL = 8f

    private fun file(m: Mood) = when (m) {
        Mood.NEUTRAL -> "neutral"; Mood.HAPPY -> "feliz"; Mood.THINKING -> "pensando"; Mood.ANGRY -> "enojado"; Mood.COFFEE -> "cafe"; Mood.RESTING -> "descansando"
    }

    /** Punto entre las orejas (x, y) de cada cuadro, medido sobre las animaciones. */
    private fun head(pet: Pet, m: Mood, k: Int): Pair<Int, Int> = HEADS["${pet.file}_${file(m)}"]?.let { it[2 * k] to it[2 * k + 1] } ?: when (m) {
        Mood.NEUTRAL, Mood.RESTING -> 161 to 83
        Mood.COFFEE -> 161 to 83
        Mood.ANGRY -> 163 to 94
        Mood.THINKING -> 174 to 106
        Mood.HAPPY -> listOf(155 to 126, 153 to 102, 157 to 87, 156 to 95, 157 to 112, 155 to 126, 154 to 130, 154 to 130)[k]
    }

    @SuppressLint("DiscouragedApi")
    fun res(c: Context, pet: Pet, m: Mood, k: Int): Int = c.resources.getIdentifier("${pet.file}_${file(if (pet == Pet.PADME && m == Mood.RESTING) Mood.NEUTRAL else m)}_$k", "drawable", c.packageName)

    /** Accesorios que están puestos y siguen desbloqueados. */
    fun worn(p: Plan, best: Int): Pair<Accessory?, Accessory?> =
        HATS.firstOrNull { it.id == p.prefs.hat && best >= it.days } to PROPS.firstOrNull { it.id == p.prefs.prop && best >= it.days }

    fun frame(c: Context, pet: Pet, m: Mood, k: Int, hat: Accessory?, prop: Accessory?, width: Int): Bitmap {
        val left = if (prop != null) 42 else 0
        val top = if (hat != null) 40 else 0
        val s = width / (W + left).toFloat()
        val base = BitmapFactory.decodeResource(c.resources, res(c, pet, m, k))
        val out = Bitmap.createBitmap(width, ((H + top) * s).toInt(), Bitmap.Config.ARGB_8888)
        Canvas(out).run {
            scale(s, s)
            drawBitmap(base, left.toFloat(), top.toFloat(), Paint(Paint.FILTER_BITMAP_FLAG))
            hat?.let {
                val (x, y) = head(pet, m, k)
                save(); translate((left + x).toFloat(), (top + y + 10).toFloat())
                if (pet == Pet.PADME && m == Mood.THINKING) rotate(-14f)
                Pixel.draw(this, it.sprite, -it.sprite.w * CELL / 2, -it.sprite.h * CELL, CELL, 0, 6f); restore()
            }
            prop?.let { Pixel.draw(this, it.sprite, 8f, top + H - 8f - it.sprite.h * CELL, CELL, 0, 6f) }
        }
        return out
    }

    /** Retrato cuadrado para los avisos. */
    fun face(c: Context, pet: Pet, m: Mood, background: Int): Bitmap {
        val (x, y) = head(pet, m, 0)
        val out = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        Canvas(out).run {
            drawColor(background); scale(256 / 250f, 256 / 250f)
            drawBitmap(BitmapFactory.decodeResource(c.resources, res(c, pet, m, 0)), 125f - x, 82f - y, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return out
    }
}

@SuppressLint("ViewConstructor")
class CatView(c: Context, pet: Pet, mood: Mood, hat: Accessory?, prop: Accessory?, private val animated: Boolean) : View(c) {
    private val frames = List(if (animated) Cat.FRAMES else 1) { Cat.frame(c, pet, mood, if (animated) it else Cat.still(mood), hat, prop, 440) }
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private var k = 0
    private val tick = object : Runnable { override fun run() { k = (k + 1) % frames.size; invalidate(); postDelayed(this, Cat.FRAME_MS) } }

    init { contentDescription = pet.label; }
    override fun onWindowVisibilityChanged(v: Int) { super.onWindowVisibilityChanged(v); removeCallbacks(tick); if (v == VISIBLE && animated) postDelayed(tick, Cat.FRAME_MS) }
    override fun onDetachedFromWindow() { removeCallbacks(tick); super.onDetachedFromWindow() }
    override fun onDraw(canvas: Canvas) {
        val b = frames[k]
        val s = minOf(width / b.width.toFloat(), height / b.height.toFloat())
        canvas.translate((width - b.width * s) / 2, (height - b.height * s) / 2)
        canvas.scale(s, s)
        canvas.drawBitmap(b, 0f, 0f, paint)
    }
}
