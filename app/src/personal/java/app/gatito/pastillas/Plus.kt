package app.gatito.pastillas

import android.app.Activity
import android.content.Context

/** Versión personal: todo abierto, sin compras y sin permiso de internet. Debe ofrecer lo mismo que src/play. */
@Suppress("UNUSED_PARAMETER")
object Plus {
    const val STORE = false
    val price: String? = null
    val perks = emptyList<String>()
    fun on(c: Context) = true
    fun start(a: Activity, update: () -> Unit) {}
    fun stop() {}
    fun use(ui: Ui, act: () -> Unit) = act()
    fun offer(ui: Ui) {}
    fun restore(ui: Ui) {}
    fun review(ui: Ui) {}
}
