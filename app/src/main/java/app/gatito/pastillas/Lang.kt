package app.gatito.pastillas

import java.util.Locale

/** Idiomas de la app. Cada texto se escribe en los tres a la vez, con `tr`: así no puede faltar una traducción. */
enum class Lang(val label: String, tag: String) {
    ES("Español", "es"), EN("English", "en"), PT("Português", "pt-BR");
    val locale: Locale = Locale.forLanguageTag(tag)

    companion object {
        /** Idioma en uso. Lo fija Store al leer o guardar los datos. */
        @Volatile var now = ES
        /** El del teléfono; inglés si no es ninguno de los tres. */
        fun system(l: Locale = Locale.getDefault()) = when (l.language) { "es" -> ES; "pt" -> PT; else -> EN }
    }
}

fun tr(es: String, en: String, pt: String): String = when (Lang.now) { Lang.ES -> es; Lang.EN -> en; Lang.PT -> pt }

/** Texto fijo de una lista o un enum: se traduce al mostrarlo. */
class Say(private val es: String, private val en: String, private val pt: String) { val now get() = tr(es, en, pt) }
