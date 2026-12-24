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
        track = MEDICAL && med.stock != null; stock = "${med.stock ?: 30}"; per = "${med.perDose}"; low = "${med.lowAt}"; every = "${med.everyN}"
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
        box.addView(text(if (isNew) (if (MEDICAL) tr("Nuevo medicamento", "New medicine", "Novo medicamento") else tr("Nuevo hábito", "New habit", "Novo hábito")) else tr("Editar", "Edit", "Editar"), 28f, t.title, true))
        section((if (MEDICAL) tr("¿Qué tomas?", "What do you take?", "O que você toma?") else tr("¿Qué quieres hacer?", "What do you want to do?", "O que você quer fazer?"))); put(input(med.name, (if (MEDICAL) tr("Hierro", "Iron", "Ferro") else tr("Leer", "Read", "Ler")), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) { med = med.copy(name = it) })

        section(tr("¿A qué hora?", "At what time?", "A que horas?"))
        med.times.sorted().forEach { x ->
            put(row().apply {
                addView(setting(formatTime(x), tr("Cambiar", "Change", "Alterar")) { pick(x) { n -> set { copy(times = (times - x + n).distinct()) } } }, lp(0, weight = 1f))
                if (med.times.size > 1) addView(chip("✕", false) { set { copy(times = times - x) } }.apply { contentDescription = tr("Quitar ${formatTime(x)}", "Remove ${formatTime(x)}", "Remover ${formatTime(x)}") }, lp(48, 48, start = 8))
            })
        }
        put(button(tr("agregar otra hora", "add another time", "adicionar outro horário"), false) { pick(LocalTime.of(21, 0)) { n -> set { copy(times = (times + n).distinct()) } } })

        section(tr("¿Qué días?", "Which days?", "Em quais dias?"))
        put(choice(listOf(tr("Todos los días", "Every day", "Todos os dias") to Repeat.DAILY, tr("Días de la semana", "Days of the week", "Dias da semana") to Repeat.WEEKDAYS, tr("Cada varios días", "Every few days", "A cada alguns dias") to Repeat.EVERY_N), med.repeat) { set { copy(repeat = it) } })
        if (med.repeat == Repeat.WEEKDAYS) put(chips(*(1..7).map { n -> chip("${WEEK_LETTERS[n - 1]}", n in med.weekdays) { set { copy(weekdays = if (n in weekdays) weekdays - n else weekdays + n) } } }.toTypedArray()))
        if (med.repeat == Repeat.EVERY_N) number(tr("Cada cuántos días", "Every how many days", "A cada quantos dias"), every, box) { every = it }

        section((if (MEDICAL) tr("Dosis indicada (opcional)", "Prescribed dose (optional)", "Dose indicada (opcional)") else tr("Detalle (opcional)", "Detail (optional)", "Detalhe (opcional)"))); put(input(med.dose, (if (MEDICAL) tr("1 tableta", "1 tablet", "1 comprimido") else tr("10 páginas", "10 pages", "10 páginas")), InputType.TYPE_CLASS_TEXT) { med = med.copy(dose = it) })
        if (!more) put(button((if (MEDICAL) tr("más opciones: avisos, icono e inventario", "more options: reminders, icon and stock", "mais opções: avisos, ícone e estoque") else tr("más opciones: avisos e icono", "more options: reminders and icon", "mais opções: avisos e ícone")), false) { more = true; render() }, 18) else {
            section(tr("Recordatorios", "Reminders", "Lembretes")); put(toggle(tr("Avisarme", "Remind me", "Me avisar"), med.remind) { set { copy(remind = it) } })
            if (med.remind) {
                section(tr("Primer aviso", "First reminder", "Primeiro aviso")); put(choice(listOf(tr("a la hora", "on time", "na hora") to 0, tr("5 min antes", "5 min before", "5 min antes") to 5, tr("10 min antes", "10 min before", "10 min antes") to 10, tr("15 min antes", "15 min before", "15 min antes") to 15, tr("30 min antes", "30 min before", "30 min antes") to 30), med.lead) { set { copy(lead = it) } })
                section(tr("Si sigue pendiente, volver a avisar", "If still pending, remind me again", "Se continuar pendente, avisar de novo")); put(choice(listOf(tr("no", "no", "não") to 0, "15 min" to 15, "30 min" to 30, tr("1 hora", "1 hour", "1 hora") to 60, tr("2 horas", "2 hours", "2 horas") to 120), med.followUp) { set { copy(followUp = it) } })
            }
            if (MEDICAL) {
                section(tr("Inventario", "Stock", "Estoque")); put(toggle(tr("Contar las que quedan", "Count how many are left", "Contar quantos restam"), track) { track = it; render() })
                if (track) { number(tr("Tengo ahora", "I have now", "Tenho agora"), stock, box) { stock = it }; number(tr("Uso en cada toma", "Used per dose", "Uso em cada dose"), per, box) { per = it }; number(tr("Avisar cuando queden", "Warn me when this many are left", "Avisar quando restarem"), low, box) { low = it } }
            }
            section(tr("Icono y color", "Icon and color", "Ícone e cor"))
            put(chips(*MED_ICONS.mapIndexed { i, (n, s) -> tap(LinearLayout(a).apply { setPadding(dp(9), dp(9), dp(9), dp(9)); addView(icon(s, 30, MED_COLORS[med.color]), lp(30, 30)) }, t.slot, n.now) { set { copy(icon = i) } }.apply { if (i == med.icon) background = box(t.slot, t.title) } }.toTypedArray()))
            put(chips(*MED_COLORS.mapIndexed { i, c -> tap(View(a).apply { minimumWidth = dp(44); minimumHeight = dp(44) }, c, MED_COLOR_NAMES[i]) { set { copy(color = i) } }.apply { background = box(c, if (i == med.color) t.title else 0) } }.toTypedArray()))
        }
        if (!isNew) {
            box.addView(View(a), lp(h = 14)); put(button(if (med.archived) tr("reactivar", "reactivate", "reativar") else tr("archivar", "archive", "arquivar"), false) { val on = !med.archived; med = med.copy(archived = on); save() })
            put(button(tr("eliminar", "delete", "excluir"), false) { confirm(tr("¿Eliminar ${med.name}?", "Delete ${med.name}?", "Excluir ${med.name}?"), tr("Dejará de aparecer desde hoy. Su historial y tu racha se conservan.", "It will stop showing from today. Its history and your streak are kept.", "Deixará de aparecer a partir de hoje. O histórico e sua sequência são mantidos."), tr("Eliminar", "Delete", "Excluir")) { store { it.deleteMed(Store.today(), med.id) } } })
        }
        val sv = KeepScroll(a, y).apply { addView(box) }
        val root = column().apply { addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)); addView(column(12).apply { setBackgroundColor(t.card); addView(button(tr("guardar", "save", "salvar")) { save() }, lp()) }, lp()) }
        window(root); setContentView(root); scroll = sv
    }

    private fun Ui.number(title: String, value: String, box: LinearLayout, change: (String) -> Unit) = box.addView(row().apply {
        addView(text(title, 15f, t.title), lp(0, weight = 1f)); addView(input(value, "0", InputType.TYPE_CLASS_NUMBER, change).apply { contentDescription = title }, lp(96, 48, start = 10)) }, lp(top = 6))

    private fun pick(x: LocalTime, done: (LocalTime) -> Unit) = TimePickerDialog(this, { _, h, m -> done(LocalTime.of(h, m)) }, x.hour, x.minute, Lang.now == Lang.PT).show()

    private fun save() {
        fun n(s: String, range: IntRange) = s.toIntOrNull()?.takeIf { it in range }
        val error = when {
            med.name.isBlank() -> tr("Escribe el nombre.", "Enter the name.", "Escreva o nome.")
            med.repeat == Repeat.WEEKDAYS && med.weekdays.isEmpty() -> tr("Elige al menos un día de la semana.", "Choose at least one day of the week.", "Escolha pelo menos um dia da semana.")
            med.repeat == Repeat.EVERY_N && n(every, 2..365) == null -> tr("Escribe cada cuántos días, entre 2 y 365.", "Enter every how many days, from 2 to 365.", "Escreva a cada quantos dias, entre 2 e 365.")
            MEDICAL && track && (n(stock, 0..99999) == null || n(per, 1..99) == null || n(low, 0..9999) == null) -> tr("Revisa los números del inventario.", "Check the stock numbers.", "Confira os números do estoque.")
            else -> null
        }
        if (error != null) { android.app.AlertDialog.Builder(this).setMessage(error).setPositiveButton(tr("Entendido", "Got it", "Entendi"), null).show(); return }
        val done = med.copy(name = med.name.trim(), dose = med.dose.trim(), everyN = n(every, 2..365) ?: 2, stock = if (track) stock.toInt() else null,
            perDose = n(per, 1..99) ?: 1, lowAt = n(low, 0..9999) ?: 5)
        // Si el día ya estaba completo, lo nuevo empieza mañana: no deshace un logro.
        store { val today = Store.today(); it.saveMed(today, if (isNew && it.isComplete(today)) done.copy(from = today.plusDays(1)) else done) }
    }

    private fun store(edit: (Plan) -> Plan) {
        try { Store.update(this, edit); Reminders.cancelAll(this); Store.changed(this) } catch (_: Exception) { ui.problem(tr("No se pudo guardar. Intenta de nuevo.", "Couldn't save. Try again.", "Não foi possível salvar. Tente de novo.")); return }
        setResult(RESULT_OK); finish()
    }
}
