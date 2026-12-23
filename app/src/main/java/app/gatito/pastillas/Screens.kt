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
    box.addView(text(tr("¡Hola!", "Hi there!", "Olá!"), 32f, t.title, true))
    box.addView(text(tr("Te ayudo a recordar tus tomas. Son dos pasos.", "I'll help you remember your doses. Just two steps.", "Eu ajudo você a lembrar das suas doses. São dois passos."), 16f), lp(top = 2))
    card(box, tr("1. Elige quién te acompaña", "1. Choose your companion", "1. Escolha quem acompanha você")) { catPicker(this) }
    card(box, tr("2. Dime qué tomas y a qué hora", "2. Tell me what you take and when", "2. Diga o que você toma e a que horas")) {
        addView(button(tr("agregar mi primera toma", "add my first dose", "adicionar minha primeira dose")) { editMed(null) })
        addView(text(tr("${plan.prefs.petName} te avisará cuando toque.", "${plan.prefs.petName} will remind you when it's time.", "${plan.prefs.petName} vai avisar quando for a hora."), 13.5f, center = true), lp(top = 8))
    }
    box.addView(button(tr("ya tengo una copia de seguridad", "I already have a backup", "já tenho um backup"), false) { pickBackup() }, lp(top = 12))
}

fun MainActivity.catPicker(box: LinearLayout) = ui.run {
    val q = plan.prefs
    fun card(pet: Pet, name: String, detail: String, on: Boolean, look: CatLook? = null, pick: () -> Unit) = tap(column(10).apply {
        gravity = Gravity.CENTER; isSelected = on
        addView(CatView(a, pet, Mood.NEUTRAL, null, null, on && q.animations, look), lp(h = 104))
        addView(text(name, 16f, if (on) t.onMain else t.title, true, true), lp(top = 6)); addView(text(detail.cap(), 12.5f, if (on) t.onMain else t.text, center = true), lp())
    }, if (on) t.main else t.slot, tr("$name, $detail${if (on) ", elegido" else ""}", "$name, $detail${if (on) ", selected" else ""}", "$name, $detail${if (on) ", selecionado" else ""}"), pick)
    fun edit(i: Int) = startActivity(android.content.Intent(this@catPicker, CatActivity::class.java).putExtra("index", i))
    val cards = PETS.map { x -> card(x, x.label, x.look, x == q.pet) { if (x != q.pet) prefs { copy(pet = x) } } } +
        q.cats.mapIndexed { i, x -> val on = q.pet == Pet.MIO && q.mine == i
            card(Pet.MIO, x.name, if (on) tr("toca para editar", "tap to edit", "toque para editar") else tr("tu gato", "your cat", "seu gato"), on, x) { if (on) edit(i) else prefs { copy(pet = Pet.MIO, mine = i) } } } +
        if (q.cats.size < MAX_CATS) listOf(tile(PrizeIcons.pencil, tr("Crea tu gato", "Create your cat", "Crie seu gato"), tr("Pelaje, ojos y nombre", "Coat, eyes and name", "Pelagem, olhos e nome")) { Plus.use(ui) { edit(-1) } }) else emptyList()
    box.addView(tiles(cards), lp())
}

private val PURRS get() = listOf(tr("Prrr… prrr…", "Purr… purr…", "Rrrr… rrrr…"), tr("¡Más, más!", "More, more!", "Mais, mais!"), tr("Justo ahí, detrás de la oreja", "Right there, behind the ear", "Bem aí, atrás da orelha"), tr("¡Miau! Te quiero", "Meow! I love you", "Miau! Gosto de você"))

private fun MainActivity.today(box: LinearLayout) = ui.run {
    val today = Store.today(); val s = plan.streaks(today); val doses = plan.doses(today)
    val taken = doses.count { it.status == Status.TAKEN }; val cafes = plan.cafes(today); val complete = plan.isComplete(today)
    box.addView(text(today.format(DAY_DATE).cap(), 14f))
    box.addView(text(if (plan.prefs.name.isBlank()) tr("¡Hola!", "Hi there!", "Olá!") else tr("Hola, ${plan.prefs.name}", "Hi, ${plan.prefs.name}", "Olá, ${plan.prefs.name}"), 28f, t.title, true))

    if (plan.activeMeds.isNotEmpty() && !Reminders.enabled(a)) card(box, tr("Tus avisos están apagados", "Your reminders are off", "Seus avisos estão desligados")) {
        addView(text(tr("Sin permiso, ${plan.prefs.petName} no puede avisarte a la hora.", "Without permission, ${plan.prefs.petName} can't remind you.", "Sem permissão, ${plan.prefs.petName} não pode avisar você."), 14f)); addView(button(tr("activar avisos", "turn on reminders", "ativar avisos")) { if (Build.VERSION.SDK_INT >= 33 && shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS)) askNotifications() else openSettings(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS) }, lp(top = 10))
    } else if (plan.activeMeds.isNotEmpty() && !Reminders.exact(a)) card(box, tr("Avisos a la hora exacta", "Reminders right on time", "Avisos na hora exata")) {
        addView(text(tr("Sin este permiso, tu teléfono puede retrasar los avisos de ${plan.prefs.petName}.", "Without this permission, your phone may delay ${plan.prefs.petName}'s reminders.", "Sem esta permissão, seu celular pode atrasar os avisos de ${plan.prefs.petName}."), 14f))
        addView(button(tr("permitir hora exacta", "allow exact time", "permitir hora exata")) { openSettings(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM) }, lp(top = 10))
    }
    card(box) {
        val (hat, prop) = Cat.worn(plan, s.best); val says = text("", 14f, center = true); var pats = 0
        addView(CatView(a, plan.prefs.pet, plan.mood(today), hat, prop, plan.prefs.animations).apply {
            contentDescription = tr("${plan.prefs.petName}. Acariciar", "${plan.prefs.petName}. Pet", "${plan.prefs.petName}. Fazer carinho")
            setOnClickListener {
                performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                // Enojado no se deja: primero la toma.
                if (plan.mood(today) == Mood.ANGRY) says.text = tr("Grrr… primero tu toma", "Grrr… your dose first", "Grrr… primeiro a sua dose") else { purr(); says.text = PURRS[pats++ % PURRS.size] }
            }
        }, lp(h = 180))
        addView(text(plan.prefs.petName, 18f, t.title, true, true), lp(top = 6))
        says.text = when {
            plan.activeMeds.isEmpty() -> tr("Cuéntame qué tomas y te acompaño", "Tell me what you take and I'll keep you company", "Conte o que você toma e eu acompanho")
            complete -> tr("¡Completaste todo por hoy!", "You're all done for today!", "Você completou tudo por hoje!")
            plan.complaint(today) != null -> plan.complaint(today)!!
            cafes > 0 -> tr("Tienes ${plural(cafes, "premio", "premios")} esperándote", "You have ${plural(cafes, "reward", "rewards")} waiting", "Você tem ${plural(cafes, "prêmio", "prêmios")} esperando")
            doses.isEmpty() -> tr("Hoy no hay tomas programadas", "No doses scheduled today", "Hoje não há doses programadas")
            else -> plan.prefs.phrase(today.dayOfYear) ?: tr("Aquí te espero, sin prisa", "I'll be right here, no rush", "Espero aqui, sem pressa")
        }
        addView(says.apply { textSize = 15f }, lp(top = 2))
        val l = levelFor(s.total)
        addView(row().apply {
            contentDescription = tr("Nivel ${l.number}, ${l.xp} de ${l.needed} puntos", "Level ${l.number}, ${l.xp} of ${l.needed} points", "Nível ${l.number}, ${l.xp} de ${l.needed} pontos")
            addView(text(tr("Nivel ${l.number}", "Level ${l.number}", "Nível ${l.number}"), 13f, t.title, true)); addView(meter(l.xp / l.needed.toFloat()), lp(0, 10, 1f, start = 10)); addView(text("${l.xp}/${l.needed}", 12f), lp(WRAP_CONTENT, start = 10))
        }, lp(top = 10))
    }

    card(box, if (doses.isEmpty()) tr("Hoy", "Today", "Hoje") else tr("Hoy: $taken de ${doses.size}", "Today: $taken of ${doses.size}", "Hoje: $taken de ${doses.size}")) {
        if (doses.isNotEmpty()) addView(image(Art(t, d).progress(doses)).apply { scaleType = android.widget.ImageView.ScaleType.FIT_XY }, lp(h = 10))
        doses.forEach { addView(doseRow(today, it), lp(top = 8)) }
        if (doses.isNotEmpty() && plan.days.values.none { l -> l.any { it.status == Status.TAKEN } }) addView(text(tr("Toca el cuadro cuando te la tomes. Toca el nombre para más opciones.", "Tap the box when you take it. Tap the name for more options.", "Toque no quadrado quando tomar. Toque no nome para mais opções."), 13.5f), lp(top = 8))
        if (complete) addView(button(tr("compartir mi logro", "share my progress", "compartilhar minha conquista")) { startActivity(android.content.Intent(this@today, CardActivity::class.java)) }, lp(top = 12))
        if (plan.overdue(today, java.time.LocalDateTime.now()).isNotEmpty())
            addView(button(tr("avisarle a ${plan.prefs.contact.ifBlank { "mi pareja" }}", "message ${plan.prefs.contact.ifBlank { "my partner" }}", "avisar ${plan.prefs.contact.ifBlank { "meu par" }}")) { try { Share.help(this@today) } catch (_: Exception) { problem(tr("No se pudo abrir WhatsApp.", "Couldn't open WhatsApp.", "Não foi possível abrir o WhatsApp.")) } }, lp(top = 12))
        addView(button(tr("+ agregar medicamento", "+ add medicine", "+ adicionar medicamento"), false) { editMed(null) }, lp(top = 10))
    }

    plan.visits.filter { it.at < LocalDateTime.now().plusDays(7) }.take(2).ifEmpty { null }?.let { l ->
        card(box, tr("Se acerca", "Coming up", "Em breve")) { l.forEachIndexed { i, v -> addView(visitRow(v), lp(top = if (i > 0) 6 else 0)) } } }
    feelCard(box, today)

    if (plan.prefs.widgetTip && plan.activeMeds.isNotEmpty() && !hasWidget()) card(box, tr("Ponlo en tu pantalla de inicio", "Put it on your home screen", "Coloque na sua tela inicial")) {
        addView(text(tr("Así marcas tus tomas con un toque, sin abrir la app.", "Mark your doses with one tap, without opening the app.", "Assim você marca suas doses com um toque, sem abrir o app."), 14f))
        addView(button(tr("poner el widget", "add the widget", "colocar o widget")) { pinWidget(PillWidget::class.java) }, lp(top = 10))
        addView(button(tr("ahora no", "not now", "agora não"), false) { prefs { copy(widgetTip = false) } }, lp(top = 6))
    }

    plan.activeMeds.filter { it.isLow }.forEach { m ->
        box.addView(tap(row().apply { setPadding(dp(14), dp(12), dp(14), dp(12)); addView(icon(MED_ICONS[m.icon].second, 24, MED_COLORS[m.color]), lp(24, 24))
            addView(text(tr("${if (m.stock == 1) "Queda" else "Quedan"} ${m.stock} de ${m.name}. Toca para actualizar.", "${m.stock} ${m.name} left. Tap to update.", "${if (m.stock == 1) "Resta" else "Restam"} ${m.stock} de ${m.name}. Toque para atualizar."), 14f, t.title), lp(0, weight = 1f, start = 10)) }, t.slot) { editMed(m.id) }, lp(top = 12))
    }

    card(box, tr("Racha de ${plural(s.current, "día", "días")}", "${s.current}-day streak", "Sequência de ${plural(s.current, "dia", "dias")}")) { cafeProgress(this); if (cafes > 0) addView(button(tr("canjear mi premio", "redeem my reward", "resgatar meu prêmio")) { redeem() }, lp(top = 10)) }
    card(box, tr("Día ${plan.goalDay(today)} de ${plan.goalDays}", "Day ${plan.goalDay(today)} of ${plan.goalDays}", "Dia ${plan.goalDay(today)} de ${plan.goalDays}")) { addView(image(Art(t, d).dots(plan.goalDots(today)), tr("${plan.goalDots(today).count { it }} días completos de ${plan.goalDays}", "${plan.goalDots(today).count { it }} completed days of ${plan.goalDays}", "${plan.goalDots(today).count { it }} dias completos de ${plan.goalDays}")), lp()) }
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
    val today = Store.today(); val n = plan.cafeBoxes(today); val q = plan.prefs; val left = q.prizeDays - n
    box.addView(image(Art(t, d).boxes(n, plan.cafes(today), q.prizeDays, !q.pickPrize && q.fixed == COFFEE), tr("$n de ${q.prizeDays} días", "$n of ${q.prizeDays} days", "$n de ${q.prizeDays} dias")), lp())
    box.addView(text(if (left == 0) tr("¡$n días seguidos!", "$n days in a row!", "$n dias seguidos!") else if (plan.streakLost(today)) tr("Se cortó la racha. Completa ${q.prizeDays} días seguidos para ganar tu premio.", "Your streak was lost. Complete ${q.prizeDays} days in a row to earn your reward.", "A sequência parou. Complete ${q.prizeDays} dias seguidos para ganhar seu prêmio.") else if (left == 1) tr("Falta 1 día para tu premio", "1 day to your reward", "Falta 1 dia para o seu prêmio") else tr("Faltan $left días para tu premio", "$left days to your reward", "Faltam $left dias para o seu prêmio"), 14f), lp(top = 6))
}

private fun MainActivity.redeem() {
    fun failed() = ui.problem(tr("No se pudo abrir WhatsApp. Tu premio sigue disponible.", "Couldn't open WhatsApp. Your reward is still available.", "Não foi possível abrir o WhatsApp. Seu prêmio continua disponível."))
    try { Share.redeem(this, plan.redemptions.size) { failed() } } catch (_: Exception) { failed() }
}

fun MainActivity.doseRow(day: LocalDate, x: Dose): View = ui.run {
    val med = plan.meds.firstOrNull { it.id == x.medId }
    val state = when (x.status) { Status.TAKEN -> x.at?.let { tr("tomada ${formatTime(it.toLocalTime())}", "taken ${formatTime(it.toLocalTime())}", "tomada ${formatTime(it.toLocalTime())}") } ?: tr("tomada", "taken", "tomada"); Status.SKIPPED -> tr("omitida", "skipped", "pulada"); else -> if (day < Store.today()) tr("sin registrar", "not logged", "sem registro") else tr("pendiente", "pending", "pendente") }
    row().apply {
        background = box(t.slot)
        addView(tap(row().apply {
            setPadding(dp(12), dp(9), dp(4), dp(9))
            addView(icon(MED_ICONS[med?.icon ?: 0].second, 28, MED_COLORS[med?.color ?: 0]), lp(28, 28))
            addView(column().apply {
                addView(text(x.name, 16f, t.title).apply { typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL) })
                addView(text(listOf(formatTime(x.time), x.amount, state).filter { it.isNotBlank() }.joinToString(" · "), 13f))
            }, lp(0, weight = 1f, start = 11))
        }, t.slot, tr("${x.name}, ${formatTime(x.time)}, $state. Editar registro", "${x.name}, ${formatTime(x.time)}, $state. Edit entry", "${x.name}, ${formatTime(x.time)}, $state. Editar registro")) { doseMenu(day, x) }, lp(0, weight = 1f))
        val undo = x.status != Status.PENDING
        addView(tap(LinearLayout(a).apply { gravity = Gravity.CENTER; addView(image(Art(t, d).status(x.status, dp(30))), lp(30, 30)) }, t.slot, if (undo) tr("Deshacer ${x.name}", "Undo ${x.name}", "Desfazer ${x.name}") else tr("Marcar ${x.name} como tomada", "Mark ${x.name} as taken", "Marcar ${x.name} como tomada")) {
            if (day == Store.today()) { Reminders.cancel(a, x.key); change { it.mark(day, x.key, if (undo) Status.PENDING else Status.TAKEN, LocalDateTime.now().withNano(0)) } } else doseMenu(day, x)
        }, lp(54, 54))
    }
}

/** Corrige un registro: hora real, omitida o pendiente. */
fun MainActivity.doseMenu(day: LocalDate, x: Dose) {
    val today = day == Store.today(); val now = LocalDateTime.now().withNano(0); val planned = momentOf(day, x.time)
    fun set(s: Status, at: LocalDateTime? = null) { Reminders.cancel(this, x.key); change { it.mark(day, x.key, s, at) } }
    val options = buildList<Pair<String, () -> Unit>> {
        if (today) add(tr("La tomé ahora", "I took it now", "Tomei agora") to { set(Status.TAKEN, now) })
        if (planned <= now) add(tr("La tomé a las ${formatTime(x.time)}", "I took it at ${formatTime(x.time)}", "Tomei às ${formatTime(x.time)}") to { set(Status.TAKEN, planned) })
        add(tr("La tomé a otra hora…", "I took it at another time…", "Tomei em outro horário…") to {
            val t = (x.at ?: if (today) now else planned).toLocalTime()
            TimePickerDialog(this@doseMenu, { _, h, m ->
                val at = momentOf(day, LocalTime.of(h, m))
                if (at > LocalDateTime.now()) toast(tr("Esa hora todavía no llega", "That time hasn't come yet", "Esse horário ainda não chegou")) else set(Status.TAKEN, at)
            }, t.hour, t.minute, Lang.now == Lang.PT).show()
        })
        if (x.status != Status.SKIPPED) add(tr("Omitida", "Skipped", "Pulada") to { set(Status.SKIPPED) })
        plan.meds.firstOrNull { it.id == x.medId }?.let { m -> add(tr("Editar ${m.name}…", "Edit ${m.name}…", "Editar ${m.name}…") to { editMed(m.id) }) }
        if (x.status != Status.PENDING) add((if (today) tr("Dejar pendiente", "Leave pending", "Deixar pendente") else tr("Quitar el registro", "Remove the entry", "Remover o registro")) to { set(Status.PENDING) })
    }
    AlertDialog.Builder(this).setTitle("${x.name} · ${formatTime(x.time)}").setItems(options.map { it.first }.toTypedArray()) { _, i -> options[i].second() }.show()
}

// ---------------------------------------------------------------- Calendario

fun MainActivity.calendar(box: LinearLayout) = ui.run {
    val today = Store.today(); val s = plan.streaks(today); val (from, to) = monthOf(month)
    box.addView(text(MainActivity.Tab.CALENDAR.label, 28f, t.title, true))
    card(box) {
        addView(row().apply {
            addView(chip("‹", false) { month = month.minusMonths(1); render(true) }.apply { contentDescription = tr("Mes anterior", "Previous month", "Mês anterior") }, lp(48, 44))
            addView(text(month.format(MONTH_DATE).cap(), 18f, t.title, true, true), lp(0, weight = 1f))
            addView(chip("›", false) { if (month.plusMonths(1) <= today) { month = month.plusMonths(1); render(true) } }.apply { contentDescription = tr("Mes siguiente", "Next month", "Próximo mês"); alpha = if (month.plusMonths(1) <= today) 1f else .4f }, lp(48, 44))
        })
        addView(row().apply { WEEK_LETTERS.forEach { addView(text("$it", 12f, center = true), lp(0, weight = 1f)) } }, lp(top = 10))
        var day = weekOf(from).first
        while (day <= to) {
            addView(row().apply { repeat(7) { addView(if (day.month == from.month) dayCell(day, today) else View(a), lp(0, 42, 1f)); day = day.plusDays(1) } }, lp(top = 3))
        }
        addView(text(tr("Relleno: día completo. Borde: parcial. Toca un día para verlo o corregirlo.", "Filled: complete day. Outline: partial. Tap a day to view or correct it.", "Preenchido: dia completo. Contorno: parcial. Toque em um dia para ver ou corrigir."), 12.5f), lp(top = 10))
    }
    visitCard(box)
    val m = plan.summary(from, to, today)
    fun stat(value: String, label: String) = column(12).apply { background = box(t.card); addView(text(value, 24f, t.title, true)); addView(text(label, 13f)) }
    fun pair(x: View, y: View) = box.addView(row().apply { addView(x, lp(0, weight = 1f)); addView(y, lp(0, weight = 1f, start = 10)) }, lp(top = 10))
    pair(stat("${s.current}", tr("Racha actual", "Current streak", "Sequência atual")), stat("${s.best}", tr("Racha más larga", "Longest streak", "Maior sequência")))
    pair(stat("${s.total}", tr("Días completados", "Days completed", "Dias completados")), stat(m.percent?.let { "$it %" } ?: "—", tr("Cumplimiento del mes", "This month's adherence", "Adesão do mês")))

    card(box, tr("Resumen", "Summary", "Resumo")) {
        addView(choice(listOf(tr("Semana", "Week", "Semana") to 0, tr("Mes", "Month", "Mês") to 1, tr("Año", "Year", "Ano") to 2), period) { period = it; render(true) })
        val (x, y) = when (period) { 0 -> weekOf(today); 1 -> from to to; else -> yearOf(month) }
        val r = plan.summary(x, y, today)
        addView(text(when (period) { 0 -> tr("Esta semana", "This week", "Esta semana"); 1 -> month.format(MONTH_DATE).cap(); else -> "${month.year}" } + tr(": ${r.percent?.let { "$it %" } ?: "sin datos"}", ": ${r.percent?.let { "$it%" } ?: "no data"}", ": ${r.percent?.let { "$it%" } ?: "sem dados"}"), 17f, t.title, true), lp(top = 12))
        addView(text(tr("${plural(r.completeDays, "día completo", "días completos")} · ${plural(r.taken, "toma", "tomas")} · ${plural(r.skipped, "omitida", "omitidas")} · ${r.missed} sin registrar", "${plural(r.completeDays, "completed day", "completed days")} · ${plural(r.taken, "dose", "doses")} · ${r.skipped} skipped · ${r.missed} not logged", "${plural(r.completeDays, "dia completo", "dias completos")} · ${plural(r.taken, "dose", "doses")} · ${plural(r.skipped, "pulada", "puladas")} · ${r.missed} sem registro"), 13.5f), lp(top = 3))
        addView(bars(when (period) {
            0 -> (0L..6).map { x.plusDays(it) }.map { "${WEEK_LETTERS[it.dayOfWeek.value - 1]}" to plan.summary(it, it, today).percent }
            1 -> (1..to.dayOfMonth step 7).map { n -> val e = minOf(n + 6, to.dayOfMonth); "$n–$e" to plan.summary(from.withDayOfMonth(n), from.withDayOfMonth(e), today).percent }
            else -> (1..12).map { n -> val q = monthOf(LocalDate.of(month.year, n, 1)); tr("EFMAMJJASOND", "JFMAMJJASOND", "JFMAMJJASOND")[n - 1].toString() to plan.summary(q.first, q.second, today).percent }
        }), lp(top = 12))
    }
    card(box, tr("Tu ánimo este mes", "Your mood this month", "Seu humor neste mês")) {
        val n = plan.feelCounts(from, to)
        if (n.sum() == 0) addView(text(tr("Elige una carita en Inicio y aquí verás cómo te has sentido.", "Pick a face on Home and you'll see how you've been feeling here.", "Escolha uma carinha no Início e aqui você verá como tem se sentido."), 14f))
        else addView(row().apply { FEEL_FACES.forEachIndexed { i, f -> addView(column().apply {
            gravity = Gravity.CENTER; contentDescription = "${feelLabel(i + 1)}: ${plural(n[i], tr("día", "day", "dia"), tr("días", "days", "dias"))}"
            addView(icon(f, 38, FEEL_COLORS[i]).apply { alpha = if (n[i] == 0) .35f else 1f }, lp(38, 38)); addView(text("${n[i]}", 16f, t.title, true, true), lp(top = 4)) }, lp(0, weight = 1f)) } })
    }
    card(box, tr("Horarios que más se te pasan", "Times you miss most", "Horários que você mais esquece")) {
        val f = plan.forgotten(from, to, today)
        if (f.isEmpty()) addView(text(tr("Ninguno este mes.", "None this month.", "Nenhum neste mês."), 14f)) else f.forEach { addView(text(tr("${formatTime(it.time)}: ${it.missed} de ${it.total} sin registrar", "${formatTime(it.time)}: ${it.missed} of ${it.total} not logged", "${formatTime(it.time)}: ${it.missed} de ${it.total} sem registro"), 15f, t.title), lp(top = 3)) }
        if (f.isNotEmpty()) addView(text(tr("Quizá te ayude mover el aviso en esos horarios.", "Moving those reminders might help.", "Talvez ajude mudar o aviso nesses horários."), 13f), lp(top = 6))
    }
    card(box, tr("Exportar", "Export", "Exportar")) {
        addView(button(tr("informe del mes en PDF", "monthly report as PDF", "relatório do mês em PDF")) { exportPdf() }); addView(button(tr("historial en CSV", "history as CSV", "histórico em CSV"), false) { exportCsv() }, lp(top = 8))
        addView(text(tr("Estos archivos incluyen los nombres de tus medicamentos.", "These files include the names of your medicines.", "Estes arquivos incluem os nomes dos seus medicamentos."), 12.5f), lp(top = 8))
    }
}

// ---------------------------------------------------------------- Ánimo y citas

/** Las cinco caritas; la elegida queda marcada. */
private fun MainActivity.faces(now: Int?, size: Int = 44, pick: (Int) -> Unit) = ui.row().apply {
    FEEL_FACES.forEachIndexed { i, s -> val on = now == i + 1
        addView(ui.tap(ui.column(4).apply { gravity = Gravity.CENTER; isSelected = on
            addView(ui.icon(s, size, FEEL_COLORS[i]), ui.lp(size, size)); addView(ui.text(feelLabel(i + 1), 11f, if (on) ui.t.title else ui.t.text, on, true).apply { maxLines = 1 }, ui.lp(top = 2))
        }, ui.t.card, feelLabel(i + 1) + if (on) tr(", elegido", ", selected", ", selecionado") else "") { pick(i + 1) }.apply { background = ui.box(if (on) ui.t.slot else ui.t.card) }, ui.lp(0, weight = 1f)) }
}

private fun MainActivity.feelCard(box: LinearLayout, today: LocalDate) = ui.run {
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

private fun MainActivity.visitCard(box: LinearLayout) = ui.run {
    card(box, tr("Citas y recetas", "Appointments and prescriptions", "Consultas e receitas")) {
        if (plan.visits.isEmpty()) addView(text(tr("Anota tus citas y cuándo renovar una receta. ${plan.prefs.petName} te avisa antes.", "Save your appointments and when to renew a prescription. ${plan.prefs.petName} reminds you ahead of time.", "Anote suas consultas e quando renovar uma receita. ${plan.prefs.petName} avisa antes."), 14f))
        plan.visits.forEachIndexed { i, v -> addView(visitRow(v), lp(top = if (i > 0) 6 else 0)) }
        addView(button(tr("+ agregar", "+ add", "+ adicionar"), plan.visits.isEmpty()) { editVisit(null) }, lp(top = 10))
    }
}

fun MainActivity.exportPdf() { val p = plan; val m = month; export("pill-and-purr-${m.format(DateTimeFormatter.ofPattern("yyyy-MM"))}.pdf", "application/pdf") { Report.pdf(p, m, Store.today(), it) } }
fun MainActivity.exportCsv() { val p = plan; export(tr("pill-and-purr-historial.csv", "pill-and-purr-history.csv", "pill-and-purr-historico.csv"), "text/csv") { it.write(Report.csv(p, Store.today()).toByteArray()) } }

private fun MainActivity.dayCell(day: LocalDate, today: LocalDate): View = ui.run {
    val l = plan.days[day].orEmpty(); val done = plan.isComplete(day); val some = l.any { it.status == Status.TAKEN }
    val visit = plan.visitsOn(day).isNotEmpty()
    val cell = text("${day.dayOfMonth}${if (visit) "•" else ""}", 14f, if (done) t.bg else if (day <= today) t.title else if (visit) t.lit else t.off, day == today || (visit && day > today), true)
    if (day <= today || visit) tap(cell, 0, tr("${day.format(DAY_DATE)}, ${if (l.isEmpty()) "sin tomas" else if (done) "completo" else "${l.count { it.status == Status.TAKEN }} de ${l.size}"}", "${day.format(DAY_DATE)}, ${if (l.isEmpty()) "no doses" else if (done) "completed" else "${l.count { it.status == Status.TAKEN }} of ${l.size}"}", "${day.format(DAY_DATE)}, ${if (l.isEmpty()) "sem doses" else if (done) "completo" else "${l.count { it.status == Status.TAKEN }} de ${l.size}"}")) { dayDialog(day) }
    val inner = when { done -> box(t.lit); some -> box(t.card, t.lit); l.isNotEmpty() && day < today -> box(t.slot); day == today -> box(t.card, t.off); else -> null }
    cell.background = inner?.let { android.graphics.drawable.InsetDrawable(it, dp(2)) }
    cell
}

private fun MainActivity.dayDialog(day: LocalDate) {
    val l = plan.doses(day)
    val b = AlertDialog.Builder(this).setTitle(day.format(DAY_DATE).cap()).setNegativeButton(tr("Cerrar", "Close", "Fechar"), null)
    val items = l.map { x ->
        "${x.name} · ${formatTime(x.time)}\n" + when (x.status) { Status.TAKEN -> tr("Tomada", "Taken", "Tomada") + (x.at?.let { tr(" a las ${formatTime(it.toLocalTime())}", " at ${formatTime(it.toLocalTime())}", " às ${formatTime(it.toLocalTime())}") } ?: ""); Status.SKIPPED -> tr("Omitida", "Skipped", "Pulada"); else -> if (day < Store.today()) tr("Sin registrar", "Not logged", "Sem registro") else tr("Pendiente", "Pending", "Pendente") } to { doseMenu(day, x) }
    } + plan.visitsOn(day).map { v -> "${v.title}\n${formatTime(v.at.toLocalTime())}" to { editVisit(v.id) } } +
        if (day > Store.today()) emptyList() else listOf((plan.feels[day]?.let { tr("Ánimo: ", "Mood: ", "Humor: ") + feelLabel(it.level) + if (it.note.isBlank()) "" else "\n${it.note}" } ?: tr("+ Agregar cómo te sentiste", "+ Add how you felt", "+ Adicionar como você se sentiu")) to { editFeel(day) })
    b.setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }.show()
}

// ---------------------------------------------------------------- Recompensas

fun MainActivity.rewards(box: LinearLayout) = ui.run {
    val today = Store.today(); val s = plan.streaks(today); val cafes = plan.cafes(today); val (hat, prop) = Cat.worn(plan, s.best)
    box.addView(text(MainActivity.Tab.REWARDS.label, 28f, t.title, true))
    card(box) {
        addView(CatView(a, plan.prefs.pet, plan.mood(today), hat, prop, plan.prefs.animations), lp(h = 190))
        addView(text(if (cafes > 0) plural(cafes, tr("premio disponible", "reward available", "prêmio disponível"), tr("premios disponibles", "rewards available", "prêmios disponíveis")) else if (plan.prefs.pickPrize) tr("Tu siguiente premio viene en camino", "Your next reward is on its way", "Seu próximo prêmio está a caminho") else tr("En camino: ${plan.prefs.reward}", "Coming up: ${plan.prefs.reward}", "A caminho: ${plan.prefs.reward}"), 20f, t.title, true, true), lp(top = 8))
        cafeProgress(this)
        if (cafes > 0) addView(button(tr("canjear por WhatsApp", "redeem on WhatsApp", "resgatar pelo WhatsApp")) { redeem() }, lp(top = 12))
        if (plan.prefs.phone.isBlank()) addView(setting(tr("¿Quién te lo invita?", "Who's treating you?", "Quem vai te dar?"), tr("Elegir contacto", "Choose contact", "Escolher contato")) { pickContact() }, lp(top = 10))
        addView(text(tr("Ganas uno por cada ${plan.prefs.prizeDays} días seguidos con todas tus tomas. Si falta una, la racha se corta y las casillas vuelven a cero. Los que ya ganaste se quedan.", "You earn one for every ${plan.prefs.prizeDays} days in a row with all your doses. Miss one and the streak and boxes go back to zero. Rewards you've earned are yours to keep.", "Você ganha um a cada ${plan.prefs.prizeDays} dias seguidos com todas as doses. Se faltar uma, a sequência e as casas voltam a zero. Os que você já ganhou ficam."), 13f), lp(top = 10))
    }
    card(box, tr("Tu premio", "Your reward", "Seu prêmio")) {
        val q = plan.prefs
        addView(text(tr("¿Cada cuántos días seguidos?", "After how many days in a row?", "A cada quantos dias seguidos?"), 14f))
        addView(choice(PRIZE_DAYS.map { tr("$it días", "$it days", "$it dias") to it }, q.prizeDays) { n ->
            if (n != q.prizeDays) confirm(tr("¿Un premio cada $n días?", "A reward every $n days?", "Um prêmio a cada $n dias?"), tr("Las casillas empiezan de cero. Tu racha y los premios que ya ganaste se conservan.", "The boxes start from zero. Your streak and earned rewards are kept.", "As casas começam do zero. Sua sequência e os prêmios que já ganhou são mantidos."), tr("Cambiar", "Change", "Alterar")) { change { it.setPrizeDays(Store.today(), n) } }
        }, lp(top = 6))
        addView(text(tr("¿Cómo lo eliges?", "How do you choose it?", "Como você escolhe?"), 14f), lp(top = 14))
        addView(choice(listOf(tr("Siempre el mismo", "Always the same", "Sempre o mesmo") to false, tr("Al canjear", "When redeeming", "Ao resgatar") to true), q.pickPrize) { prefs { copy(pickPrize = it) } }, lp(top = 6))
        addView(text(if (q.pickPrize) tr("Podrás elegir entre estos o escribir otro. Toca uno tuyo para editarlo.", "You'll choose from these or type another. Tap one of yours to edit it.", "Você poderá escolher entre estes ou escrever outro. Toque em um seu para editar.") else tr("Toca el que quieras ganar.", "Tap the one you want to earn.", "Toque no que você quer ganhar."), 13f), lp(top = 14))
        addView(tiles(PRIZES.map { x -> tile(PrizeIcons.of(x), prizeLabel(x), "", !q.pickPrize && q.fixed == x) { if (!q.pickPrize) prefs { copy(fixed = x) } } } +
            q.prizes.mapIndexed { i, x -> val on = !q.pickPrize && q.fixed == x.name
                tile(PrizeIcons.of(x.name, q.prizes), x.name, if (on || q.pickPrize) tr("toca para editar", "tap to edit", "toque para editar") else tr("tu premio", "your reward", "seu prêmio"), on) { if (on || q.pickPrize) editPrize(i) else prefs { copy(fixed = x.name) } } } +
            tile(PrizeIcons.pencil, tr("Crea tu premio", "Create your reward", "Crie seu prêmio"), tr("Nombre e icono", "Name and icon", "Nome e ícone")) { if (q.prizes.size < FREE_PRIZES) editPrize(-1) else Plus.use(ui) { editPrize(-1) } }), lp(top = 8))
    }
    card(box, tr("Accesorios", "Accessories", "Acessórios")) {
        fun shelf(title: String, list: List<Accessory>, now: String, pick: (String) -> Unit) {
            addView(text(title, 14f), lp(top = 4))
            addView(chips(*(listOf(chip(tr("ninguno", "none", "nenhum"), now.isEmpty()) { pick("") }) + list.map { x ->
                val open = x.open(s.best, today)
                tap(column(8).apply { gravity = Gravity.CENTER; addView(image(Pixel.bitmap(x.sprite, dp(44), t.title)).apply { alpha = if (open) 1f else .35f }, lp(44, 44)); addView(text(if (open) x.label.cap() else x.locked, 12f, if (now == x.id) t.onMain else t.title, center = true), lp(WRAP_CONTENT, top = 4)) },
                    if (now == x.id) t.main else t.slot, if (open) x.label else "${x.label}. ${x.how}") { if (!open) toast(x.how) else if (x.seasonal) Plus.use(ui) { pick(x.id) } else pick(x.id) }
            }).toTypedArray()), lp(top = 4))
        }
        shelf(tr("De temporada", "Seasonal", "De temporada"), HATS.filter { it.months.isNotEmpty() }.sortedByDescending { it.open(s.best, today) }, hat?.id ?: "") { prefs { copy(hat = it) } }
        shelf(tr("Sombreros", "Hats", "Chapéus"), HATS.filter { it.months.isEmpty() }, hat?.id ?: "") { prefs { copy(hat = it) } }
        shelf(tr("Decoración", "Decoration", "Decoração"), PROPS, prop?.id ?: "") { prefs { copy(prop = it) } }
    }
    card(box, tr("Logros", "Achievements", "Conquistas")) {
        MILESTONES.forEach { n ->
            val ok = s.best >= n
            addView(row().apply {
                contentDescription = tr("$n días seguidos, ${if (ok) "logrado" else "llevas ${s.best}"}", "$n days in a row, ${if (ok) "achieved" else "your best is ${s.best}"}", "$n dias seguidos, ${if (ok) "conquistado" else "seu melhor é ${s.best}"}")
                addView(image(Art(t, d).status(if (ok) Status.TAKEN else Status.PENDING, dp(24))), lp(24, 24))
                addView(text(tr("$n días seguidos", "$n days in a row", "$n dias seguidos"), 15f, t.title), lp(0, weight = 1f, start = 10)); addView(text(if (ok) tr("¡Logrado!", "Done!", "Conquistado!") else tr("${s.best} de $n", "${s.best} of $n", "${s.best} de $n"), 13f), lp(WRAP_CONTENT))
            }, lp(top = 8))
        }
    }
    card(box, tr("Historial de canjes", "Reward history", "Histórico de resgates")) {
        if (plan.redemptions.isEmpty()) addView(text(tr("Aquí verás tus canjes.", "Your redeemed rewards will show here.", "Aqui você verá seus resgates."), 14f))
        plan.redemptions.reversed().forEach { addView(row().apply { addView(image(Pixel.sticker(PrizeIcons.of(it.prize, plan.prefs.prizes), dp(36))), lp(36, 36)); addView(column().apply { addView(text(prizeLabel(it.prize).cap(), 15f, t.title)); addView(text(it.at.toLocalDate().format(LONG_DATE), 12.5f)) }, lp(0, weight = 1f, start = 10)) }, lp(top = 8)) }
        if (plan.redemptions.isNotEmpty()) addView(button(tr("volver a enviar el último mensaje", "send the last message again", "enviar de novo a última mensagem"), false) { Share.resend(this@rewards) }, lp(top = 12))
    }
}

/** Crea o edita un premio propio. */
private fun MainActivity.editPrize(index: Int) = ui.run {
    var now = plan.prefs.prizes.getOrNull(index) ?: Prize("")
    val before = now.name
    lateinit var dialog: AlertDialog
    val field = input(now.name, tr("Una tarde de juegos", "A game night", "Uma tarde de jogos"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES) { now = now.copy(name = it) }
    val icons = PrizeIcons.all.map { (key, s) -> key to tap(LinearLayout(a).apply { setPadding(dp(6), dp(6), dp(6), dp(6)); addView(image(Pixel.sticker(s, dp(44))), lp(44, 44)) }, t.slot, tr("Icono", "Icon", "Ícone")) {} }
    fun paint() = icons.forEach { (key, v) -> v.background = box(t.slot, if (key == now.icon) t.title else 0); v.isSelected = key == now.icon }
    icons.forEach { (key, v) -> v.setOnClickListener { now = now.copy(icon = key); paint() } }; paint()
    val body = column(18).apply {
        addView(text(if (index < 0) tr("Crea tu premio", "Create your reward", "Crie seu prêmio") else tr("Edita tu premio", "Edit your reward", "Edite seu prêmio"), 22f, t.title, true)); addView(field, lp(top = 12))
        icons.chunked(4).forEach { l -> addView(row().apply { l.forEach { (_, v) -> addView(v, lp(WRAP_CONTENT, start = 4)) } }, lp(top = 6)) }
        addView(button(tr("guardar", "save", "salvar")) {
            val name = now.name.trim().take(40)
            if (name.isEmpty()) field.error = tr("Escribe el premio", "Enter the reward", "Escreva o prêmio")
            else if (name != before && (name in PRIZES || plan.prefs.prizes.any { it.name == name })) field.error = tr("Ya tienes ese premio", "You already have that reward", "Você já tem esse prêmio")
            else { dialog.dismiss(); prefs { putPrize(index, now.copy(name = name)) } }
        }, lp(top = 16))
        if (index >= 0) addView(button(tr("eliminar", "delete", "excluir"), false) { dialog.dismiss(); confirm(tr("¿Eliminar este premio?", "Delete this reward?", "Excluir este prêmio?"), tr("Los premios que ya ganaste se conservan.", "Rewards you've already earned are kept.", "Os prêmios que você já ganhou são mantidos."), tr("Eliminar", "Delete", "Excluir")) { prefs { dropPrize(index) } } }, lp(top = 8))
        addView(button(tr("cancelar", "cancel", "cancelar"), false) { dialog.dismiss() }, lp(top = 8))
    }
    dialog = AlertDialog.Builder(a, dialogTheme).setView(android.widget.ScrollView(a).apply { addView(body) }).create()
    dialog.show(); dialog.window?.setBackgroundDrawable(box(t.card))
}

// ---------------------------------------------------------------- Configuración

fun MainActivity.settings(box: LinearLayout) = ui.run {
    val today = Store.today(); val q = plan.prefs; val best = plan.streaks(today).best
    fun section(title: String, summary: String, fill: LinearLayout.() -> Unit) = section(box, title, summary, opened == title, { opened = if (opened == title) null else title; render(true) }, fill)
    fun LinearLayout.put(v: View, top: Int = 6) = addView(v, lp(top = top))
    box.addView(text(tr("Configuración", "Settings", "Configurações"), 28f, t.title, true))
    card(box, tr("Tu gato", "Your cat", "Seu gato")) { catPicker(this) }
    card(box, tr("Medicamentos y suplementos", "Medicines and supplements", "Medicamentos e suplementos")) {
        fun line(m: Med) = tap(row().apply {
            setPadding(dp(12), dp(10), dp(12), dp(10)); addView(icon(MED_ICONS[m.icon].second, 28, MED_COLORS[m.color]), lp(28, 28))
            addView(column().apply { addView(text(listOf(m.name, m.dose).filter { it.isNotBlank() }.joinToString(" · "), 16f, t.title)); addView(text(m.scheduleText().cap() + (m.stock?.let { if (it == 1) tr(" · queda 1", " · 1 left", " · resta 1") else tr(" · quedan $it", " · $it left", " · restam $it") } ?: ""), 13f)) }, lp(0, weight = 1f, start = 11))
            alpha = if (m.archived) .65f else 1f
        }, t.slot) { editMed(m.id) }
        plan.activeMeds.forEach { put(line(it)) }
        put(button(tr("agregar", "add", "adicionar")) { editMed(null) }, 10)
        val old = plan.meds.filter { it.archived }
        if (old.isNotEmpty()) { put(text(tr("Archivados", "Archived", "Arquivados"), 14f), 14); old.forEach { put(line(it)) } }
    }
    if (!Plus.on(a)) card(box, "Pill & Purr Plus") {
        Plus.perks.forEachIndexed { i, x -> addView(text("•  $x", 14.5f), lp(top = if (i > 0) 4 else 0)) }
        put(button(Plus.price?.let { tr("ver Plus · $it", "see Plus · $it", "ver Plus · $it") } ?: tr("ver Plus", "see Plus", "ver Plus")) { Plus.offer(ui) }, 12)
        put(button(tr("ya lo compré: restaurar", "already bought it: restore", "já comprei: restaurar"), false) { Plus.restore(ui) })
    }
    section(tr("Tú y tu contacto", "You and your contact", "Você e seu contato"), listOf(q.name, q.contact).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { tr("nombre, WhatsApp y meta", "name, WhatsApp and goal", "nome, WhatsApp e meta") }) {
        put(setting(tr("Nombre", "Name", "Nome"), q.name.ifBlank { tr("Agregar", "Add", "Adicionar") }) { ask(tr("¿Cómo te llamas?", "What's your name?", "Como você se chama?"), q.name, tr("Tu nombre", "Your name", "Seu nome"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS) { prefs { copy(name = it) } } })
        put(setting(tr("Contacto favorito", "Favorite contact", "Contato favorito"), q.contact.ifBlank { tr("Elegir", "Choose", "Escolher") }) { pickContact() })
        put(setting("WhatsApp", if (q.phone.isBlank()) tr("Agregar", "Add", "Adicionar") else "+${q.phone}") { askPhone() })
        put(setting(tr("Meta", "Goal", "Meta"), plural(plan.goalDays, tr("día", "day", "dia"), tr("días", "days", "dias"))) { ask(tr("¿De cuántos días es tu meta?", "How many days is your goal?", "De quantos dias é a sua meta?"), "${plan.goalDays}", "90", InputType.TYPE_CLASS_NUMBER, { if ((it.toIntOrNull() ?: 0) in 1..366) null else tr("Entre 1 y 366", "From 1 to 366", "Entre 1 e 366") }) { v -> change { it.copy(goalDays = v.toInt()) } } })
        put(setting(tr("Primer día de la meta", "First day of the goal", "Primeiro dia da meta"), plan.start.format(LONG_DATE)) { DatePickerDialog(this@settings, { _, y, m, d -> change { it.copy(start = LocalDate.of(y, m + 1, d)) } }, plan.start.year, plan.start.monthValue - 1, plan.start.dayOfMonth).show() })
    }
    section(tr("Apariencia", "Appearance", "Aparência"), listOf(when (q.mode) { Mode.AUTO -> tr("automático", "automatic", "automático"); Mode.LIGHT -> tr("claro", "light", "claro"); else -> tr("oscuro", "dark", "escuro") }, q.palette.label, Lang.now.label).joinToString(" · ")) {
        put(text(tr("Idioma", "Language", "Idioma"), 14f), 0)
        put(choice(listOf<Pair<String, Lang?>>(tr("Automático", "Automatic", "Automático") to null) + Lang.entries.map { it.label to it }, q.lang) { prefs { copy(lang = it) } })
        put(text(tr("Color", "Color", "Cor"), 14f), 12)
        put(choice(listOf(tr("Automático", "Automatic", "Automático") to Mode.AUTO, tr("Claro", "Light", "Claro") to Mode.LIGHT, tr("Oscuro", "Dark", "Escuro") to Mode.DARK), q.mode) { prefs { copy(mode = it) } })
        put(chips(*Palette.entries.map { x ->
            val open = best >= x.days; val k = x.colors(t.light)
            tap(text(if (open) x.label.cap() else tr("${x.label.cap()}\n${x.days} días", "${x.label.cap()}\n${x.days} days", "${x.label.cap()}\n${x.days} dias"), 13f, k.title, center = true).apply { setPadding(dp(12), dp(6), dp(12), dp(6)); minHeight = dp(50); alpha = if (open) 1f else .55f }, k.bg,
                if (open) tr("Paleta ${x.label}", "${x.label} palette", "Paleta ${x.label}") else tr("Paleta ${x.label}, se desbloquea con ${x.days} días seguidos", "${x.label} palette, unlocks with ${x.days} days in a row", "Paleta ${x.label}, desbloqueia com ${x.days} dias seguidos")) { if (open) prefs { copy(palette = x) } else toast(tr("Se desbloquea con ${x.days} días seguidos", "Unlocks with ${x.days} days in a row", "Desbloqueia com ${x.days} dias seguidos")) }
                .apply { background = box(k.bg, if (x == q.palette) t.title else t.off) }
        }.toTypedArray()), 10)
        put(toggle(tr("Animaciones", "Animations", "Animações"), q.animations) { prefs { copy(animations = it) } }, 10)
    }
    section(tr("Foto para compartir", "Photo to share", "Foto para compartilhar"), tr("Gato, fondo, título y qué mostrar", "Cat, background, title and what to show", "Gato, fundo, título e o que mostrar")) {
        put(button(tr("personalizar mi foto", "customize my photo", "personalizar minha foto")) { startActivity(android.content.Intent(this@settings, CardActivity::class.java)) }, 0)
    }
    section("Widget", tr("tamaño, transparencia y qué muestra", "size, transparency and what it shows", "tamanho, transparência e o que mostra")) {
        put(toggle(tr("Mostrar a ${q.petName}", "Show ${q.petName}", "Mostrar ${q.petName}"), q.widgetCat, tr("El tamaño chico siempre muestra a tu gato", "The small size always shows your cat", "O tamanho pequeno sempre mostra seu gato")) { prefs { copy(widgetCat = it) } }, 0)
        put(toggle(tr("Mostrar casillas del premio", "Show reward boxes", "Mostrar casas do prêmio"), q.widgetCafes, tr("En el tamaño grande", "In the large size", "No tamanho grande")) { prefs { copy(widgetCafes = it) } })
        put(toggle(tr("Ocultar nombres", "Hide names", "Ocultar nomes"), q.hideNames, tr("Verás «Toma 1», «Toma 2»…", "You'll see “Dose 1”, “Dose 2”…", "Você verá “Dose 1”, “Dose 2”…")) { prefs { copy(hideNames = it) } })
        put(text(tr("Opacidad del fondo", "Background opacity", "Opacidade do fundo"), 14f), 10)
        put(choice(listOf(100, 85, 70, 50).map { "$it %" to it }, q.widgetOpacity) { prefs { copy(widgetOpacity = it) } })
        put(text(tr("Poner en mi pantalla", "Add to my home screen", "Colocar na minha tela"), 14f), 12)
        put(chips(*listOf(tr("chico", "small", "pequeno") to SmallWidget::class.java, tr("mediano", "medium", "médio") to MediumWidget::class.java, tr("grande", "large", "grande") to PillWidget::class.java).map { (s, k) -> chip(s, false) { pinWidget(k) } }.toTypedArray()))
    }
    section(tr("Avisos y privacidad", "Reminders and privacy", "Avisos e privacidade"), if (q.privacy) tr("privacidad activada", "privacy on", "privacidade ativada") else tr("mensajes y nombres ocultos", "messages and hidden names", "mensagens e nomes ocultos")) {
        put(toggle(tr("Mensajes de ${q.petName}", "${q.petName}'s messages", "Mensagens de ${q.petName}"), q.catMessages, tr("En las notificaciones", "In notifications", "Nas notificações")) { prefs { copy(catMessages = it) } }, 0)
        put(toggle(tr("Modo de privacidad", "Privacy mode", "Modo de privacidade"), q.privacy, tr("Oculta nombres en widget y avisos, y bloquea capturas de la app", "Hides names in the widget and reminders, and blocks app screenshots", "Oculta nomes no widget e nos avisos, e bloqueia capturas de tela do app")) { prefs { copy(privacy = it) } })
    }
    section(tr("Mensajes de ${q.petName}", "${q.petName}'s messages", "Mensagens de ${q.petName}"), if (q.phrases.isEmpty()) tr("escribe frases para tus avisos", "write phrases for your reminders", "escreva frases para seus avisos") else plural(q.phrases.size, tr("frase tuya", "phrase of yours", "frase sua"), tr("frases tuyas", "phrases of yours", "frases suas"))) {
        put(text(tr("${q.petName} las dirá en los avisos, el widget y el inicio. Por ejemplo: «Te amo, tómate la pastilla».", "${q.petName} will say them in reminders, the widget and Home. For example: “I love you, take your pill”.", "${q.petName} vai dizer nos avisos, no widget e no início. Por exemplo: “Te amo, tome o remédio”."), 13f), 0)
        fun write(i: Int) = ask(if (i < 0) tr("Nueva frase", "New phrase", "Nova frase") else tr("Editar frase", "Edit phrase", "Editar frase"), q.phrases.getOrElse(i) { "" }, tr("Escribe algo lindo", "Write something sweet", "Escreva algo carinhoso"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, { if (i < 0 && it.isBlank()) tr("Escribe una frase", "Write a phrase", "Escreva uma frase") else if (it.length > 80) tr("Máximo 80 letras", "80 characters max", "Máximo de 80 letras") else null }) { v ->
            prefs { copy(phrases = if (i < 0) phrases + v else phrases.toMutableList().also { if (v.isBlank()) it.removeAt(i) else it[i] = v }) } }
        q.phrases.forEachIndexed { i, x -> put(tap(text(x, 15f, t.title).apply { setPadding(dp(12), dp(12), dp(12), dp(12)) }, t.slot, tr("$x. Editar", "$x. Edit", "$x. Editar")) { write(i) }) }
        if (q.phrases.isNotEmpty()) put(text(tr("Toca una para cambiarla; déjala vacía para quitarla.", "Tap one to change it; leave it empty to remove it.", "Toque em uma para alterar; deixe vazia para remover."), 12.5f))
        if (q.phrases.size < MAX_PHRASES) put(button(tr("agregar una frase", "add a phrase", "adicionar uma frase")) { write(-1) }, 10)
        if (q.phrases.isNotEmpty() && (q.privacy || !q.catMessages)) put(text(if (q.privacy) tr("Con el modo de privacidad no se muestran.", "They aren't shown in privacy mode.", "No modo de privacidade elas não aparecem.") else tr("Activa «Mensajes de ${q.petName}» en Avisos y privacidad para verlas.", "Turn on “${q.petName}'s messages” in Reminders and privacy to see them.", "Ative “Mensagens de ${q.petName}” em Avisos e privacidade para ver."), 12.5f))
    }
    val checks = Reminders.checks(a)
    section(tr("¿Llegan mis avisos?", "Are my reminders working?", "Meus avisos chegam?"), if (checks.all { it.ok }) tr("todo en orden", "all good", "tudo certo") else tr("hay algo por revisar", "something needs a look", "há algo para conferir")) {
        checks.forEachIndexed { i, x -> put(tap(row().apply {
            minimumHeight = dp(48); setPadding(dp(12), dp(8), dp(12), dp(8))
            addView(column().apply { addView(text(x.title, 15f, t.title)); addView(text(if (x.ok) tr("Bien", "Good", "Certo") else x.fix, 12.5f)) }, lp(0, weight = 1f))
            addView(image(Art(t, d).status(if (x.ok) Status.TAKEN else Status.PENDING, dp(26))), lp(26, 26, start = 10))
        }, t.slot, tr("${x.title}. ${if (x.ok) "Bien" else x.fix}", "${x.title}. ${if (x.ok) "Good" else x.fix}", "${x.title}. ${if (x.ok) "Certo" else x.fix}")) { openSettings(x.settings) }, if (i == 0) 0 else 6) }
        put(button(tr("mandar un aviso de prueba", "send a test reminder", "enviar um aviso de teste")) { Reminders.test(a); toast(tr("Cierra la app: llega en unos 10 segundos", "Close the app: it arrives in about 10 seconds", "Feche o app: chega em uns 10 segundos")) }, 10)
        put(text(tr("Si no llega, busca Pill & Purr en los ajustes de batería de tu teléfono: déjala sin restricciones y permite que se inicie sola. En Xiaomi, Huawei, Oppo y Samsung suele hacer falta.", "If it doesn't arrive, find Pill & Purr in your phone's battery settings: make it unrestricted and allow it to auto-start. Xiaomi, Huawei, Oppo and Samsung phones often need this.", "Se não chegar, procure Pill & Purr nas configurações de bateria do celular: deixe sem restrições e permita que inicie sozinho. Em Xiaomi, Huawei, Oppo e Samsung costuma ser necessário."), 12.5f), 10)
    }
    section(tr("Copia de seguridad", "Backup", "Backup"), tr("guardar o restaurar", "save or restore", "salvar ou restaurar")) {
        put(button(tr("guardar copia de seguridad", "save a backup", "salvar backup"), false) { val raw = Codec.encode(plan); export(tr("pill-and-purr-copia-$today.json", "pill-and-purr-backup-$today.json", "pill-and-purr-backup-$today.json"), "application/json") { it.write(raw.toByteArray()) } }, 0)
        put(button(tr("restaurar una copia", "restore a backup", "restaurar um backup"), false) { pickBackup() })
        put(text(tr("Todo se guarda solo en este teléfono. Las copias no están cifradas: guárdalas en un lugar seguro.", "Everything is stored only on this phone. Backups aren't encrypted: keep them somewhere safe.", "Tudo fica salvo só neste celular. Os backups não são criptografados: guarde em um lugar seguro."), 12.5f), 10)
    }
    section(tr("Privacidad", "Privacy", "Privacidade"), tr("qué pasa con tus datos", "what happens to your data", "o que acontece com seus dados")) { PRIVACY.forEachIndexed { i, x -> put(text(x, 14f), if (i == 0) 0 else 10) } }
    box.addView(text(tr("Pill & Purr registra hábitos. No es un dispositivo médico y no diagnostica, trata, cura ni previene ninguna enfermedad. No recomienda medicamentos ni cambia dosis. Si olvidas una toma, no tomes de más para recuperar la racha: consulta tu receta o a tu médico.", "Pill & Purr logs habits. It is not a medical device and does not diagnose, treat, cure or prevent any medical condition. It doesn't recommend medicines or change doses. If you miss a dose, don't take extra to save your streak: check your prescription or ask your doctor.", "Pill & Purr registra hábitos. Não é um dispositivo médico e não diagnostica, trata, cura nem previne nenhuma doença. Não recomenda medicamentos nem altera doses. Se esquecer uma dose, não tome a mais para recuperar a sequência: consulte sua receita ou seu médico."), 13f), lp(top = 18))
}
