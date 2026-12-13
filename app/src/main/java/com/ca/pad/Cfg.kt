package com.ca.pad

import android.content.Context
import android.content.SharedPreferences
import android.util.SparseArray
import android.util.SparseIntArray
import android.view.KeyEvent
import kotlin.math.*

class Stick { var dz = .1f; var sx = 1f; var sy = 1f; var curve = 1f; var ix = false; var iy = false }

object Cfg {
    lateinit var p: SharedPreferences
    var name = "Padrão"
    val map = SparseIntArray()
    val taps = SparseArray<Pair<Int, Int>>()
    val sticks = arrayOf(Stick(), Stick())
    var swap = false
    var foreground = false

    fun init(c: Context) {
        p = c.applicationContext.getSharedPreferences("cfg", 0)
        name = p.getString("cur", "Padrão")!!
        load()
    }
    fun int(k: String, d: Int) = p.getInt("$name|$k", d)
    fun put(k: String, v: Int) { p.edit().putInt("$name|$k", v).apply(); load() }
    fun load() {
        map.clear(); taps.clear()
        for ((key, v) in p.all) {
            if (!key.startsWith("$name|") || v !is Int) continue
            val k = key.substringAfter('|')
            val code = k.drop(1).toIntOrNull() ?: continue
            if (k[0] == 'k') map.put(code, v)
            if (k[0] == 't') taps.put(code, Pair(v / 1000, v % 1000))
        }
        sticks.forEachIndexed { i, s ->
            s.dz = int("s${i}dz", 10) / 100f
            s.sx = int("s${i}sx", 100) / 100f
            s.sy = int("s${i}sy", 100) / 100f
            s.curve = int("s${i}cv", 100) / 100f
            s.ix = int("s${i}ix", 0) == 1
            s.iy = int("s${i}iy", 0) == 1
        }
        swap = int("swap", 0) == 1
    }
    fun clear(k: String) { p.edit().remove("$name|$k").apply(); load() }
    fun reset() {
        val e = p.edit()
        p.all.keys.filter { it.startsWith("$name|") }.forEach { e.remove(it) }
        e.apply(); load()
    }
    fun profiles() = (p.getStringSet("profiles", emptySet())!! + "Padrão").sorted()
    fun select(n: String) {
        name = n
        p.edit().putString("cur", n).putStringSet("profiles", (profiles() + n).toSet()).apply()
        load()
    }
    /** Zona morta radial reescalada, curva de resposta, sensibilidade e inversão. Sem suavização (sem atraso). */
    fun process(i: Int, x: Float, y: Float): Pair<Float, Float> {
        val s = sticks[i]
        val m = hypot(x, y)
        if (m <= s.dz) return Pair(0f, 0f)
        val g = min(1f, (m - s.dz) / (1f - s.dz)).pow(s.curve) / m
        return Pair((x * g * s.sx * if (s.ix) -1 else 1).coerceIn(-1f, 1f),
                    (y * g * s.sy * if (s.iy) -1 else 1).coerceIn(-1f, 1f))
    }
    fun label(c: Int) = if (c == -1) "OFF" else
        KeyEvent.keyCodeToString(c).removePrefix("KEYCODE_").removePrefix("BUTTON_")
}
