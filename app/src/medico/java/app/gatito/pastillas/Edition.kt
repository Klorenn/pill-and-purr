package app.gatito.pastillas

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

/** Pill & Purr completa: medicinas, citas, recetas y diario de ánimo. La edición de hábitos (src/habitos) no compila esta carpeta. */
const val MEDICAL = true
const val APP = "Pill & Purr"
/** Con qué empieza el nombre de los archivos que exporta. */
const val FILES = "pill-and-purr"
const val PRIVACY_URL = "https://klorenn.github.io/pill-and-purr/"

/** `#` color principal, `o` claro, `w` brillo, `K` contorno. */
val MED_ICONS = listOf(
    Say("cápsula", "capsule", "cápsula") to Sprite(".KKKKKKKKK.", "K#####ooooK", "K#w###ooooK", "K#####ooooK", "K#####ooooK", ".KKKKKKKKK."),
    Say("tableta", "tablet", "comprimido") to Sprite("..KKKKK..", ".K#####K.", "K##w####K", "K#######K", "KoooooooK", "K#######K", "K#######K", ".K#####K.", "..KKKKK.."),
    Say("gotas", "drops", "gotas") to Sprite("...K...", "..K#K..", "..K#K..", ".K###K.", "K#####K", "Kw####K", "K#w###K", ".K###K.", "..KKK.."),
    Say("frasco", "bottle", "frasco") to Sprite(".KKKKKKK.", ".KoooooK.", ".KKKKKKK.", "K#######K", "K#ooooo#K", "K#oo#oo#K", "K#o###o#K", "K#oo#oo#K", "K#######K", ".KKKKKKK."),
    Say("hoja", "leaf", "folha") to Sprite("....KKKKK", "..KK####K", ".K###o##K", ".K##o###K", "K##o###K.", "K#o####K.", "K#o##KK..", "KoKKK....", "KK......."),
    Say("corazón", "heart", "coração") to Sprite(".KKK.KKK.", "K###K###K", "K#w#####K", "K#######K", ".K#####K.", "..K###K..", "...K#K...", "....K...."),
)

/** Una casilla de la racha, centrada en el origen: aquí, una pastilla con carita. */
fun Canvas.dayMark(on: Boolean, slot: Int) {
    fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    rotate(-24f)
    val r = RectF(-17f, -9f, 17f, 9f)
    if (on) {
        clipPath(Path().apply { addRoundRect(r, 9f, 9f, Path.Direction.CW) })
        drawRect(r, fill(-1)); drawRect(-17f, -9f, -2f, 9f, fill(MED_COLORS[1]))
        val face = fill(INK).apply { style = Paint.Style.STROKE; strokeWidth = 1.5f; strokeCap = Paint.Cap.ROUND }
        for (ex in listOf(1.5f, 8.5f)) drawArc(ex, -4f, ex + 4f, 0f, 180f, 180f, false, face)
        drawArc(4f, -1f, 10f, 5f, 20f, 140f, false, face)
    } else drawRoundRect(r, 9f, 9f, fill(slot))
}
