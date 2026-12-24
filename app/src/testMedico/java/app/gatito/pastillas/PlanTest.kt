package app.gatito.pastillas

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class PlanTest {
    private val d = LocalDate.of(2026, 12, 22) // martes
    private fun t(h: Int, m: Int = 0) = LocalTime.of(h, m)
    private val a = Med("a", "Hierro", listOf(t(9), t(21)), d, stock = 10, perDose = 2, lowAt = 4)
    private val b = Med("b", "Vitamina", listOf(t(9)), d)
    private fun plan(vararg m: Med) = Plan(meds = m.toList(), start = d).rollover(d)
    private fun Plan.all(day: LocalDate) = rollover(day).let { p -> p.doses(day).fold(p) { q, x -> q.mark(day, x.key, Status.TAKEN, momentOf(day, x.time)) } }
    private fun Plan.run(from: Int, n: Int) = (from until from + n).fold(this) { p, i -> p.all(d.plusDays(i.toLong())) }

    @Test fun variasTomasAlDiaEnOrdenYMedianoche() {
        val n = Med("n", "Noche", listOf(t(1)), d)
        assertEquals(listOf("a@09:00", "a@21:00", "n@01:00"), plan(n, a).doses(d).map { it.key })
        assertEquals(d, dayOf(d.plusDays(1).atTime(3, 59)))
        assertEquals(d.plusDays(1).atTime(1, 0), momentOf(d, t(1)))
    }

    @Test fun frecuencias() {
        assertEquals(listOf(true, false, true), (0L..2).map { b.copy(repeat = Repeat.EVERY_N, everyN = 2).occursOn(d.plusDays(it)) })
        val w = b.copy(repeat = Repeat.WEEKDAYS, weekdays = setOf(2, 4))
        assertEquals(listOf(true, false, true, false), (0L..3).map { w.occursOn(d.plusDays(it)) })
        assertFalse(b.occursOn(d.minusDays(1)))
        assertFalse(b.copy(archived = true).occursOn(d))
    }

    @Test fun inventarioDescuentaUnaVezYSeDevuelve() {
        val p = plan(a).mark(d, "a@09:00", Status.TAKEN, d.atTime(9, 5))
        assertEquals(8, p.meds[0].stock)
        assertEquals(8, p.mark(d, "a@09:00", Status.TAKEN, d.atTime(9, 5)).meds[0].stock)
        val fixed = p.mark(d, "a@09:00", Status.TAKEN, d.atTime(9, 30))
        assertEquals(d.atTime(9, 30), fixed.doses(d)[0].at); assertEquals(8, fixed.meds[0].stock)
        assertEquals(10, p.mark(d, "a@09:00", Status.PENDING).meds[0].stock)
        assertEquals(10, p.mark(d, "a@09:00", Status.SKIPPED).meds[0].stock)
        val one = plan(a.copy(stock = 1)).mark(d, "a@09:00", Status.TAKEN)
        assertEquals(0, one.meds[0].stock); assertTrue(one.meds[0].isLow)
        assertEquals(1, one.mark(d, "a@09:00", Status.PENDING).meds[0].stock)
        assertSame(p, p.mark(d, "inventada", Status.TAKEN))
    }

    @Test fun editarNoRepiteTomasNiCambiaElPasado() {
        val p = plan(b).all(d).rollover(d.plusDays(1)).mark(d.plusDays(1), "b@09:00", Status.TAKEN)
        val e = p.saveMed(d.plusDays(1), b.copy(name = "Vitamina C", times = listOf(t(10))))
        assertEquals("Vitamina", e.doses(d).single().name)
        assertTrue(e.pending(d.plusDays(1)).isEmpty())
        val two = p.saveMed(d.plusDays(1), b.copy(times = listOf(t(10), t(20))))
        assertEquals(listOf("b@20:00"), two.pending(d.plusDays(1)).map { it.key })
        val gone = p.deleteMed(d.plusDays(1), "b")
        assertEquals(2, gone.streaks(d.plusDays(1)).total)
        assertTrue(plan(a, b).saveMed(d, b.copy(archived = true)).doses(d).none { it.medId == "b" })
    }

    @Test fun diasSinAbrirLaAppQuedanSinRegistrar() {
        val p = plan(b).all(d).rollover(d.plusDays(3))
        assertEquals(4, p.days.size)
        assertEquals(0, p.streaks(d.plusDays(3)).current)
        assertSame(p, p.rollover(d.plusDays(3)))
        assertFalse(p.rollover(d.plusDays(1)).days.containsKey(d.plusDays(3)))
    }

    @Test fun rachas() {
        val p = plan(b).run(0, 5).run(6, 3)
        val s = p.streaks(d.plusDays(8))
        assertEquals(listOf(3, 5, 8), listOf(s.current, s.best, s.total))
        assertEquals(3, p.rollover(d.plusDays(9)).streaks(d.plusDays(9)).current) // hoy pendiente no rompe
        val skip = p.rollover(d.plusDays(9)).mark(d.plusDays(9), "b@09:00", Status.SKIPPED)
        assertEquals(0, skip.rollover(d.plusDays(10)).streaks(d.plusDays(10)).current)
        val alt = plan(b.copy(repeat = Repeat.EVERY_N)).let { q -> listOf(0, 2, 4).fold(q) { r, i -> r.all(d.plusDays(i.toLong())) } }
        assertEquals(3, alt.rollover(d.plusDays(5)).streaks(d.plusDays(5)).current) // días sin tomas no rompen
    }

    @Test fun cafesSoloPorSieteSeguidos() {
        val six = plan(b).run(0, 6)
        assertEquals(0, six.cafes(d.plusDays(5))); assertEquals(6, six.cafeBoxes(d.plusDays(5)))
        val seven = six.run(6, 1); val day = d.plusDays(6)
        assertEquals(1, seven.cafes(day)); assertEquals(7, seven.cafeBoxes(day)); assertEquals(Mood.COFFEE, seven.mood(day))
        assertEquals(0, seven.rollover(day.plusDays(1)).cafeBoxes(day.plusDays(1)))
        assertEquals(1, seven.rollover(d.plusDays(20)).cafes(d.plusDays(20))) // racha perdida, café conservado
        assertEquals(2, seven.run(7, 7).cafes(d.plusDays(13)))
        assertEquals(0, plan(b).run(0, 4).run(5, 4).cafes(d.plusDays(8)))
        assertEquals(1, plan(a, b).run(0, 7).cafes(day)) // más tomas al día no dan más cafés
    }

    @Test fun canjeSinDuplicados() {
        val day = d.plusDays(13); val now = day.atTime(10, 0)
        val p = plan(b).run(0, 14)
        val one = p.redeem(day, 0, now)
        assertEquals(1, one.cafes(day))
        assertEquals(1, one.redeem(day, 0, now).cafes(day)) // doble toque
        val two = one.redeem(day, 1, now)
        assertEquals(0, two.cafes(day)); assertSame(two, two.redeem(day, 2, now))
        val again = two.mark(day, "b@09:00", Status.PENDING).mark(day, "b@09:00", Status.TAKEN)
        assertEquals(0, again.cafes(day))
    }

    @Test fun logrosYNivel() {
        assertEquals(listOf(7, 14), plan(b).run(0, 14).achieved(d.plusDays(13)))
        assertEquals(Level(1, 20, 30), levelFor(2)); assertEquals(Level(2, 0, 50), levelFor(3)); assertEquals(Level(3, 0, 70), levelFor(8))
    }

    @Test fun resumenYOlvidos() {
        val p = plan(a).mark(d, "a@09:00", Status.TAKEN).rollover(d.plusDays(1)).mark(d.plusDays(1), "a@09:00", Status.TAKEN)
            .mark(d.plusDays(1), "a@21:00", Status.SKIPPED).rollover(d.plusDays(2)).mark(d.plusDays(2), "a@09:00", Status.TAKEN)
        val s = p.summary(d, d.plusDays(6), d.plusDays(2))
        assertEquals(Summary(3, 1, 1, 0, 2), s); assertEquals(60, s.percent)
        assertEquals(listOf(Forgotten(t(21), 1, 2)), p.forgotten(d, d.plusDays(6), d.plusDays(2)))
        assertNull(plan().summary(d, d, d).percent)
    }

    @Test fun avisosPersonalizados() {
        val m = b.copy(lead = 10, followUp = 30)
        val p = plan(m)
        assertEquals(d.atTime(8, 50), p.nextWake(d.atTime(8, 0)))
        assertEquals(d.atTime(9, 30), p.nextWake(d.atTime(8, 50)))
        // A las 10:00 el gato se enoja; después ya no hay nada que hacer hasta mañana.
        assertEquals(d.atTime(10, 0), p.nextWake(d.atTime(9, 30)))
        assertEquals(dayStart(d.plusDays(1)), p.nextWake(d.atTime(10, 0)))
        assertEquals(d.atTime(9, 45), p.copy(snoozes = mapOf("b@09:00" to d.atTime(9, 45))).nextWake(d.atTime(9, 30)))
        assertTrue(plan(m.copy(remind = false)).events(d).isEmpty())
        assertEquals(1, plan(b.copy(followUp = 0)).events(d).size)
        assertTrue(p.all(d).events(d).isEmpty())
        assertEquals(dayStart(d), plan(b.copy(times = listOf(t(4, 5)), lead = 30)).events(d).first().at)
    }

    @Test fun guardarYRestaurar() {
        val p = plan(a, b.copy(repeat = Repeat.WEEKDAYS, weekdays = setOf(2), archived = true)).mark(d, "a@09:00", Status.TAKEN, LocalDateTime.of(2026, 12, 22, 9, 3))
            .copy(redemptions = listOf(Redemption(1, d.atTime(8, 0))), celebrated = setOf(7), snoozes = mapOf("a@21:00" to d.atTime(21, 10)), prefs = Prefs(name = "Ana \"X\"", hat = "bow", phone = "5215512345678"))
        assertEquals(p, Codec.decode(Codec.encode(p)))
        for (bad in listOf("", "{}", "[]", "hola", "{\"v\":99}")) assertThrows(Exception::class.java) { Codec.decode(bad) }
    }

    @Test fun migraDatosDeLaVersion1() {
        val days = (0L..8).filter { it != 3L }.map { d.plusDays(it) }
        val v1 = """{"name":"Ana","start":"$d","totalDays":90,"prize":"helado","phone":"52155","claimed":1,"theme":"ROSADO",
            "meds":[{"id":"a","name":"Hierro","time":"09:00"}],"taken":{${days.joinToString(",") { "\"$it\":[\"a\"]" }}},"stamps":[${days.joinToString(",") { "\"$it\"" }}]}"""
        val p = Codec.decode(v1); val today = d.plusDays(8)
        assertEquals(8, p.streaks(today).total); assertEquals(5, p.streaks(today).current)
        assertEquals(1, p.cafesEarned(today)); assertEquals(0, p.cafes(today)) // el ya pedido no vuelve
        assertEquals(Palette.ROSADO, p.prefs.palette); assertEquals(Mode.LIGHT, p.prefs.mode); assertEquals("helado", p.prefs.prize)
        val empty = Codec.decode("""{"name":"","start":"$d","totalDays":90,"prize":"cafecito","phone":"","claimed":0,"meds":[{"id":"a","name":"Hierro","time":"09:00"}],"taken":{},"stamps":[]}""")
        assertEquals(1, empty.rollover(today).pending(today).size)
    }

    @Test fun textosSinDatosMedicos() {
        val p = plan(a, b).run(0, 5)
        assertEquals("¡Hoy completé todas mis tomas! Llevo 5 días de racha 🐱", p.dayMessage(d.plusDays(4)))
        assertEquals("¡Completé una semana y me gané un cafecito! ☕", prizeMessage(COFFEE))
        assertEquals("12:05 a. m.", formatTime(t(0, 5))); assertEquals("12:00 p. m.", formatTime(t(12)))
    }

    private fun lum(c: Int) = listOf(16 to .2126, 8 to .7152, 0 to .0722).sumOf { (s, k) ->
        val v = (c shr s and 255) / 255.0; k * if (v <= .03928) v / 12.92 else Math.pow((v + .055) / 1.055, 2.4) }
    private fun contrast(x: Int, y: Int) = listOf(lum(x), lum(y)).sorted().let { (it[1] + .05) / (it[0] + .05) }

    @Test fun todasLasPaletasSeLeen() {
        for (p in Palette.entries) for (l in listOf(true, false)) p.colors(l).run {
            for ((n, f, g) in listOf(Triple("t/slot", title, slot), Triple("x/slot", text, slot), Triple("x/bg", text, bg), Triple("x/card", text, card), Triple("main", onMain, main)))
                assertTrue("$p claro=$l $n ${contrast(f, g)}", contrast(f, g) >= 4.5)
        }
    }
}

class ReportTest {
    @Test fun accesoriosDeTemporada() {
        val santa = HATS.first { it.id == "santa" }; val bow = HATS.first { it.id == "bow" }
        val dec = LocalDate.of(2026, 12, 24); val mar = LocalDate.of(2027, 3, 1)
        assertTrue(santa.open(0, dec)); assertTrue(santa.open(0, LocalDate.of(2027, 1, 5))); assertFalse(santa.open(400, mar))
        assertEquals("En diciembre", santa.locked); assertEquals("Vuelve en diciembre", santa.how)
        assertFalse(bow.open(6, dec)); assertTrue(bow.open(7, mar))
    }

    @Test fun gatosPropios() {
        val a = CatLook("Nube", Pet.JAZZ, Fur.BLANCO, Eyes.AZUL); val b = CatLook("Coco", Pet.TIGER, Fur.CAFE, Eyes.MIEL)
        val q = Prefs().putCat(-1, a).putCat(-1, b)
        assertEquals("Coco", q.petName); assertEquals(1, q.mine); assertEquals("Padme", Prefs().petName)
        val p = Plan(start = LocalDate.of(2026, 12, 23), prefs = q.copy(phrases = listOf("Te amo", "¡Tú puedes!"), card = CardStyle(pet = Pet.MIO)))
        assertEquals(p, Codec.decode(Codec.encode(p)))
        // Editar no agrega; borrar otro gato no cambia el elegido; borrar el elegido vuelve a Padme.
        assertEquals("Coquito", q.putCat(1, b.copy(name = "Coquito")).petName)
        q.dropCat(0).let { assertEquals("Coco", it.petName); assertEquals(0, it.mine) }
        p.prefs.dropCat(1).let { assertEquals(Pet.PADME, it.pet); assertNull(it.card.pet); assertEquals(listOf(a), it.cats) }
        assertEquals(MAX_CATS, (1..9).fold(Prefs()) { x, _ -> x.putCat(-1, a) }.cats.size)
        // Datos de la 2.4, sin gatos ni frases.
        assertEquals(Prefs(), Codec.decode(Codec.encode(Plan(start = p.start)).replace("\"cats\"", "\"x\"").replace("\"mine\"", "\"y\"").replace("\"phrases\"", "\"z\"")).prefs)
    }
    @Test fun recoloreaSoloPelajeYOjos() {
        fun c(x: Long) = x.toInt()
        val t = CatLook("", Pet.TIGER, Fur.GRIS, Eyes.AZUL); val j = CatLook("", Pet.JAZZ, Fur.BLANCO, Eyes.VERDE)
        for (keep in listOf(0x00000000L, 0xFF101010, 0xFFFFF3DF, 0xFFE03030)) for (l in listOf(t, j)) assertEquals(c(keep), Recolor.map(c(keep), l)) // vacío, contorno, borde y corazón
        fun blue(x: Int) = (x and 255) > (x shr 16 and 255)
        assertTrue(blue(Recolor.map(c(0xFFEE9256), t))) // pelaje naranja a gris azulado
        assertTrue(Recolor.map(c(0xFF2C2729), j) and 255 > 190) // pelaje negro a blanco
        assertTrue((Recolor.map(c(0xFFF5B82E), j) shr 8 and 255) > (Recolor.map(c(0xFFF5B82E), j) shr 16 and 255)) // ojo ámbar a verde
    }
    @Test fun frasesPropias() {
        val d = LocalDate.of(2026, 12, 23); val dose = listOf(Dose("a", "Hierro", "", LocalTime.of(9, 0)))
        val q = Prefs(phrases = listOf("Te amo muchísimo, tómate la pastilla"))
        q.notice(dose, Kind.FIRST, 3).let { assertEquals("Padme: Te amo muchísimo, tómate la pastilla", it.title); assertTrue(it.long.startsWith("Te amo")); assertEquals("Hierro · 9:00 a. m.", it.short) }
        assertEquals("Padme: ¿Y tu toma?", q.notice(dose, Kind.FIRST, 0, true).title) // enojado usa las suyas
        assertNull(q.copy(privacy = true).phrase(0)); assertNull(q.copy(catMessages = false).phrase(0))
    }

    @Test fun premioFijoOElegido() {
        val d = LocalDate.of(2026, 12, 22); val at = d.atTime(9, 0)
        assertEquals("un cafecito", Prefs(prize = "postre").reward); assertEquals("premio", Prefs(pickPrize = true).reward)
        assertEquals("¡Completé una semana! Mi premio: una ida al cine 🎁", prizeMessage("ida al cine"))
        val p = Plan(start = d, bonusCafes = 2, prefs = Prefs(prize = "postre", pickPrize = true)).redeem(d, 0, at, "postre").redeem(d, 1, at)
        assertEquals(listOf("postre", COFFEE), p.redemptions.map { it.prize }); assertEquals(p, Codec.decode(Codec.encode(p)))
        // Datos de la 2.3: un premio propio se respeta y el café sigue siendo fijo.
        fun old(x: Plan) = Codec.decode(Codec.encode(x).replace("\"pickPrize\"", "\"x\"").replace("\"redemptionPrizes\"", "\"y\""))
        old(p).let { assertTrue(it.prefs.pickPrize); assertEquals(listOf("postre", "postre"), it.redemptions.map { r -> r.prize }) }
        assertFalse(old(p.copy(prefs = Prefs())).prefs.pickPrize)
    }

    @Test fun animoYCitas() {
        val d = LocalDate.of(2026, 12, 23); val now = d.atTime(9, 0)
        val dentist = Visit("v", VisitKind.VISIT, "Dentista", d.plusDays(1).atTime(10, 0), "Llevar radiografía")
        val refill = Visit("r", VisitKind.REFILL, "Hierro", d.minusDays(40).atTime(10, 0), leads = setOf(0), every = 30)
        val p = Plan(start = d).rollover(d).saveVisit(dentist).saveVisit(refill).feel(d, Feel(5, " Bien ")).feel(d.minusDays(1), Feel(2))
        assertEquals(listOf("r", "v"), p.visits.map { it.id }); assertEquals(listOf(0, 1, 0, 0, 1), p.feelCounts(d.minusDays(3), d)); assertEquals("Bien", p.feels[d]!!.note)
        assertEquals(p, Codec.decode(Codec.encode(p))); assertNull(p.feel(d, null).feels[d])
        assertEquals(d.atTime(10, 0), p.nextWake(now)) // un día antes de la cita
        assertEquals(d.plusDays(20).atTime(10, 0), p.finishVisit("r", now).visits.last().at); assertEquals(1, p.finishVisit("v", now).visits.size)
        Prefs().visitNotice(dentist, d).let { assertEquals("Dentista · Mañana, 10:00 a. m.", it.short); assertTrue(it.long.contains("radiografía")) }
        assertFalse("${Prefs(privacy = true).visitNotice(dentist, d)}".contains("Dentista"))
        assertFalse(Report.csv(p, d).contains("Bien"))
    }

    @Test fun idiomas() = try {
        val nine = LocalTime.of(21, 5); val d = LocalDate.of(2026, 12, 23)
        Lang.now = Lang.EN; assertEquals("9:05 PM", formatTime(nine)); assertEquals("Wednesday, December 23", d.format(DAY_DATE)); assertEquals("a coffee", Prefs().reward); assertEquals("blue", Palette.AZUL.label); assertEquals("All done today!", CardStyle().shownTitle)
        Lang.now = Lang.PT; assertEquals("21:05", formatTime(nine)); assertEquals("quarta-feira, 23 de dezembro", d.format(DAY_DATE)); assertEquals("Em dezembro", HATS.first { it.id == "santa" }.locked)
        assertEquals(8, MED_COLOR_NAMES.size); assertEquals(7, WEEK_LETTERS.length)
        assertEquals(listOf(Lang.ES, Lang.PT, Lang.EN), listOf("es-CL", "pt-PT", "fr").map { Lang.system(java.util.Locale.forLanguageTag(it)) })
        val p = Plan(start = d, prefs = Prefs(lang = Lang.PT)); assertEquals(Lang.PT, Codec.decode(Codec.encode(p)).prefs.lang)
    } finally { Lang.now = Lang.ES }

    @Test fun premioPersonalizable() {
        val d = LocalDate.of(2026, 12, 1); val key = "a@09:00"
        fun run(p: Plan, from: Int, to: Int) = (from..to).fold(p) { q, i -> val x = d.plusDays(i.toLong()); q.rollover(x).mark(x, key, Status.TAKEN, x.atTime(9, 1)) }
        val nine = run(Plan(listOf(Med("a", "A", listOf(LocalTime.of(9, 0)), d)), start = d), 0, 8); val today = d.plusDays(8)
        assertEquals(1, nine.cafes(today)); assertEquals(2, nine.cafeBoxes(today))
        val three = nine.setPrizeDays(today, 3) // conserva lo ganado y no regala premios por días viejos
        assertEquals(1, three.cafes(today)); assertEquals(0, three.cafeBoxes(today)); assertEquals(9, three.streaks(today).current)
        run(three, 9, 11).let { assertEquals(2, it.cafes(d.plusDays(11))); assertEquals(3, it.cafeBoxes(d.plusDays(11))) }
        val own = three.copy(prefs = three.prefs.putPrize(-1, Prize("Tarde de juegos", "game")))
        assertEquals("Tarde de juegos", own.prefs.reward); assertEquals(own, Codec.decode(Codec.encode(own)))
        assertEquals("Pizza", own.prefs.putPrize(0, Prize("Pizza", "pizza")).reward); assertEquals(COFFEE, own.prefs.dropPrize(0).fixed)
    }

    @Test fun mayusculasYFoto() {
        assertEquals(listOf("¡Miau! ya", "¿Y tú?", "+ Agregar", "Ñandú", "9:00 a. m.", "", "Élla"), listOf("¡miau! ya", "¿y tú?", "+ agregar", "ñandú", "9:00 a. m.", "", "élla").map { it.cap() })
        // Lo que escribe la persona se guarda tal cual.
        val style = CardStyle(Pet.LUKE, Mood.COFFEE, Palette.MUSGO, false, true, "lo LOGRÉ, Mi Amor", false, false, false, true, false)
        val p = Plan(start = LocalDate.of(2026, 12, 22), prefs = Prefs(name = "ana MARÍA", card = style))
        assertEquals(p, Codec.decode(Codec.encode(p)))
        assertEquals(CardStyle(), Codec.decode(Codec.encode(p).replace("\"card\"", "\"otra\"")).prefs.card)
    }

    @Test fun siFaltaUnaHayQueCompletarOtrosSiete() {
        val d = LocalDate.of(2026, 12, 1); val key = "a@09:00"
        var p = Plan(listOf(Med("a", "A", listOf(LocalTime.of(9, 0)), d)), start = d).rollover(d)
        fun day(n: Int) = d.plusDays(n.toLong())
        fun take(n: Int) { p = p.rollover(day(n)).mark(day(n), key, Status.TAKEN, day(n).atTime(9, 5)) }
        (0..5).forEach(::take)
        assertEquals(6, p.cafeBoxes(day(5)))
        p = p.rollover(day(6)).rollover(day(7)) // el día 7 no la tomó
        assertEquals(0, p.cafeBoxes(day(7))); assertTrue(p.streakLost(day(7)))
        (7..12).forEach(::take)
        assertEquals(6, p.cafeBoxes(day(12))); assertEquals(0, p.cafes(day(12))); assertFalse(p.streakLost(day(12)))
        take(13); assertEquals(7, p.cafeBoxes(day(13))); assertEquals(1, p.cafes(day(13)))
    }

    @Test fun seEnojaPorAtrasoYSeCortaLaRacha() {
        val d = LocalDate.of(2026, 12, 22); val key = "a@09:00"
        val first = Plan(listOf(Med("a", "A", listOf(LocalTime.of(9, 0)), d, followUp = 0)), start = d, bonusCafes = 1).rollover(d)
        assertEquals(Mood.COFFEE, first.mood(d, d.atTime(9, 59)))
        // Enojado gana al café, y se despierta para cambiar la cara aunque no haya segundo aviso.
        assertEquals(Mood.ANGRY, first.mood(d, d.atTime(10, 0)))
        assertEquals(d.atTime(10, 0), first.nextWake(d.atTime(9, 0)))
        assertEquals(Mood.COFFEE, first.mark(d, key, Status.TAKEN, d.atTime(10, 5)).mood(d, d.atTime(10, 6)))
        val skipped = first.mark(d, key, Status.SKIPPED, null)
        assertEquals(Mood.ANGRY, skipped.mood(d, d.atTime(9, 1))); assertEquals("Te saltaste una toma", skipped.complaint(d, d.atTime(12, 0)))
        assertNull(skipped.mark(d, key, Status.TAKEN, d.atTime(9, 5)).complaint(d, d.atTime(12, 0)))
        assertNull(skipped.rollover(d.plusDays(1)).complaint(d.plusDays(1), d.plusDays(1).atTime(8, 0)))
        assertTrue(first.prefs.notice(first.doses(d), Kind.FOLLOW_UP, 0, true).title.endsWith("¿Y tu toma?"))
        val next = d.plusDays(1); val third = d.plusDays(2)
        val streak = first.mark(d, key, Status.TAKEN, d.atTime(9, 5)).rollover(next)
        assertEquals(1, streak.streaks(next).current)
        assertEquals(0, streak.rollover(third).streaks(third).current)
    }

    @Test fun gatoYAvisos() {
        val d = LocalDate.of(2026, 12, 22); val nine = LocalTime.of(9, 0)
        val p = Plan(listOf(Med("a", "Hierro", listOf(nine), d, dose = "1 tableta"), Med("b", "Zinc", listOf(nine), d)), start = d, prefs = Prefs(pet = Pet.JAZZ)).rollover(d)
        assertEquals(Pet.JAZZ, Codec.decode(Codec.encode(p)).prefs.pet)
        // Una copia anterior a los cuatro gatos sigue con Padme.
        assertEquals(Pet.PADME, Codec.decode(Codec.encode(p).replace("\"pet\":\"JAZZ\",", "").replace(",\"pet\":\"JAZZ\"", "")).prefs.pet)
        val both = p.prefs.notice(p.doses(d), Kind.FIRST, 0)
        assertTrue(both.title.startsWith("Jazz: ")); assertTrue(both.short.startsWith("2 tomas")); assertTrue(both.long.contains("• Hierro · 1 tableta\n• Zinc"))
        val hidden = p.prefs.copy(privacy = true).notice(p.doses(d), Kind.FIRST, 0)
        assertEquals("Tienes 2 tomas pendientes", hidden.long); assertFalse("$hidden".contains("Hierro"))
        assertEquals(Mood.RESTING, p.rollover(d).copy(days = mapOf(d to emptyList())).mood(d))
        assertTrue(HEADS.size == 18 && HEADS.values.all { it.size == 16 })
    }

    @Test fun loQueEmpiezaMananaNoDeshaceElDia() {
        val d = LocalDate.of(2026, 12, 22); val nine = listOf(LocalTime.of(9, 0))
        val p = Plan(listOf(Med("a", "A", nine, d)), start = d).rollover(d).mark(d, "a@09:00", Status.TAKEN, d.atTime(9, 5)).saveMed(d, Med("b", "B", nine, d.plusDays(1)))
        assertTrue(p.isComplete(d)); assertEquals(2, p.rollover(d.plusDays(1)).doses(d.plusDays(1)).size)
    }

    @Test fun csvEscapaYMarcaEstados() {
        val d = LocalDate.of(2026, 12, 22)
        val p = Plan(listOf(Med("a", "=Hierro, \"X\"", listOf(LocalTime.of(9, 0)), d, dose = "1")), start = d).rollover(d).mark(d, "a@09:00", Status.TAKEN, d.atTime(9, 5)).rollover(d.plusDays(1))
        val rows = Report.csv(p, d.plusDays(2)).trim().split("\r\n")
        assertEquals("2026-12-22,\"'=Hierro, \"\"X\"\"\",1,09:00,2026-12-22 09:05,Tomada", rows[1])
        assertTrue(rows[2].endsWith(",09:00,,Sin registrar"))
    }
}
