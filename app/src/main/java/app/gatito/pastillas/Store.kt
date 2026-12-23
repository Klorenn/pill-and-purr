package app.gatito.pastillas

import android.content.Context
import android.content.res.Configuration
import java.time.LocalDate
import java.time.LocalDateTime

/** Guarda todo en el teléfono. Los datos nunca salen por su cuenta. */
object Store {
    private var cache: Pair<String, Plan>? = null
    private fun prefs(c: Context) = c.getSharedPreferences("plan", Context.MODE_PRIVATE)
    fun today(): LocalDate = dayOf(LocalDateTime.now())

    /** Lanza una excepción si los datos están dañados; nunca los sobrescribe por su cuenta. */
    @Synchronized
    fun load(c: Context): Plan {
        if (cache == null) Lang.now = Lang.system()
        val raw = prefs(c).getString("json", null) ?: return Plan(start = today()).rollover(today())
        val plan = cache?.takeIf { it.first == raw }?.second ?: Codec.decode(raw).also { cache = raw to it }
        speak(plan)
        return plan.rollover(today())
    }

    @Synchronized
    fun update(c: Context, change: (Plan) -> Plan): Plan = change(load(c)).also { save(c, it) }

    @Synchronized
    fun save(c: Context, p: Plan) {
        val raw = Codec.encode(p)
        check(prefs(c).edit().putString("json", raw).commit()) { "No se pudo guardar" }
        cache = raw to p; speak(p)
    }
    private fun speak(p: Plan) { Lang.now = p.prefs.lang ?: Lang.system() }

    fun colors(c: Context, p: Plan): Colors {
        val light = when (p.prefs.mode) {
            Mode.LIGHT -> true
            Mode.DARK -> false
            Mode.AUTO -> c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
        }
        val palette = p.prefs.palette.takeIf { p.streaks(today()).best >= it.days } ?: Palette.AZUL
        return palette.colors(light)
    }

    /** Redibuja widgets y reprograma avisos después de cualquier cambio. */
    fun changed(c: Context) { PillWidget.refresh(c); Reminders.schedule(c) }
}
