package app.gatito.pastillas

import android.annotation.SuppressLint
import android.app.Activity
import android.app.Dialog
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import kotlin.random.Random

/** Celebra un hito de racha o un café nuevo. */
class Celebration(private val a: Activity, private val ui: Ui, private val p: Plan, private val days: Int?, private val cafe: Boolean) {
    fun show() {
        val t = ui.t
        val dialog = Dialog(a, android.R.style.Theme_DeviceDefault_NoActionBar)
        val (hat, prop) = Cat.worn(p, p.streaks(Store.today()).best)
        val won = days?.let { n -> (HATS + PROPS).filter { it.days == n }.map { it.label } + Palette.entries.filter { it.days == n }.map { tr("paleta ${it.label}", "${it.label} palette", "paleta ${it.label}") } }.orEmpty()
        val box = ui.column(28).apply {
            gravity = Gravity.CENTER
            addView(CatView(a, p.prefs.pet, if (cafe) Mood.COFFEE else Mood.HAPPY, hat, prop, p.prefs.animations), ui.lp(h = 260))
            addView(ui.text(if (days != null) tr("¡$days días seguidos!", "$days days in a row!", "$days dias seguidos!") else tr("¡Te ganaste un premio!", "You earned a reward!", "Você ganhou um prêmio!"), 30f, t.title, true, true), ui.lp(top = 16))
            if (cafe) addView(ui.text(if (p.prefs.pickPrize) tr("Elige tu premio en Recompensas 🎁", "Choose your reward in Rewards 🎁", "Escolha seu prêmio em Recompensas 🎁") else tr("Te espera ${p.prefs.reward} ${if (p.prefs.fixed == COFFEE) "☕" else "🎁"}", "Waiting for you: ${p.prefs.reward} ${if (p.prefs.fixed == COFFEE) "☕" else "🎁"}", "Esperando por você: ${p.prefs.reward} ${if (p.prefs.fixed == COFFEE) "☕" else "🎁"}"), 17f, center = true), ui.lp(top = 6))
            if (won.isNotEmpty()) addView(ui.text(tr("Desbloqueaste: ${won.joinToString(", ")}", "You unlocked: ${won.joinToString(", ")}", "Você desbloqueou: ${won.joinToString(", ")}"), 16f, center = true), ui.lp(top = 6))
            addView(ui.button(tr("¡miau!", "meow!", "miau!")) { dialog.dismiss() }, ui.lp(top = 26))
        }
        dialog.setContentView(FrameLayout(a).apply {
            setBackgroundColor(t.bg)
            if (p.prefs.animations) addView(Confetti(a), FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(box, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER))
        })
        dialog.window?.setBackgroundDrawable(ColorDrawable(t.bg))
        dialog.show()
    }
}

@SuppressLint("ViewConstructor")
private class Confetti(a: Activity) : View(a) {
    private val u = 7 * resources.displayMetrics.density
    private val bits = List(46) { floatArrayOf(Random.nextFloat(), Random.nextFloat(), .10f + Random.nextFloat() * .16f) to MED_COLORS.random() }
    private val paint = Paint()
    private val start = SystemClock.uptimeMillis()
    override fun onDraw(c: Canvas) {
        val s = (SystemClock.uptimeMillis() - start) / 1000f
        // Posiciones ajustadas a la cuadrícula para que caiga a saltos, como en 8 bits.
        for ((b, color) in bits) { val y = (b[1] + s * b[2]) % 1.1f * height; paint.color = color; val x = b[0] * width
            c.drawRect((x / u).toInt() * u, (y / u).toInt() * u, (x / u).toInt() * u + u, (y / u).toInt() * u + u, paint) }
        postInvalidateDelayed(60)
    }
}
