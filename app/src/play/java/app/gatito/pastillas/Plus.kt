package app.gatito.pastillas

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.widget.Toast
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/** Huella SHA-256 del código con que Google revisa Plus sin comprar. El código no está en el repositorio. */
private const val REVIEW = "56cbf94875673edb610e9c11d1da3fc6f7b761cbde6fbc7f9b2c33d7d4aaece1"
internal fun opensPlus(code: String) = java.security.MessageDigest.getInstance("SHA-256").digest(code.trim().uppercase(java.util.Locale.ROOT).toByteArray()).joinToString("") { "%02x".format(it) } == REVIEW

/**
 * La compra única, solo en la versión de Google Play. La personal (src/personal) trae todo abierto y no usa internet.
 * Los recordatorios, el historial y las citas nunca dependen de ella, y lo ya creado no se pierde.
 */
object Plus {
    const val STORE = true
    /** Identificador del producto en Play Console. No se puede cambiar después de crearlo. */
    private const val ID = "plus"
    private val main = Handler(Looper.getMainLooper())
    private var client: BillingClient? = null
    private var details: ProductDetails? = null
    private var ready = false
    /** Se llama cuando cambia el precio o la compra. */
    private var changed: (() -> Unit)? = null

    private fun saved(c: Context) = c.getSharedPreferences("plus", Context.MODE_PRIVATE)
    fun on(c: Context) = saved(c).let { it.getBoolean("on", false) || it.getBoolean("review", false) }

    /** Pide ese código. Se abre dejando presionado «restaurar». */
    fun review(ui: Ui) {
        ui.ask(tr("Código de revisión", "Review code", "Código de revisão"), "", tr("Código", "Code", "Código"), InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS,
            { if (opensPlus(it)) null else tr("Ese código no es válido.", "That code isn't valid.", "Esse código não é válido.") }) { saved(ui.a).edit().putBoolean("review", true).apply(); changed?.invoke() }
    }
    val price: String? get() = details?.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice

    /** Al abrir la app: revisa si ya se compró, también en otro teléfono, y trae el precio. */
    fun start(a: Activity, update: () -> Unit) {
        changed = update
        val c = a.applicationContext
        if (client != null) { if (ready) check(c); return }
        client = BillingClient.newBuilder(c)
            .setListener { r, list -> if (r.responseCode == BillingResponseCode.OK) list?.let { bought(c, it) } else if (r.responseCode == BillingResponseCode.ITEM_ALREADY_OWNED) check(c) }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()).enableAutoServiceReconnection().build()
        client!!.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(r: BillingResult) { ready = r.responseCode == BillingResponseCode.OK; if (ready) { check(c); load() } else client = null }
            override fun onBillingServiceDisconnected() {}
        })
    }
    fun stop() { changed = null }

    private fun load(done: () -> Unit = {}) {
        val product = QueryProductDetailsParams.Product.newBuilder().setProductId(ID).setProductType(ProductType.INAPP).build()
        client?.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()) { r, found ->
            main.post { if (r.responseCode == BillingResponseCode.OK) details = found.productDetailsList.firstOrNull(); changed?.invoke(); done() }
        }
    }

    /** Google Play es quien manda: si ya no aparece la compra (por ejemplo, un reembolso), se cierra. Sin conexión no cambia nada. */
    fun check(c: Context, done: (Boolean) -> Unit = {}) {
        val b = client ?: return done(false)
        b.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()) { r, list ->
            if (r.responseCode == BillingResponseCode.OK && list.none(::owns)) set(c, false) else if (r.responseCode == BillingResponseCode.OK) bought(c, list)
            main.post { done(on(c)) }
        }
    }
    private fun owns(p: Purchase) = p.purchaseState == Purchase.PurchaseState.PURCHASED && p.productsList.any { it.productId == ID }

    private fun bought(c: Context, list: List<Purchase>) {
        list.filter(::owns).forEach { p ->
            set(c, true)
            // Sin esta confirmación, Google devuelve el dinero a los tres días.
            if (!p.isAcknowledged) client?.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) {}
        }
        if (list.any { it.purchaseState == Purchase.PurchaseState.PENDING }) main.post { Toast.makeText(c, tr("Tu pago está pendiente. Se activará al confirmarse.", "Your payment is pending. It will unlock once confirmed.", "Seu pagamento está pendente. Será ativado quando for confirmado."), Toast.LENGTH_LONG).show() }
    }
    private fun set(c: Context, on: Boolean) { if (saved(c).getBoolean("on", false) != on) { saved(c).edit().putBoolean("on", on).apply(); main.post { changed?.invoke() } } }

    val perks get() = listOf(
        tr("Crea tus propios gatos, hasta $MAX_CATS", "Create your own cats, up to $MAX_CATS", "Crie seus próprios gatos, até $MAX_CATS"),
        tr("Accesorios de temporada", "Seasonal accessories", "Acessórios de temporada"),
        tr("Todos los premios propios que quieras", "As many rewards of your own as you like", "Quantos prêmios seus você quiser"),
    )

    /** Hace algo que pide la compra, o la ofrece. */
    fun use(ui: Ui, act: () -> Unit) { if (on(ui.a)) act() else offer(ui) }

    fun offer(ui: Ui) = ui.run {
        lateinit var dialog: AlertDialog
        val body = column(18).apply {
            addView(CatView(a, pet, Mood.HAPPY, null, null, true), lp(h = 130))
            addView(text("${APP} Plus", 24f, t.title, true, true), lp(top = 6))
            addView(text(tr("Un solo pago, para siempre. Sin suscripción.", "One payment, forever. No subscription.", "Um único pagamento, para sempre. Sem assinatura."), 14f, center = true), lp(top = 2))
            perks.forEach { addView(text("•  $it", 15.5f, t.title), lp(top = 10)) }
            addView(text(tr("Tus recordatorios son gratis siempre.", "Your reminders are always free.", "Seus lembretes são grátis para sempre."), 13f, center = true), lp(top = 14))
            addView(button(price?.let { tr("desbloquear por $it", "unlock for $it", "desbloquear por $it") } ?: tr("desbloquear", "unlock", "desbloquear")) { dialog.dismiss(); buy(ui) }, lp(top = 12))
            addView(button(tr("ahora no", "not now", "agora não"), false) { dialog.dismiss() }, lp(top = 8))
        }
        dialog = AlertDialog.Builder(a, dialogTheme).setView(android.widget.ScrollView(a).apply { addView(body) }).create()
        dialog.show(); dialog.window?.setBackgroundDrawable(box(t.card))
    }

    private fun failed(ui: Ui) { if (!ui.a.isFinishing && !ui.a.isDestroyed) ui.problem(tr("No se pudo conectar con Google Play. Revisa tu conexión e intenta de nuevo. No se te cobró nada.", "Couldn't connect to Google Play. Check your connection and try again. You weren't charged.", "Não foi possível conectar ao Google Play. Verifique sua conexão e tente de novo. Nada foi cobrado.")) }

    private fun buy(ui: Ui) {
        if (client == null) { changed?.let { start(ui.a, it) }; return failed(ui) }
        // El precio puede haber cambiado: se pide de nuevo justo antes de comprar.
        load {
            val d = details ?: return@load failed(ui)
            val item = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d)
            d.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken?.let { item.setOfferToken(it) }
            val r = client?.launchBillingFlow(ui.a, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(item.build())).build())
            if (r?.responseCode != BillingResponseCode.OK && r?.responseCode != BillingResponseCode.ITEM_ALREADY_OWNED) failed(ui)
        }
    }

    fun restore(ui: Ui) {
        if (client == null || !ready) { changed?.let { start(ui.a, it) }; return failed(ui) }
        check(ui.a.applicationContext) { ok -> Toast.makeText(ui.a, if (ok) tr("¡Listo! Plus está activo.", "Done! Plus is active.", "Pronto! O Plus está ativo.") else tr("No encontré una compra en esta cuenta de Google.", "I didn't find a purchase on this Google account.", "Não encontrei uma compra nesta conta do Google."), Toast.LENGTH_LONG).show() }
    }
}
