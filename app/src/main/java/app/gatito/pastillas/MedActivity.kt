package app.gatito.pastillas

import android.app.Activity
import android.app.TimePickerDialog
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import java.time.LocalTime
import java.util.UUID

/** Alta y edición de un medicamento o suplemento. */
class MedActivity : Activity() {
    private lateinit var ui: Ui
    private lateinit var med: Med
    private var isNew = false
    private var track = false
    private var more = false
    private var stock = ""; private var per = ""; private var low = ""; private var every = ""
    private var scroll: KeepScroll? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = try { Store.load(this) } catch (_: Exception) { finish(); return }
        val today = Store.today()
        val old = p.meds.firstOrNull { it.id == intent.getStringExtra("id") }
        isNew = old == null
        med = old ?: Med(UUID.randomUUID().toString(), "", listOf(LocalTime.of(9, 0)), today, color = p.meds.size % MED_COLORS.size, weekdays = setOf(today.dayOfWeek.value))
        track = med.stock != null; stock = "${med.stock ?: 30}"; per = "${med.perDose}"; low = "${med.lowAt}"; every = "${med.everyN}"
        val t = Store.colors(this, p)
        setTheme(if (t.light) R.style.App else R.style.App_Dark)
        if (p.prefs.privacy) window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        ui = Ui(this, t, p.prefs.pet); render()
    }

    private fun set(edit: Med.() -> Med) { med = med.edit(); render() }

    private fun render(): Unit = ui.run {
        val y = scroll?.position ?: 0
        val box = column(18)
        fun section(s: String) = box.addView(text(s, 14f), lp(top = 16))
        fun put(v: View, top: Int = 6) = box.addView(v, lp(top = top))
        box.addView(text(if (isNew) "Nuevo medicamento" else "Editar", 28f, t.title, true))
        section("¿Qué tomas?"); put(input(med.name, "Hierro", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) { med = med.copy(name = it) })

        section("¿A qué hora?")
        med.times.sorted().forEach { x ->
            put(row().apply {
                addView(setting(formatTime(x), "cambiar") { pick(x) { n -> set { copy(times = (times - x + n).distinct()) } } }, lp(0, weight = 1f))
                if (med.times.size > 1) addView(chip("✕", false) { set { copy(times = times - x) } }.apply { contentDescription = "Quitar ${formatTime(x)}" }, lp(48, 48, start = 8))
            })
        }
        put(button("agregar otra hora", false) { pick(LocalTime.of(21, 0)) { n -> set { copy(times = (times + n).distinct()) } } })

        section("¿Qué días?")
        put(choice(listOf("Todos los días" to Repeat.DAILY, "Días de la semana" to Repeat.WEEKDAYS, "Cada varios días" to Repeat.EVERY_N), med.repeat) { set { copy(repeat = it) } })
        if (med.repeat == Repeat.WEEKDAYS) put(chips(*(1..7).map { n -> chip("${WEEK_LETTERS[n - 1]}", n in med.weekdays) { set { copy(weekdays = if (n in weekdays) weekdays - n else weekdays + n) } } }.toTypedArray()))
        if (med.repeat == Repeat.EVERY_N) number("Cada cuántos días", every, box) { every = it }

        section("Dosis indicada (opcional)"); put(input(med.dose, "1 tableta", InputType.TYPE_CLASS_TEXT) { med = med.copy(dose = it) })
        if (!more) put(button("más opciones: avisos, icono e inventario", false) { more = true; render() }, 18) else {
            section("Recordatorios"); put(toggle("Avisarme", med.remind) { set { copy(remind = it) } })
            if (med.remind) {
                section("Primer aviso"); put(choice(listOf("a la hora" to 0, "5 min antes" to 5, "10 min antes" to 10, "15 min antes" to 15, "30 min antes" to 30), med.lead) { set { copy(lead = it) } })
                section("Si sigue pendiente, volver a avisar"); put(choice(listOf("no" to 0, "15 min" to 15, "30 min" to 30, "1 hora" to 60, "2 horas" to 120), med.followUp) { set { copy(followUp = it) } })
            }
            section("Inventario"); put(toggle("Contar las que quedan", track) { track = it; render() })
            if (track) { number("Tengo ahora", stock, box) { stock = it }; number("Uso en cada toma", per, box) { per = it }; number("Avisar cuando queden", low, box) { low = it } }
            section("Icono y color")
            put(chips(*MED_ICONS.mapIndexed { i, (n, s) -> tap(LinearLayout(a).apply { setPadding(dp(9), dp(9), dp(9), dp(9)); addView(icon(s, 30, MED_COLORS[med.color]), lp(30, 30)) }, t.slot, n) { set { copy(icon = i) } }.apply { if (i == med.icon) background = box(t.slot, t.title) } }.toTypedArray()))
            put(chips(*MED_COLORS.mapIndexed { i, c -> tap(View(a).apply { minimumWidth = dp(44); minimumHeight = dp(44) }, c, MED_COLOR_NAMES[i]) { set { copy(color = i) } }.apply { background = box(c, if (i == med.color) t.title else 0) } }.toTypedArray()))
        }
        if (!isNew) {
            box.addView(View(a), lp(h = 14)); put(button(if (med.archived) "reactivar" else "archivar", false) { val on = !med.archived; med = med.copy(archived = on); save() })
            put(button("eliminar", false) { confirm("¿Eliminar ${med.name}?", "Dejará de aparecer desde hoy. Su historial y tu racha se conservan.", "Eliminar") { store { it.deleteMed(Store.today(), med.id) } } })
        }
        val sv = KeepScroll(a, y).apply { addView(box) }
        val root = column().apply { addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)); addView(column(12).apply { setBackgroundColor(t.card); addView(button("guardar") { save() }, lp()) }, lp()) }
        window(root); setContentView(root); scroll = sv
    }

    private fun Ui.number(title: String, value: String, box: LinearLayout, change: (String) -> Unit) = box.addView(row().apply {
        addView(text(title, 15f, t.title), lp(0, weight = 1f)); addView(input(value, "0", InputType.TYPE_CLASS_NUMBER, change).apply { contentDescription = title }, lp(96, 48, start = 10)) }, lp(top = 6))

    private fun pick(x: LocalTime, done: (LocalTime) -> Unit) = TimePickerDialog(this, { _, h, m -> done(LocalTime.of(h, m)) }, x.hour, x.minute, false).show()

    private fun save() {
        fun n(s: String, range: IntRange) = s.toIntOrNull()?.takeIf { it in range }
        val error = when {
            med.name.isBlank() -> "Escribe el nombre."
            med.repeat == Repeat.WEEKDAYS && med.weekdays.isEmpty() -> "Elige al menos un día de la semana."
            med.repeat == Repeat.EVERY_N && n(every, 2..365) == null -> "Escribe cada cuántos días, entre 2 y 365."
            track && (n(stock, 0..99999) == null || n(per, 1..99) == null || n(low, 0..9999) == null) -> "Revisa los números del inventario."
            else -> null
        }
        if (error != null) { android.app.AlertDialog.Builder(this).setMessage(error).setPositiveButton("Entendido", null).show(); return }
        val done = med.copy(name = med.name.trim(), dose = med.dose.trim(), everyN = n(every, 2..365) ?: 2, stock = if (track) stock.toInt() else null,
            perDose = n(per, 1..99) ?: 1, lowAt = n(low, 0..9999) ?: 5)
        // Si el día ya estaba completo, lo nuevo empieza mañana: no deshace un logro.
        store { val today = Store.today(); it.saveMed(today, if (isNew && it.isComplete(today)) done.copy(from = today.plusDays(1)) else done) }
    }

    private fun store(edit: (Plan) -> Plan) {
        try { Store.update(this, edit); Reminders.cancelAll(this); Store.changed(this) } catch (_: Exception) { ui.problem("No se pudo guardar. Intenta de nuevo."); return }
        setResult(RESULT_OK); finish()
    }
}
