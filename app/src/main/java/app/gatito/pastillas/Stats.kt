package app.gatito.pastillas

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

data class Streaks(val current: Int, val best: Int, val total: Int, val runs: List<Int>)

/** Los días sin tomas programadas no suman ni rompen la racha. Hoy solo cuenta cuando está completo. */
fun Plan.streaks(today: LocalDate): Streaks {
    val runs = mutableListOf<Int>()
    var run = 0
    for (d in days.keys.filter { it <= today }.sorted()) when {
        days.getValue(d).isEmpty() -> {}
        isComplete(d) -> run++
        d != today -> { if (run > 0) runs += run; run = 0 }
    }
    val all = if (run > 0) runs + run else runs
    return Streaks(run, all.maxOrNull() ?: 0, all.sum(), all)
}

/** Había racha y se cortó: toca empezar de nuevo las casillas. */
fun Plan.streakLost(today: LocalDate) = streaks(today).let { it.current == 0 && it.best > 0 }

/** Rachas que cuentan para el premio: solo desde el último cambio de regla. */
private fun Plan.prizeStreaks(today: LocalDate) = (prefs.prizeFrom?.let { f -> copy(days = days.filterKeys { it >= f }) } ?: this).streaks(today)

/** Un premio por cada `prizeDays` días seguidos. Perder la racha no quita los ya ganados. */
fun Plan.cafesEarned(today: LocalDate) = bonusCafes + prizeStreaks(today).runs.sumOf { it / prefs.prizeDays }

/** Cambia cuántos días pide el premio. Lo ganado se conserva y las casillas empiezan de cero. */
fun Plan.setPrizeDays(today: LocalDate, n: Int): Plan = if (n == prefs.prizeDays) this else
    copy(bonusCafes = cafesEarned(today), prefs = prefs.copy(prizeDays = n, prizeFrom = if (isComplete(today)) today.plusDays(1) else today))
fun Plan.cafes(today: LocalDate) = maxOf(0, cafesEarned(today) - redemptions.size)

/** Casillas llenas hacia el siguiente premio; se ven todas el mismo día en que se gana. */
fun Plan.cafeBoxes(today: LocalDate): Int = prizeStreaks(today).current.let { c ->
    if (c > 0 && c % prefs.prizeDays == 0 && isComplete(today)) prefs.prizeDays else c % prefs.prizeDays
}

/** `seen` es cuántos canjes había al mostrar el botón: un doble toque no gasta dos cafés. */
fun Plan.redeem(today: LocalDate, seen: Int, now: java.time.LocalDateTime, prize: String = COFFEE): Plan =
    if (seen != redemptions.size || cafes(today) == 0) this else copy(redemptions = redemptions + Redemption(redemptions.size + 1, now, prize))

fun Plan.achieved(today: LocalDate): List<Int> = streaks(today).best.let { b -> MILESTONES.filter { b >= it } }

data class Level(val number: Int, val xp: Int, val needed: Int)

/** 10 puntos por día completo. Cada nivel pide un poco más que el anterior. */
fun levelFor(totalDays: Int): Level {
    var xp = totalDays * 10
    var level = 1
    fun need() = 30 + (level - 1) * 20
    while (xp >= need()) { xp -= need(); level++ }
    return Level(level, xp, need())
}

data class Summary(val taken: Int, val skipped: Int, val missed: Int, val completeDays: Int, val scheduledDays: Int) {
    val scheduled get() = taken + skipped + missed
    val percent: Int? get() = if (scheduled == 0) null else Math.round(taken * 100f / scheduled)
}

/** De hoy solo cuentan las tomas ya registradas: lo que falta del día no baja el porcentaje. */
fun Plan.summary(from: LocalDate, to: LocalDate, today: LocalDate): Summary {
    val range = days.filterKeys { it in from..to && it <= today }
    val list = range.flatMap { (d, l) -> l.filter { d < today || it.status != Status.PENDING } }
    return Summary(
        list.count { it.status == Status.TAKEN }, list.count { it.status == Status.SKIPPED }, list.count { it.status == Status.PENDING },
        range.keys.count { isComplete(it) }, range.count { (d, l) -> l.isNotEmpty() && (d < today || isComplete(d)) },
    )
}

fun weekOf(d: LocalDate) = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).let { it to it.plusDays(6) }
fun monthOf(d: LocalDate) = d.withDayOfMonth(1) to d.with(TemporalAdjusters.lastDayOfMonth())
fun yearOf(d: LocalDate) = d.withDayOfYear(1) to d.with(TemporalAdjusters.lastDayOfYear())

data class Forgotten(val time: LocalTime, val missed: Int, val total: Int)

/** Horarios que más se quedan sin registrar. Las omitidas a propósito no cuentan como olvido. */
fun Plan.forgotten(from: LocalDate, to: LocalDate, today: LocalDate): List<Forgotten> =
    days.filterKeys { it in from..to && it < today }.values.flatten().groupBy { it.time }
        .map { (t, l) -> Forgotten(t, l.count { it.status == Status.PENDING }, l.size) }
        .filter { it.missed > 0 }.sortedWith(compareByDescending<Forgotten> { it.missed.toFloat() / it.total }.thenByDescending { it.missed }).take(3)

/** Por qué está enojado el gato hoy; null si no lo está. Una omitida lo enoja hasta que se corrija o cambie el día. */
fun Plan.complaint(today: LocalDate, now: LocalDateTime = LocalDateTime.now()): String? = when {
    overdue(today, now).isNotEmpty() -> (if (MEDICAL) tr("¿Y tu toma?", "What about your dose?", "E a sua dose?") else tr("¿Y tu hábito?", "What about your habit?", "E o seu hábito?"))
    doses(today).any { it.status == Status.SKIPPED } -> (if (MEDICAL) tr("Te saltaste una toma", "You skipped a dose", "Você pulou uma dose") else tr("Te saltaste un hábito", "You skipped a habit", "Você pulou um hábito"))
    else -> null
}

fun Plan.mood(today: LocalDate, now: LocalDateTime = LocalDateTime.now()): Mood = when {
    complaint(today, now) != null -> Mood.ANGRY
    cafes(today) > 0 -> Mood.COFFEE
    isComplete(today) -> Mood.HAPPY
    // Hoy no toca nada: a descansar.
    activeMeds.isNotEmpty() && doses(today).isEmpty() -> Mood.RESTING
    else -> Mood.NEUTRAL
}
