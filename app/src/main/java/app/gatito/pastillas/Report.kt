package app.gatito.pastillas

import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter

object Report {
    private fun state(d: Dose, past: Boolean) = when (d.status) { Status.TAKEN -> (if (MEDICAL) tr("Tomada", "Taken", "Tomada") else tr("Hecho", "Done", "Feito")); Status.SKIPPED -> (if (MEDICAL) tr("Omitida", "Skipped", "Pulada") else tr("Omitido", "Skipped", "Pulado")); else -> if (past) tr("Sin registrar", "Not logged", "Sem registro") else tr("Pendiente", "Pending", "Pendente") }

    /** Comillas de CSV, y un apóstrofo si una hoja de cálculo pudiera leer el texto como fórmula. */
    private fun cell(s: String) = (if (s.isNotEmpty() && s[0] in "=+-@\t\r") "'$s" else s).let { if (it.any { ch -> ch in ",\"\n\r" }) "\"${it.replace("\"", "\"\"")}\"" else it }

    fun csv(p: Plan, today: LocalDate): String = buildString {
        append((if (MEDICAL) tr("\uFEFFFecha,Medicamento,Dosis,Hora programada,Hora real,Estado\r\n", "\uFEFFDate,Medicine,Dose,Scheduled time,Actual time,Status\r\n", "\uFEFFData,Medicamento,Dose,Hora programada,Hora real,Estado\r\n") else tr("\uFEFFFecha,Hábito,Detalle,Hora programada,Hora real,Estado\r\n", "\uFEFFDate,Habit,Detail,Scheduled time,Actual time,Status\r\n", "\uFEFFData,Hábito,Detalhe,Hora programada,Hora real,Estado\r\n")))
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
            page.canvas.drawText(tr("${APP} · página $number", "${APP} · page $number", "${APP} · página $number"), 48f, 815f, paint(9f, false, gray))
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
        line((if (MEDICAL) tr("Informe de cumplimiento", "Adherence report", "Relatório de adesão") else tr("Informe de hábitos", "Habit report", "Relatório de hábitos")), 22f, true); line(month.format(MONTH_DATE).replaceFirstChar { it.uppercase() }, 14f, false, gray, 14f)
        if (p.prefs.name.isNotBlank()) line(tr("Nombre: ${p.prefs.name}", "Name: ${p.prefs.name}", "Nome: ${p.prefs.name}"))
        line((if (MEDICAL) tr("Cumplimiento: ${s.percent?.let { "$it %" } ?: "sin datos"}", "Adherence: ${s.percent?.let { "$it%" } ?: "no data"}", "Adesão: ${s.percent?.let { "$it%" } ?: "sem dados"}") else tr("Cumplido: ${s.percent?.let { "$it %" } ?: "sin datos"}", "Completed: ${s.percent?.let { "$it%" } ?: "no data"}", "Cumprido: ${s.percent?.let { "$it%" } ?: "sem dados"}")), 14f, true)
        line((if (MEDICAL) tr("Tomadas: ${s.taken}   Omitidas: ${s.skipped}   Sin registrar: ${s.missed}", "Taken: ${s.taken}   Skipped: ${s.skipped}   Not logged: ${s.missed}", "Tomadas: ${s.taken}   Puladas: ${s.skipped}   Sem registro: ${s.missed}") else tr("Hechos: ${s.taken}   Omitidos: ${s.skipped}   Sin registrar: ${s.missed}", "Done: ${s.taken}   Skipped: ${s.skipped}   Not logged: ${s.missed}", "Feitos: ${s.taken}   Pulados: ${s.skipped}   Sem registro: ${s.missed}")))
        line(tr("Días completos: ${s.completeDays} de ${s.scheduledDays}", "Completed days: ${s.completeDays} of ${s.scheduledDays}", "Dias completos: ${s.completeDays} de ${s.scheduledDays}"))
        line(tr("Racha actual: ${plural(k.current, "día", "días")}   Racha más larga: ${plural(k.best, "día", "días")}", "Current streak: ${plural(k.current, "day", "days")}   Longest streak: ${plural(k.best, "day", "days")}", "Sequência atual: ${plural(k.current, "dia", "dias")}   Maior sequência: ${plural(k.best, "dia", "dias")}"), gap = 14f)
        line(tr("Horarios que más se quedan sin registrar", "Times most often left unlogged", "Horários que mais ficam sem registro"), 13f, true)
        p.forgotten(from, to, today).ifEmpty { null }?.forEach { line((if (MEDICAL) tr("${formatTime(it.time)}: ${it.missed} de ${it.total} tomas", "${formatTime(it.time)}: ${it.missed} of ${it.total} doses", "${formatTime(it.time)}: ${it.missed} de ${it.total} doses") else tr("${formatTime(it.time)}: ${it.missed} de ${it.total}", "${formatTime(it.time)}: ${it.missed} of ${it.total}", "${formatTime(it.time)}: ${it.missed} de ${it.total}"))) } ?: line(tr("Ninguno este mes", "None this month", "Nenhum neste mês"))
        y += 10; line(tr("Detalle", "Details", "Detalhes"), 13f, true, gap = 8f)
        row(listOf(tr("Fecha", "Date", "Data"), (if (MEDICAL) tr("Medicamento", "Medicine", "Medicamento") else tr("Hábito", "Habit", "Hábito")), (if (MEDICAL) tr("Dosis", "Dose", "Dose") else tr("Detalle", "Detail", "Detalhe")), tr("Programada", "Scheduled", "Programada"), tr("Real", "Actual", "Real"), tr("Estado", "Status", "Estado")), true)
        p.days.toSortedMap().filterKeys { it in from..to && it <= today }.forEach { (day, l) -> l.forEach { d ->
            row(listOf("$day", d.name, d.amount, formatTime(d.time), d.at?.let { formatTime(it.toLocalTime()) } ?: "", state(d, day < today))) } }
        y += 10; line((if (MEDICAL) tr("Registro personal de hábitos. No sustituye la indicación de un profesional de la salud.", "Personal habit log. It does not replace advice from a healthcare professional.", "Registro pessoal de hábitos. Não substitui a orientação de um profissional de saúde.") else tr("Registro personal de hábitos.", "Personal habit log.", "Registro pessoal de hábitos.")), 9f, false, gray)
        doc.finishPage(page); doc.writeTo(out); doc.close()
    }
}
