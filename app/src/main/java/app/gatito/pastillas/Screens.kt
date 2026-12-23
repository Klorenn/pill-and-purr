package app.gatito.pastillas

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Build
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

// ---------------------------------------------------------------- Inicio

fun MainActivity.home(box: LinearLayout) {
    val fresh = plan.meds.isEmpty() && plan.days.values.all { l -> l.all { it.status == Status.PENDING } }
    if (fresh) welcome(box) else today(box)
}

/** Primera vez: elegir gato y agregar una toma. El widget se propone después, en Inicio. */
private fun MainActivity.welcome(box: LinearLayout) = ui.run {
    box.addView(text("¡Hola!", 32f, t.title, true))
    box.addView(text("Te ayudo a recordar tus tomas. Son dos pasos.", 16f), lp(top = 2))
    card(box, "1. Elige quién te acompaña") { catPicker(this) }
    card(box, "2. Dime qué tomas y a qué hora") {
        addView(button("agregar mi primera toma") { editMed(null) })
        addView(text("${plan.prefs.petName} te avisará cuando toque.", 13.5f, center = true), lp(top = 8))
    }
    box.addView(button("ya tengo una copia de seguridad", false) { pickBackup() }, lp(top = 12))
}

fun MainActivity.catPicker(box: LinearLayout) = ui.run {
    val q = plan.prefs
    fun card(pet: Pet, name: String, detail: String, on: Boolean, look: CatLook? = null, pick: () -> Unit) = tap(column(10).apply {
        gravity = Gravity.CENTER; isSelected = on
        addView(CatView(a, pet, Mood.NEUTRAL, null, null, on && q.animations, look), lp(h = 104))
        addView(text(name, 16f, if (on) t.onMain else t.title, true, true), lp(top = 6)); addView(text(detail.cap(), 12.5f, if (on) t.onMain else t.text, center = true), lp())
    }, if (on) t.main else t.slot, "$name, $detail${if (on) ", elegido" else ""}", pick)
    fun edit(i: Int) = startActivity(android.content.Intent(this@catPicker, CatActivity::class.java).putExtra("index", i))
    val cards = PETS.map { x -> card(x, x.label, x.look, x == q.pet) { if (x != q.pet) prefs { copy(pet = x) } } } +
        q.cats.mapIndexed { i, x -> val on = q.pet == Pet.MIO && q.mine == i
            card(Pet.MIO, x.name, if (on) "toca para editar" else "tu gato", on, x) { if (on) edit(i) else prefs { copy(pet = Pet.MIO, mine = i) } } } +
        if (q.cats.size < MAX_CATS) listOf(tile(PrizeIcons.pencil, "Crea tu gato", "Pelaje, ojos y nombre") { edit(-1) }) else emptyList()
    box.addView(tiles(cards), lp())
}

private val PURRS = listOf("Prrr… prrr…", "¡Más, más!", "Justo ahí, detrás de la oreja", "¡Miau! Te quiero")

private fun MainActivity.today(box: LinearLayout) = ui.run {
    val today = Store.today(); val s = plan.streaks(today); val doses = plan.doses(today)
    val taken = doses.count { it.status == Status.TAKEN }; val cafes = plan.cafes(today); val complete = plan.isComplete(today)
    box.addView(text(today.format(DAY_DATE).cap(), 14f))
    box.addView(text(if (plan.prefs.name.isBlank()) "¡Hola!" else "Hola, ${plan.prefs.name}", 28f, t.title, true))

    if (plan.activeMeds.isNotEmpty() && !Reminders.enabled(a)) card(box, "Tus avisos están apagados") {
        addView(text("Sin permiso, ${plan.prefs.petName} no puede avisarte a la hora.", 14f)); addView(button("activar avisos") { if (Build.VERSION.SDK_INT >= 33 && shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS)) askNotifications() else openSettings(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS) }, lp(top = 10))
    }
    card(box) {
        val (hat, prop) = Cat.worn(plan, s.best); val says = text("", 14f, center = true); var pats = 0
        addView(CatView(a, plan.prefs.pet, plan.mood(today), hat, prop, plan.prefs.animations).apply {
            contentDescription = "${plan.prefs.petName}. Acariciar"
            setOnClickListener {
                performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                // Enojado no se deja: primero la toma.
                if (plan.mood(today) == Mood.ANGRY) says.text = "Grrr… primero tu toma" else { purr(); says.text = PURRS[pats++ % PURRS.size] }
            }
        }, lp(h = 180))
        addView(text(plan.prefs.petName, 18f, t.title, true, true), lp(top = 6))
        says.text = when {
            plan.activeMeds.isEmpty() -> "Cuéntame qué tomas y te acompaño"
            complete -> "¡Completaste todo por hoy!"
            plan.complaint(today) != null -> plan.complaint(today)!!
            cafes > 0 -> if (cafes == 1) "Tienes un ${plan.prefs.reward} esperándote" else "Tienes $cafes premios esperándote"
            doses.isEmpty() -> "Hoy no hay tomas programadas"
            else -> plan.prefs.phrase(today.dayOfYear) ?: "Aquí te espero, sin prisa"
        }
        addView(says.apply { textSize = 15f }, lp(top = 2))
        val l = levelFor(s.total)
        addView(row().apply {
            contentDescription = "Nivel ${l.number}, ${l.xp} de ${l.needed} puntos"
            addView(text("Nivel ${l.number}", 13f, t.title, true)); addView(meter(l.xp / l.needed.toFloat()), lp(0, 10, 1f, start = 10)); addView(text("${l.xp}/${l.needed}", 12f), lp(WRAP_CONTENT, start = 10))
        }, lp(top = 10))
    }

    card(box, if (doses.isEmpty()) "Hoy" else "Hoy: $taken de ${doses.size}") {
        if (doses.isNotEmpty()) addView(image(Art(t, d).progress(doses)).apply { scaleType = android.widget.ImageView.ScaleType.FIT_XY }, lp(h = 10))
        doses.forEach { addView(doseRow(today, it), lp(top = 8)) }
        if (doses.isNotEmpty() && plan.days.values.none { l -> l.any { it.status == Status.TAKEN } }) addView(text("Toca el cuadro cuando te la tomes. Toca el nombre para más opciones.", 13.5f), lp(top = 8))
        if (complete) addView(button("compartir mi logro") { startActivity(android.content.Intent(this@today, CardActivity::class.java)) }, lp(top = 12))
        if (plan.overdue(today, java.time.LocalDateTime.now()).isNotEmpty())
            addView(button("avisarle a ${plan.prefs.contact.ifBlank { "mi pareja" }}") { try { Share.help(this@today) } catch (_: Exception) { problem("No se pudo abrir WhatsApp.") } }, lp(top = 12))
        addView(button("+ agregar medicamento", false) { editMed(null) }, lp(top = 10))
    }

    if (plan.prefs.widgetTip && plan.activeMeds.isNotEmpty() && !hasWidget()) card(box, "Ponlo en tu pantalla de inicio") {
        addView(text("Así marcas tus tomas con un toque, sin abrir la app.", 14f))
        addView(button("poner el widget") { pinWidget(PillWidget::class.java) }, lp(top = 10))
        addView(button("ahora no", false) { prefs { copy(widgetTip = false) } }, lp(top = 6))
    }

    plan.activeMeds.filter { it.isLow }.forEach { m ->
        box.addView(tap(row().apply { setPadding(dp(14), dp(12), dp(14), dp(12)); addView(icon(MED_ICONS[m.icon].second, 24, MED_COLORS[m.color]), lp(24, 24))
            addView(text("${if (m.stock == 1) "Queda" else "Quedan"} ${m.stock} de ${m.name}. Toca para actualizar.", 14f, t.title), lp(0, weight = 1f, start = 10)) }, t.slot) { editMed(m.id) }, lp(top = 12))
    }

    card(box, "Racha de ${plural(s.current, "día", "días")}") { cafeProgress(this); if (cafes > 0) addView(button("canjear mi ${plan.prefs.reward}") { redeem() }, lp(top = 10)) }
    card(box, "Día ${plan.goalDay(today)} de ${plan.goalDays}") { addView(image(Art(t, d).dots(plan.goalDots(today)), "${plan.goalDots(today).count { it }} días completos de ${plan.goalDays}"), lp()) }
}

private fun MainActivity.meter(v: Float) = View(this).apply {
    val t = ui.t
    background = object : android.graphics.drawable.Drawable() {
        val p = android.graphics.Paint()
        override fun draw(c: android.graphics.Canvas) { p.color = t.slot; c.drawRect(bounds, p); p.color = t.lit; c.drawRect(0f, 0f, bounds.width() * v.coerceIn(0f, 1f), bounds.height().toFloat(), p) }
        override fun setAlpha(a: Int) {}
        override fun setColorFilter(f: android.graphics.ColorFilter?) {}
        @Deprecated("Deprecated in Java") override fun getOpacity() = android.graphics.PixelFormat.OPAQUE
    }
}

private fun MainActivity.cafeProgress(box: LinearLayout) = ui.run {
    val today = Store.today(); val n = plan.cafeBoxes(today)
    box.addView(image(Art(t, d).boxes(n, plan.cafes(today)), "$n de $DAYS_PER_CAFE días"), lp())
    box.addView(text(if (n == DAYS_PER_CAFE) "¡Siete días seguidos!" else if (plan.streakLost(today)) "Se cortó la racha. Completa 7 días seguidos para ganar tu ${plan.prefs.reward}." else "${if (n == DAYS_PER_CAFE - 1) "Falta" else "Faltan"} ${plural(DAYS_PER_CAFE - n, "día", "días")} para el siguiente ${plan.prefs.reward}", 14f), lp(top = 6))
}

private fun MainActivity.redeem() {
    fun failed() = ui.problem("No se pudo abrir WhatsApp. Tu ${plan.prefs.reward} sigue disponible.")
    try { Share.redeem(this, plan.redemptions.size) { failed() } } catch (_: Exception) { failed() }
}

fun MainActivity.doseRow(day: LocalDate, x: Dose): View = ui.run {
    val med = plan.meds.firstOrNull { it.id == x.medId }
    val state = when (x.status) { Status.TAKEN -> x.at?.let { "tomada ${formatTime(it.toLocalTime())}" } ?: "tomada"; Status.SKIPPED -> "omitida"; else -> if (day < Store.today()) "sin registrar" else "pendiente" }
    row().apply {
        background = box(t.slot)
        addView(tap(row().apply {
            setPadding(dp(12), dp(9), dp(4), dp(9))
            addView(icon(MED_ICONS[med?.icon ?: 0].second, 28, MED_COLORS[med?.color ?: 0]), lp(28, 28))
            addView(column().apply {
                addView(text(x.name, 16f, t.title).apply { typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL) })
                addView(text(listOf(formatTime(x.time), x.amount, state).filter { it.isNotBlank() }.joinToString(" · "), 13f))
            }, lp(0, weight = 1f, start = 11))
        }, t.slot, "${x.name}, ${formatTime(x.time)}, $state. Editar registro") { doseMenu(day, x) }, lp(0, weight = 1f))
        val undo = x.status != Status.PENDING
        addView(tap(LinearLayout(a).apply { gravity = Gravity.CENTER; addView(image(Art(t, d).status(x.status, dp(30))), lp(30, 30)) }, t.slot, if (undo) "Deshacer ${x.name}" else "Marcar ${x.name} como tomada") {
            if (day == Store.today()) { Reminders.cancel(a, x.key); change { it.mark(day, x.key, if (undo) Status.PENDING else Status.TAKEN, LocalDateTime.now().withNano(0)) } } else doseMenu(day, x)
        }, lp(54, 54))
    }
}

/** Corrige un registro: hora real, omitida o pendiente. */
fun MainActivity.doseMenu(day: LocalDate, x: Dose) {
    val today = day == Store.today(); val now = LocalDateTime.now().withNano(0); val planned = momentOf(day, x.time)
    fun set(s: Status, at: LocalDateTime? = null) { Reminders.cancel(this, x.key); change { it.mark(day, x.key, s, at) } }
    val options = buildList<Pair<String, () -> Unit>> {
        if (today) add("La tomé ahora" to { set(Status.TAKEN, now) })
        if (planned <= now) add("La tomé a las ${formatTime(x.time)}" to { set(Status.TAKEN, planned) })
        add("La tomé a otra hora…" to {
            val t = (x.at ?: if (today) now else planned).toLocalTime()
            TimePickerDialog(this@doseMenu, { _, h, m ->
                val at = momentOf(day, LocalTime.of(h, m))
                if (at > LocalDateTime.now()) toast("Esa hora todavía no llega") else set(Status.TAKEN, at)
            }, t.hour, t.minute, false).show()
        })
        if (x.status != Status.SKIPPED) add("Omitida" to { set(Status.SKIPPED) })
        plan.meds.firstOrNull { it.id == x.medId }?.let { m -> add("Editar ${m.name}…" to { editMed(m.id) }) }
        if (x.status != Status.PENDING) add((if (today) "Dejar pendiente" else "Quitar el registro") to { set(Status.PENDING) })
    }
    AlertDialog.Builder(this).setTitle("${x.name} · ${formatTime(x.time)}").setItems(options.map { it.first }.toTypedArray()) { _, i -> options[i].second() }.show()
}

// ---------------------------------------------------------------- Calendario

fun MainActivity.calendar(box: LinearLayout) = ui.run {
    val today = Store.today(); val s = plan.streaks(today); val (from, to) = monthOf(month)
    box.addView(text("Calendario", 28f, t.title, true))
    card(box) {
        addView(row().apply {
            addView(chip("‹", false) { month = month.minusMonths(1); render(true) }.apply { contentDescription = "Mes anterior" }, lp(48, 44))
            addView(text(month.format(MONTH_DATE).cap(), 18f, t.title, true, true), lp(0, weight = 1f))
            addView(chip("›", false) { if (month.plusMonths(1) <= today) { month = month.plusMonths(1); render(true) } }.apply { contentDescription = "Mes siguiente"; alpha = if (month.plusMonths(1) <= today) 1f else .4f }, lp(48, 44))
        })
        addView(row().apply { WEEK_LETTERS.forEach { addView(text("$it", 12f, center = true), lp(0, weight = 1f)) } }, lp(top = 10))
        var day = weekOf(from).first
        while (day <= to) {
            addView(row().apply { repeat(7) { addView(if (day.month == from.month) dayCell(day, today) else View(a), lp(0, 42, 1f)); day = day.plusDays(1) } }, lp(top = 3))
        }
        addView(text("Relleno: día completo. Borde: parcial. Toca un día para verlo o corregirlo.", 12.5f), lp(top = 10))
    }
    val m = plan.summary(from, to, today)
    fun stat(value: String, label: String) = column(12).apply { background = box(t.card); addView(text(value, 24f, t.title, true)); addView(text(label, 13f)) }
    fun pair(x: View, y: View) = box.addView(row().apply { addView(x, lp(0, weight = 1f)); addView(y, lp(0, weight = 1f, start = 10)) }, lp(top = 10))
    pair(stat("${s.current}", "Racha actual"), stat("${s.best}", "Racha más larga"))
    pair(stat("${s.total}", "Días completados"), stat(m.percent?.let { "$it %" } ?: "—", "Cumplimiento del mes"))

    card(box, "Resumen") {
        addView(choice(listOf("Semana" to 0, "Mes" to 1, "Año" to 2), period) { period = it; render(true) })
        val (x, y) = when (period) { 0 -> weekOf(today); 1 -> from to to; else -> yearOf(month) }
        val r = plan.summary(x, y, today)
        addView(text(when (period) { 0 -> "Esta semana"; 1 -> month.format(MONTH_DATE).cap(); else -> "${month.year}" } + ": ${r.percent?.let { "$it %" } ?: "sin datos"}", 17f, t.title, true), lp(top = 12))
        addView(text("${plural(r.completeDays, "día completo", "días completos")} · ${plural(r.taken, "toma", "tomas")} · ${plural(r.skipped, "omitida", "omitidas")} · ${r.missed} sin registrar", 13.5f), lp(top = 3))
        addView(bars(when (period) {
            0 -> (0L..6).map { x.plusDays(it) }.map { "${WEEK_LETTERS[it.dayOfWeek.value - 1]}" to plan.summary(it, it, today).percent }
            1 -> (1..to.dayOfMonth step 7).map { n -> val e = minOf(n + 6, to.dayOfMonth); "$n–$e" to plan.summary(from.withDayOfMonth(n), from.withDayOfMonth(e), today).percent }
            else -> (1..12).map { n -> val q = monthOf(LocalDate.of(month.year, n, 1)); "EFMAMJJASOND"[n - 1].toString() to plan.summary(q.first, q.second, today).percent }
        }), lp(top = 12))
    }
    card(box, "Horarios que más se te pasan") {
        val f = plan.forgotten(from, to, today)
        if (f.isEmpty()) addView(text("Ninguno este mes.", 14f)) else f.forEach { addView(text("${formatTime(it.time)}: ${it.missed} de ${it.total} sin registrar", 15f, t.title), lp(top = 3)) }
        if (f.isNotEmpty()) addView(text("Quizá te ayude mover el aviso en esos horarios.", 13f), lp(top = 6))
    }
    card(box, "Exportar") {
        addView(button("informe del mes en PDF") { exportPdf() }); addView(button("historial en CSV", false) { exportCsv() }, lp(top = 8))
        addView(text("Estos archivos incluyen los nombres de tus medicamentos.", 12.5f), lp(top = 8))
    }
}

fun MainActivity.exportPdf() { val p = plan; val m = month; export("pill-and-purr-${m.format(DateTimeFormatter.ofPattern("yyyy-MM"))}.pdf", "application/pdf") { Report.pdf(p, m, Store.today(), it) } }
fun MainActivity.exportCsv() { val p = plan; export("pill-and-purr-historial.csv", "text/csv") { it.write(Report.csv(p, Store.today()).toByteArray()) } }

private fun MainActivity.dayCell(day: LocalDate, today: LocalDate): View = ui.run {
    val l = plan.days[day].orEmpty(); val done = plan.isComplete(day); val some = l.any { it.status == Status.TAKEN }
    val cell = text("${day.dayOfMonth}", 14f, if (done) t.bg else if (day > today) t.off else t.title, day == today, true)
    if (day <= today) tap(cell, 0, "${day.format(DAY_DATE)}, ${if (l.isEmpty()) "sin tomas" else if (done) "completo" else "${l.count { it.status == Status.TAKEN }} de ${l.size}"}") { dayDialog(day) }
    val inner = when { done -> box(t.lit); some -> box(t.card, t.lit); l.isNotEmpty() && day < today -> box(t.slot); day == today -> box(t.card, t.off); else -> null }
    cell.background = inner?.let { android.graphics.drawable.InsetDrawable(it, dp(2)) }
    cell
}

private fun MainActivity.dayDialog(day: LocalDate) {
    val l = plan.doses(day)
    val b = AlertDialog.Builder(this).setTitle(day.format(DAY_DATE).cap()).setNegativeButton("Cerrar", null)
    if (l.isEmpty()) b.setMessage("No había tomas programadas.").show() else b.setItems(l.map { x ->
        "${x.name} · ${formatTime(x.time)}\n" + when (x.status) { Status.TAKEN -> "Tomada" + (x.at?.let { " a las ${formatTime(it.toLocalTime())}" } ?: ""); Status.SKIPPED -> "Omitida"; else -> if (day < Store.today()) "Sin registrar" else "Pendiente" }
    }.toTypedArray()) { _, i -> doseMenu(day, l[i]) }.show()
}

// ---------------------------------------------------------------- Recompensas

fun MainActivity.rewards(box: LinearLayout) = ui.run {
    val today = Store.today(); val s = plan.streaks(today); val cafes = plan.cafes(today); val (hat, prop) = Cat.worn(plan, s.best)
    box.addView(text("Recompensas", 28f, t.title, true))
    card(box) {
        addView(CatView(a, plan.prefs.pet, plan.mood(today), hat, prop, plan.prefs.animations), lp(h = 190))
        addView(text(if (cafes > 0) plural(cafes, "${plan.prefs.reward} disponible", "premios disponibles") else "Tu siguiente ${plan.prefs.reward} viene en camino", 20f, t.title, true, true), lp(top = 8))
        cafeProgress(this)
        if (cafes > 0) addView(button("canjear por WhatsApp") { redeem() }, lp(top = 12))
        if (plan.prefs.phone.isBlank()) addView(setting("¿Quién te lo invita?", "Elegir contacto") { pickContact() }, lp(top = 10))
        addView(text("Ganas uno por cada 7 días seguidos con todas tus tomas. Si falta una, la racha se corta y las casillas vuelven a cero. Los que ya ganaste se quedan.", 13f), lp(top = 10))
    }
    card(box, "Tu premio cada 7 días") {
        val pick = plan.prefs.pickPrize
        addView(tiles(listOf(
            tile(PrizeIcons.coffee, "Siempre café", "Un cafecito cada semana", !pick) { if (pick) prefs { copy(pickPrize = false) } },
            tile(PrizeIcons.gift, "Elegir premio", "Decides al canjear", pick) { if (!pick) prefs { copy(pickPrize = true) } },
        )), lp())
        if (pick) {
            addView(text("Puedes elegir entre estos o escribir otro:", 13f), lp(top = 12))
            addView(row().apply { PRIZES.forEach { addView(image(Pixel.sticker(PrizeIcons.of(it), dp(40)), it.cap()), lp(0, 40, 1f)) } }, lp(top = 6))
        }
    }
    card(box, "Accesorios") {
        fun shelf(title: String, list: List<Accessory>, now: String, pick: (String) -> Unit) {
            addView(text(title, 14f), lp(top = 4))
            addView(chips(*(listOf(chip("ninguno", now.isEmpty()) { pick("") }) + list.map { x ->
                val open = x.open(s.best, today)
                tap(column(8).apply { gravity = Gravity.CENTER; addView(image(Pixel.bitmap(x.sprite, dp(44), t.title)).apply { alpha = if (open) 1f else .35f }, lp(44, 44)); addView(text(if (open) x.label.cap() else x.locked, 12f, if (now == x.id) t.onMain else t.title, center = true), lp(WRAP_CONTENT, top = 4)) },
                    if (now == x.id) t.main else t.slot, if (open) x.label else "${x.label}. ${x.how}") { if (open) pick(x.id) else toast(x.how) }
            }).toTypedArray()), lp(top = 4))
        }
        shelf("De temporada", HATS.filter { it.months.isNotEmpty() }.sortedByDescending { it.open(s.best, today) }, hat?.id ?: "") { prefs { copy(hat = it) } }
        shelf("Sombreros", HATS.filter { it.months.isEmpty() }, hat?.id ?: "") { prefs { copy(hat = it) } }
        shelf("Decoración", PROPS, prop?.id ?: "") { prefs { copy(prop = it) } }
    }
    card(box, "Logros") {
        MILESTONES.forEach { n ->
            val ok = s.best >= n
            addView(row().apply {
                contentDescription = "$n días seguidos, ${if (ok) "logrado" else "llevas ${s.best}"}"
                addView(image(Art(t, d).status(if (ok) Status.TAKEN else Status.PENDING, dp(24))), lp(24, 24))
                addView(text("$n días seguidos", 15f, t.title), lp(0, weight = 1f, start = 10)); addView(text(if (ok) "¡Logrado!" else "${s.best} de $n", 13f), lp(WRAP_CONTENT))
            }, lp(top = 8))
        }
    }
    card(box, "Historial de canjes") {
        if (plan.redemptions.isEmpty()) addView(text("Aquí verás tus canjes.", 14f))
        plan.redemptions.reversed().forEach { addView(row().apply { addView(image(Pixel.sticker(PrizeIcons.of(it.prize), dp(36))), lp(36, 36)); addView(column().apply { addView(text(it.prize.cap(), 15f, t.title)); addView(text(it.at.toLocalDate().format(LONG_DATE), 12.5f)) }, lp(0, weight = 1f, start = 10)) }, lp(top = 8)) }
        if (plan.redemptions.isNotEmpty()) addView(button("volver a enviar el último mensaje", false) { Share.resend(this@rewards) }, lp(top = 12))
    }
}

// ---------------------------------------------------------------- Configuración

fun MainActivity.settings(box: LinearLayout) = ui.run {
    val today = Store.today(); val q = plan.prefs; val best = plan.streaks(today).best
    fun section(title: String, summary: String, fill: LinearLayout.() -> Unit) = section(box, title, summary, opened == title, { opened = if (opened == title) null else title; render(true) }, fill)
    fun LinearLayout.put(v: View, top: Int = 6) = addView(v, lp(top = top))
    box.addView(text("Configuración", 28f, t.title, true))
    card(box, "Tu gato") { catPicker(this) }
    card(box, "Medicamentos y suplementos") {
        fun line(m: Med) = tap(row().apply {
            setPadding(dp(12), dp(10), dp(12), dp(10)); addView(icon(MED_ICONS[m.icon].second, 28, MED_COLORS[m.color]), lp(28, 28))
            addView(column().apply { addView(text(listOf(m.name, m.dose).filter { it.isNotBlank() }.joinToString(" · "), 16f, t.title)); addView(text(m.scheduleText().cap() + (m.stock?.let { if (it == 1) " · queda 1" else " · quedan $it" } ?: ""), 13f)) }, lp(0, weight = 1f, start = 11))
            alpha = if (m.archived) .65f else 1f
        }, t.slot) { editMed(m.id) }
        plan.activeMeds.forEach { put(line(it)) }
        put(button("agregar") { editMed(null) }, 10)
        val old = plan.meds.filter { it.archived }
        if (old.isNotEmpty()) { put(text("Archivados", 14f), 14); old.forEach { put(line(it)) } }
    }
    section("Tú y tu contacto", listOf(q.name, q.contact).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "nombre, WhatsApp y meta" }) {
        put(setting("Nombre", q.name.ifBlank { "Agregar" }) { ask("¿Cómo te llamas?", q.name, "Tu nombre", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS) { prefs { copy(name = it) } } })
        put(setting("Contacto favorito", q.contact.ifBlank { "Elegir" }) { pickContact() })
        put(setting("WhatsApp", if (q.phone.isBlank()) "Agregar" else "+${q.phone}") { askPhone() })
        put(setting("Meta", plural(plan.goalDays, "día", "días")) { ask("¿De cuántos días es tu meta?", "${plan.goalDays}", "90", InputType.TYPE_CLASS_NUMBER, { if ((it.toIntOrNull() ?: 0) in 1..366) null else "Entre 1 y 366" }) { v -> change { it.copy(goalDays = v.toInt()) } } })
        put(setting("Primer día de la meta", plan.start.format(LONG_DATE)) { DatePickerDialog(this@settings, { _, y, m, d -> change { it.copy(start = LocalDate.of(y, m + 1, d)) } }, plan.start.year, plan.start.monthValue - 1, plan.start.dayOfMonth).show() })
    }
    section("Apariencia", listOf(when (q.mode) { Mode.AUTO -> "automático"; Mode.LIGHT -> "claro"; else -> "oscuro" }, q.palette.label).joinToString(" · ")) {
        put(choice(listOf("Automático" to Mode.AUTO, "Claro" to Mode.LIGHT, "Oscuro" to Mode.DARK), q.mode) { prefs { copy(mode = it) } }, 0)
        put(chips(*Palette.entries.map { x ->
            val open = best >= x.days; val k = x.colors(t.light)
            tap(text(if (open) x.label.cap() else "${x.label.cap()}\n${x.days} días", 13f, k.title, center = true).apply { setPadding(dp(12), dp(6), dp(12), dp(6)); minHeight = dp(50); alpha = if (open) 1f else .55f }, k.bg,
                if (open) "Paleta ${x.label}" else "Paleta ${x.label}, se desbloquea con ${x.days} días seguidos") { if (open) prefs { copy(palette = x) } else toast("Se desbloquea con ${x.days} días seguidos") }
                .apply { background = box(k.bg, if (x == q.palette) t.title else t.off) }
        }.toTypedArray()), 10)
        put(toggle("Animaciones", q.animations) { prefs { copy(animations = it) } }, 10)
    }
    section("Foto para compartir", "Gato, fondo, título y qué mostrar") {
        put(button("personalizar mi foto") { startActivity(android.content.Intent(this@settings, CardActivity::class.java)) }, 0)
    }
    section("Widget", "tamaño, transparencia y qué muestra") {
        put(toggle("Mostrar a ${q.petName}", q.widgetCat, "El tamaño chico siempre muestra a tu gato") { prefs { copy(widgetCat = it) } }, 0)
        put(toggle("Mostrar casillas del café", q.widgetCafes, "En el tamaño grande") { prefs { copy(widgetCafes = it) } })
        put(toggle("Ocultar nombres", q.hideNames, "Verás «Toma 1», «Toma 2»…") { prefs { copy(hideNames = it) } })
        put(text("Opacidad del fondo", 14f), 10)
        put(choice(listOf(100, 85, 70, 50).map { "$it %" to it }, q.widgetOpacity) { prefs { copy(widgetOpacity = it) } })
        put(text("Poner en mi pantalla", 14f), 12)
        put(chips(*listOf("chico" to SmallWidget::class.java, "mediano" to MediumWidget::class.java, "grande" to PillWidget::class.java).map { (s, k) -> chip(s, false) { pinWidget(k) } }.toTypedArray()))
    }
    section("Avisos y privacidad", if (q.privacy) "privacidad activada" else "mensajes y nombres ocultos") {
        put(toggle("Mensajes de ${q.petName}", q.catMessages, "En las notificaciones") { prefs { copy(catMessages = it) } }, 0)
        put(toggle("Modo de privacidad", q.privacy, "Oculta nombres en widget y avisos, y bloquea capturas de la app") { prefs { copy(privacy = it) } })
    }
    section("Mensajes de ${q.petName}", if (q.phrases.isEmpty()) "escribe frases para tus avisos" else plural(q.phrases.size, "frase tuya", "frases tuyas")) {
        put(text("${q.petName} las dirá en los avisos, el widget y el inicio. Por ejemplo: «Te amo, tómate la pastilla».", 13f), 0)
        fun write(i: Int) = ask(if (i < 0) "Nueva frase" else "Editar frase", q.phrases.getOrElse(i) { "" }, "Escribe algo lindo", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, { if (i < 0 && it.isBlank()) "Escribe una frase" else if (it.length > 80) "Máximo 80 letras" else null }) { v ->
            prefs { copy(phrases = if (i < 0) phrases + v else phrases.toMutableList().also { if (v.isBlank()) it.removeAt(i) else it[i] = v }) } }
        q.phrases.forEachIndexed { i, x -> put(tap(text(x, 15f, t.title).apply { setPadding(dp(12), dp(12), dp(12), dp(12)) }, t.slot, "$x. Editar") { write(i) }) }
        if (q.phrases.isNotEmpty()) put(text("Toca una para cambiarla; déjala vacía para quitarla.", 12.5f))
        if (q.phrases.size < MAX_PHRASES) put(button("agregar una frase") { write(-1) }, 10)
        if (q.phrases.isNotEmpty() && (q.privacy || !q.catMessages)) put(text(if (q.privacy) "Con el modo de privacidad no se muestran." else "Activa «Mensajes de ${q.petName}» en Avisos y privacidad para verlas.", 12.5f))
    }
    val checks = Reminders.checks(a)
    section("¿Llegan mis avisos?", if (checks.all { it.ok }) "todo en orden" else "hay algo por revisar") {
        checks.forEachIndexed { i, x -> put(tap(row().apply {
            minimumHeight = dp(48); setPadding(dp(12), dp(8), dp(12), dp(8))
            addView(column().apply { addView(text(x.title, 15f, t.title)); addView(text(if (x.ok) "Bien" else x.fix, 12.5f)) }, lp(0, weight = 1f))
            addView(image(Art(t, d).status(if (x.ok) Status.TAKEN else Status.PENDING, dp(26))), lp(26, 26, start = 10))
        }, t.slot, "${x.title}. ${if (x.ok) "Bien" else x.fix}") { openSettings(x.settings) }, if (i == 0) 0 else 6) }
        put(button("mandar un aviso de prueba") { Reminders.test(a); toast("Cierra la app: llega en unos 10 segundos") }, 10)
        put(text("Si no llega, busca Pill & Purr en los ajustes de batería de tu teléfono: déjala sin restricciones y permite que se inicie sola. En Xiaomi, Huawei, Oppo y Samsung suele hacer falta.", 12.5f), 10)
    }
    section("Copia de seguridad", "guardar o restaurar") {
        put(button("guardar copia de seguridad", false) { val raw = Codec.encode(plan); export("pill-and-purr-copia-$today.json", "application/json") { it.write(raw.toByteArray()) } }, 0)
        put(button("restaurar una copia", false) { pickBackup() })
        put(text("Todo se guarda solo en este teléfono. Las copias no están cifradas: guárdalas en un lugar seguro.", 12.5f), 10)
    }
    box.addView(text("Pill & Purr registra hábitos. No recomienda medicamentos ni cambia dosis. Si olvidas una toma, no tomes de más para recuperar la racha: consulta tu receta o a tu médico.", 13f), lp(top = 18))
}
