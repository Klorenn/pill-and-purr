package app.gatito.pastillas

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

// ---------------------------------------------------------------- Ánimo

/** Cómo se sintió la persona un día: de 1 (muy mal) a 5 (genial), con una nota opcional. */
data class Feel(val level: Int, val note: String = "")
const val MAX_NOTE = 200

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

/** Guarda el ánimo de un día; null lo quita. */
fun Plan.feel(day: LocalDate, x: Feel?): Plan = copy(feels = if (x == null) feels - day else feels + (day to x.copy(level = x.level.coerceIn(1, 5), note = x.note.trim().take(MAX_NOTE))))
/** Cuántos días de cada nivel hubo, del 1 al 5. */
fun Plan.feelCounts(from: LocalDate, to: LocalDate): List<Int> = feels.filterKeys { it in from..to }.values.let { l -> (1..5).map { n -> l.count { it.level == n } } }

// ---------------------------------------------------------------- Citas y recetas

enum class VisitKind { VISIT, REFILL }
/** Una cita médica o una receta por renovar. `leads` son los minutos de anticipación de cada aviso. */
data class Visit(
    val id: String, val kind: VisitKind, val title: String, val at: LocalDateTime, val note: String = "",
    val leads: Set<Int> = setOf(1440, 60),
    /** Cada cuántos días se repite; 0 si es una sola vez. */
    val every: Int = 0,
)
val LEADS = listOf(0, 60, 1440, 10080)
fun leadLabel(n: Int): String = when (n) {
    0 -> tr("a la hora", "on time", "na hora"); 60 -> tr("1 hora antes", "1 hour before", "1 hora antes"); 1440 -> tr("1 día antes", "1 day before", "1 dia antes"); else -> tr("1 semana antes", "1 week before", "1 semana antes")
}

fun Plan.saveVisit(x: Visit): Plan = copy(visits = (visits.filter { it.id != x.id } + x).sortedBy { it.at })
fun Plan.deleteVisit(id: String): Plan = copy(visits = visits.filter { it.id != id })
/** Al terminar una que se repite, pasa a su siguiente fecha futura; las demás se quitan. */
fun Plan.finishVisit(id: String, now: LocalDateTime): Plan {
    val x = visits.firstOrNull { it.id == id } ?: return this
    if (x.every <= 0) return deleteVisit(id)
    var next = x.at.plusDays(x.every.toLong())
    while (next <= now) next = next.plusDays(x.every.toLong())
    return saveVisit(x.copy(at = next))
}
fun Plan.visitsOn(day: LocalDate) = visits.filter { it.at.toLocalDate() == day }

/** Momentos en que hay que avisar de cada cita. */
fun Plan.visitEvents(): List<Pair<LocalDateTime, Visit>> = visits.flatMap { v -> v.leads.map { v.at.minusMinutes(it.toLong()) to v } }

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
