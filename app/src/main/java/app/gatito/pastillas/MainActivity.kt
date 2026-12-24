package app.gatito.pastillas

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.Toast
import java.time.LocalDate

/** Contiene las cuatro secciones. Cada una se vuelve a dibujar completa a partir del plan guardado. */
class MainActivity : Activity() {
    enum class Tab(private val name3: Say, val icon: Sprite) { HOME(Say("Inicio", "Home", "Início"), Icons.home), CALENDAR(Say("Calendario", "Calendar", "Calendário"), Icons.calendar), REWARDS(Say("Recompensas", "Rewards", "Recompensas"), Icons.cup), SETTINGS(Say("Configuración", "Settings", "Configurações"), Icons.gear); val label get() = name3.now }

    lateinit var ui: Ui
    var plan = Plan()
    var tab = Tab.HOME
    var month: LocalDate = Store.today().withDayOfMonth(1)
    var period = 1
    /** Sección abierta en Configuración. */
    var opened: String? = null
    private var scroll: KeepScroll? = null
    private var write: ((java.io.OutputStream) -> Unit)? = null

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        b?.let { tab = Tab.entries[it.getInt("tab")]; month = LocalDate.parse(it.getString("month")); period = it.getInt("period"); opened = it.getString("opened") }
    }
    override fun onSaveInstanceState(o: Bundle) { super.onSaveInstanceState(o); o.putInt("tab", tab.ordinal); o.putString("month", "$month"); o.putInt("period", period); o.putString("opened", opened) }
    override fun onResume() { super.onResume(); render(true); celebrate(); Plus.start(this) { if (!isDestroyed) render(true) } }
    override fun onDestroy() { if (isFinishing) Plus.stop(); super.onDestroy() }

    override fun onRequestPermissionsResult(code: Int, names: Array<out String>, results: IntArray) { super.onRequestPermissionsResult(code, names, results); render(true) }

    fun go(t: Tab) { tab = t; render(false) }

    fun render(keep: Boolean) {
        val y = if (keep) scroll?.position ?: 0 else 0
        val loaded = runCatching { Store.load(this) }
        plan = loaded.getOrDefault(Plan())
        val t = Store.colors(this, plan)
        setTheme(if (t.light) R.style.App else R.style.App_Dark)
        ui = Ui(this, t, plan.prefs.pet)
        if (plan.prefs.privacy) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val root = ui.column()
        val page = ui.column(18)
        val sv = KeepScroll(this, y).apply { addView(page); isFillViewport = true }
        root.addView(sv, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        if (loaded.isFailure) damaged(page) else {
            when (tab) { Tab.HOME -> home(page); Tab.CALENDAR -> calendar(page); Tab.REWARDS -> rewards(page); Tab.SETTINGS -> settings(page) }
            root.addView(nav())
        }
        ui.window(root); setContentView(root)
        scroll = sv
        if (!keep && plan.prefs.animations) { page.alpha = 0f; page.animate().alpha(1f).setDuration(160).start() }
    }

    private fun nav() = ui.row().apply {
        setBackgroundColor(ui.t.card)
        Tab.entries.forEach { x ->
            val on = x == tab
            addView(ui.tap(ui.column(6).apply {
                gravity = Gravity.CENTER
                addView(ui.icon(x.icon, 24, if (on) ui.t.lit else ui.t.text), ui.lp(24, 24))
                addView(ui.text(x.label, 11.5f, if (on) ui.t.title else ui.t.text, center = true).apply { maxLines = 1 }, ui.lp(top = 3))
            }, ui.t.card, x.label) { go(x) }.apply { isSelected = on }, ui.lp(0, 62, 1f))
        }
    }

    /** Los datos no se pueden leer: no se tocan, y se ofrece restaurar una copia. */
    private fun damaged(box: LinearLayout) = ui.run {
        box.addView(CatView(a, pet, Mood.ANGRY, null, null, true), lp(h = 200))
        box.addView(text(tr("No pude leer tus datos", "I couldn't read your data", "Não consegui ler seus dados"), 22f, t.title, true, true), lp(top = 10))
        box.addView(text(tr("No los he borrado. Puedes restaurar una copia de seguridad.", "I haven't deleted anything. You can restore a backup.", "Não apaguei nada. Você pode restaurar um backup."), center = true), lp(top = 6))
        box.addView(button(tr("restaurar una copia", "restore a backup", "restaurar um backup")) { pickBackup() }, lp(top = 18))
    }

    /** Guarda un cambio, actualiza widgets y avisos, y celebra si corresponde. */
    fun change(edit: (Plan) -> Plan) {
        val before = plan
        try { val after = Store.update(this, edit); Store.changed(this); stockCheck(this, before, after) }
        catch (_: Exception) { ui.problem(tr("No se pudo guardar. Intenta de nuevo.", "Couldn't save. Try again.", "Não foi possível salvar. Tente de novo.")); return }
        render(true); celebrate(before)
    }
    fun prefs(edit: Prefs.() -> Prefs) = change { it.copy(prefs = it.prefs.edit()) }

    private fun celebrate(before: Plan? = null) {
        val today = Store.today()
        val fresh = plan.achieved(today).filter { it !in plan.celebrated }
        val cafe = before != null && plan.cafes(today) > before.cafes(today)
        if (fresh.isEmpty() && !cafe) return
        if (fresh.isNotEmpty()) plan = Store.update(this) { it.copy(celebrated = it.celebrated + fresh) }
        Celebration(this, ui, plan, fresh.maxOrNull(), cafe).show()
    }

    fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
    fun askNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }
    fun openSettings(action: String) = try {
        startActivity(Intent(action).apply {
            putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName)
            if (action != android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS) data = android.net.Uri.fromParts("package", packageName, null)
        })
    } catch (_: Exception) { ui.problem(tr("Ábrelo desde los ajustes de tu teléfono.", "Open it from your phone's settings.", "Abra pelas configurações do seu celular.")) }
    fun hasWidget() = getSystemService(android.appwidget.AppWidgetManager::class.java).let { m ->
        listOf(PillWidget::class.java, MediumWidget::class.java, SmallWidget::class.java).any { m.getAppWidgetIds(android.content.ComponentName(this, it)).isNotEmpty() } }
    fun pinWidget(kind: Class<*>) {
        val m = getSystemService(android.appwidget.AppWidgetManager::class.java)
        if (!m.isRequestPinAppWidgetSupported || !m.requestPinAppWidget(android.content.ComponentName(this, kind), null, null)) toast(tr("Mantén presionada tu pantalla de inicio y elige Widgets", "Touch and hold your home screen, then choose Widgets", "Toque e segure a tela inicial e escolha Widgets"))
    }
    fun editMed(id: String?) = startActivityForResult(Intent(this, MedActivity::class.java).putExtra("id", id), MED)

    fun export(name: String, type: String, writer: (java.io.OutputStream) -> Unit) { write = writer; start(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType(type).putExtra(Intent.EXTRA_TITLE, name), SAVE) }
    fun pickBackup() = start(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), RESTORE)
    fun pickContact() = start(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI), CONTACT)
    private fun start(i: Intent, code: Int) { try { startActivityForResult(i, code) } catch (_: Exception) { ui.problem(tr("Tu teléfono no tiene una app para esto.", "Your phone doesn't have an app for this.", "Seu celular não tem um app para isso.")) } }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        if (result != RESULT_OK) return
        if (code == MED) { askNotifications(); return }
        val uri = data?.data ?: return
        render(true)
        when (code) {
            SAVE -> { val w = write ?: return ui.problem(tr("Vuelve a intentar la exportación.", "Try exporting again.", "Tente exportar de novo.")); ui.busy(tr("Preparando tu archivo…", "Preparing your file…", "Preparando seu arquivo…"), { contentResolver.openOutputStream(uri, "wt")!!.use(w) }) { toast(tr("Archivo guardado", "File saved", "Arquivo salvo")) } }
            CONTACT -> runCatching {
                contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)!!.use { it.moveToFirst(); it.getString(0) to it.getString(1) }
            }.onSuccess { (n, number) ->
                val digits = number.filter { it.isDigit() }
                prefs { copy(contact = n, phone = digits) }
                if (!number.trim().startsWith("+")) askPhone(tr("Agrega el código de país", "Add the country code", "Adicione o código do país"))
            }.onFailure { ui.problem(tr("No se pudo leer el contacto. Puedes escribir el número.", "Couldn't read the contact. You can type the number.", "Não foi possível ler o contato. Você pode digitar o número.")) }
            RESTORE -> ui.busy(tr("Leyendo tu copia…", "Reading your backup…", "Lendo seu backup…"), {
                val raw = contentResolver.openInputStream(uri)!!.use { s -> val b = s.readNBytesCompat(20_000_000); String(b, Charsets.UTF_8) }
                try { Codec.decode(raw) } catch (_: Exception) { throw IllegalArgumentException(tr("Ese archivo no es una copia de ${APP}. Tus datos no cambiaron.", "That file isn't a ${APP} backup. Your data didn't change.", "Esse arquivo não é um backup do ${APP}. Seus dados não mudaram.")) }
            }) { p ->
                ui.confirm(tr("¿Restaurar esta copia?", "Restore this backup?", "Restaurar este backup?"), (if (MEDICAL) tr("Tiene ${plural(p.meds.size, "medicamento", "medicamentos")} y ${plural(p.days.size, "día", "días")} de historial. Reemplaza lo que hay ahora en la app.", "It has ${plural(p.meds.size, "medicine", "medicines")} and ${plural(p.days.size, "day", "days")} of history. It replaces what's in the app now.", "Tem ${plural(p.meds.size, "medicamento", "medicamentos")} e ${plural(p.days.size, "dia", "dias")} de histórico. Substitui o que está no app agora.") else tr("Tiene ${plural(p.meds.size, "hábito", "hábitos")} y ${plural(p.days.size, "día", "días")} de historial. Reemplaza lo que hay ahora en la app.", "It has ${plural(p.meds.size, "habit", "habits")} and ${plural(p.days.size, "day", "days")} of history. It replaces what's in the app now.", "Tem ${plural(p.meds.size, "hábito", "hábitos")} e ${plural(p.days.size, "dia", "dias")} de histórico. Substitui o que está no app agora.")), tr("Restaurar", "Restore", "Restaurar")) {
                    runCatching { Store.save(this, p); Reminders.cancelAll(this); Store.changed(this) }.onSuccess { render(false); toast(tr("Copia restaurada", "Backup restored", "Backup restaurado")) }.onFailure { ui.problem(tr("No se pudo restaurar.", "Couldn't restore.", "Não foi possível restaurar.")) }
                }
            }
        }
    }
    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(16384)
        while (true) { val n = read(buf); if (n < 0) break; out.write(buf, 0, n); require(out.size() <= max) { tr("El archivo es demasiado grande.", "The file is too large.", "O arquivo é grande demais.") } }
        return out.toByteArray()
    }

    fun askPhone(title: String = tr("Número de WhatsApp", "WhatsApp number", "Número do WhatsApp")) = ui.ask(title, plan.prefs.phone, "52 55 1234 5678", android.text.InputType.TYPE_CLASS_PHONE,
        { s -> s.filter { it.isDigit() }.length.let { if (it == 0 || it in 10..15) null else tr("Incluye el código de país", "Include the country code", "Inclua o código do país") } }) { s -> prefs { copy(phone = s.filter { it.isDigit() }) } }

    companion object { const val MED = 10; private const val SAVE = 11; private const val RESTORE = 12; private const val CONTACT = 13 }
}
