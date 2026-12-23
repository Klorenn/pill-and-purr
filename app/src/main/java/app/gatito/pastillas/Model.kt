package app.gatito.pastillas

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** El día de tomas cambia a las 4:00 a. m., para que una toma nocturna marcada después de medianoche cuente bien. */
const val DAY_START_HOUR = 4
/** Días seguidos que pide cada premio, si no se cambia. */
const val DAYS_PER_CAFE = 7
val PRIZE_DAYS = listOf(3, 5, 7, 10, 14)
val MILESTONES = listOf(7, 14, 30, 60, 100, 365)

enum class Status { PENDING, TAKEN, SKIPPED }
enum class Repeat { DAILY, WEEKDAYS, EVERY_N }
enum class Mode { AUTO, LIGHT, DARK }
enum class Mood { NEUTRAL, HAPPY, THINKING, ANGRY, COFFEE, RESTING }

data class Med(
    val id: String,
    val name: String,
    val times: List<LocalTime>,
    val from: LocalDate,
    val dose: String = "",
    val repeat: Repeat = Repeat.DAILY,
    /** 1 = lunes … 7 = domingo. */
    val weekdays: Set<Int> = emptySet(),
    val everyN: Int = 2,
    val color: Int = 0,
    val icon: Int = 0,
    val archived: Boolean = false,
    /** Unidades que quedan; null si no se lleva inventario. */
    val stock: Int? = null,
    val perDose: Int = 1,
    val lowAt: Int = 5,
    val remind: Boolean = true,
    /** Minutos de anticipación del aviso. */
    val lead: Int = 0,
    /** Minutos para el segundo aviso; 0 lo apaga. */
    val followUp: Int = 60,
) {
    val isLow get() = stock != null && !archived && stock <= lowAt
}

/** Una toma programada de un día. Guarda copia del nombre y la dosis: editar un medicamento no cambia el pasado. */
data class Dose(
    val medId: String,
    val name: String,
    val amount: String,
    val time: LocalTime,
    val status: Status = Status.PENDING,
    /** Hora real en que se tomó. */
    val at: LocalDateTime? = null,
    /** Unidades descontadas del inventario, para devolver justo esas al corregir. */
    val used: Int = 0,
) {
    val key get() = "$medId@$time"
}

data class Redemption(val id: Int, val at: LocalDateTime, val prize: String = COFFEE)

/** Los premios incluidos se guardan con este nombre; en pantalla se muestran con prizeLabel. */
const val COFFEE = "cafecito"
val PRIZES = listOf(COFFEE, "postre", "helado", "salida a almorzar", "ida al cine", "masaje")

/** Un premio inventado por la persona. `icon` es una clave de PrizeIcons.all. */
data class Prize(val name: String, val icon: String = "gift")
/** Premios propios sin la compra única. */
const val FREE_PRIZES = 1

/** Aspecto de la foto para compartir. Lo que está en null sigue a la app. */
data class CardStyle(
    val pet: Pet? = null, val pose: Mood = Mood.HAPPY, val palette: Palette? = null, val light: Boolean? = null, val square: Boolean = false,
    val title: String = DAY_DONE, val streak: Boolean = true, val progress: Boolean = true, val date: Boolean = true, val name: Boolean = false, val accessories: Boolean = true,
) {
    /** El título de fábrica se traduce; uno escrito por la persona queda igual. */
    val shownTitle get() = if (title == DAY_DONE) tr(DAY_DONE, "All done today!", "Dia completo!") else title
}
private const val DAY_DONE = "¡Día completo!"

data class Prefs(
    val pet: Pet = Pet.PADME,
    val name: String = "",
    val mode: Mode = Mode.AUTO,
    /** null sigue el idioma del teléfono. */
    val lang: Lang? = null,
    val palette: Palette = Palette.AZUL,
    val animations: Boolean = true,
    val privacy: Boolean = false,
    val hideNames: Boolean = false,
    val widgetCat: Boolean = true,
    val widgetCafes: Boolean = true,
    /** Opacidad del fondo del widget, en porcentaje. */
    val widgetOpacity: Int = 100,
    val catMessages: Boolean = true,
    val hat: String = "",
    val prop: String = "",
    val contact: String = "",
    val phone: String = "",
    /** Último premio elegido; solo cuenta si `pickPrize` está activo. */
    val prize: String = COFFEE,
    /** Elegir el premio en cada canje; si no, siempre es `fixed`. */
    val pickPrize: Boolean = false,
    val fixed: String = COFFEE,
    val prizes: List<Prize> = emptyList(),
    val prizeDays: Int = DAYS_PER_CAFE,
    /** Desde cuándo cuenta `prizeDays`; lo ganado antes está en `bonusCafes`. */
    val prizeFrom: LocalDate? = null,
    val cats: List<CatLook> = emptyList(),
    /** Cuál de `cats` se usa cuando `pet` es MIO. */
    val mine: Int = 0,
    /** Frases propias para la voz del gato. */
    val phrases: List<String> = emptyList(),
    /** Sugerir en Inicio que ponga el widget. */
    val widgetTip: Boolean = true,
    val card: CardStyle = CardStyle(),
) {
    val custom get() = cats.getOrNull(mine)
    val petName get() = if (pet == Pet.MIO) custom?.name ?: pet.label else pet.label

    /** Guarda un gato y lo elige. Un índice fuera de la lista agrega uno nuevo. */
    fun putCat(index: Int, cat: CatLook): Prefs = when {
        index in cats.indices -> copy(cats = cats.toMutableList().also { it[index] = cat }, mine = index, pet = Pet.MIO)
        cats.size >= MAX_CATS -> this
        else -> copy(cats = cats + cat, mine = cats.size, pet = Pet.MIO)
    }
    /** Al quitar el gato en uso vuelve Padme; la foto deja de apuntar a un gato que no existe. */
    fun dropCat(index: Int): Prefs {
        if (index !in cats.indices) return this
        val left = cats.filterIndexed { i, _ -> i != index }
        return copy(cats = left, mine = if (index < mine) mine - 1 else if (index == mine) 0 else mine, pet = if (pet == Pet.MIO && index == mine) Pet.PADME else pet,
            card = if (card.pet == Pet.MIO && index == mine) card.copy(pet = null) else card)
    }
    /** Frase propia del día; con privacidad no se usan, porque podrían nombrar un medicamento. */
    fun phrase(seed: Int): String? = if (privacy || !catMessages || phrases.isEmpty()) null else phrases[Math.floorMod(seed, phrases.size)]

    /** Cómo se nombra el siguiente premio antes de canjearlo. */
    val reward get() = if (pickPrize) tr("premio", "reward", "prêmio") else prizeLabel(fixed)

    /** Guarda un premio propio. Al renombrar el que está en uso, sigue en uso. */
    fun putPrize(index: Int, x: Prize): Prefs {
        val old = prizes.getOrNull(index) ?: return copy(prizes = prizes + x, fixed = if (pickPrize) fixed else x.name)
        return copy(prizes = prizes.toMutableList().also { it[index] = x }, fixed = if (fixed == old.name) x.name else fixed, prize = if (prize == old.name) x.name else prize)
    }
    fun dropPrize(index: Int): Prefs {
        val old = prizes.getOrNull(index) ?: return this
        return copy(prizes = prizes - old, fixed = if (fixed == old.name) COFFEE else fixed, prize = if (prize == old.name) COFFEE else prize)
    }
}

data class Plan(
    val meds: List<Med> = emptyList(),
    val days: Map<LocalDate, List<Dose>> = emptyMap(),
    val redemptions: List<Redemption> = emptyList(),
    /** Cafés ganados con las reglas de la versión anterior; se respetan. */
    val bonusCafes: Int = 0,
    /** Hitos cuya celebración ya se mostró. */
    val celebrated: Set<Int> = emptySet(),
    val snoozes: Map<String, LocalDateTime> = emptyMap(),
    val start: LocalDate = LocalDate.of(2000, 1, 1),
    val goalDays: Int = 90,
    val prefs: Prefs = Prefs(),
    val feels: Map<LocalDate, Feel> = emptyMap(),
    /** En orden de fecha. */
    val visits: List<Visit> = emptyList(),
) {
    val activeMeds get() = meds.filter { !it.archived }
}
