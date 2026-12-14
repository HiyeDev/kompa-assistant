package com.hiyedev.kompa.data

import android.content.Context
import org.json.JSONArray
import java.text.Normalizer

/** Lista de la compra guardada en local (SharedPreferences, como JSON). */
class ShoppingListStore(context: Context) {

    private val prefs = context.getSharedPreferences("lista_compra", Context.MODE_PRIVATE)

    fun getAll(): List<String> {
        val arr = JSONArray(prefs.getString(KEY, "[]") ?: "[]")
        return List(arr.length()) { arr.getString(it) }
    }

    /** Añade los que no estén ya. Devuelve los realmente añadidos. */
    fun addAll(newItems: List<String>): List<String> {
        val current = getAll().toMutableList()
        val added = newItems.filter { item -> current.none { same(it, item) } }.distinctBy { key(it) }
        current += added
        save(current)
        return added
    }

    /** Quita los que coincidan (sin importar mayúsculas ni tildes). Devuelve los quitados. */
    fun removeAll(toRemove: List<String>): List<String> {
        val current = getAll()
        val removed = current.filter { item -> toRemove.any { same(it, item) } }
        save(current - removed.toSet())
        return removed
    }

    fun remove(item: String) {
        save(getAll().filterNot { it == item })
    }

    fun clear() = save(emptyList())

    private fun save(list: List<String>) {
        prefs.edit().putString(KEY, JSONArray(list).toString()).apply()
    }

    private fun same(a: String, b: String) = key(a) == key(b)

    private fun key(s: String): String =
        Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

    private companion object {
        const val KEY = "items"
    }
}
