package app.gatito.pastillas

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object Report {
    private fun state(d: Dose, past: Boolean) = when (d.status) { Status.TAKEN -> "Tomada"; Status.SKIPPED -> "Omitida"; else -> if (past) "Sin registrar" else "Pendiente" }

    /** Comillas de CSV, y un apóstrofo si una hoja de cálculo pudiera leer el texto como fórmula. */
    private fun cell(s: String) = (if (s.isNotEmpty() && s[0] in "=+-@\t\r") "'$s" else s).let { if (it.any { ch -> ch in ",\"\n\r" }) "\"${it.replace("\"", "\"\"")}\"" else it }

    fun csv(p: Plan, today: LocalDate): String = buildString {
        append("\uFEFFFecha,Medicamento,Dosis,Hora programada,Hora real,Estado\r\n")
        p.days.toSortedMap().filterKeys { it <= today }.forEach { (day, l) -> l.forEach { d ->
            append(listOf("$day", d.name, d.amount, "${d.time}", d.at?.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) ?: "", state(d, day < today)).joinToString(",") { cell(it) }).append("\r\n")
        } }
    }

    fun pdf(p: Plan, month: LocalDate, today: LocalDate, out: OutputStream) {
        val doc = PdfDocument()
        val (from, to) = monthOf(month)
        val ink = 0xFF1E2A61.toInt(); val gray = 0xFF5A6178.toInt()
        var number = 0; var y = 0f
        lateinit var page: PdfDocument.Page
        fun paint(size: Float, bold: Boolean, color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; this.color = color; typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT }
        fun next() {
            if (number > 0) doc.finishPage(page)
            page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, ++number).create()); y = 56f
            page.canvas.drawText("Pill & Purr · página $number", 48f, 815f, paint(9f, false, gray))
        }
        fun fit(s: String, w: Float, q: Paint) = if (q.measureText(s) <= w) s else s.take(q.breakText(s, true, w - q.measureText("…"), null)) + "…"
        fun line(s: String, size: Float = 11f, bold: Boolean = false, color: Int = ink, gap: Float = 6f) {
            if (y + size > 790) next()
            val q = paint(size, bold, color); y += size; page.canvas.drawText(fit(s, 500f, q), 48f, y, q); y += gap
        }
        val cols = floatArrayOf(48f, 118f, 268f, 348f, 418f, 488f)
        fun row(cells: List<String>, bold: Boolean = false) {
            if (y + 11 > 790) next()
            val q = paint(9.5f, bold, ink); y += 10f
            cells.forEachIndexed { i, s -> page.canvas.drawText(fit(s, (cols.getOrNull(i + 1) ?: 560f) - cols[i] - 6, q), cols[i], y, q) }; y += 6f
        }
        next()
        val s = p.summary(from, to, today); val k = p.streaks(today)
        line("Informe de cumplimiento", 22f, true); line(month.format(MONTH_DATE).replaceFirstChar { it.uppercase() }, 14f, false, gray, 14f)
        if (p.prefs.name.isNotBlank()) line("Nombre: ${p.prefs.name}")
        line("Cumplimiento: ${s.percent?.let { "$it %" } ?: "sin datos"}", 14f, true)
        line("Tomadas: ${s.taken}   Omitidas: ${s.skipped}   Sin registrar: ${s.missed}")
        line("Días completos: ${s.completeDays} de ${s.scheduledDays}")
        line("Racha actual: ${plural(k.current, "día", "días")}   Racha más larga: ${plural(k.best, "día", "días")}", gap = 14f)
        line("Horarios que más se quedan sin registrar", 13f, true)
        p.forgotten(from, to, today).ifEmpty { null }?.forEach { line("${formatTime(it.time)}: ${it.missed} de ${it.total} tomas") } ?: line("Ninguno este mes")
        y += 10; line("Detalle", 13f, true, gap = 8f)
        row(listOf("Fecha", "Medicamento", "Dosis", "Programada", "Real", "Estado"), true)
        p.days.toSortedMap().filterKeys { it in from..to && it <= today }.forEach { (day, l) -> l.forEach { d ->
            row(listOf("$day", d.name, d.amount, formatTime(d.time), d.at?.let { formatTime(it.toLocalTime()) } ?: "", state(d, day < today))) } }
        y += 10; line("Registro personal de hábitos. No sustituye la indicación de un profesional de la salud.", 9f, false, gray)
        doc.finishPage(page); doc.writeTo(out); doc.close()
    }
}
