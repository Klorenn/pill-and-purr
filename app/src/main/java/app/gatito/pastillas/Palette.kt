package app.gatito.pastillas

import kotlin.math.abs

/** Colores listos para pintar app, widget y tarjetas. */
class Colors(
    val light: Boolean, val bg: Int, val card: Int, val slot: Int, val title: Int, val text: Int,
    val main: Int, val onMain: Int, val lit: Int, val off: Int,
)

/** Cada paleta es un tono; las variantes clara y oscura salen de la misma receta. `days` = racha que la desbloquea. */
enum class Palette(val label: String, private val hue: Float, private val sat: Float, val days: Int = 0) {
    AZUL("azul", 230f, .53f), MUSGO("verde musgo", 86f, .30f), ROSADO("rosado", 342f, .40f),
    LAVANDA("lavanda", 266f, .36f, 14), MENTA("menta", 166f, .40f, 30), ATARDECER("atardecer", 16f, .50f, 60), DORADO("dorado", 42f, .55f, 100);

    /** Verdes y amarillos se ven más luminosos: su versión oscura baja un poco para que el texto se lea. */
    private val deep = if (hue in 40f..180f) .82f else 1f

    fun colors(light: Boolean): Colors = if (light) Colors(
        true, hsl(hue, .62f, .88f), hsl(hue, .70f, .93f), hsl(hue, .50f, .80f), hsl(hue, .50f, .19f), hsl(hue, .38f, .29f),
        hsl(hue, .50f, .23f), hsl(hue, .60f, .96f), hsl(hue, .55f, .38f), hsl(hue, .38f, .67f),
    ) else Colors(
        false, hsl(hue, sat, .25f * deep), hsl(hue, sat, .29f * deep), hsl(hue, sat * .9f, .37f * deep), hsl(hue, .75f, .95f), hsl(hue, .45f, .84f),
        hsl(hue, .75f, .95f), hsl(hue, sat, .22f * deep), hsl(hue, .85f, .80f), hsl(hue, .35f, .54f),
    )
}

fun hsl(h: Float, s: Float, l: Float): Int {
    val c = (1 - abs(2 * l - 1)) * s
    val x = c * (1 - abs(h / 60 % 2 - 1))
    val m = l - c / 2
    val (r, g, b) = when ((h / 60).toInt()) {
        0 -> Triple(c, x, 0f); 1 -> Triple(x, c, 0f); 2 -> Triple(0f, c, x)
        3 -> Triple(0f, x, c); 4 -> Triple(x, 0f, c); else -> Triple(c, 0f, x)
    }
    fun ch(v: Float) = Math.round((v + m) * 255).coerceIn(0, 255)
    return (0xFF shl 24) or (ch(r) shl 16) or (ch(g) shl 8) or ch(b)
}

const val CREAM = 0xFFFFF3DF.toInt()
const val INK = 0xFF14204F.toInt()

/** Colores de los medicamentos. */
val MED_COLORS = intArrayOf(0xFF8DBBF5.toInt(), 0xFFF08A9B.toInt(), 0xFFA9C46C.toInt(), 0xFFF5C15C.toInt(), 0xFFB79BEA.toInt(), 0xFF6CC7B9.toInt(), 0xFFF29B66.toInt(), 0xFFD9D2C5.toInt())
val MED_COLOR_NAMES = listOf("azul", "rosa", "verde", "amarillo", "lila", "turquesa", "naranja", "crema")
