package app.gatito.pastillas

/** Los cuatro gatos, y `MIO` para el que crea la persona. `file` es el prefijo de sus dibujos. */
enum class Pet(val label: String, val file: String, private val look3: Say) {
    TIGER("Tiger", "tiger", Say("naranjo", "orange", "laranja")), PADME("Padme", "gato", Say("smokin", "tuxedo", "smoking")), JAZZ("Jazz", "jazz", Say("negro", "black", "preto")),
    LUKE("Luke", "luke", Say("smokin", "tuxedo", "smoking")), MIO("Mi gato", "", Say("a tu gusto", "your way", "do seu jeito"));
    val look get() = look3.now
}
val PETS = Pet.entries - Pet.MIO

/** Punto entre las orejas (x, y) por cuadro. Lo mide herramientas/gatos.py; el de Tiger acostado está puesto a mano. */
internal val HEADS = mapOf(
        "tiger_neutral" to intArrayOf(180, 95, 181, 91, 181, 91, 182, 95, 181, 97, 181, 95, 181, 96, 181, 95),
        "tiger_feliz" to intArrayOf(174, 152, 174, 151, 173, 143, 173, 143, 174, 146, 174, 152, 174, 152, 174, 152),
        "tiger_pensando" to intArrayOf(174, 115, 175, 115, 175, 115, 175, 115, 175, 115, 175, 115, 175, 115, 175, 115),
        "tiger_enojado" to intArrayOf(181, 97, 181, 104, 180, 107, 180, 113, 181, 116, 181, 109, 180, 104, 178, 101),
        "tiger_cafe" to intArrayOf(181, 104, 181, 104, 181, 104, 181, 104, 181, 104, 181, 104, 181, 104, 181, 104),
        "tiger_descansando" to intArrayOf(222, 225, 222, 225, 222, 225, 222, 225, 222, 225, 222, 225, 222, 225, 222, 225),
        "jazz_neutral" to intArrayOf(208, 120, 207, 116, 207, 112, 206, 120, 208, 125, 207, 125, 207, 124, 207, 124),
        "jazz_feliz" to intArrayOf(204, 159, 205, 156, 206, 150, 205, 143, 209, 152, 205, 157, 205, 159, 205, 161),
        "jazz_pensando" to intArrayOf(178, 139, 178, 139, 178, 139, 178, 139, 178, 139, 178, 139, 178, 139, 178, 139),
        "jazz_enojado" to intArrayOf(186, 125, 186, 121, 186, 119, 186, 110, 186, 116, 185, 123, 185, 126, 185, 127),
        "jazz_cafe" to intArrayOf(203, 129, 204, 129, 203, 129, 204, 129, 203, 129, 203, 129, 203, 129, 204, 129),
        "jazz_descansando" to intArrayOf(143, 212, 143, 206, 141, 201, 142, 203, 142, 205, 143, 209, 143, 213, 144, 215),
        "luke_neutral" to intArrayOf(199, 109, 200, 102, 200, 109, 199, 108, 200, 108, 200, 110, 199, 111, 200, 110),
        "luke_feliz" to intArrayOf(198, 108, 199, 96, 198, 88, 198, 83, 195, 87, 199, 103, 198, 110, 199, 109),
        "luke_pensando" to intArrayOf(166, 90, 166, 91, 166, 90, 166, 91, 166, 90, 166, 90, 166, 90, 166, 90),
        "luke_enojado" to intArrayOf(190, 124, 189, 121, 188, 124, 187, 127, 188, 126, 192, 125, 192, 125, 190, 125),
        "luke_cafe" to intArrayOf(180, 86, 180, 86, 180, 86, 180, 86, 180, 87, 180, 87, 180, 87, 180, 87),
        "luke_descansando" to intArrayOf(260, 212, 260, 212, 260, 212, 259, 212, 257, 213, 259, 213, 260, 213, 258, 213),
)
