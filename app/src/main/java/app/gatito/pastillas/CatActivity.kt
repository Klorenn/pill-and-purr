package app.gatito.pastillas

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.LinearLayout

/** Crea o edita un gato propio, con vista previa fija arriba. */
class CatActivity : Activity() {
    private lateinit var ui: Ui
    private var look = CatLook()
    private var mood = Mood.NEUTRAL
    private var index = -1
    private var scroll: KeepScroll? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = try { Store.load(this) } catch (_: Exception) { finish(); return }
        index = intent.getIntExtra("index", -1)
        look = p.prefs.cats.getOrNull(index) ?: CatLook().also { index = -1 }
        val t = Store.colors(this, p)
        setTheme(if (t.light) R.style.App else R.style.App_Dark)
        if (p.prefs.privacy) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        ui = Ui(this, t, p.prefs.pet); render()
    }

    private fun set(edit: CatLook.() -> CatLook) { look = look.edit(); render() }

    private fun render(): Unit = ui.run {
        val y = scroll?.position ?: 0
        val box = column(18)
        fun section(s: String) = box.addView(text(s, 14f), lp(top = 14))
        fun put(v: View, top: Int = 6) = box.addView(v, lp(top = top))
        /** Muestra de color con su nombre encima. */
        fun swatch(name: String, rgb: Int, on: Boolean, desc: String, pick: () -> Unit): View {
            val c = rgb or (0xFF shl 24)
            val ink = if ((rgb shr 16 and 255) * 299 + (rgb shr 8 and 255) * 587 + (rgb and 255) * 114 > 140_000) INK else -1
            return tap(text((if (on) "✓ " else "") + name.cap(), 13.5f, ink, center = true).apply { setPadding(dp(13), dp(6), dp(13), dp(6)); minHeight = dp(46); isSelected = on }, c, desc + if (on) ", elegido" else "", pick)
                .apply { background = box(c, if (on) t.title else t.off) }
        }
        section("Nombre")
        put(input(look.name, "Michi", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS) { look = look.copy(name = it.take(20)) })
        section("Pelaje"); put(choice(COATS, look.base) { set { copy(base = it) } })
        section("Color"); Fur.entries.chunked(6).forEach { l -> put(chips(*l.map { x -> swatch(x.label, if (look.base == Pet.TIGER) x.light else blend(x), x == look.fur, "Pelaje ${x.label}") { set { copy(fur = x) } } }.toTypedArray())) }
        section("Ojos"); put(chips(*Eyes.entries.map { x -> swatch(x.label, x.color, x == look.eyes, "Ojos ${x.label}") { set { copy(eyes = x) } } }.toTypedArray()))
        section("Míralo en cada momento"); put(choice(MOODS, mood) { mood = it; render() })
        if (index >= 0) put(button("eliminar este gato", false) { confirm("¿Eliminar a ${look.name}?", "Tus tomas y tu racha no cambian.", "Eliminar") { delete() } }, 22)

        val sv = KeepScroll(a, y).apply { addView(box) }
        val root = column().apply {
            addView(text(if (index < 0) "Crea tu gato" else "Edita tu gato", 24f, t.title, true).apply { setPadding(dp(18), dp(12), dp(18), dp(8)) }, lp())
            addView(CatView(a, Pet.MIO, mood, null, null, true, look), LinearLayout.LayoutParams(MATCH_PARENT, 0, 7f))
            addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 11f))
            addView(column(12).apply { setBackgroundColor(t.card); addView(button("guardar") { save() }, lp()) }, lp())
        }
        window(root); setContentView(root); scroll = sv
    }

    private fun blend(f: Fur) = if (f == Fur.NEGRO) f.dark else Recolor.map(0xFF383838.toInt(), CatLook(base = Pet.JAZZ, fur = f)) and 0xFFFFFF

    private fun store(edit: Prefs.() -> Prefs) = try {
        Store.update(this) { it.copy(prefs = it.prefs.edit()) }; Store.changed(this); finish()
    } catch (_: Exception) { ui.problem("No se pudo guardar. Intenta de nuevo.") }

    private fun save() {
        val cat = look.copy(name = look.name.trim())
        if (cat.name.isEmpty()) { android.widget.Toast.makeText(this, "Ponle un nombre a tu gato", android.widget.Toast.LENGTH_LONG).show(); scroll?.smoothScrollTo(0, 0); return }
        store { putCat(index, cat) }
    }
    private fun delete() = store { dropCat(index) }

    private companion object {
        val MOODS = listOf("Tranquilo" to Mood.NEUTRAL, "Feliz" to Mood.HAPPY, "Enojado" to Mood.ANGRY, "Pensando" to Mood.THINKING, "Con café" to Mood.COFFEE, "Descansando" to Mood.RESTING)
    }
}
