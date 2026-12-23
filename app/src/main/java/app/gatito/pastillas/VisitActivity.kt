package app.gatito.pastillas

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.LinearLayout
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.UUID

/** Alta y edición de una cita o de una receta por renovar. */
class VisitActivity : Activity() {
    private lateinit var ui: Ui
    private lateinit var visit: Visit
    private var isNew = false
    private var scroll: KeepScroll? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = try { Store.load(this) } catch (_: Exception) { finish(); return }
        val old = p.visits.firstOrNull { it.id == intent.getStringExtra("id") }
        isNew = old == null
        visit = old ?: Visit(UUID.randomUUID().toString(), VisitKind.VISIT, "", LocalDate.now().plusDays(1).atTime(10, 0))
        val t = Store.colors(this, p)
        setTheme(if (t.light) R.style.App else R.style.App_Dark)
        if (p.prefs.privacy) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        ui = Ui(this, t, p.prefs.pet); render()
    }

    private fun set(edit: Visit.() -> Visit) { visit = visit.edit(); render() }

    private fun render(): Unit = ui.run {
        val y = scroll?.position ?: 0
        val box = column(18); val doctor = visit.kind == VisitKind.VISIT
        fun section(s: String) = box.addView(text(s, 14f), lp(top = 16))
        fun put(v: View, top: Int = 6) = box.addView(v, lp(top = top))
        box.addView(text(if (isNew) tr("Nuevo recordatorio", "New reminder", "Novo lembrete") else tr("Editar", "Edit", "Editar"), 28f, t.title, true))
        section(tr("¿Qué es?", "What is it?", "O que é?"))
        put(choice(listOf(tr("Cita", "Appointment", "Consulta") to VisitKind.VISIT, tr("Renovar receta", "Renew prescription", "Renovar receita") to VisitKind.REFILL), visit.kind) { set { copy(kind = it) } })
        section(if (doctor) tr("¿Con quién o para qué?", "Who with or what for?", "Com quem ou para quê?") else tr("¿Qué receta?", "Which prescription?", "Qual receita?"))
        put(input(visit.title, if (doctor) tr("Dentista", "Dentist", "Dentista") else tr("Hierro", "Iron", "Ferro"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) { visit = visit.copy(title = it.take(60)) })
        section(tr("¿Cuándo?", "When?", "Quando?"))
        put(setting(tr("Fecha", "Date", "Data"), visit.at.format(DAY_DATE).cap()) {
            DatePickerDialog(this@VisitActivity, { _, a, m, d -> set { copy(at = LocalDate.of(a, m + 1, d).atTime(at.toLocalTime())) } }, visit.at.year, visit.at.monthValue - 1, visit.at.dayOfMonth).show() })
        put(setting(tr("Hora", "Time", "Hora"), formatTime(visit.at.toLocalTime())) {
            TimePickerDialog(this@VisitActivity, { _, h, m -> set { copy(at = at.toLocalDate().atTime(LocalTime.of(h, m))) } }, visit.at.hour, visit.at.minute, Lang.now == Lang.PT).show() })
        section(tr("Avisarme", "Remind me", "Me avisar"))
        put(chips(*LEADS.reversed().map { n -> chip(leadLabel(n), n in visit.leads) { set { copy(leads = if (n in leads) leads - n else leads + n) } } }.toTypedArray()))
        section(tr("Repetir", "Repeat", "Repetir"))
        put(choice(listOf(0, 30, 60, 90, 180).map { (if (it == 0) tr("no", "no", "não") else tr("cada $it días", "every $it days", "a cada $it dias")) to it }, visit.every) { set { copy(every = it) } })
        section(tr("Notas (opcional)", "Notes (optional)", "Notas (opcional)"))
        put(input(visit.note, tr("Dirección, preguntas o qué llevar", "Address, questions or what to bring", "Endereço, perguntas ou o que levar"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE) { visit = visit.copy(note = it.take(300)) }
            .apply { isSingleLine = false; maxLines = 5; setPadding(dp(14), dp(12), dp(14), dp(12)) })
        if (!isNew) {
            put(button(tr("ya está hecho", "mark as done", "já foi feito"), false) { store { it.finishVisit(visit.id, LocalDateTime.now()) } }, 22)
            put(button(tr("eliminar", "delete", "excluir"), false) { confirm(tr("¿Eliminar este recordatorio?", "Delete this reminder?", "Excluir este lembrete?"), visit.title, tr("Eliminar", "Delete", "Excluir")) { store { it.deleteVisit(visit.id) } } })
        }
        val sv = KeepScroll(a, y).apply { addView(box) }
        val root = column().apply { addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f)); addView(column(12).apply { setBackgroundColor(t.card); addView(button(tr("guardar", "save", "salvar")) { save() }, lp()) }, lp()) }
        window(root); setContentView(root); scroll = sv
    }

    private fun save() {
        val error = when {
            visit.title.isBlank() -> tr("Escribe un nombre.", "Enter a name.", "Escreva um nome.")
            visit.at <= LocalDateTime.now() -> tr("Elige una fecha y hora que no hayan pasado.", "Choose a date and time in the future.", "Escolha uma data e hora no futuro.")
            else -> null
        }
        if (error != null) { android.app.AlertDialog.Builder(this).setMessage(error).setPositiveButton(tr("Entendido", "Got it", "Entendi"), null).show(); return }
        store { it.saveVisit(visit.copy(title = visit.title.trim(), note = visit.note.trim())) }
    }

    private fun store(edit: (Plan) -> Plan) {
        try { Store.update(this, edit); Reminders.cancelVisit(this, visit.id); Store.changed(this) }
        catch (_: Exception) { ui.problem(tr("No se pudo guardar. Intenta de nuevo.", "Couldn't save. Try again.", "Não foi possível salvar. Tente de novo.")); return }
        setResult(RESULT_OK); finish()
    }
}
