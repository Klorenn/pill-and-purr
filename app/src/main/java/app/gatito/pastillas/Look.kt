package app.gatito.pastillas

/** Pelajes: tono oscuro (sombras y rayas) y claro. */
enum class Fur(private val name3: Say, val dark: Int, val light: Int) {
    NARANJO(Say("naranjo", "orange", "laranja"), 0xB05C2C, 0xF09654), GRIS(Say("gris", "gray", "cinza"), 0x4E5462, 0xB0B8C6), AZULADO(Say("azulado", "bluish", "azulado"), 0x3E485C, 0x808EA8), CAFE(Say("café", "brown", "marrom"), 0x4A3022, 0xB2845C),
    CHOCOLATE(Say("chocolate", "chocolate", "chocolate"), 0x40261C, 0x86543A), CREMA(Say("crema", "cream", "creme"), 0xCDA070, 0xFFE8C8), BLANCO(Say("blanco", "white", "branco"), 0xCECCD4, 0xFFFCF8), NEGRO(Say("negro", "black", "preto"), 0x242226, 0x56545C),
    LILA(Say("lila", "lilac", "lilás"), 0x785CA0, 0xC8B0E8), ROSADO(Say("rosado", "pink", "rosa"), 0xC0607C, 0xF8B4C4), MENTA(Say("menta", "mint", "menta"), 0x4C9080, 0xB0E4D4);
    val label get() = name3.now
}
enum class Eyes(private val name3: Say, val color: Int) {
    VERDE(Say("verdes", "green", "verdes"), 0x82C85A), AZUL(Say("azules", "blue", "azuis"), 0x5AAAF0), AMBAR(Say("ámbar", "amber", "âmbar"), 0xFAB43C), TURQUESA(Say("turquesa", "turquoise", "turquesa"), 0x50D2C8), VIOLETA(Say("violeta", "violet", "violeta"), 0xB48CF5), MIEL(Say("miel", "honey", "mel"), 0xC88246);
    val label get() = name3.now
}

/** Un gato creado por la persona, sobre los dibujos de Tiger, Luke o Jazz. */
data class CatLook(val name: String = "", val base: Pet = Pet.TIGER, val fur: Fur = Fur.GRIS, val eyes: Eyes = Eyes.VERDE)
val COATS get() = listOf(tr("Atigrado", "Tabby", "Tigrado") to Pet.TIGER, tr("Esmoquin", "Tuxedo", "Smoking") to Pet.LUKE, tr("Liso", "Solid", "Liso") to Pet.JAZZ)
const val MAX_CATS = 6

/** Cambia solo pelaje y ojos: contorno, orejas, nariz, taza y corazones quedan igual. */
object Recolor {
    fun map(argb: Int, look: CatLook): Int {
        if (argb ushr 24 < 100) return argb
        val r = argb shr 16 and 255; val g = argb shr 8 and 255; val b = argb and 255
        val max = maxOf(r, g, b); val d = max - minOf(r, g, b)
        val v = max / 255f; val s = if (max == 0) 0f else d / max.toFloat()
        val h = if (d == 0) 0f else 60f * when (max) { r -> ((g - b) / d.toFloat() + 6) % 6; g -> (b - r) / d.toFloat() + 2; else -> (r - g) / d.toFloat() + 4 }
        val eye = v > .35f && when (look.base) { Pet.TIGER -> h in 43f..75f && s > .4f; Pet.JAZZ -> h in 36f..56f && s > .4f; else -> h in 44f..75f && s > .3f }
        val alpha = argb and (0xFF shl 24)
        if (eye) return alpha or mix(0, look.eyes.color, (.45f + .65f * v).coerceAtMost(1f))
        val tabby = look.base == Pet.TIGER
        val fur = if (tabby) h > 17f && h < 42f && s > .36f && v > .25f else v > .115f && v < .42f && s < .35f
        if (!fur) return argb
        val (lo, hi) = if (tabby) .45f to .98f else .12f to .40f
        return alpha or mix(look.fur.dark, look.fur.light, ((v - lo) / (hi - lo)).coerceIn(0f, 1f))
    }
    private fun mix(a: Int, b: Int, k: Float): Int {
        fun ch(n: Int) = ((a shr n and 255) * (1 - k) + (b shr n and 255) * k).toInt() shl n
        return ch(16) or ch(8) or ch(0)
    }
    /** Los dibujos tienen muchos píxeles seguidos iguales: se recuerda el último. */
    fun apply(px: IntArray, look: CatLook) { var from = 0; var to = map(0, look); for (i in px.indices) { if (px[i] != from) { from = px[i]; to = map(from, look) }; px[i] = to } }
}
