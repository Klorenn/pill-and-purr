package app.gatito.pastillas

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.RemoteViews

/** Grande. Conserva el nombre de la primera versión para no perder los widgets ya colocados. */
open class PillWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) {
        ids.forEach { put(c, m, it, m.getAppWidgetOptions(it), javaClass) }
        runCatching { Reminders.schedule(c) }
    }

    override fun onAppWidgetOptionsChanged(c: Context, m: AppWidgetManager, id: Int, o: Bundle) = put(c, m, id, o, javaClass)

    companion object {
        private val kinds = mapOf(PillWidget::class.java to (340 to 360), MediumWidget::class.java to (340 to 170), SmallWidget::class.java to (160 to 170))

        fun refresh(c: Context) {
            val m = AppWidgetManager.getInstance(c)
            kinds.keys.forEach { k -> m.getAppWidgetIds(ComponentName(c, k)).forEach { put(c, m, it, m.getAppWidgetOptions(it), k) } }
        }

        private fun put(c: Context, m: AppWidgetManager, id: Int, o: Bundle, kind: Class<*>) {
            val (dw, dh) = kinds[kind] ?: (340 to 360)
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: dw
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: dh
            m.updateAppWidget(id, try { WidgetRenderer(c, Store.load(c), w, h).build() } catch (e: Exception) { Log.e("PillWidget", "No se pudo dibujar", e); error(c) })
        }

        fun open(c: Context): PendingIntent = PendingIntent.getActivity(c, 1, Intent(c, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

        /** Falla técnica: Padme enojada y sin tomas a la vista. */
        private fun error(c: Context) = RemoteViews(c.packageName, R.layout.w_small).apply {
            val t = Palette.AZUL.colors(false)
            setInt(R.id.bg, "setColorFilter", t.bg)
            removeAllViews(R.id.cat); addView(R.id.cat, RemoteViews(c.packageName, R.layout.gato_quieto).apply { setImageViewResource(R.id.f0, Cat.res(c, Pet.PADME, Mood.ANGRY, 0)) })
            setTextViewText(R.id.title, tr("Algo falló, toca aquí", "Something failed, tap here", "Algo falhou, toque aqui")); setTextColor(R.id.title, t.title)
            setViewVisibility(R.id.progress, View.GONE); setViewVisibility(R.id.buttons, View.GONE)
            setOnClickPendingIntent(android.R.id.background, open(c))
        }
    }
}

class MediumWidget : PillWidget()
class SmallWidget : PillWidget()

private class WidgetRenderer(private val c: Context, private val p: Plan, private val w: Int, private val h: Int) {
    private enum class Size(val layout: Int) { SMALL(R.layout.w_small), MEDIUM(R.layout.w_medium), LARGE(R.layout.w_large) }

    private val today = Store.today()
    private val size = if (w < 215) Size.SMALL else if (h < 245) Size.MEDIUM else Size.LARGE
    private val t = Store.colors(c, p)
    private val density = c.resources.displayMetrics.density
    private val art = Art(t, density)
    private val v = RemoteViews(c.packageName, size.layout)
    private val doses = p.doses(today)
    private val streak = p.streaks(today)
    private val cafes = p.cafes(today)
    private val complete = p.isComplete(today)
    private val mood = p.mood(today)
    private val complaint = p.complaint(today)
    private val hidden = p.prefs.privacy || p.prefs.hideNames

    private fun show(id: Int, yes: Boolean) = v.setViewVisibility(id, if (yes) View.VISIBLE else View.GONE)
    private fun label(id: Int, s: String, color: Int) { v.setTextViewText(id, s); v.setTextColor(id, color) }

    fun build(): RemoteViews {
        v.setInt(R.id.bg, "setColorFilter", t.bg)
        v.setInt(R.id.bg, "setImageAlpha", p.prefs.widgetOpacity * 255 / 100)
        v.setOnClickPendingIntent(android.R.id.background, PillWidget.open(c))
        cat()
        val taken = doses.count { it.status == Status.TAKEN }
        val low = if (MEDICAL) p.activeMeds.filter { it.isLow } else emptyList()
        label(R.id.title, when {
            p.activeMeds.isEmpty() -> tr("¡Hola!", "Hi there!", "Olá!")
            complete && streak.current in MILESTONES -> tr("¡${streak.current} días seguidos!", "${streak.current} days in a row!", "${streak.current} dias seguidos!")
            complete -> tr("¡Día completo!", "All done today!", "Dia completo!")
            doses.isEmpty() -> (if (MEDICAL) tr("Hoy no hay tomas", "No doses today", "Hoje não há doses") else tr("Hoy no hay hábitos", "No habits today", "Hoje não há hábitos"))
            complaint != null -> complaint
            else -> tr("Hoy: $taken de ${doses.size}", "Today: $taken of ${doses.size}", "Hoje: $taken de ${doses.size}")
        }, t.title)
        if (size != Size.SMALL) label(R.id.text, when {
            p.activeMeds.isEmpty() -> (if (MEDICAL) tr("Toca para agregar tus tomas", "Tap to add your doses", "Toque para adicionar suas doses") else tr("Toca para agregar tus hábitos", "Tap to add your habits", "Toque para adicionar seus hábitos"))
            complaint != null -> tr("Hoy: $taken de ${doses.size}", "Today: $taken of ${doses.size}", "Hoje: $taken de ${doses.size}")
            cafes > 0 -> tr("Tienes ${plural(cafes, "premio", "premios")} por canjear", "${plural(cafes, "reward", "rewards")} to redeem", "Você tem ${plural(cafes, "prêmio", "prêmios")} para resgatar")
            low.isNotEmpty() -> lowText(low, hidden)
            p.streakLost(today) -> tr("Se cortó la racha: 0 de ${p.prefs.prizeDays}", "Streak lost: 0 of ${p.prefs.prizeDays}", "A sequência parou: 0 de ${p.prefs.prizeDays}")
            // La frase propia sale mientras falta alguna toma; al completar vuelve la racha.
            else -> p.prefs.phrase(today.dayOfYear)?.takeIf { !complete && doses.isNotEmpty() } ?: tr("Racha: ${plural(streak.current, "día", "días")}", "Streak: ${plural(streak.current, "day", "days")}", "Sequência: ${plural(streak.current, "dia", "dias")}")
        }, t.text)
        if (size == Size.LARGE) label(R.id.header, listOf(if (p.prefs.name.isBlank()) p.prefs.petName else tr("${p.prefs.name} y ${p.prefs.petName}", "${p.prefs.name} & ${p.prefs.petName}", "${p.prefs.name} e ${p.prefs.petName}"), tr("día ${p.goalDay(today)} de ${p.goalDays}", "day ${p.goalDay(today)} of ${p.goalDays}", "dia ${p.goalDay(today)} de ${p.goalDays}")).filter { it.isNotBlank() }.joinToString(" · "), t.text)
        show(R.id.progress, doses.isNotEmpty())
        if (doses.isNotEmpty()) {
            v.setImageViewBitmap(R.id.progress, art.progress(doses, if (size == Size.SMALL) 130f else 190f))
            v.setContentDescription(R.id.progress, (if (MEDICAL) tr("$taken de ${doses.size} tomas", "$taken of ${doses.size} doses", "$taken de ${doses.size} doses") else tr("$taken de ${doses.size} hábitos", "$taken of ${doses.size} habits", "$taken de ${doses.size} hábitos")))
        }
        val buttons = buttons()
        if (size != Size.SMALL) {
            val boxes = size == Size.LARGE && p.prefs.widgetCafes
            if (size == Size.LARGE) {
                show(R.id.cafes, boxes)
                if (boxes) {
                    val n = p.cafeBoxes(today)
                    v.setImageViewBitmap(R.id.cafes, art.boxes(n, cafes, p.prefs.prizeDays, !p.prefs.pickPrize && p.prefs.fixed == COFFEE))
                    v.setContentDescription(R.id.cafes, tr("$n de ${p.prefs.prizeDays} días para el siguiente premio", "$n of ${p.prefs.prizeDays} days to the next reward", "$n de ${p.prefs.prizeDays} dias para o próximo prêmio"))
                }
            }
            val free = if (size == Size.LARGE) h - 32 - 104 - (if (boxes) 44 else 0) else h - 28 - 50
            rows(maxOf(1, (free - (if (buttons) 50 else 0)) / 42))
        }
        return v
    }

    private fun cat() {
        val yes = p.prefs.widgetCat || size == Size.SMALL
        show(R.id.cat, yes)
        if (!yes) return
        val (hat, prop) = Cat.worn(p, streak.best)
        val pet = p.prefs.pet
        v.setContentDescription(R.id.cat, p.prefs.petName)
        v.removeAllViews(R.id.cat)
        v.addView(R.id.cat, if (p.prefs.animations) RemoteViews(c.packageName, R.layout.gato_vestido).apply {
            intArrayOf(R.id.f0, R.id.f1, R.id.f2, R.id.f3, R.id.f4, R.id.f5, R.id.f6, R.id.f7).forEachIndexed { k, id ->
                if (hat == null && prop == null && pet != Pet.MIO) setImageViewResource(id, Cat.res(c, pet, mood, k)) else setImageViewBitmap(id, Cat.frame(c, pet, mood, k, hat, prop, 250))
            }
        } else RemoteViews(c.packageName, R.layout.gato_quieto).apply { setImageViewBitmap(R.id.f0, Cat.frame(c, pet, mood, Cat.still(mood), hat, prop, 300)) })
    }

    private fun rows(max: Int) {
        v.removeAllViews(R.id.rows)
        // Pendientes primero; si no caben todas, la última fila lo dice.
        val sorted = doses.sortedBy { it.status != Status.PENDING }
        val shown = if (sorted.size > max) sorted.take(maxOf(1, max - 1)) else sorted
        shown.forEach { v.addView(R.id.rows, row(it)) }
        if (sorted.size > shown.size && max > 1) v.addView(R.id.rows, base(tr("Y ${sorted.size - shown.size} más", "And ${sorted.size - shown.size} more", "E mais ${sorted.size - shown.size}")).apply {
            setViewVisibility(R.id.row_check, View.GONE); setOnClickPendingIntent(R.id.row, PillWidget.open(c)) })
    }

    private fun base(name: String) = RemoteViews(c.packageName, R.layout.w_dose).apply {
        setInt(R.id.row_bg, "setColorFilter", t.slot)
        setTextViewText(R.id.row_name, name); setTextColor(R.id.row_name, t.title); setTextColor(R.id.row_time, t.text)
    }

    private fun row(d: Dose): RemoteViews {
        val med = p.meds.firstOrNull { it.id == d.medId }
        val name = if (hidden) (if (MEDICAL) tr("Toma ${doses.indexOf(d) + 1}", "Dose ${doses.indexOf(d) + 1}", "Dose ${doses.indexOf(d) + 1}") else tr("Hábito ${doses.indexOf(d) + 1}", "Habit ${doses.indexOf(d) + 1}", "Hábito ${doses.indexOf(d) + 1}")) else d.name
        val color = if (hidden) t.lit else MED_COLORS[med?.color ?: 0]
        return base(name).apply {
            setImageViewBitmap(R.id.row_icon, Pixel.bitmap(MED_ICONS[if (hidden) 0 else med?.icon ?: 0].second, 66, color))
            setTextViewText(R.id.row_time, if (d.status == Status.SKIPPED) (if (MEDICAL) tr("Omitida", "Skipped", "Pulada") else tr("Omitido", "Skipped", "Pulado")) else d.at?.toLocalTime()?.let { shortTime(it) } ?: shortTime(d.time))
            setImageViewBitmap(R.id.row_check, art.status(d.status, 70))
            // Tocar alterna: pendiente → tomada, y registrada → pendiente para corregir un toque accidental.
            val next = if (d.status == Status.PENDING) Status.TAKEN else Status.PENDING
            setContentDescription(R.id.row_check, if (next == Status.TAKEN) (if (MEDICAL) tr("Marcar $name como tomada", "Mark $name as taken", "Marcar $name como tomada") else tr("Marcar $name como hecho", "Mark $name as done", "Marcar $name como feito")) else tr("Deshacer $name", "Undo $name", "Desfazer $name"))
            setOnClickPendingIntent(R.id.row, PillReceiver.mark(c, today, d.key, next))
        }
    }

    private fun buttons(): Boolean {
        val next = p.pending(today).firstOrNull()
        val small = size == Size.SMALL
        val list = buildList {
            if (p.activeMeds.isEmpty()) add(tr("agregar", "add", "adicionar") to PillWidget.open(c))
            if (small && next != null) add((if (MEDICAL) tr("tomé la de ${shortTime(next.time)}", "took the ${shortTime(next.time)}", "tomei a das ${shortTime(next.time)}") else tr("hice el de ${shortTime(next.time)}", "did the ${shortTime(next.time)}", "fiz o das ${shortTime(next.time)}")) to PillReceiver.mark(c, today, next.key, Status.TAKEN))
            if (cafes > 0) add((if (small) tr("canjear", "redeem", "resgatar") else tr("canjear premio", "redeem reward", "resgatar prêmio")) to ShareActivity.redeem(c, p.redemptions.size))
            if (complete) add(tr("compartir", "share", "compartilhar") to ShareActivity.day(c))
        }.take(if (small) 1 else 2)
        show(R.id.buttons, list.isNotEmpty())
        listOf(Triple(R.id.b1, R.id.b1_bg, R.id.b1_text), Triple(R.id.b2, R.id.b2_bg, R.id.b2_text)).forEachIndexed { i, (box, bg, text) ->
            show(box, i < list.size)
            if (i < list.size) {
                v.setInt(bg, "setColorFilter", if (i == 0) t.main else t.slot)
                label(text, list[i].first.cap(), if (i == 0) t.onMain else t.title)
                v.setOnClickPendingIntent(box, list[i].second)
            }
        }
        return list.isNotEmpty()
    }
}
