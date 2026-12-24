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
            return tap(text((if (on) "✓ " else "") + name.cap(), 13.5f, ink, center = true).apply { setPadding(dp(13), dp(6), dp(13), dp(6)); minHeight = dp(46); isSelected = on }, c, desc + if (on) tr(", elegido", ", selected", ", selecionado") else "", pick)
                .apply { background = box(c, if (on) t.title else t.off) }
        }
        section(tr("Nombre", "Name", "Nome"))
        put(input(look.name, tr("Michi", "Whiskers", "Mingau"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS) { look = look.copy(name = it.take(20)) })
        section(tr("Pelaje", "Coat", "Pelagem")); put(choice(COATS, look.base) { set { copy(base = it) } })
        section(tr("Color", "Color", "Cor")); Fur.entries.chunked(6).forEach { l -> put(chips(*l.map { x -> swatch(x.label, if (look.base == Pet.TIGER) x.light else blend(x), x == look.fur, tr("Pelaje ${x.label}", "${x.label} coat", "Pelagem ${x.label}")) { set { copy(fur = x) } } }.toTypedArray())) }
        section(tr("Ojos", "Eyes", "Olhos")); put(chips(*Eyes.entries.map { x -> swatch(x.label, x.color, x == look.eyes, tr("Ojos ${x.label}", "${x.label} eyes", "Olhos ${x.label}")) { set { copy(eyes = x) } } }.toTypedArray()))
        section(tr("Míralo en cada momento", "See every mood", "Veja em cada momento")); put(choice(MOODS, mood) { mood = it; render() })
        if (index >= 0) put(button(tr("eliminar este gato", "delete this cat", "excluir este gato"), false) { confirm(tr("¿Eliminar a ${look.name}?", "Delete ${look.name}?", "Excluir ${look.name}?"), (if (MEDICAL) tr("Tus tomas y tu racha no cambian.", "Your doses and streak won't change.", "Suas doses e sua sequência não mudam.") else tr("Tus hábitos y tu racha no cambian.", "Your habits and streak won't change.", "Seus hábitos e sua sequência não mudam.")), tr("Eliminar", "Delete", "Excluir")) { delete() } }, 22)

        val sv = KeepScroll(a, y).apply { addView(box) }
        val root = column().apply {
            addView(text(if (index < 0) tr("Crea tu gato", "Create your cat", "Crie seu gato") else tr("Edita tu gato", "Edit your cat", "Edite seu gato"), 24f, t.title, true).apply { setPadding(dp(18), dp(12), dp(18), dp(8)) }, lp())
            addView(CatView(a, Pet.MIO, mood, null, null, true, look), LinearLayout.LayoutParams(MATCH_PARENT, 0, 7f))
            addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 11f))
            addView(column(12).apply { setBackgroundColor(t.card); addView(button(tr("guardar", "save", "salvar")) { save() }, lp()) }, lp())
        }
        window(root); setContentView(root); scroll = sv
    }

    private fun blend(f: Fur) = if (f == Fur.NEGRO) f.dark else Recolor.map(0xFF383838.toInt(), CatLook(base = Pet.JAZZ, fur = f)) and 0xFFFFFF

    private fun store(edit: Prefs.() -> Prefs) = try {
        Store.update(this) { it.copy(prefs = it.prefs.edit()) }; Store.changed(this); finish()
    } catch (_: Exception) { ui.problem(tr("No se pudo guardar. Intenta de nuevo.", "Couldn't save. Try again.", "Não foi possível salvar. Tente de novo.")) }

    private fun save() {
        val cat = look.copy(name = look.name.trim())
        if (cat.name.isEmpty()) { android.widget.Toast.makeText(this, tr("Ponle un nombre a tu gato", "Give your cat a name", "Dê um nome ao seu gato"), android.widget.Toast.LENGTH_LONG).show(); scroll?.smoothScrollTo(0, 0); return }
        store { putCat(index, cat) }
    }
    private fun delete() = store { dropCat(index) }

    private companion object {
        val MOODS get() = listOf(tr("Tranquilo", "Calm", "Tranquilo") to Mood.NEUTRAL, tr("Feliz", "Happy", "Feliz") to Mood.HAPPY, tr("Enojado", "Angry", "Bravo") to Mood.ANGRY, tr("Pensando", "Thinking", "Pensando") to Mood.THINKING, tr("Con café", "With coffee", "Com café") to Mood.COFFEE, tr("Descansando", "Resting", "Descansando") to Mood.RESTING)
    }
}
