package app.gatito.pastillas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint

/** Dibujo de pixel art escrito como texto: cada letra es un color, el punto es transparente. */
class Sprite(vararg val rows: String) {
    val w = rows.maxOf { it.length }
    val h = rows.size
}

/** `#` color principal, `o` claro, `w` brillo, `K` contorno. */
val MED_ICONS = listOf(
    "cápsula" to Sprite(".KKKKKKKKK.", "K#####ooooK", "K#w###ooooK", "K#####ooooK", "K#####ooooK", ".KKKKKKKKK."),
    "tableta" to Sprite("..KKKKK..", ".K#####K.", "K##w####K", "K#######K", "KoooooooK", "K#######K", "K#######K", ".K#####K.", "..KKKKK.."),
    "gotas" to Sprite("...K...", "..K#K..", "..K#K..", ".K###K.", "K#####K", "Kw####K", "K#w###K", ".K###K.", "..KKK.."),
    "frasco" to Sprite(".KKKKKKK.", ".KoooooK.", ".KKKKKKK.", "K#######K", "K#ooooo#K", "K#oo#oo#K", "K#o###o#K", "K#oo#oo#K", "K#######K", ".KKKKKKK."),
    "hoja" to Sprite("....KKKKK", "..KK####K", ".K###o##K", ".K##o###K", "K##o###K.", "K#o####K.", "K#o##KK..", "KoKKK....", "KK......."),
    "corazón" to Sprite(".KKK.KKK.", "K###K###K", "K#w#####K", "K#######K", ".K#####K.", "..K###K..", "...K#K...", "....K...."),
)

object Icons {
    val home = Sprite("....#....", "...###...", "..#####..", ".#######.", "#########", ".##...##.", ".##.#.##.", ".##.#.##.", ".##.#.##.")
    val calendar = Sprite(".#.....#.", "#########", "#########", "#.......#", "#.#.#.#.#", "#.......#", "#.#.#...#", "#.......#", "#########")
    val cup = Sprite("..#..#...", "...#..#..", ".........", "########.", "#######.#", "#######.#", "########.", ".#####...", "#########")
    val gear = Sprite("...###...", ".#.###.#.", ".#######.", "###...###", "###...###", "###...###", ".#######.", ".#.###.#.", "...###...")
    val check = Sprite("......##", ".....##.", "##..##..", ".####...", "..##....")
    val minus = Sprite("######", "######")
}

/** Accesorios del gato. `days` es la racha que lo desbloquea; los de temporada son gratis, pero solo en sus meses. */
class Accessory(val id: String, val label: String, val days: Int, val sprite: Sprite, val months: List<Int> = emptyList()) {
    fun open(best: Int, today: java.time.LocalDate) = if (months.isEmpty()) best >= days else today.monthValue in months
    val locked get() = if (months.isEmpty()) "$days días" else "En " + java.time.Month.of(months[0]).getDisplayName(java.time.format.TextStyle.FULL, ES)
    val how get() = if (months.isEmpty()) "Se desbloquea con $days días seguidos" else "Vuelve ${locked.lowercase()}"
}

val HATS = listOf(
    Accessory("bow", "moñito", 7, Sprite(".KK.....KK.", "KPPK...KPPK", "KPPPKKKPPPK", "KPPPKRKPPPK", "KPPPKKKPPPK", "KPPK...KPPK", ".KK.....KK.")),
    Accessory("wizard", "sombrero mágico", 30, Sprite("......K......", ".....KVK.....", ".....KVVK....", "....KVVVK....", "....KVYVK....", "...KVVVVVK...", "...KVVVYVK...", "..KYYYYYYYK..", "KKKVVVVVVVKKK", "KVVVVVVVVVVVK", ".KKKKKKKKKKK.")),
    Accessory("crown", "corona", 100, Sprite("K....K....K", "KK..KYK..KK", "KYK.KYK.KYK", "KYYKYYYKYYK", "KYYYYRYYYYK", "KYYYYYYYYYK", ".KKKKKKKKK.")),
    Accessory("halo", "aureola", 365, Sprite("..YYYYYYY..", ".YLLLLLLLY.", "YL.......LY", ".YLLLLLLLY.", "..YYYYYYY..", "...........", "...........")),
    Accessory("santa", "gorrito navideño", 0, Sprite(".....KKKKK....", "...KKRRRRRK...", "..KRPRRRRRRK..", "..KRPRRRRKRRK.", ".KRPRRRRRRKKwK", ".KRRRRRRRRRKKK", "KKKKKKKKKKKKK.", "KwwwwwwwwwwwK.", "KwwwwwwwwwwwK.", ".KKKKKKKKKKK.."), listOf(12, 1)),
    Accessory("hearts", "diadema de amor", 0, Sprite("RR.RR...RR.RR", "RPRRR...RPRRR", ".RRR.....RRR.", "..R.......R..", "..K.......K..", "...KKKKKKK..."), listOf(2)),
    Accessory("pumpkin", "calabaza", 0, Sprite("....KGGK...", "....KGK....", "..KKKKKKK..", ".KNNNKNNNK.", "KNNKNNNKNNK", "KNNNNNNNNNK", "KNKNKNKNKNK", ".KNNKNKNNK.", "..KKKKKKK.."), listOf(10)),
)
val PROPS = listOf(
    Accessory("plant", "macetita", 14, Sprite("..G...G...", ".GGG.GGG..", "..GGGGG...", "...GG.GG..", "..KKKKKKK.", "..KOOOOOK.", "...KOOOK..", "...KOOOK..", "...KKKKK..")),
    Accessory("yarn", "ovillo", 60, Sprite("..KKKKK...", ".KRPPRRK..", "KRPRRPRRK.", "KPRRPRRPK.", "KRRPRRPRK.", "KRPRRPRRK.", ".KRRPRRKKK", "..KKKKK..K")),
    Accessory("trophy", "trofeo", 365, Sprite("KKKKKKKKK", "KYKYLYKYK", "KYKYLYKYK", ".KKYLYKK.", "...KYK...", "...KYK...", "..KYYYK..", "..KKKKK..")),
)

/** Iconos de los premios. */
object PrizeIcons {
    val coffee = Sprite(
        "...M....M.......",
        "..M....M........",
        "...M....M.......",
        "................",
        ".KKKKKKKKKKK....",
        ".KCCCCCCCCCK....",
        ".KwooooooooKKK..",
        ".KwooooooooK..K.",
        ".KwooPoPoooK..K.",
        ".KwooPPPoooK..K.",
        ".KooooPooooKKK..",
        ".KooooooooOK....",
        "..KoooooOOK.....",
        "KKKKKKKKKKKKK...",
        "KOOOOOOOOOOOK...",
        ".KKKKKKKKKKK....",
    )
    val cake = Sprite(
        ".......KK.......",
        "......KRRK......",
        "......KRRK......",
        "....KKKKKKKK....",
        "...KwwwwwwwwK...",
        "..KwwwwwwwwwwK..",
        ".KPPwPPPwPPwPPK.",
        ".KOOPOOOPOOPOOK.",
        ".KOOOOOOOOOOOOK.",
        ".KwwwwwwwwwwwwK.",
        ".KOOOOOOOOOOOOK.",
        ".KOOOOOOOOOOOOK.",
        "KKKKKKKKKKKKKKKK",
        "KMMMMMMMMMMMMMMK",
        ".KKKKKKKKKKKKKK.",
    )
    val iceCream = Sprite(
        ".....KKKKK......",
        "....KPPPPPK.....",
        "...KPwPPPPPK....",
        "...KPPPPPPPK....",
        "..KKPPPPPPPKK...",
        ".KooKPPPPPKooK..",
        ".KowooKKKooooK..",
        ".KooooooooooOK..",
        "..KKKKKKKKKKK...",
        "...KOYOYOYOK....",
        "...KYOYOYOYK....",
        "....KYOYOYK.....",
        "....KOYOYOK.....",
        ".....KYOYK......",
        "......KOK.......",
        ".......K........",
    )
    val ramen = Sprite(
        "..........KK..K.",
        ".........KOK.KOK",
        ".........KOKKOK.",
        "........KOKKOK..",
        "..KKKKKKKOKOKKK.",
        ".KYLYwwwKOKOGYK.",
        ".KLYwYYwYLYGGLK.",
        "KKKKKKKKKKKKKKKK",
        "KRRRRRRRRRRRRRRK",
        "KRwRwRwRwRwRwRRK",
        "KRRwRwRwRwRwRRRK",
        ".KRRRRRRRRRRRRK.",
        "..KRRRRRRRRRRK..",
        "...KKRRRRRRKK...",
        "....KwwwwwwK....",
        ".....KKKKKK.....",
    )
    val popcorn = Sprite(
        "....KKK.KKK...",
        "...KLwLKLwLK..",
        "..KLwwLwLwwLK.",
        "..KLLwwLwwLLK.",
        ".KLwLLwwLLwLLK",
        ".KKKKKKKKKKKKK",
        ".KRRwwRRRwwRRK",
        ".KRRwwRRRwwRRK",
        "..KRwwRRRwwRK.",
        "..KRwwRRRwwRK.",
        "..KRwwRRRwwRK.",
        "..KRRwRRRwRRK.",
        "...KRwRRRwRK..",
        "...KRwRRRwRK..",
        "...KKKKKKKKK..",
    )
    val lotus = Sprite(
        ".......KK.......",
        "......KPPK......",
        ".KK..KPPPPK..KK.",
        ".KPKKPPwPPPKKPK.",
        ".KPPKPwPPPPKPPK.",
        "KKPPPKPPPPKPPPKK",
        "KPKPPKPPPPKPPKPK",
        "KPPKPPKPPKPPKPPK",
        ".KPPKPKPPKPKPPK.",
        "..KRPPRYYRPPRK..",
        "...KKRRYYRRKK...",
        "..GGGKKKKKKGGG..",
        ".GGGGGGGGGGGGGG.",
        "...GGGG..GGGG...",
    )
    val gift = Sprite(
        "...KKK....KKK...",
        "..KYYYK..KYYYK..",
        "..KYKYYKKYYKYK..",
        "...KYYYYYYYYK...",
        ".KKKKKKKKKKKKKK.",
        ".KPPPPPYYPPPPPK.",
        ".KPwPPPYYPPPPPK.",
        ".KKKKKKKKKKKKKK.",
        "..KRRRRYYRRRRK..",
        "..KRPRRYYRRRRK..",
        "..KRPRRYYRRRRK..",
        "..KRRRRYYRRRRK..",
        "..KRRRRYYRRRRK..",
        "..KKKKKKKKKKKK..",
    )
    val pencil = Sprite(
        "...........KKK..",
        "..........KPPPK.",
        ".........KMPPPK.",
        "........KYKMPPK.",
        ".......KYYYKMK..",
        "......KYLYYYK...",
        ".....KYLYYYK....",
        "....KYLYYYK.....",
        "...KYLYYYK......",
        "..KoYYYYK.......",
        "..KooYYK........",
        ".KoooKK.........",
        ".KKoK...........",
        ".KKK............",
    )

    private val byName = mapOf(COFFEE to coffee, "postre" to cake, "helado" to iceCream, "salida a almorzar" to ramen, "ida al cine" to popcorn, "masaje" to lotus)
    fun of(prize: String) = byName[prize] ?: gift
}

object Pixel {
    private val colors = mapOf(
        'K' to 0xFF1A1A1A.toInt(), 'P' to 0xFFF08A9B.toInt(), 'R' to 0xFFD9536F.toInt(), 'V' to 0xFF7B5CC4.toInt(), 'Y' to 0xFFF5C15C.toInt(),
        'L' to 0xFFFFF0B8.toInt(), 'G' to 0xFF7FA650.toInt(), 'N' to 0xFFF29440.toInt(), 'O' to 0xFFC97B4A.toInt(), 'C' to 0xFF7A4526.toInt(), 'M' to 0xFFB4B9C6.toInt(), 'o' to CREAM, 'w' to 0xFFFFFFFF.toInt(),
    )

    /** Dibuja con la esquina superior izquierda en (x, y). `outline` agrega el borde crema de las animaciones. */
    fun draw(c: Canvas, s: Sprite, x: Float, y: Float, cell: Float, main: Int, outline: Float = 0f) {
        val p = Paint()
        fun each(block: (Float, Float, Char) -> Unit) = s.rows.forEachIndexed { j, r -> r.forEachIndexed { i, ch -> if (ch != '.') block(x + i * cell, y + j * cell, ch) } }
        if (outline > 0) { p.color = CREAM; each { a, b, _ -> c.drawRect(a - outline, b - outline, a + cell + outline, b + cell + outline, p) } }
        // Medio píxel de traslape evita rayas entre celdas.
        each { a, b, ch -> p.color = if (ch == '#') main else colors[ch] ?: main; c.drawRect(a, b, a + cell + .5f, b + cell + .5f, p) }
    }

    /** Con borde crema, como los gatos: se distingue sobre cualquier fondo. */
    fun sticker(s: Sprite, size: Int): Bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
        val cell = maxOf(1, size / (maxOf(s.w, s.h) + 2)).toFloat()
        draw(Canvas(it), s, (size - s.w * cell) / 2, (size - s.h * cell) / 2, cell, CREAM, cell)
    }

    fun bitmap(s: Sprite, size: Int, main: Int): Bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
        val cell = maxOf(1, size / maxOf(s.w, s.h)).toFloat()
        draw(Canvas(it), s, (size - s.w * cell) / 2, (size - s.h * cell) / 2, cell, main)
    }
}
