package app.gatito.pastillas

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private fun dates(es: String, en: String, pt: String): DateTimeFormatter = DateTimeFormatter.ofPattern(tr(es, en, pt), Lang.now.locale)
val LONG_DATE get() = dates("d 'de' MMMM 'de' yyyy", "MMMM d, yyyy", "d 'de' MMMM 'de' yyyy")
val DAY_DATE get() = dates("EEEE d 'de' MMMM", "EEEE, MMMM d", "EEEE, d 'de' MMMM")
val MONTH_DATE get() = dates("MMMM yyyy", "MMMM yyyy", "MMMM 'de' yyyy")

fun formatTime(t: LocalTime): String = if (Lang.now == Lang.PT) "%02d:%02d".format(Locale.ROOT, t.hour, t.minute) else
    "%d:%02d %s".format(Locale.ROOT, if (t.hour % 12 == 0) 12 else t.hour % 12, t.minute, if (t.hour < 12) tr("a. m.", "AM", "") else tr("p. m.", "PM", ""))
fun shortTime(t: LocalTime): String = if (Lang.now == Lang.PT) formatTime(t) else "%d:%02d%s".format(Locale.ROOT, if (t.hour % 12 == 0) 12 else t.hour % 12, t.minute, if (t.hour < 12) "a" else "p")
fun plural(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"
val WEEK_LETTERS get() = tr("LMMJVSD", "MTWTFSS", "STQQSSD")

/** Pone en mayúscula la primera letra, también después de «¡» o «¿». */
fun String.cap(): String = indexOfFirst { it.isLetterOrDigit() }.let { i -> if (i < 0) this else substring(0, i) + this[i].uppercaseChar() + substring(i + 1) }

fun Med.scheduleText(): String = when (repeat) {
    Repeat.DAILY -> tr("todos los días", "every day", "todos os dias")
    Repeat.WEEKDAYS -> weekdays.sorted().joinToString(" ") { listOf(tr("lun", "Mon", "seg"), tr("mar", "Tue", "ter"), tr("mié", "Wed", "qua"), tr("jue", "Thu", "qui"), tr("vie", "Fri", "sex"), tr("sáb", "Sat", "sáb"), tr("dom", "Sun", "dom"))[it - 1] }
    Repeat.EVERY_N -> tr("cada $everyN días", "every $everyN days", "a cada $everyN dias")
} + " · " + times.sorted().joinToString(", ") { formatTime(it) }

/** Mensajes para compartir: nunca incluyen medicamentos, dosis ni horarios. */
fun Plan.dayMessage(today: LocalDate): String =
    (if (MEDICAL) tr("¡Hoy completé todas mis tomas! Llevo ${plural(streaks(today).current, "día", "días")} de racha 🐱", "I took all my doses today! I'm on a ${streaks(today).current}-day streak 🐱", "Hoje completei todas as minhas doses! Estou com ${plural(streaks(today).current, "dia", "dias")} de sequência 🐱") else tr("¡Hoy completé todos mis hábitos! Llevo ${plural(streaks(today).current, "día", "días")} de racha 🐱", "I completed all my habits today! I'm on a ${streaks(today).current}-day streak 🐱", "Hoje completei todos os meus hábitos! Estou com ${plural(streaks(today).current, "dia", "dias")} de sequência 🐱"))
fun prizeMessage(prize: String, days: Int = DAYS_PER_CAFE): String = when {
    days != DAYS_PER_CAFE -> tr("¡Completé $days días seguidos! Mi premio: ${prizeLabel(prize)} 🎁", "I completed $days days in a row! My reward: ${prizeLabel(prize)} 🎁", "Completei $days dias seguidos! Meu prêmio: ${prizeLabel(prize)} 🎁")
    prize == COFFEE -> tr("¡Completé una semana y me gané un cafecito! ☕", "I completed a week and earned a coffee! ☕", "Completei uma semana e ganhei um cafezinho! ☕")
    else -> tr("¡Completé una semana! Mi premio: ${prizeLabel(prize)} 🎁", "I completed a week! My reward: ${prizeLabel(prize)} 🎁", "Completei uma semana! Meu prêmio: ${prizeLabel(prize)} 🎁")
}
/** Nombre visible de un premio: los incluidos se traducen; los propios quedan como se escribieron. */
fun prizeLabel(id: String): String = when (id) {
    COFFEE -> tr("un cafecito", "a coffee", "um cafezinho"); "postre" -> tr("un postre", "a dessert", "uma sobremesa"); "helado" -> tr("un helado", "an ice cream", "um sorvete"); "salida a almorzar" -> tr("una salida a almorzar", "lunch out", "um almoço fora"); "ida al cine" -> tr("una ida al cine", "a trip to the movies", "uma ida ao cinema"); "masaje" -> tr("un masaje", "a massage", "uma massagem")
    else -> id
}

const val MAX_PHRASES = 10

/** Mensajes del gato: se enoja si hay atraso, pero nunca sugiere tomar de más. */
private val FIRST get() = listOf(tr("¡Miau! Ya toca", "Meow! It's time", "Miau! Já está na hora"), tr("Un ratito para ti", "A little moment for you", "Um momento para você"), (if (MEDICAL) tr("Es hora de tu toma", "Time for your dose", "É hora da sua dose") else tr("Es hora de tu hábito", "Time for your habit", "É hora do seu hábito")), (if (MEDICAL) tr("Te acompaño con tu toma", "I'm here for your dose", "Acompanho você na sua dose") else tr("Te acompaño con esto", "I'm here with you", "Acompanho você nisso")))
private val LATER get() = listOf((if (MEDICAL) tr("¿Ya la tomaste?", "Did you take it?", "Já tomou?") else tr("¿Ya lo hiciste?", "Did you do it?", "Já fez?")), tr("Sigo aquí, sin prisa", "Still here, no rush", "Continuo aqui, sem pressa"), (if (MEDICAL) tr("Márcala cuando puedas", "Mark it when you can", "Marque quando puder") else tr("Márcalo cuando puedas", "Mark it when you can", "Marque quando puder")))
private val ANGRY get() = listOf((if (MEDICAL) tr("¿Y tu toma?", "What about your dose?", "E a sua dose?") else tr("¿Y tu hábito?", "What about your habit?", "E o seu hábito?")), tr("¡Grrr! Sigo esperando", "Grrr! Still waiting", "Grrr! Continuo esperando"), tr("¡Miau! Se te está pasando", "Meow! You're forgetting it", "Miau! Você está esquecendo"))
fun catMessage(kind: Kind, seed: Int, angry: Boolean = false): String = when { angry -> ANGRY; kind == Kind.FIRST -> FIRST; kind == Kind.SNOOZE -> listOf(tr("Ya pasaron 10 minutos", "10 minutes have passed", "Já se passaram 10 minutos")); else -> LATER }.let { it[Math.floorMod(seed, it.size)] }

/** Título, línea corta y detalle de un aviso. Con privacidad no aparece ningún medicamento. */
data class Notice(val title: String, val short: String, val long: String)
fun Prefs.notice(doses: List<Dose>, kind: Kind, seed: Int, angry: Boolean = false): Notice {
    val n = doses.size; val time = formatTime(doses[0].time)
    val own = if (angry || kind == Kind.SNOOZE) null else phrase(seed)
    val title = if (catMessages) "$petName: ${own ?: catMessage(kind, seed, angry)}" else if (kind == Kind.FIRST) (if (MEDICAL) tr("Hora de tu toma", "Time for your dose", "Hora da sua dose") else tr("Hora de tu hábito", "Time for your habit", "Hora do seu hábito")) else (if (MEDICAL) tr("Toma sin registrar", "Dose not logged", "Dose sem registro") else tr("Hábito sin registrar", "Habit not logged", "Hábito sem registro"))
    // Una frase larga se corta en el título: se repite completa al desplegar.
    val full = own?.takeIf { title.length > 34 }?.let { "$it\n" } ?: ""
    fun line(d: Dose) = listOf(d.name, d.amount).filter { it.isNotBlank() }.joinToString(" · ")
    if (privacy) return (if (MEDICAL) tr("Tienes ${plural(n, "toma pendiente", "tomas pendientes")}", "You have ${plural(n, "pending dose", "pending doses")}", "Você tem ${plural(n, "dose pendente", "doses pendentes")}") else tr("Tienes ${plural(n, "hábito pendiente", "hábitos pendientes")}", "You have ${plural(n, "pending habit", "pending habits")}", "Você tem ${plural(n, "hábito pendente", "hábitos pendentes")}")).let { Notice(title, it, it) }
    if (n == 1) return "${line(doses[0])} · $time".let { Notice(title, it, full + it) }
    return Notice(title, (if (MEDICAL) tr("$n tomas · $time", "$n doses · $time", "$n doses · $time") else tr("$n hábitos · $time", "$n habits · $time", "$n hábitos · $time")), "$full$time\n" + doses.joinToString("\n") { "• " + line(it) })
}

/** Resumen de la política de privacidad (play/privacidad.html): si cambia una, cambia la otra. */
val PRIVACY get() = listOfNotNull(
    (if (MEDICAL) tr("Tus medicamentos, horarios, historial, diario, citas, frases y gatos se guardan solo en este teléfono. ${APP} no tiene cuentas, anuncios ni estadísticas propias.", "Your medicines, schedules, history, diary, appointments, phrases and cats are stored only on this phone. ${APP} has no accounts, ads or analytics of its own.", "Seus medicamentos, horários, histórico, diário, consultas, frases e gatos ficam salvos só neste celular. ${APP} não tem contas, anúncios nem estatísticas próprias.") else tr("Tus hábitos, horarios, historial, frases y gatos se guardan solo en este teléfono. ${APP} no tiene cuentas, anuncios ni estadísticas propias.", "Your habits, schedules, history, phrases and cats are stored only on this phone. ${APP} has no accounts, ads or analytics of its own.", "Seus hábitos, horários, histórico, frases e gatos ficam salvos só neste celular. ${APP} não tem contas, anúncios nem estatísticas próprias.")),
    tr("Nada se envía solo. Un mensaje o una foto sale únicamente cuando tocas compartir y lo mandas tú desde WhatsApp u otra app.", "Nothing is sent on its own. A message or photo only leaves when you tap share and send it yourself from WhatsApp or another app.", "Nada é enviado sozinho. Uma mensagem ou foto só sai quando você toca em compartilhar e envia pelo WhatsApp ou outro app."),
    tr("Si eliges un contacto, se guardan su nombre y su número en este teléfono para abrir el chat. La app no lee el resto de tu agenda.", "If you choose a contact, their name and number are stored on this phone to open the chat. The app doesn't read the rest of your contacts.", "Se você escolher um contato, o nome e o número ficam salvos neste celular para abrir a conversa. O app não lê o resto da sua agenda."),
    tr("Las copias de seguridad y los archivos que exportas van a donde tú elijas y no están cifrados.", "Backups and exported files go wherever you choose and aren't encrypted.", "Os backups e arquivos exportados vão para onde você escolher e não são criptografados."),
    if (!Plus.STORE) null else (if (MEDICAL) tr("El servicio de compras de Google Play usa internet y puede recibir datos técnicos, pero no tus medicamentos, diario ni citas. Si compras Plus, Google procesa el pago; la app nunca ve tu tarjeta.", "The Google Play purchase service uses the internet and may receive technical data, but not your medicines, diary or appointments. If you buy Plus, Google processes the payment; the app never sees your card.", "O serviço de compras do Google Play usa a internet e pode receber dados técnicos, mas não seus medicamentos, diário nem consultas. Se você comprar o Plus, o Google processa o pagamento; o app nunca vê seu cartão.") else tr("El servicio de compras de Google Play usa internet y puede recibir datos técnicos, pero no tus hábitos. Si compras Plus, Google procesa el pago; la app nunca ve tu tarjeta.", "The Google Play purchase service uses the internet and may receive technical data, but not your habits. If you buy Plus, Google processes the payment; the app never sees your card.", "O serviço de compras do Google Play usa a internet e pode receber dados técnicos, mas não seus hábitos. Se você comprar o Plus, o Google processa o pagamento; o app nunca vê seu cartão.")),
    tr("Para borrar todo, desinstala la app o borra sus datos en los ajustes del teléfono. Las copias que hayas guardado se borran aparte.", "To delete everything, uninstall the app or clear its data in your phone's settings. Backups you've saved are deleted separately.", "Para apagar tudo, desinstale o app ou limpe os dados nas configurações do celular. Os backups que você salvou são apagados à parte."),
)
