package app.gatito.pastillas

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.Cursor
import android.database.MatrixCursor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.text.InputType
import android.provider.OpenableColumns
import android.widget.ScrollView
import android.widget.Toast
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime

/** Prepara mensajes para WhatsApp. Siempre es la persona quien toca enviar, y nunca se incluyen datos médicos. */
object Share {
    private val WHATSAPP = listOf("com.whatsapp", "com.whatsapp.w4b")

    private fun launch(a: Activity, options: List<Intent>): Boolean = options.any { try { a.startActivity(it); true } catch (_: ActivityNotFoundException) { false } }

    private fun text(a: Activity, phone: String, text: String): Boolean {
        val uri = Uri.parse("https://wa.me/$phone?text=${Uri.encode(text)}")
        val other = Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null)
        return launch(a, WHATSAPP.map { Intent(Intent.ACTION_VIEW, uri).setPackage(it) } + other)
    }

    /** Con premio fijo canjea directo; si no, primero pregunta qué premio. `done` se llama siempre al terminar. */
    fun redeem(a: Activity, seen: Int, done: () -> Unit = {}, failed: () -> Unit) {
        fun send(prize: String) { try { claim(a, seen, prize) } catch (_: Exception) { failed() } }
        val p = Store.load(a)
        if (!p.prefs.pickPrize || p.cafes(Store.today()) == 0) { send(p.prefs.fixed); done(); return }
        val ui = Ui(a, Store.colors(a, p), p.prefs.pet)
        val list = (PRIZES + p.prefs.prizes.map { it.name } + p.prefs.prize).distinct()
        var other = false
        lateinit var dialog: AlertDialog
        val cards = list.map { x -> ui.tile(PrizeIcons.of(x, p.prefs.prizes), prizeLabel(x)) { send(x); dialog.dismiss() } } + ui.tile(PrizeIcons.pencil, tr("Otro…", "Other…", "Outro…")) {
            other = true; dialog.dismiss()
            ui.ask(tr("¿Qué premio quieres?", "What reward do you want?", "Que prêmio você quer?"), "", tr("Escribe tu premio", "Type your reward", "Escreva seu prêmio"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES, { if (it.isBlank()) tr("Escribe un premio", "Type a reward", "Escreva um prêmio") else null }) { send(it.take(40)) }
                .setOnDismissListener { done() }
        }
        val box = ui.column(16).apply {
            addView(ui.text(tr("¡Elige tu premio!", "Choose your reward!", "Escolha seu prêmio!"), 22f, ui.t.title, true, true), ui.lp()); addView(ui.text(tr("Te lo ganaste con ${p.prefs.prizeDays} días seguidos.", "You earned it with ${p.prefs.prizeDays} days in a row.", "Você ganhou com ${p.prefs.prizeDays} dias seguidos."), 14f, center = true), ui.lp(top = 2)); addView(ui.tiles(cards), ui.lp(top = 12))
            addView(ui.button(tr("ahora no", "not now", "agora não"), false) { dialog.dismiss() }, ui.lp(top = 12))
        }
        dialog = AlertDialog.Builder(a, ui.dialogTheme).setView(ScrollView(a).apply { addView(box) }).setOnDismissListener { if (!other) done() }.create()
        dialog.show(); dialog.window?.setBackgroundDrawable(ui.box(ui.t.card))
    }

    /** Registra el canje solo si se abrió la app de mensajes. `seen` evita gastar dos premios con un doble toque. */
    private fun claim(a: Activity, seen: Int, prize: String) {
        val p = Store.load(a)
        val fresh = seen == p.redemptions.size
        if (fresh && p.cafes(Store.today()) == 0) return
        if (text(a, p.prefs.phone, prizeMessage(prize, p.prefs.prizeDays)) && fresh) {
            Store.update(a) { x -> x.redeem(Store.today(), seen, LocalDateTime.now().withNano(0), prize).let { if (x.prefs.pickPrize) it.copy(prefs = it.prefs.copy(prize = prize)) else it } }
            Store.changed(a)
        }
    }

    /** Pide ayuda para recordar, sin decir qué toma es. */
    fun help(a: Activity) { text(a, Store.load(a).prefs.phone, (if (MEDICAL) tr("Se me está pasando mi toma de hoy. ¿Me la recuerdas? 🐱", "I'm running late with today's dose. Can you remind me? 🐱", "Estou me esquecendo da dose de hoje. Pode me lembrar? 🐱") else tr("Se me está pasando mi hábito de hoy. ¿Me lo recuerdas? 🐱", "I'm running late with today's habit. Can you remind me? 🐱", "Estou me esquecendo do hábito de hoje. Pode me lembrar? 🐱"))) }

    fun resend(a: Activity) { val p = Store.load(a); text(a, p.prefs.phone, prizeMessage(p.redemptions.last().prize, p.prefs.prizeDays)) }

    fun day(a: Activity, message: String) {
        val p = Store.load(a); val today = Store.today()
        if (!p.isComplete(today)) return
        val file = File(a.cacheDir, "share").apply { mkdirs() }.resolve("logro.png")
        file.outputStream().use { card(a, p, today).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = Uri.parse("content://app.gatito.pastillas.share/logro.png")
        val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_TEXT, message)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = ClipData.newRawUri(null, uri) }
        // `jid` lleva directo al contacto; si WhatsApp lo ignora, muestra su lista de chats.
        launch(a, WHATSAPP.map { Intent(send).setPackage(it).apply { if (p.prefs.phone.isNotEmpty()) putExtra("jid", "${p.prefs.phone}@s.whatsapp.net") } } + Intent.createChooser(send, null))
    }

    /** Dibuja la foto con el estilo elegido. Nunca incluye medicamentos, dosis ni horarios. */
    fun card(c: Context, p: Plan, today: LocalDate): Bitmap {
        val st = p.prefs.card; val s = p.streaks(today); val base = Store.colors(c, p)
        val palette = (st.palette ?: p.prefs.palette).takeIf { s.best >= it.days } ?: Palette.AZUL
        val t = palette.colors(st.light ?: base.light)
        val h = if (st.square) 1080 else 1350
        val out = Bitmap.createBitmap(1080, h, Bitmap.Config.ARGB_8888)
        Canvas(out).run {
            drawColor(t.bg)
            val flat = Paint().apply { color = t.card }
            for (k in 0..2) drawRect(60f + (2 - k) * 14, 60f + k * 14, 1020f - (2 - k) * 14, h - 60f - k * 14, flat)
            fun write(text: String, y: Float, size: Float, color: Int, bold: Boolean) = drawText(text, 540f, y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color; textSize = size; textAlign = Paint.Align.CENTER; typeface = Typeface.create(if (bold) "sans-serif-black" else "sans-serif", Typeface.NORMAL)
                while (measureText(text) > 860 && textSize > 20) textSize -= 2 })
            // Textos de arriba y de abajo; el gato ocupa lo que queda.
            var top = 100f
            val line = listOf(if (st.name) p.prefs.name else "", if (st.date) today.format(LONG_DATE) else "").filter { it.isNotBlank() }.joinToString(" · ")
            if (line.isNotEmpty()) { top += 55f; write(line, top, 40f, t.text, false) }
            if (st.shownTitle.isNotBlank()) { top += 100f; write(st.shownTitle, top, 92f, t.title, true) }
            var end = h - 110f
            write("${APP}", end, 36f, t.text, true); end -= 70f
            if (st.progress) {
                val doses = p.doses(today); val taken = doses.count { it.status == Status.TAKEN }
                if (doses.isNotEmpty()) drawBitmap(Art(t, 3f).progress(doses), null, android.graphics.RectF(200f, end - 22f, 880f, end), null)
                write((if (MEDICAL) tr("$taken de ${doses.size} tomas de hoy", "$taken of ${doses.size} doses today", "$taken de ${doses.size} doses de hoje") else tr("$taken de ${doses.size} hábitos de hoy", "$taken of ${doses.size} habits today", "$taken de ${doses.size} hábitos de hoje")), end - 50f, 40f, t.text, false); end -= 115f
            }
            if (st.streak) { write(tr("${plural(s.current, "día", "días")} de racha", "${s.current}-day streak", "${plural(s.current, "dia", "dias")} seguidos"), end, 72f, t.title, true); end -= 80f }
            val (hat, prop) = if (st.accessories) Cat.worn(p, s.best) else null to null
            val pose = if (st.pose == Mood.HAPPY) 2 else Cat.still(st.pose)
            val cat = Cat.frame(c, st.pet ?: p.prefs.pet, st.pose, pose, hat, prop, 500)
            top += 35f
            val k = minOf((end - top) / cat.height, 760f / cat.width)
            save(); translate(540f - cat.width * k / 2, (top + end - cat.height * k) / 2); scale(k, k); drawBitmap(cat, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG)); restore()
        }
        return out
    }
}

/** Puente transparente entre el widget y WhatsApp. */
class ShareActivity : Activity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        fun failed() = Toast.makeText(this, tr("No se pudo compartir. Abre ${APP}.", "Couldn't share. Open ${APP}.", "Não foi possível compartilhar. Abra o ${APP}."), Toast.LENGTH_LONG).show()
        try { Share.redeem(this, intent.getIntExtra("seen", -1), ::finish) { failed() } } catch (_: Exception) { failed(); finish() }
    }

    companion object {
        private const val REDEEM = "redeem"
        private fun intent(c: Context, code: Int, i: Intent) = PendingIntent.getActivity(c, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun redeem(c: Context, seen: Int): PendingIntent = intent(c, 2, Intent(c, ShareActivity::class.java).setAction(REDEEM).putExtra("seen", seen))
        fun day(c: Context): PendingIntent = intent(c, 3, Intent(c, CardActivity::class.java))
    }
}

/** Entrega únicamente la tarjeta recién creada, y solo a la app elegida para compartir. */
class ShareProvider : ContentProvider() {
    private fun file() = File(context!!.cacheDir, "share/logro.png")
    override fun onCreate() = true
    override fun getType(uri: Uri) = "image/png"
    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        require(uri.path == "/logro.png" && mode == "r")
        return ParcelFileDescriptor.open(file(), ParcelFileDescriptor.MODE_READ_ONLY)
    }
    override fun query(uri: Uri, projection: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor {
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(cols).apply { addRow(cols.map { when (it) { OpenableColumns.DISPLAY_NAME -> "logro.png"; OpenableColumns.SIZE -> file().length(); else -> null } }) }
    }
    override fun insert(uri: Uri, v: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
}
