package app.gatito.pastillas

import android.app.AlertDialog
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.text.InputType
import android.view.Gravity
import android.widget.LinearLayout
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

// Diario de ánimo, citas y recetas: solo en Pill & Purr.

val FEEL_COLORS = intArrayOf(0xFFB79BEA.toInt(), 0xFF8DBBF5.toInt(), 0xFFF5C15C.toInt(), 0xFFA9C46C.toInt(), 0xFFF08A9B.toInt())
fun feelLabel(level: Int): String = when (level) {
    1 -> tr("Muy mal", "Awful", "Muito mal"); 2 -> tr("Mal", "Bad", "Mal"); 3 -> tr("Normal", "Okay", "Normal"); 4 -> tr("Bien", "Good", "Bem"); else -> tr("Genial", "Great", "Ótimo")
}

/** Caritas de gato: solo cambian los ojos y la boca. */
val FEEL_FACES = listOf(
    face("#K#K###K#K#", "##K#M###K##", "####KKK####", "###K###K###"),
    face("##K#####K##", "##K#####K##", "####KKK####", "###K###K###"),
    face("##K#####K##", "##K#####K##", "###########", "###KKKKK###"),
    face("##K#####K##", "##K#####K##", "###K###K###", "####KKK####"),
    face("##K#####K##", "#K#K###K#K#", "###KKKKK###", "####KwK####"),
)
private fun face(eyes: String, under: String, mouth: String, chin: String) = Sprite(
    ".K.........K.", "K#K.......K#K", "K##KKKKKKK##K", "K###########K", "K${eyes}K", "K${under}K", "K###########K", "K${mouth}K", "K${chin}K", ".K#########K.", "..KKKKKKKKK..",
)

fun leadLabel(n: Int): String = when (n) {
    0 -> tr("a la hora", "on time", "na hora"); 60 -> tr("1 hora antes", "1 hour before", "1 hora antes"); 1440 -> tr("1 día antes", "1 day before", "1 dia antes"); else -> tr("1 semana antes", "1 week before", "1 semana antes")
}

/** «hoy, 10:00 a. m.», «mañana, …» o la fecha completa. */
fun whenText(at: LocalDateTime, today: LocalDate): String = when (ChronoUnit.DAYS.between(today, at.toLocalDate())) {
    0L -> tr("hoy", "today", "hoje"); 1L -> tr("mañana", "tomorrow", "amanhã"); else -> at.format(DAY_DATE)
} + ", " + formatTime(at.toLocalTime())

fun Prefs.visitNotice(v: Visit, today: LocalDate): Notice {
    val visit = v.kind == VisitKind.VISIT
    val title = (if (catMessages) "$petName: " else "") + if (visit) tr("Tienes una cita", "You have an appointment", "Você tem uma consulta") else tr("Renueva tu receta", "Renew your prescription", "Renove sua receita")
    val time = whenText(v.at, today).cap()
    if (privacy) return Notice(title, time, time)
    return "${v.title} · $time".let { Notice(title, it, if (v.note.isBlank()) it else "$it\n${v.note}") }
}

fun visitAlarm(c: Context, p: Plan, v: Visit) {
    val text = p.prefs.visitNotice(v, LocalDate.now())
    val name = tr("Citas y recetas", "Appointments and prescriptions", "Consultas e receitas")
    val public = Reminders.builder(c, "citas", name, NotificationManager.IMPORTANCE_HIGH).setContentTitle("Pill & Purr").setContentText(tr("Tienes un recordatorio", "You have a reminder", "Você tem um lembrete")).build()
    Reminders.manager(c).notify("cita:${v.id}", 5, Reminders.builder(c, "citas", name, NotificationManager.IMPORTANCE_HIGH)
        .setLargeIcon(Cat.face(c, p.prefs.pet, Mood.NEUTRAL, Store.colors(c, p).slot)).setContentTitle(text.title).setContentText(text.short).setStyle(Notification.BigTextStyle().bigText(text.long))
        .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(public).build())
}
fun cancelVisit(c: Context, id: String) = Reminders.manager(c).cancel("cita:$id", 5)

/** Usa el mismo código que MedActivity: al volver se pide el permiso de avisos si falta. */
@Suppress("DEPRECATION")
private fun MainActivity.editVisit(id: String?) = startActivityForResult(Intent(this, VisitActivity::class.java).putExtra("id", id), MainActivity.MED)

fun MainActivity.upcoming(box: LinearLayout) { ui.run {
    plan.visits.filter { it.at < LocalDateTime.now().plusDays(7) }.take(2).ifEmpty { null }?.let { l ->
        card(box, tr("Se acerca", "Coming up", "Em breve")) { l.forEachIndexed { i, v -> addView(visitRow(v), lp(top = if (i > 0) 6 else 0)) } } }
} }

fun MainActivity.feelMonth(box: LinearLayout, from: LocalDate, to: LocalDate) = ui.run {
    card(box, tr("Tu ánimo este mes", "Your mood this month", "Seu humor neste mês")) {
        val n = plan.feelCounts(from, to)
        if (n.sum() == 0) addView(text(tr("Elige una carita en Inicio y aquí verás cómo te has sentido.", "Pick a face on Home and you'll see how you've been feeling here.", "Escolha uma carinha no Início e aqui você verá como tem se sentido."), 14f))
        else addView(row().apply { FEEL_FACES.forEachIndexed { i, f -> addView(column().apply {
            gravity = Gravity.CENTER; contentDescription = "${feelLabel(i + 1)}: ${plural(n[i], tr("día", "day", "dia"), tr("días", "days", "dias"))}"
            addView(icon(f, 38, FEEL_COLORS[i]).apply { alpha = if (n[i] == 0) .35f else 1f }, lp(38, 38)); addView(text("${n[i]}", 16f, t.title, true, true), lp(top = 4)) }, lp(0, weight = 1f)) } })
    }
}

/** Lo que se añade al detalle de un día del calendario. */
fun MainActivity.dayExtras(day: LocalDate): List<Pair<String, () -> Unit>> = plan.visitsOn(day).map { v -> "${v.title}\n${formatTime(v.at.toLocalTime())}" to { editVisit(v.id) } } +
        if (day > Store.today()) emptyList() else listOf((plan.feels[day]?.let { tr("Ánimo: ", "Mood: ", "Humor: ") + feelLabel(it.level) + if (it.note.isBlank()) "" else "\n${it.note}" } ?: tr("+ Agregar cómo te sentiste", "+ Add how you felt", "+ Adicionar como você se sentiu")) to { editFeel(day) })

/** Las cinco caritas; la elegida queda marcada. */
private fun MainActivity.faces(now: Int?, size: Int = 44, pick: (Int) -> Unit) = ui.row().apply {
    FEEL_FACES.forEachIndexed { i, s -> val on = now == i + 1
        addView(ui.tap(ui.column(4).apply { gravity = Gravity.CENTER; isSelected = on
            addView(ui.icon(s, size, FEEL_COLORS[i]), ui.lp(size, size)); addView(ui.text(feelLabel(i + 1), 11f, if (on) ui.t.title else ui.t.text, on, true).apply { maxLines = 1 }, ui.lp(top = 2))
        }, ui.t.card, feelLabel(i + 1) + if (on) tr(", elegido", ", selected", ", selecionado") else "") { pick(i + 1) }.apply { background = ui.box(if (on) ui.t.slot else ui.t.card) }, ui.lp(0, weight = 1f)) }
}

fun MainActivity.feelCard(box: LinearLayout, today: LocalDate) = ui.run {
    val now = plan.feels[today]
    card(box, tr("¿Cómo te sientes hoy?", "How do you feel today?", "Como você está hoje?")) {
        addView(faces(now?.level) { n -> change { it.feel(today, Feel(n, now?.note.orEmpty())) } })
        if (now != null) addView(setting(now.note.ifBlank { tr("Agregar una nota", "Add a note", "Adicionar uma nota") }, if (now.note.isBlank()) "+" else tr("Editar", "Edit", "Editar")) { editFeel(today) }, lp(top = 8))
    }
}

/** Corrige el ánimo y la nota de cualquier día. */
private fun MainActivity.editFeel(day: LocalDate): Unit = ui.run {
    var now = plan.feels[day] ?: Feel(3)
    lateinit var dialog: AlertDialog
    val field = input(now.note, tr("¿Qué pasó hoy?", "What happened today?", "O que aconteceu hoje?"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or InputType.TYPE_TEXT_FLAG_MULTI_LINE) { now = now.copy(note = it.take(MAX_NOTE)) }
        .apply { isSingleLine = false; maxLines = 5; setPadding(dp(14), dp(12), dp(14), dp(12)); filters = arrayOf(android.text.InputFilter.LengthFilter(MAX_NOTE)) }
    val holder = column()
    fun paint() { holder.removeAllViews(); holder.addView(faces(now.level, 38) { now = now.copy(level = it); paint() }) }
    paint()
    val body = column(16).apply {
        addView(text(day.format(DAY_DATE).cap(), 19f, t.title, true)); addView(holder, lp(top = 10)); addView(field, lp(top = 10))
        addView(text(tr("Tu diario se queda en este teléfono y no sale en los informes.", "Your diary stays on this phone and isn't included in reports.", "Seu diário fica neste celular e não aparece nos relatórios."), 12.5f), lp(top = 8))
        addView(button(tr("guardar", "save", "salvar")) { dialog.dismiss(); change { it.feel(day, now) } }, lp(top = 12))
        if (plan.feels[day] != null) addView(button(tr("borrar", "delete", "apagar"), false) { dialog.dismiss(); change { it.feel(day, null) } }, lp(top = 8))
        addView(button(tr("cancelar", "cancel", "cancelar"), false) { dialog.dismiss() }, lp(top = 8))
    }
    dialog = AlertDialog.Builder(a, dialogTheme).setView(android.widget.ScrollView(a).apply { addView(body) }).create()
    dialog.show(); dialog.window?.setBackgroundDrawable(box(t.card))
}

private fun MainActivity.visitRow(v: Visit) = ui.run {
    val late = v.at < LocalDateTime.now()
    tap(row().apply {
        setPadding(dp(12), dp(9), dp(12), dp(9)); addView(icon(if (v.kind == VisitKind.VISIT) Icons.calendar else MED_ICONS[3].second, 26, if (v.kind == VisitKind.VISIT) t.lit else MED_COLORS[3]), lp(26, 26))
        addView(column().apply {
            addView(text(if (v.kind == VisitKind.VISIT) v.title else tr("Renovar: ${v.title}", "Renew: ${v.title}", "Renovar: ${v.title}"), 16f, t.title))
            addView(text((if (late) tr("Ya pasó · ", "Past · ", "Já passou · ") else "") + whenText(v.at, LocalDate.now()).cap(), 13f))
        }, lp(0, weight = 1f, start = 11))
    }, t.slot) { editVisit(v.id) }
}

fun MainActivity.visitCard(box: LinearLayout) = ui.run {
    card(box, tr("Citas y recetas", "Appointments and prescriptions", "Consultas e receitas")) {
        if (plan.visits.isEmpty()) addView(text(tr("Anota tus citas y cuándo renovar una receta. ${plan.prefs.petName} te avisa antes.", "Save your appointments and when to renew a prescription. ${plan.prefs.petName} reminds you ahead of time.", "Anote suas consultas e quando renovar uma receita. ${plan.prefs.petName} avisa antes."), 14f))
        plan.visits.forEachIndexed { i, v -> addView(visitRow(v), lp(top = if (i > 0) 6 else 0)) }
        addView(button(tr("+ agregar", "+ add", "+ adicionar"), plan.visits.isEmpty()) { editVisit(null) }, lp(top = 10))
    }
}

// Inventario

/** Avisa solo cuando un inventario acaba de cruzar su límite. */
fun stockCheck(c: Context, before: Plan, after: Plan) = after.meds.filter { m -> m.isLow && before.meds.firstOrNull { it.id == m.id }?.isLow == false }.forEach { m ->
    val text = if (after.prefs.privacy) tr("Revisa tu inventario", "Check your stock", "Confira seu estoque") else tr("${if (m.stock == 1) "Queda" else "Quedan"} ${m.stock} de ${m.name}", "${m.stock} ${m.name} left", "${if (m.stock == 1) "Resta" else "Restam"} ${m.stock} de ${m.name}")
    Reminders.manager(c).notify("stock:${m.id}", 2, Reminders.builder(c, "inventario", tr("Inventario bajo", "Low stock", "Estoque baixo"), NotificationManager.IMPORTANCE_DEFAULT)
        .setContentTitle(tr("Queda poco inventario", "Stock is running low", "O estoque está acabando")).setContentText(text).setVisibility(Notification.VISIBILITY_PRIVATE).build())
}

fun lowText(low: List<Med>, hidden: Boolean): String = if (hidden || low.size > 1) tr("Queda poco inventario", "Stock is running low", "O estoque está acabando") else tr("${if (low[0].stock == 1) "Queda" else "Quedan"} ${low[0].stock} de ${low[0].name}", "${low[0].stock} ${low[0].name} left", "${if (low[0].stock == 1) "Resta" else "Restam"} ${low[0].stock} de ${low[0].name}")
