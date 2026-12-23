package app.gatito.pastillas

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

object Reminders {
    private const val CHANNEL = "tomas"
    private const val STOCK = "inventario"
    private const val CHEER = "logros"
    private const val VISITS = "citas"
    private const val KEYS = "tomas"
    private const val KIND = "tipo"
    private fun manager(c: Context) = c.getSystemService(NotificationManager::class.java)

    fun schedule(c: Context) {
        val at = Store.load(c).nextWake(LocalDateTime.now())
        val millis = at.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val pi = PendingIntent.getBroadcast(c, 0, Intent(c, PillReceiver::class.java).setAction(PillReceiver.WAKE).putExtra("at", at.toString()),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val am = c.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pi)
    }

    fun enabled(c: Context) = manager(c).areNotificationsEnabled() && manager(c).getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    fun exact(c: Context) = Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** Lo que puede impedir que un aviso llegue a tiempo. */
    data class Check(val title: String, val ok: Boolean, val fix: String, val settings: String)
    fun checks(c: Context) = listOfNotNull(
        Check(tr("Permiso de avisos", "Notification permission", "Permissão de avisos"), enabled(c), tr("Está apagado. Toca para activarlo", "It's off. Tap to turn it on", "Está desligada. Toque para ativar"), Settings.ACTION_APP_NOTIFICATION_SETTINGS),
        if (Build.VERSION.SDK_INT < 31) null else Check(tr("Avisar a la hora exacta", "Remind at the exact time", "Avisar na hora exata"), exact(c), tr("Podría llegar tarde. Toca para permitirlo", "It may arrive late. Tap to allow it", "Pode chegar atrasado. Toque para permitir"), Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM),
        Check(tr("Batería sin restricciones", "Unrestricted battery", "Bateria sem restrições"), c.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(c.packageName), tr("Recomendado: toca y elige «Sin restricciones»", "Recommended: tap and choose “Unrestricted”", "Recomendado: toque e escolha “Sem restrições”"), Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
    )

    /** Prueba el camino completo: alarma, receptor y aviso. */
    fun test(c: Context) {
        val at = System.currentTimeMillis() + 10_000
        val pi = PendingIntent.getBroadcast(c, 0, Intent(c, PillReceiver::class.java).setAction(PillReceiver.TEST), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val am = c.getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
    }
    fun showTest(c: Context) { val p = Store.load(c)
        manager(c).notify("prueba", 4, builder(c, CHANNEL, tr("Hora de las tomas", "Dose reminders", "Hora das doses"), NotificationManager.IMPORTANCE_HIGH)
            .setLargeIcon(Cat.face(c, p.prefs.pet, Mood.HAPPY, Store.colors(c, p).slot)).setContentTitle(tr("${p.prefs.petName}: ¡Tus avisos funcionan!", "${p.prefs.petName}: Your reminders work!", "${p.prefs.petName}: Seus avisos funcionam!")).setContentText(tr("Así te avisaré a la hora de tus tomas.", "This is how I'll remind you to take your doses.", "É assim que vou avisar na hora das suas doses.")).build()) }

    fun cancelAll(c: Context) = manager(c).cancelAll()
    /** Quita una toma de su aviso. Si quedan otras del mismo horario, el aviso sigue con ellas, sin volver a sonar. */
    fun cancel(c: Context, key: String) = manager(c).activeNotifications.forEach { n ->
        val keys = n.notification.extras.getStringArray(KEYS) ?: return@forEach
        if (key !in keys) return@forEach
        val p = Store.load(c); val today = Store.today()
        val rest = p.doses(today).filter { it.key != key && it.key in keys && it.status == Status.PENDING }
        if (rest.isEmpty()) manager(c).cancel(n.tag, n.id) else post(c, p, today, rest, Kind.valueOf(n.notification.extras.getString(KIND)!!), true)
    }

    private fun builder(c: Context, channel: String, name: String, importance: Int): Notification.Builder {
        manager(c).createNotificationChannel(NotificationChannel(channel, name, importance))
        return Notification.Builder(c, channel).setSmallIcon(R.drawable.ic_pill).setContentIntent(PillWidget.open(c))
            .setColor(Store.colors(c, Store.load(c)).slot).setAutoCancel(true)
    }

    /** Un solo aviso por horario, aunque haya varias tomas. */
    fun notify(c: Context, p: Plan, day: LocalDate, events: List<Event>) = events.groupBy { it.dose.time }.values.forEach { l ->
        post(c, p, day, l.map { it.dose }.distinctBy { it.key }, l.maxBy { it.at }.kind, false)
    }

    private fun post(c: Context, p: Plan, day: LocalDate, doses: List<Dose>, kind: Kind, quiet: Boolean) {
        val late = p.overdue(day, LocalDateTime.now()).map { it.key }; val angry = doses.any { it.key in late }
        val text = p.prefs.notice(doses, kind, day.dayOfYear + doses[0].time.hour, angry); val keys = doses.map { it.key }
        fun action(label: String, pi: PendingIntent) = Notification.Action.Builder(null, label, pi).build()
        val public = builder(c, CHANNEL, tr("Hora de las tomas", "Dose reminders", "Hora das doses"), NotificationManager.IMPORTANCE_HIGH).setContentTitle("Pill & Purr").setContentText(tr("Tienes ${plural(doses.size, "toma pendiente", "tomas pendientes")}", "You have ${plural(doses.size, "pending dose", "pending doses")}", "Você tem ${plural(doses.size, "dose pendente", "doses pendentes")}")).build()
        val n = builder(c, CHANNEL, tr("Hora de las tomas", "Dose reminders", "Hora das doses"), NotificationManager.IMPORTANCE_HIGH)
            .setLargeIcon(Cat.face(c, p.prefs.pet, if (angry) Mood.ANGRY else Mood.NEUTRAL, Store.colors(c, p).slot))
            .setContentTitle(text.title).setContentText(text.short).setStyle(Notification.BigTextStyle().bigText(text.long))
            .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(public)
            .setOnlyAlertOnce(quiet).addExtras(Bundle().apply { putStringArray(KEYS, keys.toTypedArray()); putString(KIND, kind.name) })
            .addAction(action(if (keys.size == 1) tr("Ya la tomé", "Took it", "Já tomei") else tr("Ya las tomé", "Took them", "Já tomei todas"), PillReceiver.mark(c, day, keys, Status.TAKEN)))
            .addAction(action(tr("En 10 min", "In 10 min", "Em 10 min"), PillReceiver.snooze(c, day, keys)))
            .addAction(action(tr("Omitir", "Skip", "Pular"), PillReceiver.mark(c, day, keys, Status.SKIPPED)))
            .build()
        manager(c).notify("toma:${doses[0].time}", 1, n)
    }

    fun visit(c: Context, p: Plan, v: Visit) {
        val text = p.prefs.visitNotice(v, LocalDate.now())
        val name = tr("Citas y recetas", "Appointments and prescriptions", "Consultas e receitas")
        val public = builder(c, VISITS, name, NotificationManager.IMPORTANCE_HIGH).setContentTitle("Pill & Purr").setContentText(tr("Tienes un recordatorio", "You have a reminder", "Você tem um lembrete")).build()
        manager(c).notify("cita:${v.id}", 5, builder(c, VISITS, name, NotificationManager.IMPORTANCE_HIGH)
            .setLargeIcon(Cat.face(c, p.prefs.pet, Mood.NEUTRAL, Store.colors(c, p).slot)).setContentTitle(text.title).setContentText(text.short).setStyle(Notification.BigTextStyle().bigText(text.long))
            .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(public).build())
    }
    fun cancelVisit(c: Context, id: String) = manager(c).cancel("cita:$id", 5)

    /** Festejo silencioso que se quita solo. */
    fun cheer(c: Context, p: Plan) {
        manager(c).notify("logro", 3, builder(c, CHEER, tr("Días completos", "Completed days", "Dias completos"), NotificationManager.IMPORTANCE_LOW)
            .setLargeIcon(Cat.face(c, p.prefs.pet, Mood.HAPPY, Store.colors(c, p).slot)).setTimeoutAfter(15_000)
            .setContentTitle(if (p.prefs.catMessages) tr("${p.prefs.petName}: ¡Día completo!", "${p.prefs.petName}: All done today!", "${p.prefs.petName}: Dia completo!") else tr("¡Día completo!", "All done today!", "Dia completo!"))
            .setContentText(tr("Racha de ${plural(p.streaks(Store.today()).current, "día", "días")}", "${p.streaks(Store.today()).current}-day streak", "Sequência de ${plural(p.streaks(Store.today()).current, "dia", "dias")}")).build())
    }

    /** Avisa solo cuando un inventario acaba de cruzar su límite. */
    fun stockCheck(c: Context, before: Plan, after: Plan) = after.meds.filter { m -> m.isLow && before.meds.firstOrNull { it.id == m.id }?.isLow == false }.forEach { m ->
        val text = if (after.prefs.privacy) tr("Revisa tu inventario", "Check your stock", "Confira seu estoque") else tr("${if (m.stock == 1) "Queda" else "Quedan"} ${m.stock} de ${m.name}", "${m.stock} ${m.name} left", "${if (m.stock == 1) "Resta" else "Restam"} ${m.stock} de ${m.name}")
        manager(c).notify("stock:${m.id}", 2, builder(c, STOCK, tr("Inventario bajo", "Low stock", "Estoque baixo"), NotificationManager.IMPORTANCE_DEFAULT)
            .setContentTitle(tr("Queda poco inventario", "Stock is running low", "O estoque está acabando")).setContentText(text).setVisibility(Notification.VISIBILITY_PRIVATE).build())
    }
}

class PillReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        try { handle(c, i) } catch (e: Exception) { Log.e("PillReceiver", "No se pudo procesar ${i.action}", e) }
        PillWidget.refresh(c)
        runCatching { Reminders.schedule(c) }
    }

    private fun handle(c: Context, i: Intent) {
        val now = LocalDateTime.now()
        val today = dayOf(now)
        val path = i.data?.pathSegments.orEmpty()
        // Un botón viejo (de ayer) no debe marcar la toma de hoy.
        val keys = path.getOrNull(1)?.takeIf { path[0] == today.toString() }?.split(",").orEmpty()
        when (i.action) {
            MARK -> if (keys.isNotEmpty()) {
                val before = Store.load(c)
                val after = Store.update(c) { keys.fold(it) { p, key -> p.mark(today, key, Status.valueOf(path[2]), now.withNano(0)) } }
                keys.forEach { Reminders.cancel(c, it) }
                Reminders.stockCheck(c, before, after)
                if (i.getBooleanExtra(NOTICE, false) && !before.isComplete(today) && after.isComplete(today)) Reminders.cheer(c, after)
            }
            SNOOZE -> if (keys.isNotEmpty()) {
                Store.update(c) { it.copy(snoozes = it.snoozes + keys.associateWith { now.withNano(0).plusMinutes(10) }) }
                keys.forEach { Reminders.cancel(c, it) }
            }
            WAKE -> {
                val at = LocalDateTime.parse(i.getStringExtra("at"))
                if (at == dayStart(today)) Reminders.cancelAll(c)
                Store.load(c).let { p -> Reminders.notify(c, p, today, p.events(today).filter { it.at == at }); p.visitEvents().filter { it.first == at }.forEach { Reminders.visit(c, p, it.second) } }
            }
            TEST -> Reminders.showTest(c)
            Intent.ACTION_BOOT_COMPLETED -> // Avisar lo que se perdió con el teléfono apagado.
                Store.load(c).let { p -> Reminders.notify(c, p, today, p.events(today).filter { it.at <= now }); p.visitEvents().filter { it.first <= now && it.second.at > now }.distinctBy { it.second.id }.forEach { Reminders.visit(c, p, it.second) } }
            Intent.ACTION_MY_PACKAGE_REPLACED -> Reminders.cancelAll(c)
        }
    }

    companion object {
        const val MARK = "app.gatito.pastillas.MARK"
        const val SNOOZE = "app.gatito.pastillas.SNOOZE"
        const val TEST = "app.gatito.pastillas.TEST"
        const val WAKE = "app.gatito.pastillas.WAKE"

        private const val NOTICE = "aviso"

        private fun broadcast(c: Context, action: String, notice: Boolean, vararg path: String) = PendingIntent.getBroadcast(c, 0,
            Intent(c, PillReceiver::class.java).setAction(action).putExtra(NOTICE, notice).setData(path.fold(Uri.Builder().scheme("pastilla").authority("toma")) { b, s -> b.appendPath(s) }.build()), PendingIntent.FLAG_IMMUTABLE)

        /** Desde un aviso: una o varias tomas del mismo horario. */
        fun mark(c: Context, day: LocalDate, keys: List<String>, status: Status) = broadcast(c, MARK, true, "$day", keys.joinToString(","), status.name, "aviso")
        /** Desde el widget. */
        fun mark(c: Context, day: LocalDate, key: String, status: Status) = broadcast(c, MARK, false, "$day", key, status.name)
        fun snooze(c: Context, day: LocalDate, keys: List<String>) = broadcast(c, SNOOZE, true, "$day", keys.joinToString(","))
    }
}
