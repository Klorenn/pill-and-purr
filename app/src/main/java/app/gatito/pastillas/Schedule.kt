package app.gatito.pastillas

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

fun dayOf(now: LocalDateTime): LocalDate = now.minusHours(DAY_START_HOUR.toLong()).toLocalDate()
fun dayStart(day: LocalDate): LocalDateTime = day.atTime(DAY_START_HOUR, 0)

/** Momento real de una hora dentro de un día de tomas. */
fun momentOf(day: LocalDate, time: LocalTime): LocalDateTime = (if (time.hour < DAY_START_HOUR) day.plusDays(1) else day).atTime(time)

fun Med.occursOn(day: LocalDate): Boolean = !archived && day >= from && when (repeat) {
    Repeat.DAILY -> true
    Repeat.WEEKDAYS -> day.dayOfWeek.value in weekdays
    Repeat.EVERY_N -> (day.toEpochDay() - from.toEpochDay()) % everyN.coerceAtLeast(1) == 0L
}

private fun List<Dose>.ordered(day: LocalDate) = sortedWith(compareBy({ momentOf(day, it.time) }, { it.name }))

fun Plan.scheduled(day: LocalDate): List<Dose> = meds.filter { it.occursOn(day) }
    .flatMap { m -> m.times.distinct().map { Dose(m.id, m.name, m.dose, it) } }.ordered(day)

fun Plan.doses(day: LocalDate): List<Dose> = days[day] ?: emptyList()
fun Plan.pending(day: LocalDate) = doses(day).filter { it.status == Status.PENDING }

/** Crea la copia de cada día que falta hasta hoy. Los días ya guardados no se tocan. */
fun Plan.rollover(today: LocalDate): Plan {
    // Si el reloj del teléfono estuvo adelantado, se quitan los días futuros sin registros.
    val kept = days.filter { (d, list) -> d <= today || list.any { it.status != Status.PENDING } }
    val last = kept.keys.filter { it <= today }.maxOrNull()
    if (last == today && kept.size == days.size) return this
    val added = if (last == null) listOf(today) else generateSequence(last.plusDays(1)) { it.plusDays(1) }.takeWhile { it <= today }.toList()
    return copy(days = kept + added.associateWith { scheduled(it) }, snoozes = if (last == today) snoozes else emptyMap())
}

/**
 * Rehace hoy tras editar medicamentos. Lo ya registrado se conserva, y cada registro ocupa la hora programada
 * más cercana del mismo medicamento: cambiar un horario nunca vuelve a pedir una toma ya registrada.
 */
fun Plan.resync(today: LocalDate): Plan {
    val done = doses(today).filter { it.status != Status.PENDING }
    val open = scheduled(today).toMutableList()
    val pairs = done.flatMap { d -> open.filter { it.medId == d.medId }.map { s -> Triple(d, s, Duration.between(momentOf(today, d.time), momentOf(today, s.time)).abs()) } }
    val used = mutableSetOf<Dose>()
    for ((d, s, _) in pairs.sortedBy { it.third }) if (d !in used && s in open) { used += d; open -= s }
    return copy(days = days + (today to (done + open).ordered(today)))
}

fun Plan.saveMed(today: LocalDate, med: Med): Plan =
    copy(meds = if (meds.any { it.id == med.id }) meds.map { if (it.id == med.id) med else it } else meds + med).resync(today)

/** Quita el medicamento; su historial se conserva. */
fun Plan.deleteMed(today: LocalDate, id: String): Plan = copy(meds = meds.filter { it.id != id }).resync(today)

/** Cambia el estado de una toma programada y ajusta el inventario. Repetir la misma acción no descuenta dos veces. */
fun Plan.mark(day: LocalDate, key: String, status: Status, at: LocalDateTime? = null): Plan {
    val old = doses(day).firstOrNull { it.key == key } ?: return this
    val real = if (status == Status.TAKEN) at else null
    if (old.status == status) return if (old.at == real || status != Status.TAKEN) this else copy(days = days + (day to doses(day).map { if (it.key == key) it.copy(at = real) else it }))
    val med = meds.firstOrNull { it.id == old.medId }
    val stock = med?.stock?.plus(old.used)
    val used = if (status == Status.TAKEN && stock != null) minOf(stock, med.perDose) else 0
    return copy(
        days = days + (day to doses(day).map { if (it.key == key) it.copy(status = status, at = real, used = used) else it }),
        meds = if (stock == null) meds else meds.map { if (it.id == med.id) it.copy(stock = stock - used) else it },
        snoozes = snoozes - key,
    )
}

fun Plan.isComplete(day: LocalDate) = doses(day).let { l -> l.isNotEmpty() && l.all { it.status == Status.TAKEN } }

enum class Kind { FIRST, FOLLOW_UP, SNOOZE }
data class Event(val at: LocalDateTime, val dose: Dose, val kind: Kind)

/** Avisos de un día. Los que caerían en otro día de tomas se omiten. */
fun Plan.events(day: LocalDate): List<Event> = pending(day).flatMap { d ->
    val med = meds.firstOrNull { it.id == d.medId && it.remind } ?: return@flatMap emptyList()
    val at = momentOf(day, d.time)
    listOfNotNull(
        Event(maxOf(at.minusMinutes(med.lead.toLong()), dayStart(day)), d, Kind.FIRST),
        if (med.followUp > 0) Event(at.plusMinutes(med.followUp.toLong()), d, Kind.FOLLOW_UP) else null,
        snoozes[d.key]?.let { Event(it, d, Kind.SNOOZE) },
    )
}.filter { it.at >= dayStart(day) && it.at < dayStart(day.plusDays(1)) }

/** Minutos de atraso con los que el gato se enoja. */
const val ANGRY_AFTER = 60L
private fun angryAt(day: LocalDate, d: Dose) = momentOf(day, d.time).plusMinutes(ANGRY_AFTER)

/** Tomas de hoy sin registrar y con más de una hora de atraso. */
fun Plan.overdue(day: LocalDate, now: LocalDateTime): List<Dose> = pending(day).filter { angryAt(day, it) <= now }

/** Próximo momento en que hay que avisar (de una toma o una cita) o cambiar la cara del gato. */
fun Plan.nextWake(now: LocalDateTime): LocalDateTime {
    val day = dayOf(now)
    return (events(day).map { it.at } + pending(day).map { angryAt(day, it) }.filter { it < dayStart(day.plusDays(1)) } + if (MEDICAL) visitEvents().map { it.first } else emptyList()).filter { it > now }.minOrNull() ?: dayStart(day.plusDays(1))
}

/** Días desde el inicio. Al llegar a la meta empieza otra ronda; los recordatorios nunca se apagan solos. */
fun Plan.goalDay(day: LocalDate): Int = (maxOf(0L, day.toEpochDay() - start.toEpochDay()) % goalDays).toInt() + 1
fun Plan.goalDots(day: LocalDate): List<Boolean> =
    day.minusDays((goalDay(day) - 1).toLong()).let { s -> List(goalDays) { isComplete(s.plusDays(it.toLong())) } }
