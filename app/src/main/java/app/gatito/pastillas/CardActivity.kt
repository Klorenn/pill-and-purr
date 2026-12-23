package app.gatito.pastillas

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout

/** Personaliza la foto antes de enviarla. Los gustos se guardan; el mensaje escrito es solo para esta vez. */
class CardActivity : Activity() {
    private lateinit var ui: Ui
    private lateinit var plan: Plan
    private lateinit var preview: ImageView
    private var message: String? = null
    private var scroll: KeepScroll? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        message = b?.getString("message")
        plan = try { Store.load(this) } catch (_: Exception) { finish(); return }
        val t = Store.colors(this, plan)
        setTheme(if (t.light) R.style.App else R.style.App_Dark)
        if (plan.prefs.privacy) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        ui = Ui(this, t, plan.prefs.pet); render()
    }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putString("message", message) }

    private fun set(redraw: Boolean = true, edit: CardStyle.() -> CardStyle) {
        plan = try { Store.update(this) { it.copy(prefs = it.prefs.copy(card = it.prefs.card.edit())) } } catch (_: Exception) { ui.problem("No se pudo guardar. Intenta de nuevo."); return }
        if (redraw) render() else show()
    }
    private fun show() = preview.setImageBitmap(Share.card(this, plan, Store.today()))

    private fun render(): Unit = ui.run {
        val y = scroll?.position ?: 0
        val s = plan.prefs.card; val today = Store.today(); val best = plan.streaks(today).best
        val pet = s.pet ?: plan.prefs.pet
        val box = column(18)
        fun section(x: String) = box.addView(text(x, 14f), lp(top = 16))
        fun put(v: View, top: Int = 6) = box.addView(v, lp(top = top))

        section("Gato"); put(choice(PETS.map { it.label to it } + listOfNotNull(plan.prefs.custom?.let { it.name to Pet.MIO }), pet) { set { copy(pet = it) } })
        section("Pose"); put(choice(POSES.filter { it.second != Mood.RESTING || pet != Pet.PADME }, s.pose) { set { copy(pose = it) } })
        section("Fondo")
        val light = s.light ?: t.light; val now = s.palette ?: plan.prefs.palette
        put(choice(listOf("Claro" to true, "Oscuro" to false), light) { set { copy(light = it) } })
        put(chips(*Palette.entries.filter { best >= it.days }.map { x ->
            val k = x.colors(light)
            tap(text(x.label.cap(), 13f, k.title, center = true).apply { setPadding(dp(12), dp(6), dp(12), dp(6)); minHeight = dp(46) }, k.bg, "Fondo ${x.label}") { set { copy(palette = x) } }
                .apply { background = box(k.bg, if (x == now) t.title else t.off) }
        }.toTypedArray()))
        section("Forma"); put(choice(listOf("Vertical" to false, "Cuadrada" to true), s.square) { set { copy(square = it) } })
        section("Título de la foto")
        put(input(s.title, CardStyle().title, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) { v -> set(false) { copy(title = v.take(40)) } })
        section("Qué mostrar")
        put(toggle("Racha", s.streak) { set { copy(streak = it) } }); put(toggle("Tomas del día", s.progress, "Solo la cantidad, nunca los nombres") { set { copy(progress = it) } })
        put(toggle("Fecha", s.date) { set { copy(date = it) } })
        if (plan.prefs.name.isNotBlank()) put(toggle("Mi nombre", s.name) { set { copy(name = it) } })
        if (Cat.worn(plan, best).toList().any { it != null }) put(toggle("Sombrero y decoración", s.accessories) { set { copy(accessories = it) } })
        section("Mensaje que acompaña la foto")
        put(input(message ?: plan.dayMessage(today), plan.dayMessage(today), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE) { message = it }
            .apply { isSingleLine = false; maxLines = 4; setPadding(dp(14), dp(12), dp(14), dp(12)) })

        preview = ImageView(a).apply { adjustViewBounds = true; scaleType = ImageView.ScaleType.FIT_CENTER; contentDescription = "Vista previa de la foto" }
        val sv = KeepScroll(a, y).apply { addView(box) }
        val root = column().apply {
            addView(text("Tu foto", 24f, t.title, true).apply { setPadding(dp(18), dp(12), dp(18), dp(8)) }, lp())
            // La vista previa queda fija para ver cada cambio al momento.
            addView(preview, LinearLayout.LayoutParams(MATCH_PARENT, 0, 9f))
            addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 10f))
            addView(column(12).apply {
                setBackgroundColor(t.card)
                if (plan.isComplete(today)) addView(button("Enviar por WhatsApp") { send() }, lp())
                else addView(text("Podrás enviarla cuando completes las tomas de hoy.", 14f, center = true).apply { minHeight = dp(44); gravity = Gravity.CENTER }, lp())
            }, lp())
        }
        window(root); setContentView(root); scroll = sv; show()
    }

    private fun send() = try { Share.day(this, message?.trim().orEmpty().ifBlank { plan.dayMessage(Store.today()) }) } catch (_: Exception) { ui.problem("No se pudo compartir. Intenta de nuevo.") }

    private companion object {
        val POSES = listOf("Feliz" to Mood.HAPPY, "Con café" to Mood.COFFEE, "En calma" to Mood.NEUTRAL, "Descansando" to Mood.RESTING, "Pensando" to Mood.THINKING, "Con carácter" to Mood.ANGRY)
    }
}
