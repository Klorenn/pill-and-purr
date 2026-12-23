package app.gatito.pastillas

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val ES = Locale.forLanguageTag("es")
val LONG_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", ES)
val DAY_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES)
val MONTH_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("MMMM yyyy", ES)

fun formatTime(t: LocalTime): String = "%d:%02d %s".format(ES, if (t.hour % 12 == 0) 12 else t.hour % 12, t.minute, if (t.hour < 12) "a. m." else "p. m.")
fun shortTime(t: LocalTime): String = "%d:%02d%s".format(ES, if (t.hour % 12 == 0) 12 else t.hour % 12, t.minute, if (t.hour < 12) "a" else "p")
fun plural(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"
const val WEEK_LETTERS = "LMMJVSD"

/** Pone en mayúscula la primera letra, también después de «¡» o «¿». */
fun String.cap(): String = indexOfFirst { it.isLetterOrDigit() }.let { i -> if (i < 0) this else substring(0, i) + this[i].uppercaseChar() + substring(i + 1) }

fun Med.scheduleText(): String = when (repeat) {
    Repeat.DAILY -> "todos los días"
    Repeat.WEEKDAYS -> weekdays.sorted().joinToString(" ") { listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")[it - 1] }
    Repeat.EVERY_N -> "cada $everyN días"
} + " · " + times.sorted().joinToString(", ") { formatTime(it) }

/** Mensajes para compartir: nunca incluyen medicamentos, dosis ni horarios. */
fun Plan.dayMessage(today: LocalDate): String =
    "¡Hoy completé todas mis tomas! Llevo ${plural(streaks(today).current, "día", "días")} de racha 🐱"
fun prizeMessage(prize: String): String = if (prize == COFFEE) "¡Completé una semana y me gané un cafecito! ☕" else "¡Completé una semana! Mi premio: $prize 🎁"

const val MAX_PHRASES = 10

/** Mensajes del gato: se enoja si hay atraso, pero nunca sugiere tomar de más. */
private val FIRST = listOf("¡Miau! Ya toca", "Un ratito para ti", "Es hora de tu toma", "Te acompaño con tu toma")
private val LATER = listOf("¿Ya la tomaste?", "Sigo aquí, sin prisa", "Márcala cuando puedas")
private val ANGRY = listOf("¿Y tu toma?", "¡Grrr! Sigo esperando", "¡Miau! Se te está pasando")
fun catMessage(kind: Kind, seed: Int, angry: Boolean = false): String = when { angry -> ANGRY; kind == Kind.FIRST -> FIRST; kind == Kind.SNOOZE -> listOf("Ya pasaron 10 minutos"); else -> LATER }.let { it[Math.floorMod(seed, it.size)] }

/** Título, línea corta y detalle de un aviso. Con privacidad no aparece ningún medicamento. */
data class Notice(val title: String, val short: String, val long: String)
fun Prefs.notice(doses: List<Dose>, kind: Kind, seed: Int, angry: Boolean = false): Notice {
    val n = doses.size; val time = formatTime(doses[0].time)
    val own = if (angry || kind == Kind.SNOOZE) null else phrase(seed)
    val title = if (catMessages) "$petName: ${own ?: catMessage(kind, seed, angry)}" else if (kind == Kind.FIRST) "Hora de tu toma" else "Toma sin registrar"
    // Una frase larga se corta en el título: se repite completa al desplegar.
    val full = own?.takeIf { title.length > 34 }?.let { "$it\n" } ?: ""
    fun line(d: Dose) = listOf(d.name, d.amount).filter { it.isNotBlank() }.joinToString(" · ")
    if (privacy) return "Tienes ${plural(n, "toma pendiente", "tomas pendientes")}".let { Notice(title, it, it) }
    if (n == 1) return "${line(doses[0])} · $time".let { Notice(title, it, full + it) }
    return Notice(title, "$n tomas · $time", "$full$time\n" + doses.joinToString("\n") { "• " + line(it) })
}
