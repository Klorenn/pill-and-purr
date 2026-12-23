package app.gatito.pastillas

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/** Rectángulo con esquinas escalonadas, como un botón de 8 bits. */
class PixelBox(private val color: Int, private val u: Float, private val border: Int = 0) : Drawable() {
    private val p = Paint()
    private fun steps(c: Canvas, inset: Float, color: Int) {
        p.color = color
        val b = bounds
        for (k in 0..2) c.drawRect(b.left + inset + (2 - k) * u, b.top + inset + k * u, b.right - inset - (2 - k) * u, b.bottom - inset - k * u, p)
    }
    override fun draw(c: Canvas) { if (border != 0) { steps(c, 0f, border); steps(c, u * .8f, color) } else steps(c, 0f, color) }
    override fun setAlpha(a: Int) {}
    override fun setColorFilter(f: ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity() = PixelFormat.TRANSLUCENT
}

/** ScrollView que vuelve a su posición después de redibujar la pantalla. */
class KeepScroll(a: Activity, private var target: Int) : android.widget.ScrollView(a) {
    val position get() = if (target > 0) target else scrollY
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) { super.onLayout(changed, l, t, r, b); if (target > 0) { scrollTo(0, target); target = 0 } }
}

/** Componentes con el estilo de la app. */
class Ui(val a: Activity, val t: Colors, val pet: Pet = Pet.PADME) {
    val d = a.resources.displayMetrics.density
    fun dp(n: Int) = (n * d).toInt()
    fun box(color: Int, border: Int = 0) = PixelBox(color, 3 * d, border)
    fun lp(w: Int = MATCH_PARENT, h: Int = WRAP_CONTENT, weight: Float = 0f, top: Int = 0, start: Int = 0) =
        LinearLayout.LayoutParams(if (w > 0) dp(w) else w, if (h > 0) dp(h) else h, weight).apply { topMargin = dp(top); marginStart = dp(start) }

    fun column(pad: Int = 0) = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(pad), dp(pad), dp(pad), dp(pad)) }
    fun row() = LinearLayout(a).apply { gravity = Gravity.CENTER_VERTICAL }
    fun text(s: String, size: Float = 15f, color: Int = t.text, black: Boolean = false, center: Boolean = false) = TextView(a).apply {
        text = s; textSize = size; setTextColor(color); if (black) typeface = Typeface.create("sans-serif-black", Typeface.NORMAL); if (center) gravity = Gravity.CENTER
    }
    fun image(b: Bitmap, desc: String? = null) = ImageView(a).apply { setImageBitmap(b); adjustViewBounds = true; contentDescription = desc; if (desc == null) importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    fun icon(s: Sprite, size: Int, color: Int, desc: String? = null) = image(Pixel.bitmap(s, dp(size), color), desc)

    fun <V : View> tap(v: V, color: Int, desc: String? = null, click: () -> Unit): V = v.apply {
        background = RippleDrawable(ColorStateList.valueOf(Color.argb(60, Color.red(t.lit), Color.green(t.lit), Color.blue(t.lit))), box(color), null)
        isClickable = true; isFocusable = true; desc?.let { contentDescription = it }; setOnClickListener { click() }
    }
    fun card(parent: LinearLayout, title: String? = null, top: Int = 12, fill: LinearLayout.() -> Unit) = column(16).apply {
        background = box(t.card)
        title?.let { addView(text(it, 17f, t.title, true), lp().apply { bottomMargin = dp(8) }) }
        fill(); parent.addView(this, lp(top = top))
    }
    /** Sección plegable: cerrada muestra un resumen. */
    fun section(parent: LinearLayout, title: String, summary: String, open: Boolean, click: () -> Unit, fill: LinearLayout.() -> Unit) = column().apply {
        background = box(t.card)
        addView(tap(row().apply {
            minimumHeight = dp(60); setPadding(dp(16), dp(10), dp(16), dp(10))
            addView(column().apply { addView(text(title, 17f, t.title, true)); if (!open) addView(text(summary.cap(), 13f).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END }) }, lp(0, weight = 1f))
            addView(text(if (open) "−" else "+", 24f, t.title, true), lp(WRAP_CONTENT, start = 10))
        }, t.card, tr("$title. ${if (open) "Cerrar" else "$summary. Abrir"}", "$title. ${if (open) "Close" else "$summary. Open"}", "$title. ${if (open) "Fechar" else "$summary. Abrir"}"), click), lp())
        if (open) addView(column(16).apply { setPadding(paddingLeft, 0, paddingRight, paddingBottom); fill() }, lp())
        parent.addView(this, lp(top = 12))
    }
    fun button(s: String, main: Boolean = true, click: () -> Unit) = tap(text(s.cap(), 15f, if (main) t.onMain else t.title, center = true).apply {
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); minHeight = dp(48); setPadding(dp(10), dp(6), dp(10), dp(6)) }, if (main) t.main else t.slot, click = click)
    fun chip(s: String, on: Boolean, click: () -> Unit) = tap(text(s.cap(), 14f, if (on) t.onMain else t.title, center = true).apply {
        minHeight = dp(44); minWidth = dp(44); setPadding(dp(13), dp(4), dp(13), dp(4)); isSelected = on }, if (on) t.main else t.slot, click = click)
    fun chips(vararg v: View) = HorizontalScrollView(a).apply {
        isHorizontalScrollBarEnabled = false
        addView(row().apply { v.forEachIndexed { i, x -> addView(x, lp(WRAP_CONTENT, start = if (i > 0) 6 else 0)) } })
    }
    fun <T> choice(options: List<Pair<String, T>>, now: T, pick: (T) -> Unit) = chips(*options.map { (s, v) -> chip(s, v == now) { pick(v) } }.toTypedArray())

    /** Tarjeta con dibujo, para elegir. */
    fun tile(s: Sprite, title: String, detail: String = "", on: Boolean = false, click: () -> Unit) = tap(column(10).apply {
        gravity = Gravity.CENTER; isSelected = on; minimumHeight = dp(112)
        addView(image(Pixel.sticker(s, dp(60))), lp(60, 60)); addView(text(title.cap(), 15f, if (on) t.onMain else t.title, true, true), lp(top = 6))
        if (detail.isNotEmpty()) addView(text(detail, 12.5f, if (on) t.onMain else t.text, center = true), lp(top = 2))
    }, if (on) t.main else t.slot, tr("$title${if (detail.isNotEmpty()) ", $detail" else ""}${if (on) ", elegido" else ""}", "$title${if (detail.isNotEmpty()) ", $detail" else ""}${if (on) ", selected" else ""}", "$title${if (detail.isNotEmpty()) ", $detail" else ""}${if (on) ", selecionado" else ""}"), click)
    /** Tarjetas de dos en dos, del mismo alto. */
    fun tiles(list: List<View>) = column().apply { list.chunked(2).forEachIndexed { r, pair ->
        addView(row().apply { pair.forEachIndexed { i, v -> addView(v, lp(0, MATCH_PARENT, 1f, start = if (i > 0) 8 else 0)) } }, lp(top = if (r > 0) 8 else 0)) } }

    /** Fila de ajustes: título, valor y acción. */
    fun setting(title: String, value: String = "", click: () -> Unit) = tap(row().apply {
        minimumHeight = dp(48); setPadding(dp(12), dp(8), dp(12), dp(8))
        addView(text(title, 15f, t.title), lp(0, weight = 1f)); addView(text(value, 14f).apply { gravity = Gravity.END }, lp(WRAP_CONTENT, start = 10))
    }, t.slot, click = click)
    fun toggle(title: String, on: Boolean, detail: String = "", click: (Boolean) -> Unit) = tap(row().apply {
        minimumHeight = dp(48); setPadding(dp(12), dp(8), dp(12), dp(8))
        addView(column().apply { addView(text(title, 15f, t.title)); if (detail.isNotEmpty()) addView(text(detail, 12.5f)) }, lp(0, weight = 1f))
        addView(image(Art(t, d).status(if (on) Status.TAKEN else Status.PENDING, dp(26))), lp(26, 26, start = 10))
    }, t.slot, tr("$title, ${if (on) "activado" else "desactivado"}", "$title, ${if (on) "on" else "off"}", "$title, ${if (on) "ativado" else "desativado"}")) { click(!on) }

    fun input(value: String, hint: String, type: Int, change: (String) -> Unit) = EditText(a).apply {
        isSaveEnabled = false; inputType = type; setText(value); this.hint = hint; textSize = 16f; isSingleLine = true
        setTextColor(t.title); setHintTextColor(t.text); background = box(t.slot); setPadding(dp(14), 0, dp(14), 0); minHeight = dp(50)
        addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable) = change(e.toString())
            override fun beforeTextChanged(s: CharSequence?, x: Int, y: Int, z: Int) {}
            override fun onTextChanged(s: CharSequence?, x: Int, y: Int, z: Int) {}
        })
    }

    val dialogTheme = if (t.light) android.R.style.Theme_DeviceDefault_Light_Dialog_Alert else android.R.style.Theme_DeviceDefault_Dialog_Alert

    fun ask(title: String, value: String, hint: String, type: Int = InputType.TYPE_CLASS_TEXT, error: (String) -> String? = { null }, save: (String) -> Unit): AlertDialog {
        var now = value
        val field = input(value, hint, type) { now = it }
        val dialog = AlertDialog.Builder(a, dialogTheme).setTitle(title).setView(column(20).apply { addView(field, lp()) }).setNegativeButton(tr("Cancelar", "Cancel", "Cancelar"), null).setPositiveButton(tr("Guardar", "Save", "Salvar"), null).create()
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { val e = error(now.trim()); if (e != null) field.error = e else { save(now.trim()); dialog.dismiss() } }
        return dialog
    }
    fun confirm(title: String, message: String, yes: String, act: () -> Unit) {
        AlertDialog.Builder(a).setTitle(title).setMessage(message).setNegativeButton(tr("Cancelar", "Cancel", "Cancelar"), null).setPositiveButton(yes) { _, _ -> act() }.show()
    }

    /** Error técnico, con el gato enojado. */
    fun problem(message: String) {
        AlertDialog.Builder(a).setView(column(20).apply {
            addView(CatView(a, pet, Mood.ANGRY, null, null, true), lp(h = 150)); addView(text(tr("Algo falló", "Something went wrong", "Algo deu errado"), 19f, center = true).apply { setTextAppearance(android.R.style.TextAppearance_DeviceDefault_DialogWindowTitle) }, lp())
            addView(TextView(a).apply { text = message; gravity = Gravity.CENTER }, lp(top = 6))
        }).setPositiveButton(tr("Entendido", "Got it", "Entendi"), null).show()
    }

    /** Trabajo en segundo plano con el gato pensando. */
    fun <T> busy(message: String, work: () -> T, done: (T) -> Unit) {
        val wait = AlertDialog.Builder(a).setCancelable(false).setView(column(20).apply {
            addView(CatView(a, pet, Mood.THINKING, null, null, true), lp(h = 150)); addView(TextView(a).apply { text = message; gravity = Gravity.CENTER }, lp(top = 8)) }).show()
        Thread {
            val r = runCatching(work)
            a.runOnUiThread {
                if (a.isDestroyed) return@runOnUiThread
                wait.dismiss()
                r.onSuccess(done).onFailure { problem(it.message?.takeIf { _ -> it is IllegalArgumentException } ?: tr("No se pudo completar. Tus datos no cambiaron.", "Couldn't finish. Your data didn't change.", "Não foi possível concluir. Seus dados não mudaram.")) }
            }
        }.start()
    }

    /** Aplica fondo, barras del sistema y márgenes seguros. */
    fun window(root: View) {
        a.window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(t.bg))
        @Suppress("DEPRECATION")
        a.window.decorView.systemUiVisibility = if (t.light) View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0
        @Suppress("DEPRECATION")
        if (Build.VERSION.SDK_INT < 35) { a.window.statusBarColor = t.bg; a.window.navigationBarColor = t.bg }
        root.setOnApplyWindowInsetsListener { v, i ->
            if (Build.VERSION.SDK_INT >= 30) i.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime()).let { v.setPadding(it.left, it.top, it.right, it.bottom) }
            else @Suppress("DEPRECATION") v.setPadding(i.systemWindowInsetLeft, i.systemWindowInsetTop, i.systemWindowInsetRight, i.systemWindowInsetBottom)
            i
        }
    }

    /** Barras de cumplimiento; null significa sin tomas. */
    fun bars(list: List<Pair<String, Int?>>) = row().apply {
        gravity = Gravity.BOTTOM
        list.forEach { (name, v) ->
            addView(column().apply {
                gravity = Gravity.CENTER_HORIZONTAL or Gravity.BOTTOM; contentDescription = tr("$name: ${v?.let { "$it por ciento" } ?: "sin datos"}", "$name: ${v?.let { "$it percent" } ?: "no data"}", "$name: ${v?.let { "$it por cento" } ?: "sem dados"}")
                addView(View(a).apply { setBackgroundColor(if (v == null) t.slot else t.lit) }, lp(16, maxOf(3, (v ?: 0) * 56 / 100)))
                addView(text(name, 11f, center = true), lp(top = 4))
            }, lp(0, 82, 1f))
        }
    }
}
