package app.gatito.pastillas

import android.content.Context
import android.graphics.Canvas
import android.widget.LinearLayout
import java.time.LocalDate

/** Edición de hábitos para Google Play: sin medicinas, inventario, citas, recetas ni diario de ánimo. Lo médico vive en src/medico y aquí no se compila. */
const val MEDICAL = false
const val APP = "Pill & Purr"
/** Con qué empieza el nombre de los archivos que exporta. */
const val FILES = "pill-and-purr"
const val PRIVACY_URL = "https://klorenn.github.io/pill-and-purr/habitos/"

/** `#` color principal, `o` claro, `w` brillo, `K` contorno. */
val MED_ICONS = listOf(
    Say("estrella", "star", "estrela") to Sprite("....K....", "...K#K...", "...K#K...", "KKKK#KKKK", "K##w####K", ".K#####K.", "..K###K..", ".K##K##K.", ".K#K.K#K.", ".KK...KK."),
    Say("gota", "drop", "gota") to Sprite("...K...", "..K#K..", "..K#K..", ".K###K.", "K#####K", "Kw####K", "K#w###K", ".K###K.", "..KKK.."),
    Say("libro", "book", "livro") to Sprite("KKKKK.KKKKK", "K####K####K", "K#oo#K#oo#K", "K####K####K", "K#oo#K#oo#K", "K####K####K", "KKKK#K#KKKK", "....KKK...."),
    Say("casa", "house", "casa") to Sprite("....K....", "...K#K...", "..K###K..", ".K#####K.", "K#######K", "KK##o##KK", ".K#ooo#K.", ".K#ooo#K.", ".KKKKKKK."),
    Say("hoja", "leaf", "folha") to Sprite("....KKKKK", "..KK####K", ".K###o##K", ".K##o###K", "K##o###K.", "K#o####K.", "K#o##KK..", "KoKKK....", "KK......."),
    Say("corazón", "heart", "coração") to Sprite(".KKK.KKK.", "K###K###K", "K#w#####K", "K#######K", ".K#####K.", "..K###K..", "...K#K...", "....K...."),
    Say("luna", "moon", "lua") to Sprite("...KKKK..", "..K##K...", ".K##K....", "K##K.....", "K#wK.....", "K##K....K", ".K##KKKK#", "..K####K.", "...KKKK.."),
)

private val PAW = Sprite("...##..##...", "...##..##...", "##.##..##.##", "##........##", "##..####..##", "...######...", "..########..", "..########..", "..###..###..")

/** Una casilla de la racha, centrada en el origen: aquí, una huellita. */
fun Canvas.dayMark(on: Boolean, slot: Int) = Pixel.draw(this, PAW, -PAW.w * 1.35f, -PAW.h * 1.35f, 2.7f, if (on) MED_COLORS[1] else slot)

// Lo que en la edición completa ocupan las citas, el diario y el inventario.
fun MainActivity.upcoming(box: LinearLayout) {}
fun MainActivity.feelCard(box: LinearLayout, today: LocalDate) {}
fun MainActivity.feelMonth(box: LinearLayout, from: LocalDate, to: LocalDate) {}
fun MainActivity.visitCard(box: LinearLayout) {}
fun MainActivity.dayExtras(day: LocalDate): List<Pair<String, () -> Unit>> = emptyList()
fun visitAlarm(c: Context, p: Plan, v: Visit) {}
fun stockCheck(c: Context, before: Plan, after: Plan) {}
fun lowText(low: List<Med>, hidden: Boolean) = ""
