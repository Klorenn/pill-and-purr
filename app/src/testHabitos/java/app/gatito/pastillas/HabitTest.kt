package app.gatito.pastillas

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class HabitTest {
    private val d = LocalDate.of(2026, 12, 23)
    private val plan = Plan(listOf(Med("a", "Leer", listOf(LocalTime.of(9, 0)), d, dose = "10 páginas"), Med("b", "Agua", listOf(LocalTime.of(9, 0)), d)), start = d).rollover(d)
    private val medical = Regex("toma|medic|dosis|dose|pastilla|pill|remédio|receta|prescri|cita|consulta|appointment|tablet|farmac|pharma|doctor", RegexOption.IGNORE_CASE)

    @Test fun ningunTextoEsMedico() = try {
        for (l in Lang.entries) { Lang.now = l
            val skipped = plan.mark(d, "a@09:00", Status.SKIPPED)
            val all = PRIVACY + plan.dayMessage(d) + skipped.complaint(d, d.atTime(9, 0))!! + plan.complaint(d, d.atTime(11, 0))!! + Report.csv(plan, d) +
                MED_ICONS.map { it.first.now } +
                Kind.entries.flatMap { k -> (0..3).flatMap { i -> listOf(true, false).flatMap { a -> listOf(Prefs(), Prefs(privacy = true), Prefs(catMessages = false)).map { "${it.notice(plan.doses(d), k, i, a)}${it.notice(plan.doses(d).take(1), k, i, a)}" } } } }
            all.forEach { assertFalse("$l: $it", medical.containsMatchIn(it.replace(APP, ""))) }
        }
    } finally { Lang.now = Lang.ES }

    @Test fun lasCitasGuardadasNoAvisan() {
        val v = Visit("v", VisitKind.VISIT, "X", d.plusDays(1).atTime(10, 0))
        assertEquals(plan.nextWake(d.atTime(9, 30)), plan.saveVisit(v).nextWake(d.atTime(9, 30)))
        assertEquals(d.atTime(10, 0), plan.nextWake(d.atTime(9, 30)))
    }

    @Test fun rachaPremioYCopia() {
        val p = (0L..6).fold(plan) { q, i -> val x = d.plusDays(i); q.rollover(x).let { r -> r.doses(x).fold(r) { s, h -> s.mark(x, h.key, Status.TAKEN, x.atTime(9, 1)) } } }
        val end = d.plusDays(6)
        assertEquals(1, p.cafes(end)); assertEquals(7, p.streaks(end).current); assertEquals(Mood.COFFEE, p.mood(end)); assertEquals(p, Codec.decode(Codec.encode(p)))
    }

    /** El icono se elige por posición; una copia de la edición completa usa hasta la sexta. */
    @Test fun hayIconosParaCualquierCopia() = assertTrue(MED_ICONS.size >= 6)
}
